package com.andrikmetal.eyelocal;

import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import java.util.ArrayList;
import java.util.function.BooleanSupplier;

final class SceneSampler {
 private SceneSampler(){}
 static SceneSelection.Choice analyze(Context context,Uri uri,long duration,long target,BooleanSupplier stopped)throws Exception{
  long[] times=SceneSelection.samplingTimes(duration,target);
  ArrayList<SceneSelection.Frame> frames=new ArrayList<>(times.length);
  if(times.length==0)return SceneSelection.choose(duration,target,frames);
  try(MediaMetadataRetriever decoder=new MediaMetadataRetriever()){
   decoder.setDataSource(context,uri);
   for(long ms:times){
    if(stopped.getAsBoolean())throw new java.util.concurrent.CancellationException();
    SceneSelection.Frame sample=null;
    Bitmap frame=null;
    try{
     frame=decoder.getScaledFrameAtTime(ms*1000L,MediaMetadataRetriever.OPTION_CLOSEST,64,64);
     if(frame!=null&&frame.getConfig()==Bitmap.Config.HARDWARE){
      Bitmap software=frame.copy(Bitmap.Config.ARGB_8888,false);
      frame.recycle();frame=software;
     }
     if(frame!=null){
      int width=frame.getWidth(),height=frame.getHeight(),grid=SceneSelection.GRID;
      int[] pixels=new int[grid*grid];
      for(int y=0;y<grid;y++)for(int x=0;x<grid;x++){
       int offsetX=(2*x+1)*width/(2*grid),offsetY=(2*y+1)*height/(2*grid);
       pixels[y*grid+x]=frame.getPixel(offsetX,offsetY);
      }
      sample=new SceneSelection.Frame(ms,pixels);
     }
    }catch(RuntimeException ignored){
     // Missing frames cannot be merged into a false contiguous transition.
    }finally{if(frame!=null&&!frame.isRecycled())frame.recycle();}
    frames.add(sample);
   }
  }
  if(stopped.getAsBoolean())throw new java.util.concurrent.CancellationException();
  return SceneSelection.choose(duration,target,frames);
 }
}
