package com.andrikmetal.eyelocal;

import android.graphics.*;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import androidx.media3.common.Effect;
import androidx.media3.common.OverlaySettings;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.Size;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.BitmapOverlay;
import androidx.media3.effect.OverlayEffect;
import androidx.media3.effect.StaticOverlaySettings;
import androidx.media3.transformer.Effects;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Applied once at composition output, so its clock includes clips, trims, and rate changes. */
@UnstableApi
final class TimedTitleOverlay extends BitmapOverlay {
 private static final OverlaySettings[] POS={
  new StaticOverlaySettings.Builder().setBackgroundFrameAnchor(0f,-.71f).build(),
  new StaticOverlaySettings.Builder().setBackgroundFrameAnchor(0f,0f).build(),
  new StaticOverlaySettings.Builder().setBackgroundFrameAnchor(0f,.71f).build()
 };
 private final List<TitleTrackPolicy.Cue> cues;
 private final Map<TitleTrackPolicy.Cue,Bitmap> images=new HashMap<>();
 private Bitmap clear;
 private int frameWidth=720,frameHeight=1280;
 private TimedTitleOverlay(List<TitleTrackPolicy.Cue> cues){this.cues=List.copyOf(cues);}
 static Effects effects(List<TitleTrackPolicy.Cue> cues){
  if(cues.isEmpty())return Effects.EMPTY;
  return new Effects(List.of(),List.<Effect>of(new OverlayEffect(List.of(new TimedTitleOverlay(cues)))));
 }
 @Override public void configure(Size videoSize){
  if(videoSize.getWidth()==frameWidth&&videoSize.getHeight()==frameHeight)return;
  recycle();
  frameWidth=videoSize.getWidth();frameHeight=videoSize.getHeight();
 }
 @Override public Bitmap getBitmap(long timeUs){
  TitleTrackPolicy.Cue cue=TitleTrackPolicy.active(cues,timeUs);
  if(cue!=null)return images.computeIfAbsent(cue,this::draw);
  if(clear==null)clear=Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888);
  return clear;
 }
 @Override public OverlaySettings getOverlaySettings(long timeUs){
  TitleTrackPolicy.Cue cue=TitleTrackPolicy.active(cues,timeUs);
  if(cue==null)return POS[1];
  if(cue.motion()==TitleMotion.NONE)return POS[cue.position()];
  TitleMotion.Pose p=TitleMotion.pose(cue,timeUs);
  float anchor=cue.position()==0?-.71f:cue.position()==2?.71f:0f;
  return new StaticOverlaySettings.Builder().setBackgroundFrameAnchor(p.x(),anchor+p.y())
   .setScale(p.scale(),p.scale()).setAlphaScale(p.alpha()).build();
 }
 private Bitmap draw(TitleTrackPolicy.Cue cue){
  int shortEdge=Math.max(16,Math.min(frameWidth,frameHeight)), width=Math.max(2,Math.round(frameWidth*.88f));
  int pad=Math.max(2,Math.round(shortEdge*.022f)), line= Math.max(1,Math.round(shortEdge*.008f));
  TextPaint text=new TextPaint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
  text.setColor(0xfff2fbff);text.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  text.setTextSize(Math.max(8,shortEdge*.051f));
  int textWidth=Math.max(1,width-2*pad);
  StaticLayout layout=StaticLayout.Builder.obtain(cue.text(),0,cue.text().length(),text,textWidth)
   .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(true).setEllipsize(TextUtils.TruncateAt.END)
   .setMaxLines(3).build();
  int height=layout.getHeight()+2*pad;
  Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
  Canvas canvas=new Canvas(bitmap);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  p.setColor(0xd91a2d3e);canvas.drawRoundRect(0,0,width,height,pad,pad,p);
  p.setColor(TitleMotion.color(cue.color()));canvas.drawRoundRect(width*.4f,1,width*.6f,1+line,line,line,p);
  canvas.save();canvas.translate(pad,pad);layout.draw(canvas);canvas.restore();
  return bitmap;
 }
 private void recycle(){
  for(Bitmap b:images.values())b.recycle();images.clear();
  if(clear!=null){clear.recycle();clear=null;}
 }
 @Override public void release()throws VideoFrameProcessingException{
  try{super.release();}finally{recycle();}
 }
}
