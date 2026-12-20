package com.andrikmetal.eyelocal;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import java.util.List;
import java.util.function.LongConsumer;

final class MusicWaveView extends View {
 private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final LongConsumer select;
 private MusicWavePolicy.Envelope waveform;
 private List<Long> marks=List.of(),beats=List.of();
 private long delay,total,point;
 private float downX,downY;
 MusicWaveView(Context context,LongConsumer select){
  super(context);this.select=select;
  // All markers can also be chosen with the labelled buttons directly below.
  setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
 }
 void show(MusicWavePolicy.Envelope wave,long delay,long total,List<Long> marks,List<Long> beats,long selected){
  this.waveform=wave;this.delay=delay;this.total=total;this.marks=marks;this.beats=beats;this.point=selected;
  setVisibility((wave!=null||!beats.isEmpty())&&total>0?VISIBLE:GONE);invalidate();
 }
 private int px(int dp){return Home.px(getContext(),dp);}
 @Override protected void onDraw(Canvas c){
  if(waveform==null&&beats.isEmpty()||total<=0)return;
  float mid=getHeight()*.5f,w=getWidth();
  if(w<=0)return;
  p.setColor(0xff102636);c.drawRoundRect(0,0,w,getHeight(),px(8),px(8),p);
  int count=Math.max(1,Math.min(150,(int)w/Math.max(1,px(3))));
  float unit=w/count;
  if(waveform!=null)for(int i=0;i<count;i++){
   long a=(long)i*total/count-delay,b=(long)(i+1)*total/count-delay;
   if(b<=waveform.first()||a>=waveform.end())continue;
   float peak=waveform.peak(a,b);
   float h=Math.max(1,peak*(mid-px(4)));
   p.setColor(0xff66dcd5);float x=i*unit;
   c.drawRect(x,mid-h,x+Math.max(1,unit-1),mid+h,p);
  }
  p.setStrokeWidth(px(1));p.setColor(0xffbc9cfa);
  for(long beat:beats){
   float x=w*(beat/(float)total);c.drawLine(x,getHeight()-px(12),x,getHeight(),p);
  }
  p.setColor(0xffefb56f);
  for(long mark:marks)if(mark>=0&&mark<total){
   float x=w*(mark/(float)total);c.drawLine(x,0,x,px(10),p);
  }
  if(point>=0&&point<total){
   p.setColor(0xffe6ffff);float x=w*(point/(float)total);c.drawLine(x,0,x,getHeight(),p);
  }
 }
 @Override public boolean onTouchEvent(MotionEvent event){
  if(waveform==null&&beats.isEmpty()||total<=0||getWidth()==0)return false;
  switch(event.getActionMasked()){
   case MotionEvent.ACTION_DOWN:downX=event.getX();downY=event.getY();return true;
   case MotionEvent.ACTION_UP:
    if(Math.abs(downY-event.getY())<=px(16)&&Math.abs(downX-event.getX())<=px(24)){
     long ms=Math.max(0,Math.min(total-1,Math.round((double)event.getX()*total/getWidth())));
     select.accept(ms);performClick();
    }
    return true;
   default:return true;
  }
 }
 @Override public boolean performClick(){super.performClick();return true;}
}
