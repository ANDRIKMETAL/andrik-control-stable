package com.andrikmetal.eyelocal;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import java.util.Locale;

/** Touch-first mastering console. The response is the exact sum of active DSP filters;
 * the dim background is the source's measured long-term spectrum, never a fake live meter. */
final class StudioEqPanel extends LinearLayout {
 interface Adjust {void changed(long state);void tone(boolean bass,double db);}
 static final int PAPER=0xff121b26,FRAME=0xff304254,WELL=0xff09121b,TEXT=0xffecf3f5,MUTED=0xffa0b1bc,
  MINT=0xff65e3cf,AMBER=0xffffc27a,ICE=0xff8fc8ff;
 private static final String[] SHORT={"31","63","125","250","500","1k","2k","4k","8k","16k"};
 private final Adjust events;
 private final Bank graph;
 private final Dial low,mid,high;
 private final SeekBar fine;
 private final TextView label,legend;
 private final Button bypass,back,next,reset;
 private boolean binding;
 private long state;
 private int chosen=5,rate=48000;
 private double[] spectrum;
 private MasterDsp.EqShape shape;
 StudioEqPanel(Context c,Adjust events){
  super(c);this.events=events;
  setOrientation(VERTICAL);setPadding(dp(10),dp(10),dp(10),dp(8));setBackground(skin(PAPER,FRAME,14));
  LinearLayout cap=row();cap.setGravity(Gravity.CENTER_VERTICAL);
  LinearLayout titles=new LinearLayout(c);titles.setOrientation(VERTICAL);
  cap.addView(titles,new LayoutParams(0,-2,1));
  name(titles,"ANDRIK   /   MASTER BUS",10,MINT,true);
  name(titles,"Графический EQ",19,TEXT,true);
  bypass=action(cap,"10 полос",()->{state^=MasterDsp.Graphic.BYPASS;sync();events.changed(state);});
  legend=name(this,"Кривая EQ",11,MUTED,false);
  graph=new Bank(c);
  addView(graph,new LayoutParams(-1,dp(195)));
  LinearLayout select=row();select.setGravity(Gravity.CENTER_VERTICAL);
  back=action(select,"‹",()->choose(-1));back.setContentDescription("Предыдущая полоса");
  label=name(select,"",15,TEXT,true);label.setGravity(Gravity.CENTER);label.setLayoutParams(new LayoutParams(0,-2,1));
  next=action(select,"›",()->choose(1));next.setContentDescription("Следующая полоса");
  fine=new SeekBar(c);fine.setMax(24);fine.setMinimumHeight(dp(44));fine.setProgressTintList(ColorStateList.valueOf(MINT));
  fine.setThumbTintList(ColorStateList.valueOf(MINT));addView(fine,new LayoutParams(-1,-2));
  fine.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}
   public void onProgressChanged(SeekBar s,int p,boolean user){if(user&&!binding&&isEnabled())band((p-12)*.5);}
  });
  LinearLayout topline=row();topline.setGravity(Gravity.CENTER_VERTICAL);
  TextView tone=name(topline,"ТЕМБР",11,MUTED,true);tone.setLayoutParams(new LayoutParams(0,-2,1));
  reset=action(topline,"Сброс EQ",()->new android.app.AlertDialog.Builder(c).setTitle("Сбросить 10 полос и тембр?")
   .setMessage("Положение фейдеров и трёх ручек вернётся к нулю. Другие эффекты не изменятся.")
   .setPositiveButton("Сбросить",(d,n)->{state=0;events.tone(true,0);events.tone(false,0);events.changed(0);sync();})
   .setNegativeButton("Отмена",null).show());
  LinearLayout dials=row();
  low=new Dial(c,"Бас",AMBER,db->events.tone(true,db));
  mid=new Dial(c,"Середина",MINT,db->{state=MasterDsp.Graphic.set(state,MasterDsp.Graphic.MID,db);sync();events.changed(state);});
  high=new Dial(c,"Верх",ICE,db->events.tone(false,db));
  for(Dial dial:new Dial[]{low,mid,high})dials.addView(dial,new LayoutParams(0,dp(102),1));
  sync();
 }
 long state(){return state;}
 void state(long v){state=MasterDsp.Graphic.validated(v);sync();}
 void update(int rate,double[] spectrum,MasterDsp.EqShape shape,double bass,double treble){
  this.rate=rate;this.shape=shape;this.spectrum=spectrum;
  if(!available(chosen)){while(chosen>0&&!available(chosen))chosen--;}
  low.display(bass);high.display(treble);
  legend.setText(spectrum==null?"Передаточная кривая · дБ":"Передаточная кривая · фон: средний спектр трека");
  sync();
 }
 private boolean available(int n){return MasterDsp.Graphic.supported(rate,n);}
 private boolean bypassed(){return (state&MasterDsp.Graphic.BYPASS)!=0;}
 private String hz(){return (chosen==0?"31,5":Integer.toString((int)MasterDsp.Graphic.hz(chosen)))+" Гц";}
 private void sync(){
  if(mid==null)return;
  binding=true;boolean on=!bypassed();
  mid.display(MasterDsp.Graphic.gain(state,MasterDsp.Graphic.MID));
  double db=MasterDsp.Graphic.gain(state,chosen);
  label.setText(hz()+"   ·   "+fmt(db));fine.setProgress(12+(int)Math.round(db*2));fine.setContentDescription("Усиление "+hz());
  bypass.setText(on?"10 полос · вкл":"10 полос · выкл");bypass.setSelected(on);bypass.setTextColor(on?MINT:MUTED);
  back.setEnabled(isEnabled()&&chosen>0);next.setEnabled(isEnabled()&&chosen<9&&available(Math.min(9,chosen+1)));
  fine.setEnabled(isEnabled()&&on);graph.invalidate();binding=false;
 }
 @Override public void setEnabled(boolean enabled){
  super.setEnabled(enabled);
  if(low!=null){for(View v:new View[]{low,mid,high,bypass,reset,graph})v.setEnabled(enabled);sync();}
 }
 private void choose(int dir){int n=chosen+dir;if(n>=0&&n<10&&available(n)){chosen=n;sync();}}
 private void band(double db){if(bypassed()||!available(chosen))return;state=MasterDsp.Graphic.set(state,chosen,db);sync();events.changed(state);}
 private static String fmt(double db){return String.format(Locale.ROOT,"%+.1f дБ",db).replace('.',',');}
 private int dp(double v){return (int)Math.round(v*getResources().getDisplayMetrics().density);}
 private GradientDrawable skin(int bg,int border,int rad){GradientDrawable b=new GradientDrawable();b.setColor(bg);b.setCornerRadius(dp(rad));b.setStroke(dp(1),border);return b;}
 private LinearLayout row(){LinearLayout r=new LinearLayout(getContext());addView(r,new LayoutParams(-1,-2));return r;}
 private TextView name(LinearLayout p,String text,int size,int color,boolean bold){
  TextView t=new TextView(getContext());t.setText(text);t.setTextColor(color);t.setTextSize(size);if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);
  t.setPadding(0,dp(2),0,dp(2));p.addView(t,new LayoutParams(-2,-2));return t;
 }
 private Button action(LinearLayout p,String text,Runnable run){
  Button b=new Button(getContext());b.setAllCaps(false);b.setText(text);b.setTextColor(TEXT);b.setTextSize(12);b.setMinWidth(dp(46));b.setMinimumWidth(dp(46));
  b.setMinHeight(dp(42));b.setMinimumHeight(dp(42));b.setPadding(dp(8),0,dp(8),0);b.setBackground(skin(WELL,FRAME,9));b.setOnClickListener(v->run.run());
  p.addView(b,new LayoutParams(-2,-2));return b;
 }
 private final class Bank extends View{
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final Path curve=new Path(),fill=new Path();
  float l,r,top,bottom;boolean captured;
  Bank(Context c){super(c);setBackground(skin(WELL,FRAME,10));setContentDescription("Передаточная кривая и 10 фейдеров. Точная настройка ползунком ниже.");}
  void pen(int color,float width){p.setColor(color);p.setStyle(Paint.Style.FILL);p.setStrokeWidth(width);}
  void text(Canvas c,String s,float x,float y,int size,int color){pen(color,1);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(dp(size));c.drawText(s,x,y,p);}
  float x(int i){return l+(r-l)*(i+.5f)/10;}
  @Override protected void onDraw(Canvas c){
   super.onDraw(c);l=dp(21);r=getWidth()-dp(5);float gt=dp(10),gb=dp(69),gc=(gt+gb)/2;
   top=dp(84);bottom=getHeight()-dp(21);if(r<=l||bottom<=top)return;float step=(r-l)/10;
   pen(FRAME,dp(1));for(int i=0;i<5;i++){float y=gt+(gb-gt)*i/4;c.drawLine(l,y,r,y,p);}
   double maxHz=Math.min(20000,rate*.495);double log=Math.log(maxHz/20);
   if(spectrum!=null){
    double[] edges={20,60,120,250,500,1000,2000,4000,8000,12000,20000};
    for(int i=0;i<spectrum.length&&i<10;i++){
     if(edges[i]>=maxHz)break;
     double mag=Math.max(0,Math.min(1,(spectrum[i]+60)/60));if(!Double.isFinite(mag))continue;
     float x0=l+(float)(Math.log(edges[i]/20)/log)*(r-l),x1=l+(float)(Math.log(Math.min(maxHz,edges[i+1])/20)/log)*(r-l);
     pen(0xff1d4453,1);c.drawRect(x0+1,gb-(float)mag*(gb-gt),x1,gb,p);
    }
   }
   text(c,"+12",dp(10),gt+dp(5),8,MUTED);text(c,"0",dp(10),gc+dp(3),8,MUTED);text(c,"−12",dp(10),gb,8,MUTED);
   curve.reset();int samples=120;
   for(int i=0;i<=samples;i++){double f=20*Math.exp(log*i/samples);double db=shape==null?0:shape.dbAt(f);
    float xp=l+(r-l)*i/samples,yp=gc-(float)Math.max(-12,Math.min(12,db))*(gb-gt)/24f;
    if(i==0)curve.moveTo(xp,yp);else curve.lineTo(xp,yp);
   }
   fill.set(curve);fill.lineTo(r,gb);fill.lineTo(l,gb);fill.close();pen(0x1e58e7cf,1);c.drawPath(fill,p);
   pen(MINT,dp(2));p.setStyle(Paint.Style.STROKE);c.drawPath(curve,p);p.setStyle(Paint.Style.FILL);
   float center=(top+bottom)/2;
   text(c,"+6",dp(10),top+dp(3),8,MUTED);text(c,"0",dp(10),center+dp(3),8,MUTED);text(c,"−6",dp(10),bottom+dp(3),8,MUTED);
   for(int i=0;i<10;i++){
    float xp=x(i);boolean active=available(i)&&!bypassed(),sel=chosen==i;
    int color=!active?0xff52616d:sel?MINT:0xffbbd5dc;
    if(sel){pen(0xff193337,1);c.drawRoundRect(xp-step*.45f,top-dp(5),xp+step*.45f,bottom+dp(7),dp(4),dp(4),p);}
    pen(FRAME,dp(2));c.drawLine(xp,top,xp,bottom,p);
    pen(0xff57717c,dp(1));c.drawLine(xp-step*.20f,center,xp+step*.20f,center,p);
    float yp=center-(float)MasterDsp.Graphic.gain(state,i)*(bottom-top)/12;
    pen(color,dp(2));c.drawLine(xp,center,xp,yp,p);
    c.drawRoundRect(xp-step*.32f,yp-dp(4),xp+step*.32f,yp+dp(4),dp(2),dp(2),p);
    pen(WELL,dp(1));c.drawLine(xp-step*.22f,yp,xp+step*.22f,yp,p);
    text(c,SHORT[i],xp,getHeight()-dp(5),9,color);
   }
  }
  @Override public boolean onTouchEvent(MotionEvent e){
   if(!isEnabled()||r<=l||bottom<=top)return false;
   int act=e.getActionMasked();
   if(act==MotionEvent.ACTION_DOWN){
    if(e.getY()<top-dp(5)||e.getY()>bottom+dp(15)||bypassed())return false;
    int i=(int)((e.getX()-l)*10/(r-l));if(i<0||i>9||!available(i))return false;
    chosen=i;captured=true;getParent().requestDisallowInterceptTouchEvent(true);sync();
    if(e.getY()<=bottom)band(6-12*(e.getY()-top)/(bottom-top));return true;
   }
   if(!captured)return false;
   if(act==MotionEvent.ACTION_MOVE){band(6-12*(e.getY()-top)/(bottom-top));return true;}
   if(act==MotionEvent.ACTION_UP||act==MotionEvent.ACTION_CANCEL){captured=false;getParent().requestDisallowInterceptTouchEvent(false);if(act==MotionEvent.ACTION_UP)performClick();return true;}return true;
  }
  @Override public boolean performClick(){super.performClick();return true;}
 }
 private interface DialChange {void at(double db);}
 /** Remains an Android SeekBar for keyboard, D-pad and TalkBack set-progress actions. */
 private final class Dial extends SeekBar {
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final String title;final int tint;final DialChange event;
  double value,startValue;float down;boolean dragging,programmatic;
  Dial(Context c,String title,int tint,DialChange event){
   super(c);this.title=title;this.tint=tint;this.event=event;setMax(48);
   setContentDescription(title+", усиление");setFocusable(true);
   setOnSeekBarChangeListener(new OnSeekBarChangeListener(){
    public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}
    public void onProgressChanged(SeekBar s,int n,boolean user){if(user&&!programmatic)change((n-24)*.5);}
   });
   display(0);
  }
  void display(double v){value=v;programmatic=true;setProgress((int)Math.round(v*2)+24);programmatic=false;setStateDescription(fmt(v));invalidate();}
  void change(double v){double newV=Math.round(Math.max(-12,Math.min(12,v))*2)*.5;display(newV);event.at(newV);}
  @Override protected synchronized void onDraw(Canvas c){
   float cx=getWidth()/2f,cy=dp(33),rad=Math.min(dp(24),getWidth()*.30f);if(rad<=0)return;
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(3));p.setStrokeCap(Paint.Cap.ROUND);p.setColor(FRAME);
   c.drawArc(cx-rad,cy-rad,cx+rad,cy+rad,135,270,false,p);p.setColor(tint);float sweep=(float)value*135/12;
   c.drawArc(cx-rad,cy-rad,cx+rad,cy+rad,Math.min(270,270+sweep),Math.abs(sweep),false,p);
   p.setStyle(Paint.Style.FILL);p.setColor(0xff33424e);c.drawCircle(cx,cy,rad*.81f,p);p.setColor(0xff1d2935);c.drawCircle(cx,cy,rad*.72f,p);
   double angle=Math.toRadians(270+sweep);p.setColor(tint);p.setStrokeWidth(dp(2));
   c.drawLine(cx+(float)Math.cos(angle)*rad*.27f,cy+(float)Math.sin(angle)*rad*.27f,
    cx+(float)Math.cos(angle)*rad*.64f,cy+(float)Math.sin(angle)*rad*.64f,p);
   p.setTextAlign(Paint.Align.CENTER);p.setColor(TEXT);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(dp(13));c.drawText(title,cx,dp(77),p);
   p.setTypeface(Typeface.MONOSPACE);p.setTextSize(dp(11));p.setColor(tint);c.drawText(fmt(value),cx,dp(94),p);
  }
  @Override public boolean onTouchEvent(MotionEvent e){
   if(!isEnabled())return false;
   switch(e.getActionMasked()){
    case MotionEvent.ACTION_DOWN:down=e.getY();startValue=value;dragging=true;getParent().requestDisallowInterceptTouchEvent(true);return true;
    case MotionEvent.ACTION_MOVE:if(!dragging)return false;change(startValue+(down-e.getY())/dp(5));return true;
    case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:if(!dragging)return false;dragging=false;getParent().requestDisallowInterceptTouchEvent(false);
     if(e.getActionMasked()==MotionEvent.ACTION_UP)performClick();return true;
    default:return dragging;
   }
  }
  @Override public boolean performClick(){super.performClick();return true;}
 }
}
