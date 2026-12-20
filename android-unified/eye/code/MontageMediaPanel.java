package com.andrikmetal.eyelocal;

import android.widget.*;

final class MontageMediaPanel extends LinearLayout {
 final Button projects,add;
 private final LinearLayout selected;
 private final Button earlier,later,duplicate,remove;
 MontageMediaPanel(Home home,Runnable showProjects,Runnable importVideo,Runnable moveEarlier,Runnable moveLater,Runnable copy,Runnable drop){
  super(home);setOrientation(VERTICAL);
  MontageUi.label(this,"Медиа",17,MontageUi.INK).setAccessibilityHeading(true);
  projects=MontageUi.add(this,"Мои проекты",false,showProjects);
  add=MontageUi.add(this,"Добавить видео",true,importVideo);
  MontageUi.label(this,"Карточки с номером, длительностью и миниатюрой находятся на таймлайне выше. Удерживай карточку и перетащи к другому клипу.",14,MontageUi.SUB);
  selected=MontageUi.column(home);addView(selected);
  earlier=MontageUi.button(home,"Раньше",false,moveEarlier);later=MontageUi.button(home,"Позже",false,moveLater);
  MontageUi.pair(selected,earlier,later);
  duplicate=MontageUi.add(selected,"Дублировать фрагмент",false,copy);
  remove=MontageUi.add(selected,"Убрать только из проекта",false,drop);
 }
 void selection(int current,int count,boolean busy){
  selected.setVisibility(current<0?GONE:VISIBLE);
  earlier.setEnabled(!busy&&current>0);later.setEnabled(!busy&&current>=0&&current+1<count);
  duplicate.setEnabled(!busy&&count<12);remove.setEnabled(!busy);
 }
}
