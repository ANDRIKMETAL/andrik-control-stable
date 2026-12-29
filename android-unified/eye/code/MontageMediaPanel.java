package com.andrikmetal.eyelocal;

import android.widget.*;

final class MontageMediaPanel extends LinearLayout {
 final Button projects,add;
 private LinearLayout shelf;
 private final LinearLayout otherSources;
 private Button cloud;
 private final LinearLayout selected;
 private final Button earlier,later,duplicate,remove;
 MontageMediaPanel(Home home,Runnable showProjects,Runnable importVideo,Runnable moveEarlier,Runnable moveLater,Runnable copy,Runnable drop){
  super(home);setOrientation(VERTICAL);
  MontageUi.label(this,"1. Добавьте видео",17,MontageUi.INK).setAccessibilityHeading(true);
  add=MontageUi.add(this,"Добавить видео",true,importVideo);
  projects=MontageUi.add(this,"Мои проекты",false,showProjects);
  otherSources=MontageUi.disclosure(this,"Другие способы импорта",false);
  selected=MontageUi.column(home);addView(selected);
  earlier=MontageUi.button(home,"Раньше",false,moveEarlier);later=MontageUi.button(home,"Позже",false,moveLater);
  MontageUi.pair(selected,earlier,later);
  duplicate=MontageUi.add(selected,"Дублировать фрагмент",false,copy);
  remove=MontageUi.add(selected,"Убрать только из проекта",false,drop);
 }
 void attachMedia(HorizontalScrollView thumbnails,Runnable importMp4){
  Home home=(Home)getContext();
  cloud=MontageUi.add(otherSources,"Импорт MP4 · Диск и файлы",false,importMp4);
  shelf=MontageUi.column(home);addView(shelf,indexOfChild(selected));
  LinearLayout details=MontageUi.disclosure(shelf,"Миниатюры и порядок клипов",false);
  MontageUi.label(details,"Удержи миниатюру и перетащи к соседнему клипу.",14,MontageUi.SUB);
  details.addView(thumbnails,new LayoutParams(-1,-2));
 }
 LinearLayout extraSources(){return otherSources;}
 void selection(int current,int count,boolean busy){
  if(cloud!=null)cloud.setEnabled(!busy&&count<12);
  if(shelf!=null)shelf.setVisibility(count>0?VISIBLE:GONE);
  selected.setVisibility(current<0?GONE:VISIBLE);
  earlier.setEnabled(!busy&&current>0);later.setEnabled(!busy&&current>=0&&current+1<count);
  duplicate.setEnabled(!busy&&count<12);remove.setEnabled(!busy);
 }
}
