package com.andrikmetal.eyelocal;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;

/** Direct manipulation of the composition canvas, independent of the timeline's pixels per second. */
final class PreviewFraming implements View.OnTouchListener {
 interface Edits {
  ReframePolicy.Pose begin();
  void preview(ReframePolicy.Key value);
  void finish(ReframePolicy.Key value); // null = discard the transient preview
 }
 private final Edits edits;
 private final Poster poster;
 private final RectF canvas=new RectF();
 private ReframePolicy.Pose initial;
 private ReframePolicy.Key proposed;
 private int first,second;
 private float span0,cx0,cy0,slop;
 private boolean moved;
 PreviewFraming(Poster poster,Edits edits){this.poster=poster;this.edits=edits;}
 @Override public boolean onTouch(View view,MotionEvent event){
  switch(event.getActionMasked()){
   case MotionEvent.ACTION_DOWN -> {end(view,false);return true;}
   case MotionEvent.ACTION_POINTER_DOWN -> {
    if(event.getPointerCount()!=2){end(view,false);return true;}
    float x0=event.getX(0),y0=event.getY(0),x1=event.getX(1),y1=event.getY(1);
    span0=(float)Math.hypot(x1-x0,y1-y0);cx0=(x0+x1)/2;cy0=(y0+y1)/2;
    if(span0<4)return true;
    first=event.getPointerId(0);second=event.getPointerId(1);initial=edits.begin();
    if(initial!=null){
     // The inline player may just have been replaced with a poster. Its first layout
     // may not have run yet, but it fills exactly the same project frame.
     poster.box(view.getWidth(),view.getHeight(),canvas);
     if(!canvas.contains(cx0,cy0)){end(view,false);return true;}
     slop=2*view.getResources().getDisplayMetrics().density;
     if(view.getParent()!=null)view.getParent().requestDisallowInterceptTouchEvent(true);
    }
   }
   case MotionEvent.ACTION_MOVE,MotionEvent.ACTION_POINTER_UP -> {
    if(initial==null)return true;
    int a=event.findPointerIndex(first),b=event.findPointerIndex(second);
    if(a<0||b<0||event.getPointerCount()!=2){end(view,false);return true;}
    float ax=event.getX(a),ay=event.getY(a),bx=event.getX(b),by=event.getY(b),span=(float)Math.hypot(bx-ax,by-ay);
    float cx=(ax+bx)/2,cy=(ay+by)/2;
    if(moved||Math.abs(span-span0)>slop||Math.hypot(cx-cx0,cy-cy0)>slop){
     moved=true;
     var next=ReframePolicy.pinch(initial,span/span0,
      (cx0-canvas.centerX())*2/canvas.width(),(cy0-canvas.centerY())*2/canvas.height(),
      (cx-canvas.centerX())*2/canvas.width(),(cy-canvas.centerY())*2/canvas.height());
     if(!next.equals(proposed)){proposed=next;edits.preview(next);}
    }
    if(event.getActionMasked()==MotionEvent.ACTION_POINTER_UP)end(view,true);
   }
   case MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL -> end(view,false);
  }
  return true;
 }
 private void end(View view,boolean commit){
  if(initial!=null){initial=null;if(view.getParent()!=null)view.getParent().requestDisallowInterceptTouchEvent(false);edits.finish(commit&&moved?proposed:null);}
  proposed=null;moved=false;
 }
 /** A paused source frame follows the same order as Media3: rotate, fit/crop to
  * the project canvas, then transform that canvas inside a fixed viewport. */
 static final class Poster extends ImageView {
  private final RectF box=new RectF();
  private final Paint outline=new Paint(Paint.ANTI_ALIAS_FLAG);
  private int boxW=16,boxH=9,srcW=16,srcH=9,turn;
  private boolean crop;
  private ReframePolicy.Pose pose=ReframePolicy.IDENTITY;
  Poster(Context context){
   super(context);outline.setStyle(Paint.Style.STROKE);outline.setColor(0xff83e5dc);
   outline.setStrokeWidth(Math.max(1,getResources().getDisplayMetrics().density));
  }
  void geometry(int width,int height,int sourceWidth,int sourceHeight,int turn,boolean crop){
   boxW=width;boxH=height;srcW=sourceWidth;srcH=sourceHeight;this.turn=turn;this.crop=crop;invalidate();
  }
  void pose(ReframePolicy.Pose value){pose=value;invalidate();}
  void box(int w,int h,RectF target){
   float unit=Math.min((float)w/boxW,(float)h/boxH);
   float hw=boxW*unit/2,hh=boxH*unit/2;
   target.set(w/2f-hw,h/2f-hh,w/2f+hw,h/2f+hh);
  }
  @Override protected void onDraw(Canvas c){
   Drawable d=getDrawable();if(d==null)return;
   box(getWidth(),getHeight(),box);if(box.isEmpty())return;
   float w=box.width(),h=box.height();
   int saved=c.save();
   c.clipRect(box);c.drawColor(Color.BLACK);
   c.translate(box.centerX()+pose.tx()*w/2,box.centerY()-pose.ty()*h/2);
   c.scale(pose.scale(),pose.scale());c.clipRect(-w/2,-h/2,w/2,h/2);
   int rw=(turn&1)==0?srcW:srcH,rh=(turn&1)==0?srcH:srcW;
   float s=crop?Math.max(w/rw,h/rh):Math.min(w/rw,h/rh);
   c.rotate(turn*90f);c.scale(s,s);c.translate(-srcW/2f,-srcH/2f);
   d.setBounds(0,0,srcW,srcH);d.draw(c);c.restoreToCount(saved);
   if(isSelected()){
    float half=outline.getStrokeWidth()/2;
    c.drawRect(box.left+half,box.top+half,box.right-half,box.bottom-half,outline);
   }
  }
 }
}
