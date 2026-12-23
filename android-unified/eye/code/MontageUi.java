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
 static final int PAGE=0xff0c1521, CARD=0xff172637, INK=0xfff3f8fc, SUB=0xffa9bbcc, TEAL=0xff83e5dc, RED=0xff065854, EDGE=0xff32495c;
 static final int WORKSPACE=0xff121317,TOOLBAR=0xff202126;
 enum Icon{BACK,UNDO,REDO,MEDIA,CLIP,SOUND,TEXT,EXPORT,MENU,SPLIT,VOLUME,MOTION,EFFECT,COPY,CROP,MASK,DELETE,UNLINK,KEY,MUTE,ROTATE,REVERSE,COLOR,CAPTIONS,PUNCH}
 static int dp(Context c,int dp){return Home.px(c,dp);}
 static GradientDrawable bg(Context c,int color){
  GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,10));d.setStroke(dp(c,1),color==RED?0xff448e8d:EDGE);return d;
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
 /** Low-chrome controls for the montage workspace; dialogs retain the regular cards. */
 static void flat(Button b,boolean highlighted){
  var c=b.getContext();
  var base=new GradientDrawable();base.setColor(highlighted?0xffa4efe8:Color.TRANSPARENT);base.setCornerRadius(dp(c,7));
  var mask=new GradientDrawable();mask.setColor(Color.WHITE);mask.setCornerRadius(dp(c,7));
  b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x3cffffff),base,mask));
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
 /** A pinned navigation area; it reflows instead of hiding tabs offscreen. */
 static final class Dock extends FrameLayout {
  private final Button[] buttons=new Button[7];
  private final TabRow row;
  private View tools;
  private Action[] current=new Action[0];
  record Action(String name,Icon icon,boolean enabled,Runnable run){}
  void contextual(Runnable close,Action... actions){
   current=actions;
   if(tools==null){
    Context c=getContext();
    LinearLayout group=new LinearLayout(c);group.setGravity(Gravity.CENTER_VERTICAL);group.setBaselineAligned(false);
    int height=dp(c,Math.max(62,48+Math.round(13*c.getResources().getConfiguration().fontScale)));
    group.setPadding(dp(c,5),dp(c,4),dp(c,5),dp(c,5));
    Button back=button(c,"",false,close);flat(back,false);icon(back,Icon.BACK,true);
    back.setContentDescription("Закрыть инструменты клипа");back.setTooltipText("Назад к вкладкам");
    back.setMinimumWidth(0);back.setMinWidth(0);
    group.addView(back,new LinearLayout.LayoutParams(dp(c,44),height));
    HorizontalScrollView scroll=new HorizontalScrollView(c);scroll.setFillViewport(false);
    scroll.setHorizontalScrollBarEnabled(true);
    group.addView(scroll,new LinearLayout.LayoutParams(0,-2,1));
    LinearLayout list=new LinearLayout(c);list.setBaselineAligned(false);scroll.addView(list,new HorizontalScrollView.LayoutParams(-2,-2));
    Button more=button(c,"Ещё",false,()->{});flat(more,false);icon(more,Icon.MENU,true);
    more.setPadding(0,0,0,0);more.setTextSize(11);more.setMinWidth(0);more.setMinimumWidth(0);
    more.setContentDescription("Все инструменты клипа");
    group.addView(more,new LinearLayout.LayoutParams(dp(c,46),height));
    more.setOnClickListener(v->{
     var menu=new PopupMenu(c,more);
     for(Action a:current)menu.getMenu().add(fullName(a.name())).setEnabled(a.enabled())
      .setOnMenuItemClickListener(item->{a.run().run();return true;});
     menu.show();
    });
    tools=group;addView(tools,new FrameLayout.LayoutParams(-1,-2));
   }
   HorizontalScrollView scroll=(HorizontalScrollView)((LinearLayout)tools).getChildAt(1);
   LinearLayout list=(LinearLayout)scroll.getChildAt(0);
   int x=tools.getVisibility()==VISIBLE?scroll.getScrollX():0;
   if(list.getChildCount()!=actions.length){
    list.removeAllViews();
    for(Action a:actions){
     Button b=button(getContext(),a.name(),false,a.run());flat(b,false);
     b.setTextSize(12);b.setSingleLine(true);b.setEllipsize(android.text.TextUtils.TruncateAt.END);b.setPadding(dp(getContext(),3),dp(getContext(),5),dp(getContext(),3),dp(getContext(),5));
     icon(b,a.icon(),true);b.setContentDescription(fullName(a.name()));
     LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(getContext(),77),dp(getContext(),Math.max(62,48+Math.round(13*getResources().getConfiguration().fontScale))));lp.setMarginStart(dp(getContext(),4));list.addView(b,lp);
    }
   }
   for(int i=0;i<actions.length;i++){
    Action a=actions[i];Button b=(Button)list.getChildAt(i);
    if(!a.name().contentEquals(b.getText())){b.setText(a.name());b.setContentDescription(fullName(a.name()));icon(b,a.icon(),true);}
    b.setEnabled(a.enabled());b.setAlpha(a.enabled()?1f:.47f);b.setOnClickListener(v->a.run().run());
   }
   row.setVisibility(GONE);tools.setVisibility(VISIBLE);
   scroll.post(()->{if(tools.getVisibility()==VISIBLE)scroll.scrollTo(x,0);});
  }
  private static String fullName(String name){return switch(name){
   case "Копия"->"Создать копию";
   case "Отвязать"->"Отвязать звук";
   case "Выкл. звук"->"Выключить звук клипа";
   case "Вкл. звук"->"Включить звук клипа";
   default->name;
  };}
  void normal(){row.setVisibility(VISIBLE);if(tools!=null)tools.setVisibility(GONE);}
  Dock(Context c,IntConsumer select,Runnable captions,Runnable punch){
   super(c);setBackgroundColor(TOOLBAR);
   row=new TabRow(c);addView(row,new FrameLayout.LayoutParams(-1,-2));
   String[] names={"Медиа","Клип","Звук","Текст","Экспорт","Субтитры","Автоудар"};
   Icon[] signs={Icon.MEDIA,Icon.CLIP,Icon.SOUND,Icon.TEXT,Icon.EXPORT,Icon.CAPTIONS,Icon.PUNCH};
   for(int i=0;i<names.length;i++){
    final int t=i;Button b=button(c,names[i],false,t==5?captions:t==6?punch:()->select.accept(t));buttons[i]=b;
    styleTab(b,false);icon(b,signs[i],true);
    row.addView(b,new LinearLayout.LayoutParams(-1,-2));
   }
  }
  private static void styleTab(Button b,boolean selected){
   flat(b,false);b.setTextColor(selected?TEAL:INK);
   b.setTextSize(12);b.setSingleLine(true);b.setEllipsize(android.text.TextUtils.TruncateAt.END);
   b.setMinimumWidth(0);b.setMinWidth(0);
   b.setPadding(dp(b.getContext(),2),dp(b.getContext(),5),dp(b.getContext(),2),dp(b.getContext(),5));
  }
  void mark(int index){
   for(int n=0;n<buttons.length;n++){
    Button b=buttons[n];boolean active=n==index;b.setSelected(active);styleTab(b,active);
   }
  }
 }
 /** Keep actual Buttons as direct children for stable focus and accessibility order. */
 private static final class TabRow extends LinearLayout {
  private final int gap;
  private boolean wrapped;
  private int topHeight,bottomHeight;
  TabRow(Context c){
   super(c);gap=dp(c,4);setPadding(dp(c,5),dp(c,4),dp(c,5),dp(c,5));
   setBaselineAligned(false);
  }
  private int left(int inner,int count,int slot){
   return (inner-gap*(count-1))*slot/count+gap*slot;
  }
  private int slotWidth(int inner,int count,int slot){
   int budget=inner-gap*(count-1);
   return Math.max(0,budget*(slot+1)/count-budget*slot/count);
  }
  @Override protected void onMeasure(int widthSpec,int heightSpec){
   int width=MeasureSpec.getMode(widthSpec)==MeasureSpec.UNSPECIFIED?getResources().getDisplayMetrics().widthPixels:MeasureSpec.getSize(widthSpec);
   int inner=Math.max(0,width-getPaddingLeft()-getPaddingRight());
   int countAll=getChildCount();
   int smallest=(inner-gap*(countAll-1))/countAll;wrapped=smallest<dp(getContext(),48);
   for(int i=0;i<getChildCount()&&!wrapped;i++){
    Button tab=(Button)getChildAt(i);
    float required=android.text.Layout.getDesiredWidth(tab.getText(),tab.getPaint())+tab.getPaddingLeft()+tab.getPaddingRight();
    wrapped=required>smallest;
   }
   topHeight=bottomHeight=0;
   for(int i=0;i<getChildCount();i++){
    boolean second=wrapped&&i>=3;int count=wrapped?(second?getChildCount()-3:3):getChildCount(),slot=second?i-3:i;
    View tab=getChildAt(i);
    tab.measure(MeasureSpec.makeMeasureSpec(slotWidth(inner,count,slot),MeasureSpec.EXACTLY),
     MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
    if(second)bottomHeight=Math.max(bottomHeight,tab.getMeasuredHeight());else topHeight=Math.max(topHeight,tab.getMeasuredHeight());
   }
   for(int i=0;i<getChildCount();i++){
    View tab=getChildAt(i);int height=wrapped&&i>=3?bottomHeight:topHeight;
    if(tab.getMeasuredHeight()!=height)
     tab.measure(MeasureSpec.makeMeasureSpec(tab.getMeasuredWidth(),MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(height,MeasureSpec.EXACTLY));
   }
   setMeasuredDimension(resolveSize(width,widthSpec),
    resolveSize(getPaddingTop()+topHeight+(wrapped?gap+bottomHeight:0)+getPaddingBottom(),heightSpec));
  }
  @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
   int inner=Math.max(0,r-l-getPaddingLeft()-getPaddingRight());
   boolean rtl=getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;
   for(int i=0;i<getChildCount();i++){
    boolean second=wrapped&&i>=3;int count=wrapped?(second?getChildCount()-3:3):getChildCount(),slot=second?i-3:i;
    View tab=getChildAt(i);int tabWidth=tab.getMeasuredWidth();
    int x=left(inner,count,slot);
    if(rtl)x=inner-x-tabWidth;
    x+=getPaddingLeft();int y=getPaddingTop()+(second?topHeight+gap:0);
    tab.layout(x,y,x+tabWidth,y+tab.getMeasuredHeight());
   }
  }
 }
 private static final class Vector extends Drawable {
  final Icon kind;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  Vector(Icon kind){this.kind=kind;p.setColor(kind==Icon.DELETE?0xffffa7a9:INK);p.setStrokeWidth(1.7f);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeCap(Paint.Cap.ROUND);p.setStyle(Paint.Style.STROKE);}
  void path(Canvas c,float... xy){Path a=new Path();a.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)a.lineTo(xy[i],xy[i+1]);c.drawPath(a,p);}
  @Override public void draw(Canvas c){Rect r=getBounds();c.save();c.translate(r.left,r.top);c.scale(r.width()/24f,r.height()/24f);
   switch(kind){
    case SPLIT->{path(c,10,5,6,5,6,19,10,19);path(c,14,5,18,5,18,19,14,19);path(c,12,8,12,16);}
    case PUNCH->{path(c,2,12,6,12,9,5,12,19,15,8,18,12,22,12);}
    case CAPTIONS->{c.drawRect(3,5,21,19,p);path(c,6,11,11,11);path(c,14,11,18,11);path(c,6,15,9,15);path(c,12,15,18,15);}
    case COLOR->{c.drawCircle(9,10,5,p);c.drawCircle(15,10,5,p);c.drawCircle(12,15,5,p);}
    case ROTATE->{c.drawArc(4,4,20,20,-90,270,false,p);path(c,4,5,4,12,10,12);}
    case REVERSE->{path(c,19,6,9,12,19,18,19,6);path(c,5,6,5,18);}
    case MUTE->{path(c,3,9,7,9,12,5,12,19,7,15,3,15,3,9);path(c,16,9,21,15);path(c,21,9,16,15);}
    case VOLUME->{path(c,4,9,8,9,13,5,13,19,8,15,4,15,4,9);c.drawArc(11,7,21,17,-62,124,false,p);}
    case MOTION->{c.drawRect(3,5,21,19,p);path(c,10,9,15,12,10,15,10,9);}
    case EFFECT->{path(c,12,3,14,9,21,9,16,13,18,20,12,16,6,20,8,13,3,9,10,9,12,3);}
    case COPY->{c.drawRect(4,8,16,20,p);path(c,8,4,20,4,20,16);}
    case CROP->{path(c,7,3,7,17,21,17);path(c,3,7,17,7,17,21);}
    case MASK->{c.drawRect(3,3,21,21,p);c.drawCircle(12,12,5,p);}
    case DELETE->{path(c,6,8,7,21,17,21,18,8);path(c,4,6,20,6);path(c,9,6,9,3,15,3,15,6);}
    case UNLINK->{path(c,4,7,3,10,7,14,10,13);path(c,14,11,17,10,21,14,20,17);path(c,14,4,10,8);path(c,14,16,10,20);}
    case KEY->{path(c,12,4,20,12,12,20,4,12,12,4);}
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
