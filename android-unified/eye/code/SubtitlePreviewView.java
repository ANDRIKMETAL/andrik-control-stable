package com.andrikmetal.eyelocal;

import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import androidx.media3.common.util.Size;
import java.util.List;

/** Loop a disposable sample using the same artwork and playback poses as the MP4. */
final class SubtitlePreviewView extends View {
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
 private final Bitmap background;
 private TimedTitleOverlay renderer;
 private TitleTrackPolicy.Cue cue;
 private long since;
 SubtitlePreviewView(Home home,Bitmap image){
  super(home);background=image;setContentDescription("Предпросмотр оформления субтитров");
 }
 void update(String text,int place,int motion,int speed,int strength,int direction,int color,int font,int look){
  String sample=text==null||Compat166.blank(text)?"Здесь появятся субтитры":text;
  try{cue=TitleTrackPolicy.checked(sample,0,3200,place,3200,motion,speed,strength,direction,color,font,look);}
  catch(IllegalArgumentException ex){cue=TitleTrackPolicy.checked("Здесь появятся субтитры",0,3200,place,3200,motion,speed,strength,direction,color,font,look);}
  dispose();
  renderer=new TimedTitleOverlay(List.of(cue));
  renderer.configure(new Size(Math.max(2,getWidth()),Math.max(2,getHeight())));
  since=SystemClock.uptimeMillis();invalidate();
 }
 @Override protected void onSizeChanged(int x,int y,int oldX,int oldY){if(renderer!=null&&x>0&&y>0)renderer.configure(new Size(x,y));}
 @Override protected void onDraw(Canvas c){
  super.onDraw(c);
  c.drawColor(0xff10263a);
  if(background!=null&&!background.isRecycled()){
   float s=Math.min(getWidth()/(float)background.getWidth(),getHeight()/(float)background.getHeight());
   float w=background.getWidth()*s,h=background.getHeight()*s,x=(getWidth()-w)/2,y=(getHeight()-h)/2;
   paint.setAlpha(255);c.drawBitmap(background,null,new RectF(x,y,x+w,y+h),paint);
  }
  if(renderer==null)return;
  long now=((SystemClock.uptimeMillis()-since)%3600)*1000;
  if(now<3_200_000){
   Bitmap bitmap=renderer.getBitmap(now);
   var settings=renderer.getOverlaySettings(now);
   var anchor=settings.getBackgroundFrameAnchor();
   var scale=settings.getScale();
   float w=bitmap.getWidth()*scale.first,h=bitmap.getHeight()*scale.second;
   float x=(getWidth()*(1+anchor.first)-w)/2,y=(getHeight()*(1-anchor.second)-h)/2;
   paint.setAlpha(Math.round(settings.getAlphaScale()*255));
   c.drawBitmap(bitmap,null,new RectF(x,y,x+w,y+h),paint);
   if(cue.motion()==TitleMotion.SWEEP){
    float px=getWidth()*(1+TitleMotion.sweepX(cue,now))/2;
    paint.setColor(TimedTitleOverlay.withAlpha(TitleMotion.color(cue.color()),Math.round(TitleMotion.sweepAlpha(cue,now)*255)));
    c.drawRoundRect(px-getWidth()*.045f,y,px+getWidth()*.045f,y+Math.max(1,getHeight()*.008f),2,2,paint);
   }
  }
  if(cue.motion()!=0)postInvalidateDelayed(32);
 }
 @Override protected void onDetachedFromWindow(){dispose();super.onDetachedFromWindow();}
 private void dispose(){if(renderer!=null){try{renderer.release();}catch(Exception ignored){}renderer=null;}}
}
