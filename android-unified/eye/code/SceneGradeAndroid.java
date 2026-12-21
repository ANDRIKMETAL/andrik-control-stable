package com.andrikmetal.eyelocal;

import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import androidx.media3.common.Effect;
import androidx.media3.effect.Brightness;
import androidx.media3.effect.Contrast;
import androidx.media3.effect.RgbAdjustment;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

final class SceneGradeAndroid {
 record Source(Uri uri,long start,long end) {}
 static SceneGrade.Sample scan(Context context,Source source,AtomicBoolean cancel){
  SceneGrade.Meter meter=new SceneGrade.Meter();
  int[] pixels=new int[96*96];
  try(MediaMetadataRetriever frames=new MediaMetadataRetriever()){
   frames.setDataSource(context,source.uri);
   for(int i=0;i<5&&!cancel.get();i++){
    long us=source.start*1000+(source.end-source.start)*1000*(2*i+1)/10;
    Bitmap frame=frames.getScaledFrameAtTime(us,MediaMetadataRetriever.OPTION_CLOSEST,96,96);
    if(frame==null)continue;
    try{
     int w=frame.getWidth(),h=frame.getHeight(),n=w*h;
     if(n>pixels.length)continue;
     frame.getPixels(pixels,0,w,0,0,w,h);
     for(int px=0;px<n;px++)meter.add(pixels[px]);
    }finally{frame.recycle();}
   }
   return cancel.get()?null:meter.finish();
  }catch(Exception invalid){return null;}
 }
 static void append(List<Effect> filters,int color){
  if(color==1)filters.add(new Brightness(.035f));
  if(color==2)filters.add(new Contrast(.12f));
  if(!SceneGrade.automatic(color))return;
  var g=SceneGrade.decode(color);
  if(g.red()!=0||g.green()!=0||g.blue()!=0)
   filters.add(new RgbAdjustment.Builder().setRedScale(1+g.red()*.01f)
    .setGreenScale(1+g.green()*.01f).setBlueScale(1+g.blue()*.01f).build());
  if(g.contrast()!=0)filters.add(new Contrast(g.contrast()*.01f));
 }
}
