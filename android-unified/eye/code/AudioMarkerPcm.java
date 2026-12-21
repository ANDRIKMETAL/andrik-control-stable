package com.andrikmetal.eyelocal;

import android.content.Context;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.SystemClock;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.function.BooleanSupplier;

/** One local extractor/decoder, bounded in audio length, elapsed time and retained PCM memory. */
final class AudioMarkerPcm {
 static final long MAX_SCAN_MS=180_000;
 static final int RATE=AudioMarkerResampler.RATE, WINDOW=AudioMarkerResampler.WINDOW, HOP=AudioMarkerResampler.HOP;
 private static final long MAX_SOURCE_MS=86_400_000, WALL_MS=90_000, STALLED_MS=6_000, FEED_AHEAD_US=2_000_000;
 enum Stop { COMPLETE, END_OF_SOURCE, LIMIT, TIMEOUT, CANCELED, STOPPED }
 record Scan(long analyzedToMs,int windows,Stop reason){}
 @FunctionalInterface interface WindowConsumer {
  /** The float buffer is reused after this call. Copy it only if it must be retained. */
  boolean accept(long startMs,float[] window)throws Exception;
 }
 private AudioMarkerPcm(){}
 static Scan scan(Context context,Uri uri,long fromMs,long toMs,BooleanSupplier canceled,WindowConsumer receiver)throws Exception{
  if(uri==null||!"content".equals(uri.getScheme())||fromMs<0||fromMs>=toMs||toMs>MAX_SOURCE_MS||canceled==null||receiver==null)
   throw new IllegalArgumentException("Выбери локальную музыку и участок анализа.");
  if(canceled.getAsBoolean())return new Scan(fromMs,0,Stop.CANCELED);
  MediaExtractor source=new MediaExtractor();
  MediaCodec decoder=null;
  boolean started=false;
  try{
   source.setDataSource(context,uri,null);
   MediaFormat format=null;String mime=null;
   for(int i=0;i<source.getTrackCount()&&i<32;i++){
    MediaFormat candidate=source.getTrackFormat(i);String kind=candidate.getString(MediaFormat.KEY_MIME);
    if(kind!=null&&kind.startsWith("audio/")){
     source.selectTrack(i);format=candidate;mime=kind;break;
    }
   }
   if(format==null)throw new IOException("В файле нет читаемой аудиодорожки.");
   long boundedTo=Math.min(toMs,fromMs+MAX_SCAN_MS);
   long sourceUs=format.containsKey(MediaFormat.KEY_DURATION)?format.getLong(MediaFormat.KEY_DURATION):-1;
   long sourceEnd=sourceUs>0?Math.min(MAX_SOURCE_MS,(sourceUs-1)/1000+1):MAX_SOURCE_MS;
   long endMs=Math.min(boundedTo,sourceEnd);
   if(endMs<=fromMs)return new Scan(fromMs,0,Stop.END_OF_SOURCE);
   Stop endReason=sourceEnd<boundedTo?Stop.END_OF_SOURCE:boundedTo<toMs?Stop.LIMIT:Stop.COMPLETE;
   if(canceled.getAsBoolean())return new Scan(fromMs,0,Stop.CANCELED);
   source.seekTo(fromMs*1000,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
   decoder=MediaCodec.createDecoderByType(mime);
   decoder.configure(format,null,null,0);
   decoder.start();started=true;
   return decode(decoder,source,fromMs,endMs,endReason,canceled,receiver);
  }finally{
   if(decoder!=null){
    if(started)try{decoder.stop();}catch(RuntimeException ignored){}
    try{decoder.release();}catch(RuntimeException ignored){}
   }
   try{source.release();}catch(RuntimeException ignored){}
  }
 }
 private static Scan decode(MediaCodec codec,MediaExtractor source,long fromMs,long endMs,Stop normal,
                            BooleanSupplier canceled,WindowConsumer receiver)throws Exception{
  long start=SystemClock.elapsedRealtime(),progress=start,endNs=endMs*1_000_000;
  AudioMarkerResampler pcm=new AudioMarkerResampler(fromMs,endMs,receiver::accept);
  MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
  NativeFormat format=null;AudioMarkerResampler.LowPass lowPass=null;long previousFrameNs=Long.MIN_VALUE;
  boolean fedEos=false,decoderEos=false,reached=false,sourceEos=false;
  Stop reason=null;
  while(!decoderEos&&!reached&&!pcm.stopped()){
   long now=SystemClock.elapsedRealtime();
   if(canceled.getAsBoolean()){reason=Stop.CANCELED;break;}
   if(now-start>=WALL_MS||now-progress>=STALLED_MS){reason=Stop.TIMEOUT;break;}
   if(!fedEos){
    int slot=codec.dequeueInputBuffer(4_000);
    if(slot>=0){
     ByteBuffer target=codec.getInputBuffer(slot);
     if(target==null)throw new IOException("Аудиодекодер не вернул входной буфер.");
     target.clear();long time=source.getSampleTime();
     int count=-1;
     if(time>=0&&time<endMs*1000+FEED_AHEAD_US){
      if((source.getSampleFlags()&MediaExtractor.SAMPLE_FLAG_ENCRYPTED)!=0)
       throw new IOException("Защищённую аудиодорожку нельзя анализировать.");
      count=source.readSampleData(target,0);
     }
     if(count<0){
      codec.queueInputBuffer(slot,0,0,Math.max(0,time),MediaCodec.BUFFER_FLAG_END_OF_STREAM);
      fedEos=true;sourceEos=time<0||time<endMs*1000;
     }else{
      codec.queueInputBuffer(slot,0,count,time,0);source.advance();
     }
     progress=SystemClock.elapsedRealtime();
    }
   }
   int slot=codec.dequeueOutputBuffer(info,4_000);
   if(slot==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
    format=NativeFormat.read(codec.getOutputFormat());lowPass=new AudioMarkerResampler.LowPass(format.rate);
    previousFrameNs=Long.MIN_VALUE;progress=SystemClock.elapsedRealtime();
   }else if(slot>=0){
    try{
     if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
      if(info.presentationTimeUs>=endMs*1000+FEED_AHEAD_US){reached=true;}
      else if(info.presentationTimeUs>=0){
       if(format==null){
        format=NativeFormat.read(codec.getOutputFormat(slot));lowPass=new AudioMarkerResampler.LowPass(format.rate);
       }
       ByteBuffer buffer=codec.getOutputBuffer(slot);
       if(buffer==null)throw new IOException("Аудиодекодер не вернул PCM.");
       if(info.offset<0||info.size>buffer.capacity()-info.offset)throw new IOException("Декодер вернул неверный PCM-буфер.");
       buffer=buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN);
       buffer.limit(info.offset+info.size).position(info.offset);
       int stride=format.channels*(format.floating?4:2);
       long begin=info.presentationTimeUs*1000;
       int frame=0;
       while(buffer.remaining()>=stride&&!pcm.stopped()){
        if((frame&511)==0){
         if(canceled.getAsBoolean()){reason=Stop.CANCELED;break;}
         if(SystemClock.elapsedRealtime()-start>=WALL_MS){reason=Stop.TIMEOUT;break;}
        }
        long timeNs=begin+frame++*1_000_000_000L/format.rate;
        float mono=0;
        for(int channel=0;channel<format.channels;channel++){
         float value=format.floating?buffer.getFloat():buffer.getShort()/32768f;
         if(Float.isFinite(value))mono+=Math.max(-1,Math.min(1,value));
        }
        if(previousFrameNs!=Long.MIN_VALUE&&timeNs<=previousFrameNs)continue;
        if(previousFrameNs!=Long.MIN_VALUE&&timeNs-previousFrameNs>25_000_000L)lowPass.reset();
        previousFrameNs=timeNs;
        pcm.add(lowPass.filter(mono/format.channels),timeNs);
        if(timeNs>=endNs){reached=true;break;}
       }
      }
     }
     decoderEos=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;
    }finally{codec.releaseOutputBuffer(slot,false);}
    progress=SystemClock.elapsedRealtime();
   }
   if(reason!=null)break;
  }
  if(reason==null&&canceled.getAsBoolean())reason=Stop.CANCELED;
  if(reason==null&&SystemClock.elapsedRealtime()-start>=WALL_MS)reason=Stop.TIMEOUT;
  if(reason==null&&!pcm.stopped())pcm.finish();
  if(reason==null){
   if(pcm.stopped())reason=Stop.STOPPED;
   else if(!reached&&decoderEos&&sourceEos&&pcm.analyzedToMs()+500<endMs)reason=Stop.END_OF_SOURCE;
   else reason=normal;
  }
  return new Scan(pcm.analyzedToMs(),pcm.windows(),reason);
 }
 private record NativeFormat(int rate,int channels,boolean floating){
  static NativeFormat read(MediaFormat media)throws IOException{
   int rate=media.containsKey(MediaFormat.KEY_SAMPLE_RATE)?media.getInteger(MediaFormat.KEY_SAMPLE_RATE):0;
   int count=media.containsKey(MediaFormat.KEY_CHANNEL_COUNT)?media.getInteger(MediaFormat.KEY_CHANNEL_COUNT):0;
   int encoding=media.containsKey(MediaFormat.KEY_PCM_ENCODING)?media.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;
   if(rate<8000||rate>192000||count<1||count>8||
       (encoding!=AudioFormat.ENCODING_PCM_16BIT&&encoding!=AudioFormat.ENCODING_PCM_FLOAT))
    throw new IOException("Аудиодекодер не вернул поддерживаемый PCM.");
   return new NativeFormat(rate,count,encoding==AudioFormat.ENCODING_PCM_FLOAT);
  }
 }
}
