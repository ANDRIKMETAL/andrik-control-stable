package com.andrikmetal.eyelocal;

import android.content.Context;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import java.io.IOException;
import java.io.File;
import java.io.RandomAccessFile;
import java.util.Locale;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/** Check the saved MP4, not the encoder's return code. Silence is never replaced. */
final class EyeAgentEvidence {
 private EyeAgentEvidence(){}
 record Proof(int width,int height,long ms,boolean audio,boolean sample,int peak) {
  String display(){return width+"×"+height+" · "+String.format(Locale.ROOT,"%.2f",ms/1000.)+" с · "+
   (audio?"AAC декодирован, пик PCM "+peak+(peak==0?" (тишина)":""):"без аудио, как исходник")+
   " · кадр прочитан";}
 }
 static int wavPeak(File file)throws Exception{
  AudioMetadata.detachedWav(file);int peak=0;try(var in=new RandomAccessFile(file,"r")){
   in.seek(44);byte[] b=new byte[32768];int n;
   while((n=in.read(b))!=-1){if(n%2!=0)throw new IOException("PCM alignment");for(int i=0;i<n;i+=2){int v=(short)((b[i]&255)|(b[i+1]<<8));peak=Math.max(peak,Math.abs(v));}}
  }return peak;
 }
 static int audioPeak(Context c,Uri uri,long ms,BooleanSupplier stop)throws Exception{
  File target=new File(c.getCacheDir(),"eye-agent-pcm-"+UUID.randomUUID()+".wav");
  try{ClipAudioExtract.decodeInto(c,uri,0,ms,target,stop,x->{});return wavPeak(target);}
  finally{target.delete();}
 }
 static Proof verify(Context c,Uri uri,long expected,boolean audio,BooleanSupplier stop)throws Exception{
  Film.Meta m=new Film.Meta(c,uri);
  if(!FilmChecks.exportMatches(m.w,m.h,1080,1920,m.ms,expected,m.audio,audio))throw new IOException("Размер, длительность или аудио не совпали с планом.");
  boolean videoSample=false;
  try(var r=new MediaMetadataRetriever()){
   r.setDataSource(c,uri);var frame=r.getScaledFrameAtTime(Math.min(m.ms-1,m.ms/2)*1000,MediaMetadataRetriever.OPTION_CLOSEST,96,96);
   if(frame==null)throw new IOException("Кадр MP4 не декодируется.");frame.recycle();
  }
  var x=new MediaExtractor();
  try{x.setDataSource(c,uri,null);
   for(int i=0;i<x.getTrackCount()&&i<32;i++){
    String mime=x.getTrackFormat(i).getString(MediaFormat.KEY_MIME);
    if(!"video/avc".equals(mime))continue;x.selectTrack(i);
    videoSample=x.getSampleTime()>=0&&x.getSampleSize()>0;break;
   }
  }finally{x.release();}
  if(!videoSample)throw new IOException("Нет читаемого H.264 видеопотока.");
  var a=AudioMetadata.read(c,uri);
  if(a.audioTracks()!=(audio?1:0)||audio&&(!a.sample()||!"audio/mp4a-latm".equals(a.mime())))throw new IOException("Звуковой поток не подтверждён.");
  int peak=audio?audioPeak(c,uri,Math.min(m.ms,expected),stop):0;
  if(stop.getAsBoolean())throw new java.util.concurrent.CancellationException();
  return new Proof(m.w,m.h,m.ms,audio,a.sample(),peak);
 }
}
