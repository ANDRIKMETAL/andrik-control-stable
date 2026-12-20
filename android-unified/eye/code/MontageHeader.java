package com.andrikmetal.eyelocal;

import android.widget.*;
import android.view.View;

final class MontageHeader extends LinearLayout {
 final TextView name,status,clock,hint;
 final LinearLayout player;
 final Button source,project,undo,redo;
 MontageHeader(Home home,Runnable openSource,Runnable openProject,Runnable undoAction,Runnable redoAction){
  super(home);setOrientation(VERTICAL);
  Button back=MontageUi.add(this,"Назад",false,home::backInside);MontageUi.icon(back,MontageUi.Icon.BACK,false);
  name=MontageUi.label(this,"Монтажный стол",21,MontageUi.INK);name.setAccessibilityHeading(true);
  status=MontageUi.label(this,"Открываю проект",14,MontageUi.TEAL);
  FrameLayout frame=new FrameLayout(home);frame.setBackground(MontageUi.bg(home,0xff18181c));addView(frame,new LayoutParams(-1,-2));
  LinearLayout column=MontageUi.column(home);int p=MontageUi.dp(home,10);column.setPadding(p,p,p,p);frame.addView(column);
  hint=MontageUi.label(column,"Выбери клип, чтобы открыть предпросмотр",14,MontageUi.SUB);
  source=MontageUi.add(column,"Открыть клип",false,openSource);
  player=MontageUi.column(home);column.addView(player);
  clock=MontageUi.label(column,"",14,MontageUi.TEAL);clock.setVisibility(GONE);
  project=MontageUi.add(this,"Предпросмотр проекта",true,openProject);
  undo=MontageUi.button(home,"Отменить",false,undoAction);MontageUi.icon(undo,MontageUi.Icon.UNDO,false);
  redo=MontageUi.button(home,"Повторить",false,redoAction);MontageUi.icon(redo,MontageUi.Icon.REDO,false);
  MontageUi.pair(this,undo,redo);
 }
 void sourceReady(boolean available,boolean opened){
  source.setVisibility(opened?View.GONE:View.VISIBLE);
  hint.setVisibility(opened?View.GONE:View.VISIBLE);
  source.setEnabled(available);source.setAlpha(available?1f:.55f);
  hint.setText(available?"Исходник выбран. Готовую склейку открывай через «Предпросмотр проекта».":"Выбери доступный клип на шкале.");
 }
 void saved(boolean dirty,boolean accessible){
  status.setText(!accessible?"Сохранение недоступно":dirty?"Есть изменения":"Сохранено");
 }
}
