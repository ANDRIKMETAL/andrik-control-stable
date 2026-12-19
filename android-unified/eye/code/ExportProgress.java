package com.andrikmetal.eyelocal;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** Display only real Media3 progress, with indeterminate animation when unknown. */
final class ExportProgress extends LinearLayout {
 private final ProgressBar bar;
 private final TextView label;
 private String stage="";
 private int shown=-1;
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
  if(isShown()&&stage.equals(next)&&shown<0)return;
  stage=next;shown=-1;
  bar.setIndeterminate(true);
  bar.setContentDescription(next+" · в процессе");
  label.setText(next);
  setVisibility(View.VISIBLE);
 }
 void value(int percent){
  if(getVisibility()!=View.VISIBLE||percent<0||percent>100)return;
  if(percent==shown)return;
  if(bar.isIndeterminate()){
   bar.setIndeterminate(false);bar.setProgress(0);
  }
  shown=percent;
  bar.setProgress(percent,true);
  label.setText(stage+" · "+percent+" %");
  bar.setContentDescription(stage+" · "+percent+" процентов");
 }
 void clear(){
  stage="";shown=-1;
  bar.setIndeterminate(false);bar.setProgress(0);
  setVisibility(View.GONE);
 }
}
