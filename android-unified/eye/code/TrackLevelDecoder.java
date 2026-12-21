package com.andrikmetal.eyelocal;

import android.content.Context;
import android.media.*;
import android.net.Uri;
import android.os.SystemClock;
import java.io.*;
import java.nio.*;
import java.util.function.BooleanSupplier;

final class TrackLevelDecoder {
 private record Format(int rate,int channels,int encoding){
  static Format read(MediaFormat f){
   return new Format(f.getInteger(MediaFormat.KEY_SAMPLE_RATE),f.getInteger(MediaFormat.KEY_CHANNEL_COUNT),
     f.containsKey(MediaFormat.KEY_PCM_ENCODING)?f.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT);
  }
  int bytes()throws IOException{
   return switch(encoding){
    case AudioFormat.ENCODING_PCM_8BIT -> 1;
    case AudioFormat.ENCODING_PCM_16BIT -> 2;
    case AudioFormat.ENCODING_PCM_24BIT_PACKED -> 3;
    case AudioFormat.ENCODING_PCM_FLOAT,AudioFormat.ENCODING_PCM_32BIT -> 4;
    default -> throw new IOException("Этот формат PCM не поддерживается.");
   };
  }
  float sample(ByteBuffer b)throws IOException{
   return switch(encoding){
    case AudioFormat.ENCODING_PCM_8BIT -> ((b.get()&255)-128)/128f;
    case AudioFormat.ENCODING_PCM_16BIT -> b.getShort()/32768f;
    case AudioFormat.ENCODING_PCM_24BIT_PACKED -> ((b.get()&255)|((b.get()&255)<<8)|(b.get()<<16))/8388608f;
    case AudioFormat.ENCODING_PCM_32BIT -> b.getInt()/2147483648f;
    case AudioFormat.ENCODING_PCM_FLOAT -> finite(b.getFloat());
    default -> throw new IOException("Этот формат PCM не поддерживается.");
   };
  }
  private static float finite(float x)throws IOException{
   if(!Float.isFinite(x)||Math.abs(x)>8)throw new IOException("Повреждённые аудиоданные.");
   return x;
  }
 }
 static TrackLoudness.Meter decode(Context context,Uri uri,File raw,BooleanSupplier canceled)throws IOException{
  return decode(context,uri,new FileOutputStream(raw),null,true,canceled);
 }
 static TrackLoudness.Meter measure(Context context,File file,BooleanSupplier canceled)throws IOException{
  return decode(context,Uri.fromFile(file),null,null,true,canceled);
 }
 @FunctionalInterface interface FrameSink {void add(int rate,int channels,float left,float right)throws IOException;}
 static TrackLoudness.Meter capture(Context context,Uri uri,OutputStream raw,FrameSink sink,BooleanSupplier canceled)throws IOException{
  return decode(context,uri,raw,sink,false,canceled);
 }
 private static TrackLoudness.Meter decode(Context context,Uri uri,OutputStream raw,FrameSink sink,boolean meterEnabled,BooleanSupplier canceled)throws IOException{
  MediaExtractor extractor=new MediaExtractor();
  MediaCodec codec=null;
  try(DataOutputStream dst=raw==null?null:new DataOutputStream(new BufferedOutputStream(raw,65536))){
   extractor.setDataSource(context,uri,null);
   MediaFormat input=null;String mime=null;
   for(int i=0;i<extractor.getTrackCount()&&i<32;i++){
    MediaFormat candidate=extractor.getTrackFormat(i);String type=candidate.getString(MediaFormat.KEY_MIME);
    if(type!=null&&type.startsWith("audio/")){
     extractor.selectTrack(i);input=candidate;mime=type;break;
    }
   }
   if(input==null)throw new IOException("Нет читаемой аудиодорожки.");
   TrackLoudness.check(canceled);
   if("audio/raw".equals(mime)){
    Format format=Format.read(input);
    TrackLoudness.Meter meter=new TrackLoudness.Meter(format.rate,format.channels);
    int capacity=input.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)?input.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE):0;
    ByteBuffer b=ByteBuffer.allocateDirect(Math.max(262144,Math.min(16*1024*1024,capacity))).order(ByteOrder.LITTLE_ENDIAN);
    while(true){
     TrackLoudness.check(canceled);b.clear();int n=extractor.readSampleData(b,0);if(n<0)break;
     b.limit(n).position(0);pcm(b,format,meter,dst,sink,meterEnabled,canceled);extractor.advance();
    }
    return finish(meter);
   }
   codec=MediaCodec.createDecoderByType(mime);
   codec.configure(input,null,null,0);codec.start();
   boolean queuedEnd=false,outputEnd=false;
   Format format=null;TrackLoudness.Meter meter=null;
   MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
   long progress=SystemClock.elapsedRealtime();
   while(!outputEnd){
    TrackLoudness.check(canceled);
    if(SystemClock.elapsedRealtime()-progress>12_000)throw new IOException("Декодер перестал отвечать.");
    if(!queuedEnd){
     int slot=codec.dequeueInputBuffer(4_000);
     if(slot>=0){
      ByteBuffer b=codec.getInputBuffer(slot);if(b==null)throw new IOException("Нет входного буфера.");b.clear();
      if((extractor.getSampleFlags()&MediaExtractor.SAMPLE_FLAG_ENCRYPTED)!=0&&extractor.getSampleTime()>=0)
       throw new IOException("Защищённая аудиодорожка.");
      int n=extractor.readSampleData(b,0);
      if(n<0){codec.queueInputBuffer(slot,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);queuedEnd=true;}
      else {codec.queueInputBuffer(slot,0,n,extractor.getSampleTime(),0);extractor.advance();}
     }
    }
    int slot=codec.dequeueOutputBuffer(info,4_000);
    if(slot==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
     Format next=Format.read(codec.getOutputFormat());
     if(format!=null&&meter!=null&&meter.frames>0&&!next.equals(format))throw new IOException("Формат изменился внутри трека.");
     format=next;progress=SystemClock.elapsedRealtime();
    }else if(slot>=0){
     try{
      if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
       if(format==null)format=Format.read(codec.getOutputFormat(slot));
       if(meter==null)meter=new TrackLoudness.Meter(format.rate,format.channels);
       ByteBuffer b=codec.getOutputBuffer(slot);
       if(b==null||info.offset<0||info.size>b.capacity()-info.offset)throw new IOException("Ошибка PCM-буфера.");
       b=b.duplicate().order(ByteOrder.LITTLE_ENDIAN);b.limit(info.offset+info.size).position(info.offset);
       pcm(b,format,meter,dst,sink,meterEnabled,canceled);
      }
      outputEnd=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;
      progress=SystemClock.elapsedRealtime();
     }finally{codec.releaseOutputBuffer(slot,false);}
    }
   }
   return finish(meter);
  }finally{
   if(codec!=null){try{codec.stop();}catch(RuntimeException ignored){}try{codec.release();}catch(RuntimeException ignored){}}
   extractor.release();
  }
 }
 private static TrackLoudness.Meter finish(TrackLoudness.Meter meter)throws IOException{
  if(meter==null||meter.frames<meter.hop*4L)throw new IOException("Аудио короче 0,4 секунды или пустое.");
  meter.finish();return meter;
 }
 private static void pcm(ByteBuffer b,Format f,TrackLoudness.Meter meter,DataOutputStream dst,FrameSink sink,boolean meterEnabled,BooleanSupplier canceled)throws IOException{
  int stride=f.channels*f.bytes();
  if(b.remaining()%stride!=0)throw new IOException("Неполный PCM-кадр.");
  if((meter.frames+b.remaining()/stride)*f.channels*4>TrackLoudness.MAX_BYTES)
   throw new IOException("Трек слишком большой для обработки.");
  int i=0;
  while(b.remaining()>=stride){
   if((i++&8191)==0)TrackLoudness.check(canceled);
   float left=f.sample(b),right=f.channels==2?f.sample(b):0;
   if(meterEnabled)meter.add(left,right);else meter.frames++;
   if(sink!=null)sink.add(f.rate,f.channels,left,right);
   if(dst!=null){dst.writeFloat(left);if(f.channels==2)dst.writeFloat(right);}
  }
 }
 private TrackLevelDecoder(){}
}
