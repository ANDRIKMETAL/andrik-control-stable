package com.andrikmetal.eyelocal;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

final class ClipTrimBar extends View {
 interface Changes { boolean begin(); void move(long time); void finish(TimelineDragPolicy.Range value,long time); void cancel(); }
 private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final long source;
 private final int speed;
 private final Changes changes;
 private TimelineDragPolicy.Range range,initial;
 private long low,high,anchor;
 private boolean start;
 private int pointer=-1;
 private float down;
 private int zoom;
 ClipTrimBar(Context c,long source,int speed,Changes changes){
  super(c);this.source=source;this.speed=speed;this.changes=changes;high=source;
  setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); // Equivalent exact fields are immediately below.
 }
 void range(TimelineDragPolicy.Range value){if(pointer<0){range=value;zoom(zoom);}}
 void zoom(int value){
  if(pointer>=0)return;
  zoom=value;low=0;high=source;
  if(value!=0&&range!=null&&source>8000){
   long middle=zoom==1?range.from():range.to();low=Math.max(0,Math.min(source-8000,middle-4000));high=low+8000;
  }
  invalidate();
 }
 private int px(int dp){return Home.px(getContext(),dp);}
 private float width(){return Math.max(1,getWidth()-px(46));}
 private float x(long time){return px(23)+(float)((time-low)*width()/(double)Math.max(1,high-low));}
 @Override protected void onDraw(Canvas c){
  float y=getHeight()*.5f;
  p.setColor(0xff18364a);c.drawRoundRect(px(12),y-px(9),getWidth()-px(12),y+px(9),px(6),px(6),p);
  if(range==null)return;
  float l=x(range.from()),r=x(range.to());
  p.setColor(0xff27685f);
  c.drawRect(Math.max(px(12),l),y-px(9),Math.min(getWidth()-px(12),r),y+px(9),p);
  handle(c,range.from(),y,true);handle(c,range.to(),y,false);
 }
 private void handle(Canvas c,long time,float y,boolean first){
  if(time<low||time>high)return;
  float x=x(time);
  // When the handles overlap horizontally, the upper/lower grips remain separate.
  float cy=y+(first?-px(12):px(12));
  p.setColor(pointer>=0&&first==start?0xffffbf79:0xff7be5dd);
  c.drawRoundRect(x-px(10),cy-px(11),x+px(10),cy+px(11),px(5),px(5),p);
  p.setColor(0xff08323b);p.setStrokeWidth(px(2));
  c.drawLine(x-px(2),cy-px(5),x-px(2),cy+px(5),p);
  c.drawLine(x+px(2),cy-px(5),x+px(2),cy+px(5),p);
 }
 @Override public boolean onTouchEvent(MotionEvent e){
  int action=e.getActionMasked();
  if(action==MotionEvent.ACTION_DOWN){
   if(range==null||!isEnabled())return false;
   float x=e.getX(), y=e.getY(),mid=getHeight()*.5f;
   double left=range.from()<low||range.from()>high?Double.MAX_VALUE:Math.hypot(x-x(range.from()),y-(mid-px(12)));
   double right=range.to()<low||range.to()>high?Double.MAX_VALUE:Math.hypot(x-x(range.to()),y-(mid+px(12)));
   if(Math.min(left,right)>px(34)||!changes.begin())return false;
   start=left<=right;initial=range;anchor=start?range.from():range.to();
   pointer=e.getPointerId(0);down=x;getParent().requestDisallowInterceptTouchEvent(true);invalidate();return true;
  }
  if(pointer<0)return false;
  if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){cancelDrag();return true;}
  int i=e.findPointerIndex(pointer);
  if(i<0){cancelDrag();return true;}
  if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP){
   long target=anchor+TimelineDragPolicy.delta(high-low,e.getX(i)-down,width());
   range=TimelineDragPolicy.trim(source,initial,start,target,speed);
   long at=start?range.from():range.to();
   invalidate();
   if(action==MotionEvent.ACTION_MOVE)changes.move(at);
   else{endTouch();changes.finish(range,at);performClick();}
   return true;
  }
  return true;
 }
 @Override public boolean performClick(){super.performClick();return true;}
 void cancelDrag(){if(pointer>=0){range=initial;endTouch();changes.cancel();}}
 private void endTouch(){pointer=-1;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);invalidate();}
 @Override protected void onDetachedFromWindow(){cancelDrag();super.onDetachedFromWindow();}
}
