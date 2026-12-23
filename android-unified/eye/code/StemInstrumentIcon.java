package com.andrikmetal.eyelocal;
import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Vector glyphs: no emoji/font dependence; the strike-through is a second cue besides colour. */
final class StemInstrumentIcon extends View {
 final int lane,tint;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 boolean audible,loaded,focusLane,rangeMuted;final Path path=new Path();
 StemInstrumentIcon(Context ctx,int lane,int tint){super(ctx);this.lane=lane;this.tint=tint;setFocusable(true);setClickable(true);}
 void look(boolean audible,boolean loaded,boolean selected,boolean rangeMuted){this.audible=audible;this.loaded=loaded;focusLane=selected;this.rangeMuted=rangeMuted;setSelected(loaded&&(rangeMuted||!audible));invalidate();}
 private void color(int c){p.setColor(c);}private void line(Canvas c,float a,float b,float x,float y){c.drawLine(a,b,x,y,p);}
 private void outline(){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);}
 @Override protected void onDraw(Canvas c){float w=getWidth(),h=getHeight(),s=Math.min(w,h)/38f;c.save();c.translate((w-s*38)/2,(h-s*38)/2);c.scale(s,s);
  p.setStyle(Paint.Style.FILL);color(loaded&&audible?((tint&0xffffff)|0x20000000):0xff18232d);c.drawRoundRect(2,2,36,36,8,8,p);
  outline();p.setStrokeWidth(focusLane?1.35f:.75f);color(focusLane?tint:0xff384756);c.drawRoundRect(2,2,36,36,8,8,p);
  outline();color(loaded&&audible&&!rangeMuted?tint:0xff88939e);
  switch(lane){
  case 0 -> {c.drawRoundRect(16,8,22,22,3,3,p);c.drawArc(12,13,26,26,0,180,false,p);line(c,12,17,12,20);line(c,26,17,26,20);line(c,19,26,19,30);line(c,15,30,23,30);}
  case 1,3 -> {path.reset();path.moveTo(20,18);path.cubicTo(18,16,16,16,15,18);path.cubicTo(14,20,13,19,11,21);path.cubicTo(6,27,13,33,18,29);path.cubicTo(20,28,21,26,21,24);path.cubicTo(25,23,24,20,21,19);path.close();c.drawPath(path,p);
   line(c,19,21,27,11);line(c,21,23,29,13);c.drawRoundRect(26,8,30,13,1,1,p);c.drawCircle(15.7f,24.5f,1.3f,p);if(lane==3)line(c,12,26,16,29);}
  case 2 -> {c.drawOval(8.5f,15,29.5f,20,p);c.drawArc(8.5f,22,29.5f,29,0,180,false,p);line(c,8.5f,18,8.5f,25.5f);line(c,29.5f,18,29.5f,25.5f);line(c,12,20,15,27);line(c,15,27,19,21);line(c,19,21,23,27);line(c,23,27,26,20);line(c,9,8,23,15);line(c,29,7,17,16);}
  case 4 -> {c.drawRoundRect(8,12,30,26,2,2,p);for(int k=1;k<5;k++)line(c,8+k*4.4f,13,8+k*4.4f,25);p.setStyle(Paint.Style.FILL);for(int k:new int[]{1,2,4})c.drawRect(7+k*4.4f,12,9.5f+k*4.4f,20,p);}
  default -> {for(int k=0;k<5;k++){float m=new float[]{4,7,10,5,7}[k];line(c,10+k*4.5f,19-m,10+k*4.5f,19+m);}}}
  if(loaded&&(!audible||rangeMuted)){outline();color(0xff15232d);p.setStrokeWidth(3.9f);line(c,8,8,30,30);color(0xffabadb9);p.setStrokeWidth(1.65f);line(c,8,8,30,30);}
  c.restore();
 }
}
