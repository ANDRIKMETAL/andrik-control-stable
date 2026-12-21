package com.andrikmetal.eyelocal;

import android.graphics.Bitmap;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

final class MontageHeader extends LinearLayout {
 final TextView name,status,clock,hint,projectStatus,projectClock;
 final LinearLayout player;
 final FrameLayout projectFrame;
 final Button source,project,undo,redo,key;
 private final LinearLayout previewPanel,videoPanel;
 private final ImageView poster;
 private boolean hasProject,sourceOpened;
 MontageHeader(Home home,Runnable openSource,Runnable openProject,Runnable undoAction,Runnable redoAction,Runnable export){
  super(home);setOrientation(VERTICAL);setBackgroundColor(MontageUi.PAGE);setPadding(MontageUi.dp(home,8),MontageUi.dp(home,4),MontageUi.dp(home,8),0);
  int pad=MontageUi.dp(home,8),touch=MontageUi.dp(home,48);
  LinearLayout identity=new LinearLayout(home);identity.setGravity(Gravity.CENTER_VERTICAL);
  Button back=compact(home,"",false,home::backInside);
  back.setContentDescription("Назад");back.setTooltipText("Назад");
  MontageUi.icon(back,MontageUi.Icon.BACK,true);back.setCompoundDrawablePadding(0);back.setPadding(0,0,0,0);
  LayoutParams backSize=new LayoutParams(touch,touch);backSize.setMarginEnd(pad);identity.addView(back,backSize);
  LinearLayout info=MontageUi.column(home);identity.addView(info,new LayoutParams(0,-2,1));
  name=MontageUi.label(info,"Монтажный стол",16,MontageUi.INK);
  name.setAccessibilityHeading(true);name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);name.setPadding(0,0,0,0);
  status=MontageUi.label(info,"Открываю проект",11,MontageUi.TEAL);status.setPadding(0,0,0,0);
  Button save=compact(home,"Экспорт",true,export);
  LayoutParams saveSize=new LayoutParams(-2,touch);saveSize.setMarginStart(pad);identity.addView(save,saveSize);
  addView(identity,new LayoutParams(-1,-2));

  videoPanel=MontageUi.column(home);addView(videoPanel,new LayoutParams(-1,-2));
  projectFrame=new FrameLayout(home);projectFrame.setBackgroundColor(0xff080c13);
  int height=Math.min(196,Math.max(86,home.getResources().getConfiguration().screenHeightDp/4));
  LayoutParams frameSize=new LayoutParams(-1,MontageUi.dp(home,height));frameSize.topMargin=pad;
  videoPanel.addView(projectFrame,frameSize);
  poster=new ImageView(home);poster.setScaleType(ImageView.ScaleType.FIT_CENTER);
  poster.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  showPoster(null);
  LinearLayout transport=new LinearLayout(home);transport.setGravity(Gravity.CENTER_VERTICAL);
  videoPanel.addView(transport,new LayoutParams(-1,touch));
  LinearLayout readout=MontageUi.column(home);transport.addView(readout,new LayoutParams(0,-2,1));
  projectClock=new TextView(home);projectClock.setTextSize(13);projectClock.setTextColor(MontageUi.INK);
  projectClock.setTypeface(android.graphics.Typeface.MONOSPACE);projectClock.setSingleLine(true);
  readout.addView(projectClock);
  projectStatus=new TextView(home);projectStatus.setText("Предпросмотр монтажа");projectStatus.setTextColor(MontageUi.SUB);
  projectStatus.setTextSize(11);projectStatus.setMaxLines(2);projectStatus.setEllipsize(TextUtils.TruncateAt.END);
  projectStatus.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
  readout.addView(projectStatus);
  project=compact(home,"▶",true,openProject);project.setContentDescription("Воспроизвести монтаж");
  transport.addView(project,new LayoutParams(touch,touch));
  key=compact(home,"◇+",false,()->{});key.setVisibility(GONE);
  transport.addView(key,new LayoutParams(touch,touch));
  undo=compact(home,"",false,undoAction);redo=compact(home,"",false,redoAction);
  for(Button b:new Button[]{undo,redo}){
   boolean first=b==undo;String title=first?"Отменить":"Повторить";b.setContentDescription(title);b.setTooltipText(title);
   MontageUi.icon(b,first?MontageUi.Icon.UNDO:MontageUi.Icon.REDO,true);b.setCompoundDrawablePadding(0);
   LayoutParams lp=new LayoutParams(touch,touch);lp.setMarginStart(MontageUi.dp(home,4));transport.addView(b,lp);
  }
  hint=MontageUi.label(this,"Добавь клип, чтобы открыть предпросмотр",13,MontageUi.SUB);
  source=compact(home,"Открыть исходник",false,openSource);source.setVisibility(GONE);
  source.setContentDescription("Просмотреть выбранный исходник отдельно");
  previewPanel=MontageUi.column(home);previewPanel.setPadding(pad,pad,pad,pad);
  previewPanel.setBackground(MontageUi.bg(home,0xff121e2c));previewPanel.setVisibility(GONE);
  addView(previewPanel,new LayoutParams(-1,-2));
  player=MontageUi.column(home);previewPanel.addView(player,new LayoutParams(-1,-2));
  clock=MontageUi.label(previewPanel,"",13,MontageUi.TEAL);clock.setVisibility(GONE);
 }
 private Button compact(Home home,String text,boolean primary,Runnable work){
  Button b=MontageUi.button(home,text,primary,work);b.setMinWidth(0);b.setMinimumWidth(0);
  b.setPadding(MontageUi.dp(home,6),0,MontageUi.dp(home,6),0);b.setTextSize(13);return b;
 }
 void showPoster(Bitmap bitmap){
  if(poster.getParent()!=projectFrame){projectFrame.removeAllViews();projectFrame.addView(poster,new FrameLayout.LayoutParams(-1,-1));}
  poster.setImageBitmap(bitmap);
 }
 void projectPresent(boolean present){hasProject=present;}
 void historyChanged(){visibility();}
 private void visibility(){
  videoPanel.setVisibility(sourceOpened||!hasProject&&!undo.isEnabled()&&!redo.isEnabled()?GONE:VISIBLE);
  projectFrame.setVisibility(project.isEnabled()&&hasProject?VISIBLE:GONE);
 }
 void sourceReady(boolean available,boolean opened){
  sourceOpened=opened;boolean show=available&&!opened;
  source.setVisibility(show?View.VISIBLE:View.GONE);source.setEnabled(show);
  previewPanel.setVisibility(opened?View.VISIBLE:View.GONE);
  visibility();
  hint.setVisibility(!available&&!opened?View.VISIBLE:View.GONE);
 }
 void position(long at,long total){
  String t=MontagePolicy.clock(at)+" / "+MontagePolicy.clock(total);
  if(!t.contentEquals(projectClock.getText()))projectClock.setText(t);
 }
 void saved(boolean dirty,boolean accessible){
  status.setText(!accessible?"Сохранение недоступно":dirty?"Есть изменения":"Сохранено");
 }
}
