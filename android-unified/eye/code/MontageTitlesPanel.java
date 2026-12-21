package com.andrikmetal.eyelocal;

import android.widget.*;
import java.util.List;
import java.util.function.Consumer;

final class MontageTitlesPanel extends LinearLayout {
 private final LinearLayout rows;
 private final Button add,draft,sync,auto,style;
 private int page;
 private List<TitleTrackPolicy.Cue> shown;
 private long shownLength=-1;
 private final Consumer<TitleTrackPolicy.Cue> edit;
 MontageTitlesPanel(Home home,Consumer<TitleTrackPolicy.Cue> edit,Runnable textDraft,Runnable syncTitles,Runnable autoTitles,Runnable styleAll){
  super(home);this.edit=edit;setOrientation(VERTICAL);
  MontageUi.label(this,"Текст",17,MontageUi.INK).setAccessibilityHeading(true);
  MontageUi.label(this,"Титры привязаны к времени проекта. Они не накладываются друг на друга.",14,MontageUi.SUB);
  auto=MontageUi.add(this,"Автосубтитры · русский / English",true,autoTitles);
  style=MontageUi.add(this,"Оформление всех субтитров",false,styleAll);
  add=MontageUi.add(this,"Добавить титр",true,()->edit.accept(null));
  draft=MontageUi.add(this,"Из строк песни или сценария",false,textDraft);
  sync=MontageUi.add(this,"Синхронизировать титры по музыке",false,syncTitles);
  rows=MontageUi.column(home);addView(rows);
 }
 void show(List<TitleTrackPolicy.Cue> entries,long length,boolean blocked,boolean music){
  auto.setEnabled(!blocked&&length>=MontagePolicy.MIN_MS&&length<=MontagePolicy.MAX_MS);
  style.setVisibility(entries.isEmpty()?GONE:VISIBLE);style.setEnabled(!blocked);
  boolean free=TitleTrackPolicy.suggestion(entries,length,MontagePolicy.MIN_MS)>=0;
  add.setEnabled(!blocked&&entries.size()<TitleTrackPolicy.CAP&&length<=MontagePolicy.MAX_MS&&free);
  draft.setVisibility(entries.isEmpty()&&length>=MontagePolicy.MIN_MS&&length<=MontagePolicy.MAX_MS?VISIBLE:GONE);
  draft.setEnabled(!blocked);
  sync.setVisibility(music&&!entries.isEmpty()&&entries.size()<=TitleTrackPolicy.LYRIC_CAP&&length>=MontagePolicy.MIN_MS?VISIBLE:GONE);sync.setEnabled(!blocked);
  rows.setEnabled(!blocked);
  if(entries.equals(shown)&&length==shownLength)return;
  boolean wasEmpty=shown==null||shown.isEmpty();
  shown=List.copyOf(entries);shownLength=length;if(wasEmpty)page=0;renderPage();
 }
 private void renderPage(){
  List<TitleTrackPolicy.Cue> entries=shown;long length=shownLength;rows.removeAllViews();
  int pages=Math.max(1,(entries.size()+11)/12);
  page=Math.min(page,pages-1);
  if(pages>1){
   MontageUi.label(rows,"Фразы · "+(page+1)+" / "+pages,14,MontageUi.SUB);
   if(page>0)MontageUi.add(rows,"‹ Предыдущие",false,()->{page--;renderPage();});
   if(page+1<pages)MontageUi.add(rows,"Следующие ›",false,()->{page++;renderPage();});
  }
  if(entries.isEmpty())MontageUi.label(rows,length<MontagePolicy.MIN_MS?"Добавь клип, чтобы поставить титр.":"Титров ещё нет.",14,MontageUi.SUB);
  for(var title:entries.subList(page*12,Math.min(entries.size(),(page+1)*12))){
   String first=title.text().split("\n",2)[0];
   MontageUi.add(rows,MontagePolicy.clock(title.from())+" – "+MontagePolicy.clock(title.to())+
    " · "+TitleTrackPolicy.positions()[title.position()]+(title.to()>length?" · вне видео":"")+(title.motion()==0?"":" · "+TitleMotion.styles()[title.motion()])+"\n"+first,false,()->edit.accept(title));
  }
 }
}
