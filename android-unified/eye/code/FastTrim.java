package com.andrikmetal.eyelocal;

import android.content.Context;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.transformer.ExportResult;
import java.io.IOException;

@UnstableApi
final class FastTrim {
 private record Tracks(int video,int audio,long videoLength,long audioLength){}
 private static long duration(MediaFormat f){
  return f.containsKey(MediaFormat.KEY_DURATION)?f.getLong(MediaFormat.KEY_DURATION):-1;
 }
 private static Tracks tracks(MediaExtractor e)throws IOException{
  int video=-1,audio=-1;long v=-1,a=-1;
  for(int n=0;n<e.getTrackCount();n++){
   MediaFormat f=e.getTrackFormat(n);
   String mime=f.getString(MediaFormat.KEY_MIME);
   if("video/avc".equals(mime)&&video==-1){video=n;v=duration(f);}
   else if("audio/mp4a-latm".equals(mime)&&audio==-1){audio=n;a=duration(f);}
   else throw new IOException("Копирование доступно для одной дорожки H.264 и, если есть звук, одной дорожки AAC.");
  }
  if(video<0||v<=0||audio>=0&&a<=0)throw new IOException("Не удалось подтвердить дорожки MP4. Используй обычный экспорт.");
  return new Tracks(video,audio,v,a);
 }
 private static long nearestKey(MediaExtractor e,long target){
  e.seekTo(target,MediaExtractor.SEEK_TO_CLOSEST_SYNC);
  int flags=e.getSampleFlags();
  return e.getSampleSize()>0&&(flags&MediaExtractor.SAMPLE_FLAG_SYNC)!=0&&(flags&MediaExtractor.SAMPLE_FLAG_ENCRYPTED)==0?e.getSampleTime():-1;
 }
 static FastTrimPolicy.Bounds inspect(Context ctx,Uri uri,Film.Meta meta,long startMs,long endMs)throws Exception{
  try(MediaMetadataRetriever r=new MediaMetadataRetriever()){
   r.setDataSource(ctx,uri);
   if(!"video/mp4".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE))||
    !"0".equals(java.util.Objects.toString(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION),"0")))
    throw new IOException("Для копирования нужен MP4 без поворота в метаданных. Используй обычный экспорт.");
  }
  MediaExtractor e=new MediaExtractor();
  try{
   e.setDataSource(ctx,uri,null);
   Tracks t=tracks(e);
   if(meta.audio!=(t.audio()>=0))throw new IOException("Не удалось подтвердить исходный звук.");
   e.selectTrack(t.video());
   long start=nearestKey(e,startMs*1000);
   long end=endMs==meta.ms?-1:nearestKey(e,endMs*1000);
   return FastTrimPolicy.bounds(startMs,endMs,meta.ms,t.videoLength(),start,end);
  }finally{e.release();}
 }
 static MediaItem edit(Uri uri,FastTrimPolicy.Bounds cut){
  var clip=new MediaItem.ClippingConfiguration.Builder().setStartPositionUs(cut.fromUs()).setStartsAtKeyFrame(true);
  if(!cut.toEof())clip.setEndPositionUs(cut.endUs());
  return new MediaItem.Builder().setUri(uri).setClippingConfiguration(clip.build()).build();
 }
 static boolean copied(ExportResult r,boolean audio){
  return r.videoConversionProcess==ExportResult.CONVERSION_PROCESS_TRANSMUXED&&
   r.audioConversionProcess==(audio?ExportResult.CONVERSION_PROCESS_TRANSMUXED:ExportResult.CONVERSION_PROCESS_NA)
   &&r.videoEncoderName==null&&r.audioEncoderName==null;
 }
 static void verify(Context ctx,Uri uri,Film.Meta meta,FastTrimPolicy.Bounds cut)throws Exception{
  MediaExtractor e=new MediaExtractor();
  try{
   e.setDataSource(ctx,uri,null);
   Tracks t=tracks(e);
   if(meta.audio!=(t.audio()>=0))throw new IOException();
   e.selectTrack(t.video());
   long firstVideo=e.getSampleTime();
   boolean sync=e.getSampleSize()>0&&(e.getSampleFlags()&MediaExtractor.SAMPLE_FLAG_SYNC)!=0;
   e.unselectTrack(t.video());
   long firstAudio=-1;
   if(t.audio()>=0){
    // Use a clean cursor: changing the selected track does not imply rewind.
    e.release();e=new MediaExtractor();e.setDataSource(ctx,uri,null);
    e.selectTrack(t.audio());if(e.getSampleSize()>0)firstAudio=e.getSampleTime();
   }
   if(!FastTrimPolicy.output(cut.lengthUs(),meta.ms*1000,t.videoLength(),firstVideo,sync,meta.audio,t.audioLength(),firstAudio))
    throw new IOException();
  }finally{e.release();}
 }
}
