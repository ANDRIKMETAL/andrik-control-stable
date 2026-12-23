package com.andrikmetal.eyelocal;

import android.content.Context;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

/** Bounded, local scan of the first audio track, using decoded PCM window levels. */
final class ClipAudioQuality {
 record Result(boolean trackPresent,long startedMs,long analyzedMs,boolean complete,List<AudioQualityPolicy.Finding> findings,List<Long> accents,MusicWavePolicy.Envelope waveform,List<Long> rhythm) {}
 private static final long MAX_US=600_000_000L, TIME_BUDGET_NS=25_000_000_000L;
 private static final long MAX_BYTES=256L*1024*1024;
 private static final int MAX_ITERATIONS=240_000;
 static Result analyze(Context context,Uri uri,long endMs,BooleanSupplier canceled)throws Exception{
  return scan(context,uri,endMs,canceled,false,null);
 }
 static Result accents(Context context,Uri uri,long endMs,BooleanSupplier canceled)throws Exception{
  return scan(context,uri,endMs,canceled,true,null);
 }
 static SpectrumPolicy.Spectrum spectrum(Context context,Uri uri,long endMs,BooleanSupplier canceled)throws Exception{
  var capture=new SpectrumPolicy.Capture();
  Result scanned=scan(context,uri,endMs,canceled,true,capture);
  if(!scanned.trackPresent())throw new IllegalArgumentException("Музыка не найдена.");
  long sourceMs=AudioMetadata.read(context,uri).lengthUs()/1000;
  return capture.finish(sourceMs);
 }
 record TimelineSignal(MusicWavePolicy.Envelope waveform,SpectrumPolicy.Spectrum spectrum){}
 /** One PCM pass for both timeline displays, no microphone or duplicate decode. */
 static TimelineSignal timelineSignal(Context context,Uri uri,long endMs,BooleanSupplier canceled)throws Exception{
  java.io.File detached=StudioPhotoProvider.detachedAudio(context,uri);
  if(detached!=null)return detachedTimelineSignal(detached,endMs,canceled);
  var capture=new SpectrumPolicy.Capture();
  var result=scan(context,uri,endMs,canceled,true,capture);
  return new TimelineSignal(result.waveform(),capture.finish(result.analyzedMs()));
 }
 // Our generated PCM needs no second MediaCodec pass to show the waveform.
 static TimelineSignal detachedTimelineSignal(java.io.File file,long endMs,BooleanSupplier canceled)throws Exception{
  var format=AudioMetadata.detachedWav(file);
  long frames=Math.min((file.length()-44)/(format.channels()*2L),Math.max(0,Math.min(endMs,MontagePolicy.MAX_MS))*format.rate()/1000);
  var wave=new MusicWavePolicy.Capture();var spectrum=new SpectrumPolicy.Capture();
  byte[] bytes=new byte[4096*format.channels()*2];
  try(var in=new java.io.RandomAccessFile(file,"r")){
   in.seek(44);
   for(long n=0;n<frames;){
    check(canceled);int count=(int)Math.min(4096,frames-n);in.readFully(bytes,0,count*format.channels()*2);
    var b=java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN);
    for(int k=0;k<count;k++){
     double l=b.getShort()/32768d,r=format.channels()==2?b.getShort()/32768d:l;
     long us=(n+k)*1_000_000L/format.rate();wave.accept(us,Math.max(Math.abs(l),Math.abs(r)));spectrum.sample(us,format.rate(),(l+r)/2);
    }
    n+=count;
   }
  }
  long end=frames*1000/format.rate();
  return new TimelineSignal(wave.finish(0,end),spectrum.finish(end));
 }
 private static Result scan(Context context,Uri uri,long endMs,BooleanSupplier canceled,boolean forAccents,SpectrumPolicy.Capture spectrum)throws Exception{
  long limit=Math.min(Math.max(0L,endMs),MAX_US/1000)*1000;
  MediaExtractor reader=new MediaExtractor();
  MediaCodec codec=null;
  try{
   check(canceled);reader.setDataSource(context,uri,null);
   int audio=-1;MediaFormat input=null;
   for(int i=0;i<reader.getTrackCount();i++){
    MediaFormat candidate=reader.getTrackFormat(i);String type=candidate.getString(MediaFormat.KEY_MIME);
    if(type==null)continue;
    if(audio<0&&type.startsWith("audio/")){audio=i;input=candidate;}
   }
   if(audio<0)return new Result(false,0,0,true,List.of(),List.of(),null,List.of());
   if(limit==0)return new Result(true,0,0,true,List.of(),List.of(),null,List.of());
   reader.selectTrack(audio);reader.seekTo(0,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
   check(canceled);
   codec=MediaCodec.createDecoderByType(input.getString(MediaFormat.KEY_MIME));
   codec.configure(input,null,null,0);codec.start();
   boolean queuedEnd=false,outputEnd=false,rangeEnd=false,naturalEnd=false,budgetEnd=false;
   AudioQualityPolicy qc=forAccents?null:new AudioQualityPolicy();
   AccentPolicy accents=forAccents?new AccentPolicy():null;
   MusicWavePolicy.Capture wave=forAccents?new MusicWavePolicy.Capture():null;
   MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
   long deadline=System.nanoTime()+TIME_BUDGET_NS, analyzed=0, started=-1, bytes=0;
   int rate=input.getInteger(MediaFormat.KEY_SAMPLE_RATE),channels=input.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
   int encoding=AudioFormat.ENCODING_PCM_16BIT;
   for(int iterations=0;iterations<MAX_ITERATIONS&&!outputEnd&&System.nanoTime()<deadline&&bytes<MAX_BYTES;iterations++){
    check(canceled);
    if(!queuedEnd){
     int slot=codec.dequeueInputBuffer(1500);
     if(slot>=0){
      long pts=reader.getSampleTime();
      ByteBuffer buffer=codec.getInputBuffer(slot);
      if(buffer==null)throw new IllegalStateException("PCM input unavailable");
      buffer.clear();
      // Keep a small tail to allow decoders with frame delay to deliver last in-range PCM.
      int count=pts<0||pts>limit+100_000?-1:reader.readSampleData(buffer,0);
      if(count<0){
       codec.queueInputBuffer(slot,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);queuedEnd=true;naturalEnd=pts<0;
      }else{
       codec.queueInputBuffer(slot,0,count,pts,0);
       reader.advance();
      }
     }
    }
    int out=codec.dequeueOutputBuffer(info,4_000);
    if(out==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
     MediaFormat format=codec.getOutputFormat();
     rate=format.getInteger(MediaFormat.KEY_SAMPLE_RATE);
     channels=format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
     encoding=format.containsKey(MediaFormat.KEY_PCM_ENCODING)?format.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;
    }
    if(out<0)continue;
    try{
     if(rate<8000||rate>192000||channels<1||channels>16)throw new IllegalArgumentException("Unsupported PCM format");
     int sampleBytes=encoding==AudioFormat.ENCODING_PCM_FLOAT?4:encoding==AudioFormat.ENCODING_PCM_16BIT?2:0;
     if(sampleBytes==0)throw new IllegalArgumentException("Unsupported PCM encoding");
     ByteBuffer pcm=codec.getOutputBuffer(out);
     if(pcm!=null&&info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
      if(info.offset<0||info.size>pcm.capacity()-info.offset)throw new IllegalStateException("Invalid PCM bounds");
      pcm.clear();pcm.position(info.offset);pcm.limit(info.offset+info.size);pcm.order(ByteOrder.nativeOrder());
      int frameBytes=sampleBytes*channels,frames=info.size/frameBytes,duration=Math.max(1,1_000_000/rate);
      long origin=info.presentationTimeUs;
      for(int f=0;f<frames;f++){
       if((f&511)==0){
        check(canceled);
        if(System.nanoTime()>=deadline||bytes+frameBytes>MAX_BYTES){outputEnd=true;budgetEnd=true;break;}
       }
       bytes+=frameBytes;
       long t=origin+(f*1_000_000L)/rate;
       if(t>=limit){outputEnd=true;rangeEnd=true;break;}
       double peak=0,sum=0,mono=0; int hot=0;
       for(int ch=0;ch<channels;ch++){
        double signed=sampleBytes==4?pcm.getFloat():pcm.getShort()/32768.0;
        double x=Math.abs(signed);if(spectrum!=null)mono+=signed;
        if(!Double.isFinite(x))throw new IllegalArgumentException("Invalid decoded sample");
        sum+=x*x;
        if(x>peak)peak=x;
        if(x>=0.999)hot++;
       }
       if(t>=0){
        if(started<0)started=t;
        if(qc!=null)qc.accept(t,duration,sum,peak,channels,hot);
        else{accents.accept(t,sum,channels);wave.accept(t,peak);if(spectrum!=null)spectrum.sample(t,rate,mono/channels);}
        analyzed=Math.max(analyzed,Math.min(limit,t+duration));
       }
      }
     }
    }finally{codec.releaseOutputBuffer(out,false);}
    outputEnd|=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;
   }
   check(canceled);
   if(analyzed==0)throw new IllegalStateException("No decoded PCM");
   return new Result(true,started/1000,analyzed/1000,outputEnd&&!budgetEnd&&(naturalEnd||endMs<=MAX_US/1000&&(rangeEnd||queuedEnd)),qc==null?List.of():qc.finish(),accents==null?List.of():accents.finish(analyzed/1000),wave==null?null:wave.finish(started/1000,analyzed/1000),accents==null?List.of():accents.rhythm(analyzed/1000));
  }finally{
   try{if(codec!=null)codec.release();}finally{reader.release();}
  }
 }
 private static void check(BooleanSupplier canceled){
  if(Thread.currentThread().isInterrupted()||canceled!=null&&canceled.getAsBoolean())throw new CancellationException();
 }
}
