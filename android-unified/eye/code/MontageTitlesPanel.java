package com.andrikmetal.eyelocal;

import android.widget.*;
import java.util.List;
import java.util.function.Consumer;

final class MontageTitlesPanel extends LinearLayout {
 private final LinearLayout rows;
 private final Button add,draft,sync;
 private List<TitleTrackPolicy.Cue> shown;
 private long shownLength=-1;
 private final Consumer<TitleTrackPolicy.Cue> edit;
 MontageTitlesPanel(Home home,Consumer<TitleTrackPolicy.Cue> edit,Runnable textDraft,Runnable syncTitles){
  super(home);this.edit=edit;setOrientation(VERTICAL);
  MontageUi.label(this,"Текст",17,MontageUi.INK).setAccessibilityHeading(true);
  MontageUi.label(this,"Титры привязаны к времени проекта. Они не накладываются друг на друга.",14,MontageUi.SUB);
  add=MontageUi.add(this,"Добавить титр",true,()->edit.accept(null));
  draft=MontageUi.add(this,"Из строк песни или сценария",false,textDraft);
  sync=MontageUi.add(this,"Синхронизировать титры по музыке",false,syncTitles);
  rows=MontageUi.column(home);addView(rows);
 }
 void show(List<TitleTrackPolicy.Cue> entries,long length,boolean blocked,boolean music){
  boolean free=TitleTrackPolicy.suggestion(entries,length,MontagePolicy.MIN_MS)>=0;
  add.setEnabled(!blocked&&entries.size()<TitleTrackPolicy.CAP&&length<=MontagePolicy.MAX_MS&&free);
  draft.setVisibility(entries.isEmpty()&&length>=MontagePolicy.MIN_MS&&length<=MontagePolicy.MAX_MS?VISIBLE:GONE);
  draft.setEnabled(!blocked);
  sync.setVisibility(music&&!entries.isEmpty()&&length>=MontagePolicy.MIN_MS?VISIBLE:GONE);sync.setEnabled(!blocked);
  rows.setEnabled(!blocked);
  if(entries.equals(shown)&&length==shownLength)return;
  shown=List.copyOf(entries);shownLength=length;rows.removeAllViews();
  if(entries.isEmpty())MontageUi.label(rows,length<MontagePolicy.MIN_MS?"Добавь клип, чтобы поставить титр.":"Титров ещё нет.",14,MontageUi.SUB);
  for(var title:entries){
   String first=title.text().split("\n",2)[0];
   MontageUi.add(rows,MontagePolicy.clock(title.from())+" – "+MontagePolicy.clock(title.to())+
    " · "+TitleTrackPolicy.positions()[title.position()]+(title.to()>length?" · вне видео":"")+(title.motion()==0?"":" · "+TitleMotion.styles()[title.motion()])+"\n"+first,false,()->edit.accept(title));
  }
 }
}
