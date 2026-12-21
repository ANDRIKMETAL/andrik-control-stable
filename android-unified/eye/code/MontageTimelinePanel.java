package com.andrikmetal.eyelocal;

import android.widget.*;

/** One visible ruler; thumbnail management is a separate media-panel tool. */
final class MontageTimelinePanel extends LinearLayout {
 final TextView summary;
 final HorizontalScrollView scroll;
 final LinearLayout strip;
 private final LinearLayout empty,editor;
 private final Button emptyAdd,emptyImport,joins;
 MontageTimelinePanel(Home home,Runnable addVideo,Runnable importMp4,Runnable editJoins){
  super(home);setOrientation(VERTICAL);
  MontageUi.label(this,"Таймлайн",19,MontageUi.INK).setAccessibilityHeading(true);
  summary=MontageUi.label(this,"",14,MontageUi.TEAL);
  summary.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
  empty=MontageUi.column(home);addView(empty);
  MontageUi.label(empty,"Добавь видео, чтобы начать. Под ним появятся звук, титры и эффекты.",14,MontageUi.SUB);
  emptyAdd=MontageUi.add(empty,"Добавить видео",true,addVideo);
  emptyImport=MontageUi.add(empty,"Импорт MP4 · Диск и файлы",false,importMp4);
  editor=MontageUi.column(home);addView(editor);
  joins=MontageUi.add(editor,"Настроить переходы",false,editJoins);
  scroll=new HorizontalScrollView(home);scroll.setHorizontalScrollBarEnabled(true);
  strip=new LinearLayout(home);scroll.addView(strip);
 }
 void attachLane(AudioCutLane lane){editor.addView(lane,0,new LayoutParams(-1,-2));}
 void state(int count,boolean busy){
  boolean present=count>0;
  summary.setVisibility(present?VISIBLE:GONE);editor.setVisibility(present?VISIBLE:GONE);
  empty.setVisibility(present?GONE:VISIBLE);emptyAdd.setEnabled(!busy);emptyImport.setEnabled(!busy);
  joins.setVisibility(count>1?VISIBLE:GONE);joins.setEnabled(!busy);
 }
}
