package com.andrikmetal.eyelocal;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.widget.SeekBar;

/** Native, accessible seek gesture. Filled region starts where music starts. */
final class AudioShiftBar extends SeekBar {
 private boolean canceled;
 boolean wasCanceled(){return canceled;}
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 AudioShiftBar(Context c){
  super(c);
  setProgressDrawable(null);setThumb(null);setContentDescription("Начало музыки на шкале проекта");
 }
 @Override protected synchronized void onDraw(Canvas canvas){
  float x1=getPaddingLeft(),x2=getWidth()-getPaddingRight(),y=getHeight()*.5f;
  float thickness=Home.px(getContext(),11);
  float x=x1+(x2-x1)*(getMax()==0?0:getProgress()/(float)getMax());
  paint.setColor(0xff23354c);canvas.drawRoundRect(x1,y-thickness,x2,y+thickness,thickness,thickness,paint);
  paint.setColor(isEnabled()?0xff7458a3:0xff454961);
  canvas.drawRoundRect(x,y-thickness,x2,y+thickness,thickness,thickness,paint);
  paint.setColor(0xffd5b9ff);canvas.drawCircle(x,y,Home.px(getContext(),7),paint);
 }
 @Override public void setProgress(int value){super.setProgress(value);invalidate();}
 @Override public boolean onTouchEvent(MotionEvent ev){if(ev.getActionMasked()==MotionEvent.ACTION_DOWN)canceled=false;
  if(ev.getActionMasked()==MotionEvent.ACTION_CANCEL)canceled=true;
  boolean handled=super.onTouchEvent(ev);invalidate();return handled;}
}
