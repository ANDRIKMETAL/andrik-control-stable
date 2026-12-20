package com.andrikmetal.eyelocal;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.PointF;
import android.media.FaceDetector;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.SystemClock;
import androidx.media3.common.util.Size;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.MatrixTransformation;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

/** Local face detection; no recognition of identity, snapshots, or network dependency. */
@UnstableApi
final class ShortsAutoFrame implements MatrixTransformation {
 record Scan(long[] times,List<ShortsFraming.Sample> samples,int found){}
 private static final int MAX_FACES=12;
 private final Scan scan;
 private List<ShortsFraming.View> windows=List.of();
 private double aspect;
 private final Matrix matrix=new Matrix();

 ShortsAutoFrame(Scan scan){this.scan=scan;}
 @Override public Size configure(int w,int h){
  aspect=(double)w/h;
  windows=ShortsFraming.windows(aspect,scan.samples());
  return new Size(1080,1920);
 }
 @Override public Matrix getMatrix(long presentationTimeUs){
  var frame=ShortsFraming.at(scan.times(),windows,presentationTimeUs/1000.0);
  var p=ShortsFraming.transform(aspect,frame);
  matrix.setScale(p.sx(),p.sy());
  matrix.postTranslate(p.tx(),0);
  return matrix;
 }
 static Scan analyze(Context context,Uri uri,Film.Meta meta,long start,long end,BooleanSupplier stop,IntConsumer progress){
  long[] times=ShortsFraming.times(end-start);
  ArrayList<ShortsFraming.Sample> samples=new ArrayList<>(times.length);
  int found=0;
  long deadline=SystemClock.elapsedRealtime()+55_000;
  double aspect=(double)meta.w/meta.h;
  try(MediaMetadataRetriever media=new MediaMetadataRetriever()){
   media.setDataSource(context,uri);
   FaceDetector detector=null;
   int oldW=0,oldH=0;
   for(int i=0;i<times.length;i++){
    if(stop.getAsBoolean())throw new CancellationException();
    long t=times[i];
    var sample=ShortsFraming.Sample.unknown(t);
    if(SystemClock.elapsedRealtime()<deadline){
     Bitmap frame=null,rgb=null;
     try{
      frame=media.getScaledFrameAtTime((start+t)*1000,MediaMetadataRetriever.OPTION_CLOSEST,640,640);
      if(frame!=null&&frame.getHeight()>0&&Math.abs((double)frame.getWidth()/frame.getHeight()/aspect-1)<.05){
       int w=frame.getWidth()&~1,h=frame.getHeight();
       if(w>=64&&h>=64){
        Bitmap even=w==frame.getWidth()?frame:Bitmap.createScaledBitmap(frame,w,h,true);
        try{rgb=even.copy(Bitmap.Config.RGB_565,false);}
        finally{if(even!=frame&&even!=rgb)even.recycle();}
        if(rgb!=null){
         if(detector==null||oldW!=w||oldH!=h){detector=new FaceDetector(w,h,MAX_FACES);oldW=w;oldH=h;}
         FaceDetector.Face[] faces=new FaceDetector.Face[MAX_FACES];
         int count=detector.findFaces(rgb,faces);
         double left=1,right=0;
         PointF middle=new PointF();
         for(int f=0;f<count;f++){
          FaceDetector.Face face=faces[f];
          if(face==null||face.confidence()<.45f||face.eyesDistance()<4)continue;
          face.getMidPoint(middle);
          double margin=Math.max(w*.04,face.eyesDistance()*2.6);
          left=Math.min(left,Math.max(0,(middle.x-margin)/w));
          right=Math.max(right,Math.min(1,(middle.x+margin)/w));
         }
         if(right>left&&count<MAX_FACES){sample=new ShortsFraming.Sample(t,left,right);found++;}
        }
       }
      }
     }catch(RuntimeException invalidFrame){/* Missing evidence leaves the whole shot visible. */}
     finally{if(rgb!=null&&rgb!=frame)rgb.recycle();if(frame!=null)frame.recycle();}
    }
    samples.add(sample);
    progress.accept(100*(i+1)/times.length);
   }
  }catch(CancellationException stopNow){throw stopNow;}
  catch(Exception unavailable){
   // A decode failure does not invalidate the original or force an unsafe center crop.
   while(samples.size()<times.length)samples.add(ShortsFraming.Sample.unknown(times[samples.size()]));
  }
  if(stop.getAsBoolean())throw new CancellationException();
  return new Scan(times,List.copyOf(samples),found);
 }
}
