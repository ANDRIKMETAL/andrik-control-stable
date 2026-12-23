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
import java.util.TreeMap;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

/** A bounded, local look at the entire selected interval; the frame data stays on this device. */
@UnstableApi
final class ShortsAutoFrame implements MatrixTransformation {
 record Scan(List<ShortsComposition.Image> images,int found){}
 private static final int MAX_FACES=12;
 private final Scan scan;
 private ShortsComposition.Plan plan;
 private double aspect;
 private long firstUs=Long.MIN_VALUE;
 private final Matrix matrix=new Matrix();

 ShortsAutoFrame(Scan scan){this.scan=scan;}
 @Override public Size configure(int w,int h){
  aspect=(double)w/h;plan=ShortsComposition.plan(scan.images(),aspect);firstUs=Long.MIN_VALUE;
  return new Size(1080,1920);
 }
 @Override public Matrix getMatrix(long ptsUs){
  if(firstUs==Long.MIN_VALUE)firstUs=ptsUs;
  var p=ShortsFraming.transform(aspect,plan.at((ptsUs-firstUs)/1000d));
  matrix.setScale(p.sx(),p.sy());matrix.postTranslate(p.tx(),0);return matrix;
 }
 static Scan analyze(Context context,Uri uri,Film.Meta meta,long start,long end,BooleanSupplier stop,IntConsumer progress){
  long[] times=ShortsFraming.times(end-start);
  TreeMap<Long,ShortsComposition.Image> images=new TreeMap<>();
  long deadline=SystemClock.elapsedRealtime()+55_000;
  double aspect=(double)meta.w/meta.h;
  try(MediaMetadataRetriever media=new MediaMetadataRetriever()){
   media.setDataSource(context,uri);
   Reader reader=new Reader(media,aspect);
   // Coarse samples span the full interval first: a slower decoder doesn't spend the
   // entire budget on just the opening seconds and silently mark the tail as wide.
   ArrayList<Integer> order=new ArrayList<>(times.length);boolean[] used=new boolean[times.length];
   for(int step:new int[]{8,4,2,1}){
    for(int i=0;i<times.length;i+=step)if(!used[i]){order.add(i);used[i]=true;}
    int last=times.length-1;if(!used[last]){order.add(last);used[last]=true;}
   }
   for(int i=0;i<order.size();i++){
    if(stop.getAsBoolean())throw new CancellationException();
    if(SystemClock.elapsedRealtime()>=deadline)break;
    long pos=times[order.get(i)];
    images.put(pos,reader.at(start,pos));progress.accept(85*(i+1)/times.length);
   }
   // Add a sample inside visible shot changes where possible; avoids long sweeps
   // between different people. Never synthesize faces across a change of scene.
   for(int pass=0;pass<2&&SystemClock.elapsedRealtime()<deadline;pass++){
    var snap=new ArrayList<>(images.values());int added=0;
    for(int i=1;i<snap.size()&&added<24;i++){
     if(stop.getAsBoolean())throw new CancellationException();
     if(SystemClock.elapsedRealtime()>=deadline)break;
     var a=snap.get(i-1);var b=snap.get(i);
     if(b.ms()-a.ms()>=245&&ShortsComposition.cut(a,b)){
      long t=(a.ms()+b.ms())/2;
      images.put(t,reader.at(start,t));added++;
     }
    }
   }
  }catch(CancellationException stopNow){throw stopNow;}
  catch(Exception ignored){/* Retain usable samples from other positions. */}
  if(stop.getAsBoolean())throw new CancellationException();
  int found=0;for(var image:images.values())if(image.rgb()!=null)found++;
  progress.accept(100);
  return new Scan(List.copyOf(images.values()),found);
 }

 private static final class Reader {
  final MediaMetadataRetriever media;final double aspect;final int requestW,requestH;
  FaceDetector detector;int oldW,oldH;
  Reader(MediaMetadataRetriever m,double aspect){
   media=m;this.aspect=aspect;
   requestW=Math.max(2,((int)Math.round(512*Math.min(1,aspect)))&~1);
   requestH=Math.max(2,((int)Math.round(512*Math.min(1,1/aspect)))&~1);
  }
  ShortsComposition.Image at(long start,long t){
   Bitmap raw=null,grid=null,rgb=null;
   int[] pixels=null;double left=1,right=0;
   try{
    raw=media.getScaledFrameAtTime((start+t)*1000,MediaMetadataRetriever.OPTION_CLOSEST,requestW,requestH);
    if(raw==null||raw.getWidth()<8||raw.getHeight()<8||
       Math.abs((double)raw.getWidth()/raw.getHeight()/aspect-1)>.09)
     return new ShortsComposition.Image(t,null,1,0);
    // Downscale before any expensive object/motion computation. The grid is sufficient for
    // energy/colour/composition. Face native code failing must NOT discard that evidence.
    grid=Bitmap.createScaledBitmap(raw,ShortsComposition.COLS,ShortsComposition.ROWS,true);
    Bitmap readable=grid.getConfig()==Bitmap.Config.HARDWARE?grid.copy(Bitmap.Config.ARGB_8888,false):grid;
    if(readable!=null)try{
     pixels=new int[ShortsComposition.COLS*ShortsComposition.ROWS];
     readable.getPixels(pixels,0,ShortsComposition.COLS,0,0,ShortsComposition.COLS,ShortsComposition.ROWS);
    }finally{if(readable!=grid)readable.recycle();}
    try{
     int w=raw.getWidth()&~1,h=raw.getHeight();
     if(w>=64&&h>=64){
      Bitmap even=w==raw.getWidth()?raw:Bitmap.createScaledBitmap(raw,w,h,true);
      try{rgb=even.copy(Bitmap.Config.RGB_565,false);}finally{if(even!=raw&&even!=rgb)even.recycle();}
      if(rgb!=null){
       if(detector==null||oldW!=w||oldH!=h){detector=new FaceDetector(w,h,MAX_FACES);oldW=w;oldH=h;}
       FaceDetector.Face[] faces=new FaceDetector.Face[MAX_FACES];
       int count=detector.findFaces(rgb,faces);PointF middle=new PointF();
       for(int f=0;f<count;f++){
        var face=faces[f];if(face==null||face.confidence()<.45f||face.eyesDistance()<4)continue;
        face.getMidPoint(middle);double margin=Math.max(w*.04,face.eyesDistance()*2.6);
        left=Math.min(left,Math.max(0,(middle.x-margin)/w));right=Math.max(right,Math.min(1,(middle.x+margin)/w));
       }
       if(count>=MAX_FACES){left=0;right=1;}
      }
     }
    }catch(RuntimeException|LinkageError unavailable){/* Composition remains available for masked musicians. */}
   }catch(RuntimeException unreadable){pixels=null;}
   finally{if(rgb!=null&&rgb!=raw&&rgb!=grid)rgb.recycle();if(grid!=null&&grid!=raw)grid.recycle();if(raw!=null)raw.recycle();}
   return new ShortsComposition.Image(t,pixels,left,right);
  }
 }
}
