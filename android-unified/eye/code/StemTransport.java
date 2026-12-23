package com.andrikmetal.eyelocal;

import android.media.*;
import android.os.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.function.Supplier;

/** Interleave the six sources into ONE AudioTrack: no drifting stem players. */
final class StemTransport {
 interface Callback {void done(long frame,String error);}
 final Handler ui=new Handler(Looper.getMainLooper());
 final ExecutorService queue=Executors.newSingleThreadExecutor();
 final AudioAttributes attrs=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
 volatile int generation;volatile long frame;volatile boolean running;volatile AudioTrack live;
 void stop(){
  generation++;running=false;AudioTrack t=live;
  if(t!=null)try{t.pause();t.flush();}catch(IllegalStateException ignored){}
 }
 void start(File[] files,long from,Supplier<StemMix.Levels> levels,Callback cb){
  start(files,from,StemEdits.Plan.EMPTY,levels,cb);
 }
 void start(File[] files,long from,StemEdits.Plan plan,Supplier<StemMix.Levels> levels,Callback cb){
  stop();int token=generation;frame=from;running=true;
  queue.execute(()->{
   AudioTrack t=null;String error=null;boolean complete=false;long to=from;
   try(StemMix.Reader mix=new StemMix.Reader(files,from,plan)){
    if(token!=generation)return;
    int mask=AudioFormat.CHANNEL_OUT_STEREO, enc=AudioFormat.ENCODING_PCM_FLOAT;
    int min=AudioTrack.getMinBufferSize(StemMix.RATE,mask,enc);if(min<=0)throw new IOException("Стереовыход недоступен.");
    t=new AudioTrack.Builder().setAudioAttributes(attrs).setAudioFormat(new AudioFormat.Builder().setEncoding(enc)
        .setSampleRate(StemMix.RATE).setChannelMask(mask).build()).setBufferSizeInBytes(Math.max(8192*4,min*2))
        .setTransferMode(AudioTrack.MODE_STREAM).build();
    if(t.getState()!=AudioTrack.STATE_INITIALIZED)throw new IOException("Не удалось открыть аудиовыход.");
    if(token!=generation)return;live=t;t.play();float[] f=new float[StemMix.BLOCK*2];int n;
    while(token==generation&&(n=mix.read(f,levels.get(),true))>0){for(int off=0;token==generation&&off<n*2;){
      int w=t.write(f,off,n*2-off,AudioTrack.WRITE_BLOCKING);if(w<=0)throw new IOException("Аудиовыход остановлен.");off+=w;}
     if(token==generation)frame=Math.min(mix.end,from+Integer.toUnsignedLong(t.getPlaybackHeadPosition()));}
    long timeout=SystemClock.elapsedRealtime()+2500;
    while(token==generation&&frame<mix.end&&SystemClock.elapsedRealtime()<timeout){
     frame=Math.min(mix.end,from+Integer.toUnsignedLong(t.getPlaybackHeadPosition()));
     if(frame<mix.end)Thread.sleep(15);}
    to=mix.end;complete=token==generation;
   }catch(Exception|LinkageError e){error=e.getMessage()==null?"Ошибка воспроизведения":e.getMessage();}
   finally{if(t!=null){try{t.pause();t.flush();}catch(RuntimeException ignored){}t.release();}if(live==t)live=null;
    if(token==generation){final long at=complete?to:frame;final String why=error;
     ui.post(()->{if(token==generation){running=false;frame=at;cb.done(at,why);}});}}
  });
 }
 void close(){stop();queue.shutdownNow();}
}
