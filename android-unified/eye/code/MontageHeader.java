package com.andrikmetal.eyelocal;

import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

final class MontageHeader extends LinearLayout {
 final TextView name,status,clock,hint;
 final LinearLayout player;
 final Button source,project,undo,redo;
 private final LinearLayout previewPanel;
 MontageHeader(Home home,Runnable openSource,Runnable openProject,Runnable undoAction,Runnable redoAction){
  super(home);setOrientation(VERTICAL);
  int pad=MontageUi.dp(home,8),touch=MontageUi.dp(home,48);
  LinearLayout identity=new LinearLayout(home);identity.setGravity(Gravity.CENTER_VERTICAL);
  Button back=MontageUi.button(home,"",false,home::backInside);
  back.setContentDescription("Назад");back.setTooltipText("Назад");
  MontageUi.icon(back,MontageUi.Icon.BACK,true);back.setCompoundDrawablePadding(0);back.setPadding(0,0,0,0);
  LayoutParams backSize=new LayoutParams(touch,touch);backSize.setMarginEnd(pad);identity.addView(back,backSize);
  LinearLayout projectInfo=MontageUi.column(home);identity.addView(projectInfo,new LayoutParams(0,-2,1));
  name=MontageUi.label(projectInfo,"Монтажный стол",19,MontageUi.INK);
  name.setAccessibilityHeading(true);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);name.setPadding(0,0,0,0);
  status=MontageUi.label(projectInfo,"Открываю проект",12,MontageUi.TEAL);
  status.setPadding(0,MontageUi.dp(home,2),0,0);
  addView(identity,new LayoutParams(-1,-2));

  project=MontageUi.add(this,"Предпросмотр проекта",true,openProject);
  hint=MontageUi.label(this,"Добавь клип, чтобы открыть предпросмотр",13,MontageUi.SUB);
  hint.setPadding(pad,0,pad,MontageUi.dp(home,4));
  source=MontageUi.add(this,"Открыть клип",false,openSource);
  source.setVisibility(GONE);

  previewPanel=MontageUi.column(home);previewPanel.setPadding(pad,pad,pad,pad);
  previewPanel.setBackground(MontageUi.bg(home,0xff18181c));previewPanel.setVisibility(GONE);
  addView(previewPanel,new LayoutParams(-1,-2));
  player=MontageUi.column(home);previewPanel.addView(player,new LayoutParams(-1,-2));
  clock=MontageUi.label(previewPanel,"",13,MontageUi.TEAL);clock.setVisibility(GONE);

  LinearLayout history=new LinearLayout(home);
  undo=MontageUi.button(home,"Отменить",false,undoAction);
  redo=MontageUi.button(home,"Повторить",false,redoAction);
  if(home.getResources().getConfiguration().fontScale<1.35f){
   MontageUi.icon(undo,MontageUi.Icon.UNDO,false);MontageUi.icon(redo,MontageUi.Icon.REDO,false);
  }
  LayoutParams first=new LayoutParams(0,-2,1);first.setMarginEnd(MontageUi.dp(home,5));
  history.addView(undo,first);history.addView(redo,new LayoutParams(0,-2,1));
  LayoutParams row=new LayoutParams(-1,-2);row.topMargin=MontageUi.dp(home,3);addView(history,row);
 }
 void sourceReady(boolean available,boolean opened){
  boolean show=available&&!opened;
  source.setVisibility(show?View.VISIBLE:View.GONE);source.setEnabled(show);
  previewPanel.setVisibility(opened?View.VISIBLE:View.GONE);
  hint.setVisibility(!available&&!opened?View.VISIBLE:View.GONE);
  project.setAlpha(project.isEnabled()?1f:.58f);
 }
 void saved(boolean dirty,boolean accessible){
  status.setText(!accessible?"Сохранение недоступно":dirty?"Есть изменения":"Сохранено");
 }
}
