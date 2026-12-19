package com.andrikmetal.eyelocal;

import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.CancellationSignal;
import android.os.SystemClock;
import java.util.List;

final class ClipFrameScan {
 private static final int COLS=32,ROWS=18,MAX_SAMPLES=360;
 private static final long TIME_LIMIT_MS=65_000;
 record Result(long stepMs,long coveredMs,int frames,int attempted,boolean complete,boolean truncated,List<ClipQualityPolicy.Finding> findings) {}
 interface Progress {void update(int completed,int total);}
 private static byte[] luma(Bitmap frame){
  Bitmap image=frame.getConfig()==Bitmap.Config.HARDWARE?frame.copy(Bitmap.Config.ARGB_8888,false):frame;
  if(image==null)return null;
  try{
   int w=image.getWidth(),h=image.getHeight();
   if(w<1||h<1||w>256||h>256)return null;
   int[] pixels=new int[w*h];
   image.getPixels(pixels,0,w,0,0,w,h);
   byte[] out=new byte[COLS*ROWS];
   for(int y=0;y<ROWS;y++){
    int iy=(int)(h*(.05+.9*(y+.5)/ROWS));
    for(int x=0;x<COLS;x++){
     int ix=(int)(w*(.05+.9*(x+.5)/COLS));
     int rgb=pixels[iy*w+ix];
     out[y*COLS+x]=(byte)((54*((rgb>>>16)&255)+183*((rgb>>>8)&255)+19*(rgb&255)+128)>>>8);
    }
   }
   return out;
  }finally{if(image!=frame)image.recycle();}
 }
 static Result scan(Context c,Uri uri,long duration,CancellationSignal cancel,Progress progress)throws Exception{
  if(duration<1||duration>Integer.MAX_VALUE)throw new IllegalArgumentException("Invalid clip duration");
  long step=Math.max(750,(duration+MAX_SAMPLES-1)/MAX_SAMPLES);
  // Center of each sample interval (including the possibly short final interval).
  int total=(int)((duration+step-1)/step);
  long covered=0,deadline=SystemClock.elapsedRealtime()+TIME_LIMIT_MS;
  int decoded=0,attempted=0,misses=0;
  ClipQualityPolicy policy=new ClipQualityPolicy(step);
  try(MediaMetadataRetriever r=new MediaMetadataRetriever()){
   r.setDataSource(c,uri);
   for(int index=0;index<total;index++){
    cancel.throwIfCanceled();
    if(SystemClock.elapsedRealtime()>=deadline||misses>=8)break;
    long left=index*step;
    long right=Math.min(duration,left+step);
    long at=left+(right-left-1)/2;
    Bitmap frame=null;
    try{
     frame=r.getScaledFrameAtTime(at*1000L,MediaMetadataRetriever.OPTION_CLOSEST,96,96);
     byte[] values=frame==null?null:luma(frame);
     if(values!=null){policy.accept(at,values);decoded++;misses=0;}
     else{misses++;policy.gap();}
    }catch(IllegalArgumentException|IllegalStateException unavailable){misses++;policy.gap();}
    finally{if(frame!=null)frame.recycle();}
    attempted++;
    covered=right;
    progress.update(attempted,total);
   }
  }
  cancel.throwIfCanceled();
  var findings=policy.finish();
  return new Result(step,covered,decoded,attempted,attempted==total,policy.truncated(),findings);
 }
}
