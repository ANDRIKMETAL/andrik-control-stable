package com.andrikmetal.eyelocal;

import android.content.Context;
import android.media.*;
import android.net.Uri;
import android.os.SystemClock;
import java.io.*;
import java.nio.*;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

/** Decode only the selected source span into a real, independent PCM WAV.
 * Use decoded timestamps, not container track count or first packet metadata. */
final class ClipAudioExtract {
 record Result(Uri uri,File file,long lengthMs,int originalTrack){}
 static Result extract(Context context,Uri source,long from,long to,BooleanSupplier stop,IntConsumer progress)throws Exception{
  File dir=StudioPhotoProvider.audioRoot(context);
  if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Не удалось создать папку звука проекта.");
  File ready=new File(dir,UUID.randomUUID().toString().replace("-","")+".wav");
  int track=decodeInto(context,source,from,to,ready,stop,progress);
  return new Result(StudioPhotoProvider.audioUri(context,ready.getName()),ready,to-from,track);
 }
 // Also used by automatic preview. The destination is a private derived file, not the source.
 static int decodeInto(Context context,Uri source,long from,long to,File ready,BooleanSupplier stop,IntConsumer progress)throws Exception{
  if(from<0||to-from<350||to-from>MontagePolicy.MAX_MS)throw new IOException("Проверь границы клипа.");
  File dir=ready.getParentFile();
  if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Не удалось создать папку звука.");
  ArrayList<Integer> tracks=new ArrayList<>();
  MediaExtractor probe=new MediaExtractor();
  try{
   probe.setDataSource(context,source,null);
   for(int n=0;n<probe.getTrackCount()&&n<32;n++){
    String mime=probe.getTrackFormat(n).getString(MediaFormat.KEY_MIME);
    if(mime!=null&&mime.startsWith("audio/"))tracks.add(n);
   }
  }finally{probe.release();}
  if(tracks.isEmpty())throw new IOException("В видео действительно нет аудиодорожки.");
  String error=null;
  for(int track:tracks){
   if(stop.getAsBoolean())throw new CancellationException();
   File temp=File.createTempFile("extract-", ".tmp",dir);
   try{
    decode(context,source,track,from,to,temp,stop,progress);
    if(stop.getAsBoolean())throw new CancellationException();
    var meta=AudioMetadata.detachedWav(temp);
    if(meta.audioTracks()!=1||!meta.sample()||Math.abs(meta.lengthUs()/1000-(to-from))>3)
     throw new IOException("Извлечённый WAV не прошёл проверку.");
    if(ready.exists()||!temp.renameTo(ready))throw new IOException("Не удалось сохранить звуковую дорожку.");
    progress.accept(100);return track;
   }catch(CancellationException stopNow){throw stopNow;}
   catch(Exception|LinkageError failure){error=failure.getMessage();}
   finally{temp.delete();}
  }
  throw new IOException(error==null?"Звук в выбранном отрезке не декодируется.":error);
 }
 private record Format(int rate,int channels,int encoding){
  static Format of(MediaFormat f)throws IOException{
   int rate=f.getInteger(MediaFormat.KEY_SAMPLE_RATE),channels=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT),
    enc=f.containsKey(MediaFormat.KEY_PCM_ENCODING)?f.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;
   if(rate<8000||rate>96000||channels<1||channels>8)throw new IOException("Неподдерживаемый формат звука.");
   return new Format(rate,channels,enc);
  }
  int bytes()throws IOException{return switch(encoding){
   case AudioFormat.ENCODING_PCM_8BIT->1;case AudioFormat.ENCODING_PCM_16BIT->2;
   case AudioFormat.ENCODING_PCM_24BIT_PACKED->3;
   case AudioFormat.ENCODING_PCM_32BIT,AudioFormat.ENCODING_PCM_FLOAT->4;
   default->throw new IOException("Неподдерживаемый PCM.");
  };}
  float read(ByteBuffer b)throws IOException{return switch(encoding){
   case AudioFormat.ENCODING_PCM_8BIT->((b.get()&255)-128)/128f;
   case AudioFormat.ENCODING_PCM_16BIT->b.getShort()/32768f;
   case AudioFormat.ENCODING_PCM_24BIT_PACKED->((b.get()&255)|((b.get()&255)<<8)|(b.get()<<16))/8388608f;
   case AudioFormat.ENCODING_PCM_32BIT->b.getInt()/2147483648f;
   case AudioFormat.ENCODING_PCM_FLOAT->b.getFloat();
   default->throw new IOException("Неподдерживаемый PCM.");
  };}
 }
 /** Millisecond-aligned, sparse zero-padded WAV; write real decoded frames at original PTS. */
 static final class Wav implements Closeable {
  final long fromUs,frames;final int rate,channels;final RandomAccessFile out;final byte[] buffer;long writtenUntil,realFrames;
  Wav(File file,long from,long to,int rate,int channels)throws IOException{
   this.fromUs=from*1000;this.rate=rate;this.channels=channels;frames=(to-from)*rate/1000;buffer=new byte[8192*channels*2];
   long bytes=frames*channels*2;
   if(bytes<=0||bytes>250_000_000L||file.getParentFile().getUsableSpace()<bytes+16_000_000L)throw new IOException("Недостаточно места для звуковой дорожки.");
   out=new RandomAccessFile(file,"rw");
   var h=ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
   h.putInt(0x46464952).putInt((int)(36+bytes)).putInt(0x45564157).putInt(0x20746d66).putInt(16);
   h.putShort((short)1).putShort((short)channels).putInt(rate).putInt(rate*channels*2);
   h.putShort((short)(2*channels)).putShort((short)16).putInt(0x61746164).putInt((int)bytes);
   try{out.write(h.array());out.setLength(44+bytes);}catch(IOException e){out.close();throw e;}
  }
  void pcm(long atUs,ByteBuffer data,int sourceChannels,int encoding,BooleanSupplier stop)throws IOException{
   Format format=new Format(rate,sourceChannels,encoding);
   int stride=sourceChannels*format.bytes();
   if(data.remaining()%stride!=0)throw new IOException("Неполный PCM-кадр.");
   long at=Math.round((atUs-fromUs)*(double)rate/1_000_000);
   int used=0;long first=-1;
   while(data.remaining()>=stride&&at<frames){
    if((at&4095)==0&&stop.getAsBoolean())throw new CancellationException();
    float l=format.read(data),r=sourceChannels==1?l:format.read(data);
    // Keep stereo; for multichannel sources fold remaining channels into both sides at reduced gain.
    if(sourceChannels>2){
     float sum=0;for(int n=2;n<sourceChannels;n++)sum+=format.read(data);
     l=(l+.5f*sum)/(1+.5f*(sourceChannels-2));r=(r+.5f*sum)/(1+.5f*(sourceChannels-2));
    }
    if(at>=0&&at>=writtenUntil){
     if(first<0)first=at;
     short a=pcm16(l);buffer[used++]=(byte)a;buffer[used++]=(byte)(a>>8);
     if(channels==2){short b=pcm16(r);buffer[used++]=(byte)b;buffer[used++]=(byte)(b>>8);}
     writtenUntil=at+1;realFrames++;
     if(used==buffer.length){out.seek(44+first*channels*2);out.write(buffer);used=0;first=-1;}
    }
    at++;
   }
   if(used>0){out.seek(44+first*channels*2);out.write(buffer,0,used);}
  }
  private static short pcm16(float value){return (short)Math.max(-32768,Math.min(32767,Math.round((Float.isFinite(value)?value:0)*32768)));}
  @Override public void close()throws IOException{out.close();}
 }
 private static void decode(Context c,Uri uri,int track,long from,long to,File target,BooleanSupplier stop,IntConsumer progress)throws Exception{
  MediaExtractor source=new MediaExtractor();MediaCodec codec=null;Wav wav=null;
  try{
   source.setDataSource(c,uri,null);
   MediaFormat input=source.getTrackFormat(track);String mime=input.getString(MediaFormat.KEY_MIME);
   source.selectTrack(track);source.seekTo(Math.max(0,from-1000)*1000,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
   long endUs=to*1000;Format format=null;int lastPercent=-1;
   if("audio/raw".equals(mime)){
    format=Format.of(input);wav=new Wav(target,from,to,format.rate,Math.min(2,format.channels));
    ByteBuffer b=ByteBuffer.allocateDirect(2*1024*1024).order(ByteOrder.LITTLE_ENDIAN);
    while(source.getSampleTime()>=0&&source.getSampleTime()<endUs){
     if(stop.getAsBoolean())throw new CancellationException();
     b.clear();int size=source.readSampleData(b,0);if(size<0)break;
     b.limit(size).position(0);wav.pcm(source.getSampleTime(),b,format.channels,format.encoding,stop);
     int p=(int)Math.min(99,100*wav.writtenUntil/wav.frames);if(p>lastPercent){lastPercent=p;progress.accept(p);}
     if(!source.advance())break;
    }
   }else{
    codec=MediaCodec.createDecoderByType(mime);codec.configure(input,null,null,0);codec.start();
    boolean inputEnd=false,outputEnd=false;MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
    long last=SystemClock.elapsedRealtime();
    while(!outputEnd){
     if(stop.getAsBoolean())throw new CancellationException();
     if(SystemClock.elapsedRealtime()-last>12_000)throw new IOException("Аудиодекодер перестал отвечать.");
     if(!inputEnd){
      int slot=codec.dequeueInputBuffer(4_000);
      if(slot>=0){
       ByteBuffer b=codec.getInputBuffer(slot);if(b==null)throw new IOException("Нет буфера декодера.");b.clear();
       long pts=source.getSampleTime();int size=-1;
       if(pts>=0&&pts<endUs+500_000){
        if((source.getSampleFlags()&MediaExtractor.SAMPLE_FLAG_ENCRYPTED)!=0)throw new IOException("Защищённый звук.");
        size=source.readSampleData(b,0);
       }
       if(size<0){codec.queueInputBuffer(slot,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputEnd=true;}
       else{codec.queueInputBuffer(slot,0,size,pts,0);source.advance();}
       last=SystemClock.elapsedRealtime();
      }
     }
     int slot=codec.dequeueOutputBuffer(info,4_000);
     if(slot==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
      Format f=Format.of(codec.getOutputFormat());
      if(wav!=null&&!f.equals(format))throw new IOException("Формат изменился внутри клипа.");
      format=f;last=SystemClock.elapsedRealtime();
     }else if(slot>=0){
      try{
       if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0&&info.presentationTimeUs<endUs){
        if(format==null)format=Format.of(codec.getOutputFormat(slot));
        if(wav==null)wav=new Wav(target,from,to,format.rate,Math.min(2,format.channels));
        ByteBuffer b=codec.getOutputBuffer(slot);
        if(b==null||info.offset<0||info.offset+info.size>b.capacity())throw new IOException("Неверный PCM-буфер.");
        b=b.duplicate().order(ByteOrder.LITTLE_ENDIAN);b.limit(info.offset+info.size).position(info.offset);
        wav.pcm(info.presentationTimeUs,b,format.channels,format.encoding,stop);
        int p=(int)Math.min(99,100*wav.writtenUntil/wav.frames);if(p>lastPercent){lastPercent=p;progress.accept(p);}
       }
       outputEnd=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0||(wav!=null&&wav.writtenUntil>=wav.frames);
      }finally{codec.releaseOutputBuffer(slot,false);}
      last=SystemClock.elapsedRealtime();
     }
    }
   }
   if(wav==null||wav.realFrames==0)throw new IOException("В выбранном отрезке видео нет декодированных аудиоданных.");
  }finally{
   if(codec!=null){try{codec.stop();}catch(RuntimeException ignored){}try{codec.release();}catch(RuntimeException ignored){}}
   try{source.release();}finally{if(wav!=null)wav.close();}
  }
 }
}
