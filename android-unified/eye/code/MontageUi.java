package com.andrikmetal.eyelocal;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.function.IntConsumer;

final class MontageUi {
 static final int PAGE=0xff121215, CARD=0xff242429, INK=0xfff6f4f4, SUB=0xffc7c1c3, TEAL=0xff83e5dc, RED=0xffa52036, EDGE=0xff515057;
 enum Icon{BACK,UNDO,REDO,MEDIA,CLIP,SOUND,TEXT,EXPORT,MENU}
 static int dp(Context c,int dp){return Home.px(c,dp);}
 static GradientDrawable bg(Context c,int color){
  GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,10));d.setStroke(dp(c,1),color==RED?0xffed5267:EDGE);return d;
 }
 static LinearLayout column(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);return l;}
 static TextView label(LinearLayout host,String text,int sp,int color){
  TextView v=new TextView(host.getContext());v.setText(text);v.setTextSize(sp);v.setTextColor(color);
  if(sp>=17)v.setTypeface(Typeface.DEFAULT_BOLD);
  int p=dp(host.getContext(),5);v.setPadding(0,p,0,p);host.addView(v);return v;
 }
 static Button button(Context c,String label,boolean primary,Runnable run){
  Button b=Home.button(c,label,primary?RED:CARD,run);style(b,primary);return b;
 }
 static void style(Button b,boolean active){
  var c=b.getContext();
  b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),bg(c,active?RED:CARD),null));
  b.setTextColor(INK);b.setTextSize(14);b.setMinHeight(dp(c,48));b.setMinimumHeight(dp(c,48));b.setMaxLines(Integer.MAX_VALUE);
  b.setGravity(Gravity.CENTER);b.setPadding(dp(c,10),dp(c,8),dp(c,10),dp(c,8));
 }
 static Button add(LinearLayout into,String text,boolean primary,Runnable run){
  Button b=button(into.getContext(),text,primary,run);
  var p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(into.getContext(),3),0,dp(into.getContext(),3));into.addView(b,p);return b;
 }
 static void pair(LinearLayout into,View first,View second){
  Context c=into.getContext();LinearLayout row=new LinearLayout(c);
  if(c.getResources().getConfiguration().fontScale>=1.35f){
   row.setOrientation(LinearLayout.VERTICAL);row.addView(first,new LinearLayout.LayoutParams(-1,-2));
   var p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(c,5);row.addView(second,p);
  }else{
   var p=new LinearLayout.LayoutParams(0,-2,1);p.setMarginEnd(dp(c,6));row.addView(first,p);
   row.addView(second,new LinearLayout.LayoutParams(0,-2,1));
  }
  into.addView(row,new LinearLayout.LayoutParams(-1,-2));
 }
 static LinearLayout disclosure(LinearLayout into,String title,boolean open){
  LinearLayout body=column(into.getContext());
  Button toggle=add(into,(open?"Скрыть: ":"")+title,false,()->{});
  body.setVisibility(open?View.VISIBLE:View.GONE);into.addView(body);
  toggle.setOnClickListener(v->{boolean show=body.getVisibility()!=View.VISIBLE;body.setVisibility(show?View.VISIBLE:View.GONE);toggle.setText((show?"Скрыть: ":"")+title);toggle.setSelected(show);});
  return body;
 }
 static void icon(Button b,Icon kind,boolean above){
  int size=dp(b.getContext(),18);Drawable g=new Vector(kind);g.setBounds(0,0,size,size);
  b.setCompoundDrawablePadding(dp(b.getContext(),5));
  if(above)b.setCompoundDrawables(null,g,null,null);else b.setCompoundDrawablesRelative(g,null,null,null);
 }
 static final class Dock extends HorizontalScrollView {
  private final Button[] buttons=new Button[5];
  Dock(Context c,IntConsumer select){
   super(c);setFillViewport(true);setHorizontalScrollBarEnabled(false);setBackgroundColor(PAGE);
   LinearLayout row=new LinearLayout(c);row.setPadding(dp(c,5),dp(c,5),dp(c,5),dp(c,5));addView(row,new FrameLayout.LayoutParams(-2,-2));
   String[] names={"Медиа","Клип","Звук","Текст","Экспорт"};
   Icon[] signs={Icon.MEDIA,Icon.CLIP,Icon.SOUND,Icon.TEXT,Icon.EXPORT};
   for(int i=0;i<names.length;i++){
    final int t=i;Button b=button(c,names[i],false,()->select.accept(t));buttons[i]=b;
    b.setTextSize(13);b.setMinimumWidth(dp(c,58));b.setPadding(dp(c,7),dp(c,6),dp(c,7),dp(c,6));icon(b,signs[i],true);
    var p=new LinearLayout.LayoutParams(-2,-2,1);p.setMarginEnd(dp(c,3));row.addView(b,p);
   }
  }
  void mark(int index){
   for(int n=0;n<buttons.length;n++){Button b=buttons[n];b.setSelected(n==index);style(b,n==index);b.setTextSize(13);b.setPadding(dp(getContext(),7),dp(getContext(),6),dp(getContext(),7),dp(getContext(),6));}
   Button chosen=buttons[index];post(()->chosen.requestRectangleOnScreen(new Rect(0,0,chosen.getWidth(),chosen.getHeight())));
  }
 }
 private static final class Vector extends Drawable {
  final Icon kind;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  Vector(Icon kind){this.kind=kind;p.setColor(INK);p.setStrokeWidth(1.7f);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeCap(Paint.Cap.ROUND);p.setStyle(Paint.Style.STROKE);}
  void path(Canvas c,float... xy){Path a=new Path();a.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)a.lineTo(xy[i],xy[i+1]);c.drawPath(a,p);}
  @Override public void draw(Canvas c){Rect r=getBounds();c.save();c.translate(r.left,r.top);c.scale(r.width()/24f,r.height()/24f);
   switch(kind){
    case MENU->{path(c,5,6,19,6);path(c,5,12,19,12);path(c,5,18,19,18);}
    case BACK->{path(c,14,5,7,12,14,19);path(c,7,12,21,12);}
    case UNDO->{path(c,9,5,4,10,9,15);path(c,4,10,16,10,20,13,20,19);}
    case REDO->{path(c,15,5,20,10,15,15);path(c,20,10,8,10,4,13,4,19);}
    case MEDIA->{path(c,3,7,9,7,11,10,21,10,21,20,3,20,3,7);}
    case CLIP->{c.drawRect(4,5,20,19,p);path(c,4,10,20,10);path(c,8,5,12,10);path(c,14,5,18,10);}
    case SOUND->{path(c,4,10,4,14);path(c,8,7,8,17);path(c,12,4,12,20);path(c,16,7,16,17);path(c,20,10,20,14);}
    case TEXT->{path(c,5,6,19,6);path(c,12,6,12,19);path(c,8,19,16,19);}
    case EXPORT->{path(c,12,4,12,16);path(c,7,9,12,4,17,9);path(c,4,15,4,20,20,20,20,15);}
   }c.restore();
  }
  @Override public void setAlpha(int a){p.setAlpha(a);}
  @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
  @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
 }
}
