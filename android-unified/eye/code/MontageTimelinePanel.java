package com.andrikmetal.eyelocal;

import android.widget.*;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;

/** One visible ruler; thumbnail management is a separate media-panel tool. */
final class MontageTimelinePanel extends LinearLayout {
 final TextView summary;
 final HorizontalScrollView scroll;
 final LinearLayout strip;
 final Button removeVideo;
 private final LinearLayout empty,editor;
 private final Button emptyAdd,emptyImport,joins,clipTools,addToTimeline;
 private final SpectrumMeter meter;
 MontageTimelinePanel(Home home,Runnable addVideo,Runnable importMp4,Runnable editJoins,Runnable openClipTools,Runnable removeClip){
  super(home);setOrientation(VERTICAL);
  var info=new LinearLayout(home);info.setGravity(Gravity.CENTER_VERTICAL);addView(info,new LayoutParams(-1,-2));
  info.setPadding(0,0,0,MontageUi.dp(home,3));
  TextView title=new TextView(home);title.setText("Таймлайн");title.setTextColor(MontageUi.INK);
  title.setTextSize(13);title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);title.setAccessibilityHeading(true);
  info.addView(title,new LayoutParams(-2,-2));
  summary=new TextView(home);summary.setTextColor(MontageUi.SUB);summary.setTextSize(11);
  summary.setMaxLines(2);summary.setEllipsize(android.text.TextUtils.TruncateAt.END);
  summary.setPadding(MontageUi.dp(home,7),0,MontageUi.dp(home,5),0);
  info.addView(summary,new LayoutParams(0,-2,1));
  meter=new SpectrumMeter(home);meter.setVisibility(GONE);
  info.addView(meter,new LayoutParams(MontageUi.dp(home,66),MontageUi.dp(home,37)));
  summary.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
  removeVideo=MontageUi.button(home,"Удалить",false,removeClip);MontageUi.flat(removeVideo,false);
  removeVideo.setMinWidth(0);removeVideo.setMinimumWidth(0);removeVideo.setPadding(0,0,0,0);
  removeVideo.setMaxLines(1);removeVideo.setTextColor(0xffffa7a9);
  removeVideo.setAutoSizeTextTypeUniformWithConfiguration(8,11,1,android.util.TypedValue.COMPLEX_UNIT_SP);
  MontageUi.icon(removeVideo,MontageUi.Icon.DELETE,true);removeVideo.setCompoundDrawablePadding(MontageUi.dp(home,2));
  removeVideo.setTooltipText("Удалить выбранный клип из монтажа");
  info.addView(removeVideo,new LayoutParams(MontageUi.dp(home,56),MontageUi.dp(home,48)));
  addToTimeline=MontageUi.button(home,"+",false,addVideo);MontageUi.flat(addToTimeline,false);
  addToTimeline.setMinWidth(0);addToTimeline.setMinimumWidth(0);
  addToTimeline.setPadding(0,0,0,0);addToTimeline.setTextSize(20);
  addToTimeline.setContentDescription("Добавить клип на таймлайн");addToTimeline.setTooltipText("Добавить клип");
  info.addView(addToTimeline,new LayoutParams(MontageUi.dp(home,48),MontageUi.dp(home,48)));
  empty=MontageUi.column(home);addView(empty);
  MontageUi.label(empty,"Добавь видео, чтобы начать. Под ним появятся звук, титры и эффекты.",14,MontageUi.SUB);
  emptyAdd=MontageUi.add(empty,"Добавить видео",true,addVideo);
  emptyImport=MontageUi.add(empty,"Импорт MP4 · Диск и файлы",false,importMp4);
  editor=MontageUi.column(home);addView(editor);
  clipTools=MontageUi.add(editor,"Инструменты клипа",false,openClipTools);
  joins=MontageUi.add(editor,"Настроить переходы",false,editJoins);
  scroll=new HorizontalScrollView(home);scroll.setHorizontalScrollBarEnabled(true);
  strip=new LinearLayout(home);scroll.addView(strip);
 }
 void attachLane(AudioCutLane lane){editor.addView(lane,0,new LayoutParams(-1,-2));}
 void spectrum(SpectrumPolicy.Spectrum value,int row){
  if(meter.bands==value&&meter.row==row)return;
  meter.bands=value;meter.row=row;
  meter.setVisibility(value==null?GONE:VISIBLE);meter.invalidate();
 }
 private static final class SpectrumMeter extends View {
  private SpectrumPolicy.Spectrum bands;
  private int row=-1;
  private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  SpectrumMeter(Home home){super(home);setContentDescription("Частотный спектр выбранной аудиодорожки в позиции указателя");}
  @Override protected void onDraw(Canvas c){
   if(bands==null)return;
   float d=getResources().getDisplayMetrics().density,w=getWidth(),h=getHeight(),cell=(w-8*d)/SpectrumPolicy.BANDS;
   p.setColor(0xff172c3c);c.drawRoundRect(0,0,w,h,4*d,4*d,p);
   p.setColor(MontageUi.SUB);p.setTextSize(9*d);c.drawText("Спектр",5*d,11*d,p);
   for(int i=0;i<SpectrumPolicy.BANDS;i++){
    float a=4*d+i*cell,level=bands.band(row,i)/255f;
    p.setColor(MontageUi.TEAL);
    c.drawRoundRect(a,h-4*d-(h-19*d)*level,a+cell-2*d,h-4*d,1*d,1*d,p);
   }
  }
 }
 void state(int count,int selected,boolean busy){
  boolean present=count>0;
  summary.setVisibility(present?VISIBLE:GONE);editor.setVisibility(present?VISIBLE:GONE);
  addToTimeline.setVisibility(present?VISIBLE:GONE);addToTimeline.setEnabled(!busy&&count<TimelinePolicy.MAX_CLIPS);
  removeVideo.setVisibility(present?VISIBLE:GONE);removeVideo.setEnabled(!busy&&selected>=0&&selected<count);
  removeVideo.setContentDescription("Удалить клип "+(selected+1)+" из монтажа");
  empty.setVisibility(present?GONE:VISIBLE);emptyAdd.setEnabled(!busy);emptyImport.setEnabled(!busy);
  clipTools.setEnabled(!busy);
  joins.setVisibility(count>1?VISIBLE:GONE);joins.setEnabled(!busy);
 }
}
