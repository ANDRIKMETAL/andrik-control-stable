package com.andrikmetal.eyelocal;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Logarithmic display of the measured-in-dB transfer curve of the static EQ. */
final class MasterEqGraph extends View {
 interface Adjust { void change(double hz,double db); }
 private static final int[] FREQUENCIES={20,100,1000,10000,20000};
 private static final String[] LABELS={"20","100","1k","10k","20k"};
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final RectF plot=new RectF();
 private final Path line=new Path(), fill=new Path();
 private final Adjust adjust;
 private MasterDsp.EqShape shape=new MasterDsp.EqShape(48000,1000,1,0,0,0,0);
 private boolean bellEnabled,dragging;
 private double maxHz=20000,rangeDb=12;
 private float handleX,handleY;

 MasterEqGraph(Context context,Adjust adjust){
  super(context);
  this.adjust=adjust;
  setBackground(Home.bg(context,Home.PAGE));
  setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
  setContentDescription("График эквалайзера: частота по горизонтали, усиление или ослабление по вертикали. Точные значения в полях ниже.");
 }
 void update(int rate,double hz,double q,double gain,double low,double high,double presence,boolean enabled){
  update(rate,hz,q,gain,low,high,presence,enabled,0);
 }
 void update(int rate,double hz,double q,double gain,double low,double high,double presence,boolean enabled,long studio){
  shape=new MasterDsp.EqShape(rate,hz,q,enabled?gain:0,low,high,presence,studio);
  maxHz=Math.min(20000,rate*.5);
  // Keep the scale fixed during a gesture so the handle tracks the finger.
  if(!dragging)rangeDb=low==0&&high==0&&presence==0&&studio==0?12:24;
  bellEnabled=enabled;
  invalidate();
 }
 @Override protected void onDraw(Canvas c){
  super.onDraw(c);
  plot.set(dp(34),dp(13),getWidth()-dp(18),getHeight()-dp(24));
  if(plot.width()<dp(20)||plot.height()<dp(20)){plot.setEmpty();return;}
  double step=rangeDb/2;
  for(double db=-rangeDb;db<=rangeDb;db+=step){
   float y=y(db);
   grid(c,plot.left,y,plot.right,y,db==0?0xff557786:Home.BORDER);
   String label=db>0?"+"+(int)db:db<0?"−"+(int)-db:"0";
   label(c,label,plot.left-dp(5),y+dp(3),Paint.Align.RIGHT);
  }
  for(int i=0;i<FREQUENCIES.length;i++){
   double hz=FREQUENCIES[i];
   if(hz>maxHz)continue;
   float x=x(hz);
   grid(c,x,plot.top,x,plot.bottom,Home.BORDER);
   label(c,LABELS[i],x,plot.bottom+dp(16),Paint.Align.CENTER);
  }
  line.reset();
  for(int i=0;i<=180;i++){
   float x=plot.left+plot.width()*i/180f,y=y(shape.dbAt(hz(x)));
   if(i==0)line.moveTo(x,y);else line.lineTo(x,y);
  }
  fill.set(line);fill.lineTo(plot.right,y(0));fill.lineTo(plot.left,y(0));fill.close();
  paint.setColor(0x2870ecdd);paint.setStyle(Paint.Style.FILL);c.drawPath(fill,paint);
  paint.setColor(Home.ACCENT);paint.setStrokeWidth(dp(2));paint.setStyle(Paint.Style.STROKE);
  c.drawPath(line,paint);paint.setStyle(Paint.Style.FILL);
  handleX=x(shape.centerHz);handleY=y(shape.dbAt(shape.centerHz));
  if(bellEnabled){
   paint.setColor(Home.PAGE);c.drawCircle(handleX,handleY,dp(9),paint);
   paint.setColor(Home.ACCENT);c.drawCircle(handleX,handleY,dp(6),paint);
  }
 }
 @Override public boolean onTouchEvent(MotionEvent event){
  if(!isEnabled()||!bellEnabled||plot.isEmpty())return false;
  float x=event.getX(), y=event.getY();
  switch(event.getActionMasked()){
   case MotionEvent.ACTION_DOWN:
    if(Math.hypot(x-handleX,y-handleY)>dp(34))return false;
    dragging=true;
    if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
    return true;
   case MotionEvent.ACTION_MOVE:
    if(!dragging)return false;
    apply(x,y);
    return true;
   case MotionEvent.ACTION_UP:
    if(!dragging)return false;
    finishDrag();
    performClick();
    return true;
   case MotionEvent.ACTION_CANCEL:
    if(!dragging)return false;
    finishDrag();
    return true;
   default:return dragging;
  }
 }
 @Override public boolean performClick(){super.performClick();return true;}
 private void finishDrag(){
  dragging=false;
  if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
 }
 private void apply(float x,float y){
  double center=Math.round(Math.min(hz(x),shape.rate*.44));
  double total=rangeDb*(1-2*unit((y-plot.top)/plot.height()));
  double gain=Math.round(10*Math.max(-12,Math.min(12,total-shape.fixedDbAt(center))))/10d;
  adjust.change(center,gain);
 }
 private void grid(Canvas canvas,float x,float y,float endX,float endY,int color){
  paint.setStyle(Paint.Style.FILL);paint.setColor(color);paint.setStrokeWidth(dp(1));
  canvas.drawLine(x,y,endX,endY,paint);
 }
 private void label(Canvas canvas,String text,float x,float y,Paint.Align align){
  paint.setStyle(Paint.Style.FILL);paint.setTextAlign(align);paint.setTextSize(dp(10));paint.setColor(Home.SUBTLE);
  canvas.drawText(text,x,y,paint);
 }
 private int dp(int value){return Home.px(getContext(),value);}
 private static double unit(double value){return Math.max(0,Math.min(1,value));}
 private double hz(float x){return 20*Math.pow(maxHz/20,unit((x-plot.left)/plot.width()));}
 private float x(double hz){return plot.left+(float)unit(Math.log(hz/20)/Math.log(maxHz/20))*plot.width();}
 private float y(double db){return plot.bottom-(float)unit((db/rangeDb+1)/2)*plot.height();}
}
