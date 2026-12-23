package com.andrikmetal.eyelocal;

import android.graphics.Matrix;
import androidx.media3.common.util.Size;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.MatrixTransformation;

/** Moves a portrait crop over a landscape source without tracking or modifying the source. */
@UnstableApi
final class ShortsPanFrame implements MatrixTransformation {
 private final long durationMs;
 private final int speedTicks;
 private final Matrix matrix=new Matrix();
 private double aspect;
 private long firstFrameUs=Long.MIN_VALUE;

 ShortsPanFrame(long durationMs){this(durationMs,ShortsFraming.PAN_SPEED_DEFAULT);}
 ShortsPanFrame(long durationMs,int speedTicks){this.durationMs=durationMs;this.speedTicks=ShortsFraming.panSpeed(speedTicks);}
 @Override public Size configure(int w,int h){
  aspect=(double)w/h;
  firstFrameUs=Long.MIN_VALUE;
  return new Size(1080,1920);
 }
 @Override public Matrix getMatrix(long presentationTimeUs){
  if(firstFrameUs==Long.MIN_VALUE)firstFrameUs=presentationTimeUs;
  var view=ShortsFraming.panorama(aspect,durationMs,(presentationTimeUs-firstFrameUs)/1000.0,speedTicks);
  var transform=ShortsFraming.transform(aspect,view);
  matrix.setScale(transform.sx(),transform.sy());
  matrix.postTranslate(transform.tx(),0);
  return matrix;
 }
}
