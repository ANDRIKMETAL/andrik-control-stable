package com.andrikmetal.eyelocal;

import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.CancellationSignal;
import android.os.SystemClock;
import java.util.ArrayList;

final class SceneCutScan {
 private static final long BUDGET_MS=48_000;
 static SceneCutPolicy.Report scan(Context context,Uri uri,long duration,CancellationSignal cancel,ClipFrameScan.Progress progress)throws Exception{
  long step=SceneCutPolicy.step(duration);
  int total=(int)((duration+step-1)/step);
  long deadline=SystemClock.elapsedRealtime()+BUDGET_MS;
  ArrayList<SceneSelection.Frame> frames=new ArrayList<>(total);
  try(MediaMetadataRetriever decoder=new MediaMetadataRetriever()){
   decoder.setDataSource(context,uri);
   int failures=0;
   for(int i=0;i<total;i++){
    cancel.throwIfCanceled();
    if(SystemClock.elapsedRealtime()>=deadline||failures>=8)break;
    long ms=i*step;
    SceneSelection.Frame sample=sample(decoder,ms);
    frames.add(sample);
    failures=sample==null?failures+1:0;
    progress.update(i+1,total);
   }
  }
  cancel.throwIfCanceled();
  return SceneCutPolicy.analyze(step,total,frames);
 }
 private static SceneSelection.Frame sample(MediaMetadataRetriever decoder,long ms){
  Bitmap bitmap=null,software=null;
  try{
   bitmap=decoder.getScaledFrameAtTime(ms*1000,MediaMetadataRetriever.OPTION_CLOSEST,72,72);
   if(bitmap==null)return null;
   software=bitmap.getConfig()==Bitmap.Config.HARDWARE?bitmap.copy(Bitmap.Config.ARGB_8888,false):bitmap;
   if(software==null)return null;
   int width=software.getWidth(),height=software.getHeight(),grid=SceneSelection.GRID;
   int[] points=new int[grid*grid];
   for(int y=0;y<grid;y++)for(int x=0;x<grid;x++)
    points[y*grid+x]=software.getPixel((2*x+1)*width/(2*grid),(2*y+1)*height/(2*grid));
   return new SceneSelection.Frame(ms,points);
  }catch(IllegalArgumentException|IllegalStateException ex){return null;}
  finally{
   if(software!=null&&software!=bitmap)software.recycle();
   if(bitmap!=null)bitmap.recycle();
  }
 }
}
