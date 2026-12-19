package com.andrikmetal.eyelocal;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.View;
import android.os.SystemClock;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** Display only real Media3 progress, with indeterminate animation when unknown. */
final class ExportProgress extends LinearLayout {
 private final ProgressBar bar;
 private final TextView label;
 private String stage="";
 private int shown=-1;
 private long started=-1L, phaseStart, estimated=-1L, estimateAt;
 private final Runnable ticker=new Runnable(){public void run(){
  if(started<0||!isAttachedToWindow())return;
  updateLabel();postDelayed(this,1000L);
 }};
 ExportProgress(Context c){
  super(c);
  setOrientation(VERTICAL);
  int pad=Home.px(c,12);
  setPadding(pad,Home.px(c,8),pad,Home.px(c,9));
  setBackground(Home.bg(c,0xff0c2731));
  label=new TextView(c);
  label.setTextColor(0xffc7eee8);label.setTextSize(13);
  label.setPadding(0,0,0,Home.px(c,4));
  addView(label,new LayoutParams(-1,-2));
  bar=new ProgressBar(c,null,android.R.attr.progressBarStyleHorizontal);
  bar.setMax(100);
  bar.setProgressTintList(ColorStateList.valueOf(0xff70ecdd));
  bar.setProgressBackgroundTintList(ColorStateList.valueOf(0xff27525e));
  bar.setIndeterminateTintList(ColorStateList.valueOf(0xff70ecdd));
  bar.setContentDescription("Ход экспорта");
  addView(bar,new LayoutParams(-1,Home.px(c,9)));
  setVisibility(View.GONE);
 }
 void phase(String next){
  if(started>=0&&stage.equals(next))return;
  phaseStart=SystemClock.elapsedRealtime();
  if(started<0)started=phaseStart;
  stage=next;shown=-1;estimated=-1L;
  bar.setIndeterminate(true);
  bar.setContentDescription(next+" · в процессе");
  setVisibility(View.VISIBLE);
  removeCallbacks(ticker);ticker.run();
 }
 void value(int percent){
  if(getVisibility()!=View.VISIBLE||percent<0||percent>100)return;
  if(percent<=shown)return;
  if(bar.isIndeterminate()){
   bar.setIndeterminate(false);bar.setProgress(0);
  }
  shown=percent;
  bar.setProgress(percent,true);
  estimateAt=SystemClock.elapsedRealtime();
  estimated=ExportClock.estimate(estimateAt-phaseStart,percent);
  updateLabel();
  bar.setContentDescription(stage+" · "+percent+" процентов");
 }
 private void updateLabel(){
  if(started<0)return;
  String pct=shown<0?stage:stage+" · "+shown+" %";
  long now=SystemClock.elapsedRealtime(),age=Math.max(0,now-estimateAt);
  boolean fresh=estimated>=age&&age<=10000;
  label.setText(pct+"\nПрошло "+ExportClock.time(now-started)
   +(fresh?" · этап: ещё ≈ "+ExportClock.time(estimated-age):""));
 }
 @Override protected void onDetachedFromWindow(){removeCallbacks(ticker);super.onDetachedFromWindow();}
 void clear(){
  removeCallbacks(ticker);started=-1L;estimated=-1L;stage="";shown=-1;
  bar.setIndeterminate(false);bar.setProgress(0);
  setVisibility(View.GONE);
 }
}
