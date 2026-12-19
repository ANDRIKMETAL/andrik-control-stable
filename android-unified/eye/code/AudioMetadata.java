package com.andrikmetal.eyelocal;

import android.content.Context;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;

/** Reads track metadata and confirms an actual audio sample without decoding the whole file. */
record AudioMetadata(int tracks,int audioTracks,String mime,boolean sample,long lengthUs) {
 static AudioMetadata read(Context context,Uri uri)throws Exception{
  MediaExtractor source=new MediaExtractor();
  try{
   source.setDataSource(context,uri,null);
   int tracks=source.getTrackCount(),count=0,first=-1;
   long us=0;String mime="";
   if(tracks>32)throw new java.io.IOException("Слишком много дорожек");
   for(int i=0;i<tracks;i++){
    MediaFormat f=source.getTrackFormat(i);
    String type=f.getString(MediaFormat.KEY_MIME);
    if(type==null||!type.startsWith("audio/"))continue;
    count++;
    if(first>=0)continue;
    first=i;mime=type;
    if(f.containsKey(MediaFormat.KEY_DURATION))us=f.getLong(MediaFormat.KEY_DURATION);
   }
   boolean sample=false;
   if(first>=0){
    source.selectTrack(first);
    sample=source.getSampleTime()>=0&&source.getSampleSize()>0;
   }
   return new AudioMetadata(tracks,count,mime,sample,us);
  }finally{source.release();}
 }
}
