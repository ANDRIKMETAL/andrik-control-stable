package com.andrikmetal.eyelocal;

import android.graphics.*;
import androidx.media3.common.OverlaySettings;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.Size;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.BitmapOverlay;
import androidx.media3.effect.StaticOverlaySettings;

/** Moves a small static gradient on the GPU rather than repainting the full title every frame. */
@UnstableApi
final class MotionSweepOverlay extends BitmapOverlay {
 private static final OverlaySettings HIDDEN=new StaticOverlaySettings.Builder().setAlphaScale(0).build();
 private final TimedTitleOverlay title;
 private Bitmap art,clear;
 private int width=128,height=8,cachedColor;
 MotionSweepOverlay(TimedTitleOverlay title){this.title=title;}
 @Override public void configure(Size size){
  int nextWidth=Math.max(2,Math.round(size.getWidth()*.17f));
  int nextHeight=Math.max(2,Math.round(Math.min(size.getWidth(),size.getHeight())*.006f));
  if(nextWidth!=width||nextHeight!=height){recycle();width=nextWidth;height=nextHeight;}
 }
 @Override public Bitmap getBitmap(long timeUs){
  TitleTrackPolicy.Cue cue=title.active(timeUs);
  if(cue==null||cue.motion()!=TitleMotion.SWEEP){
   if(clear==null)clear=Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888);
   return clear;
  }
  int color=TitleMotion.color(cue.color());
  if(art==null){
   art=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
   cachedColor=0;
  }
  if(color!=cachedColor){
   art.eraseColor(Color.TRANSPARENT);
   Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
   paint.setShader(new LinearGradient(0,0,width,0,
    new int[]{TimedTitleOverlay.withAlpha(color,0),color,Color.WHITE,color,TimedTitleOverlay.withAlpha(color,0)},
    new float[]{0f,.25f,.5f,.75f,1f},Shader.TileMode.CLAMP));
   new Canvas(art).drawRoundRect(0,0,width,height,height*.5f,height*.5f,paint);
   cachedColor=color;
  }
  return art;
 }
 @Override public OverlaySettings getOverlaySettings(long timeUs){
  TitleTrackPolicy.Cue cue=title.active(timeUs);
  if(cue==null||cue.motion()!=TitleMotion.SWEEP)return HIDDEN;
  float alpha=TitleMotion.sweepAlpha(cue,timeUs);
  if(alpha==0)return HIDDEN;
  return new StaticOverlaySettings.Builder().setAlphaScale(alpha)
   .setBackgroundFrameAnchor(TitleMotion.sweepX(cue,timeUs),title.sweepY(cue)).build();
 }
 private void recycle(){
  if(art!=null){art.recycle();art=null;}
  if(clear!=null){clear.recycle();clear=null;}
 }
 @Override public void release()throws VideoFrameProcessingException{
  try{super.release();}finally{recycle();}
 }
}
