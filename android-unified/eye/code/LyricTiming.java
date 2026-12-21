package com.andrikmetal.eyelocal;

import android.net.Uri;
import android.widget.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;

/** Extra controls for the same project player used by normal preview. No second decoder/player. */
final class LyricTiming {
 private final Home home;
 private final Uri music;
 private final LyricTimingPolicy draft;
 private final long delay;
 private final List<Long> markers,beats;
 private final Consumer<List<TitleTrackPolicy.Cue>> commit;
 private final AtomicBoolean closed=new AtomicBoolean();
 private final TextView phrase,range,atCursor,message,waveStatus;
 private final MusicWaveView wave;
 private final Button earlier,later,start,end,backStep,forwardStep,save;
 final LinearLayout panel;
 private LongConsumer seek=ignored->{};
 private LongSupplier position=()->0L;
 private MusicWavePolicy.Envelope shape;
 private int index,active=-2;
 private long cursor=-1;
 private boolean ready;
 LyricTiming(Home home,Uri music,List<TitleTrackPolicy.Cue> styleSeeds,long total,long delay,
             List<Long> markers,List<Long> beats,MusicWavePolicy.Envelope existing,
             boolean keepTiming,Consumer<List<TitleTrackPolicy.Cue>> commit){
  this.home=home;this.music=music;this.draft=new LyricTimingPolicy(styleSeeds,total,keepTiming);
  this.delay=delay;this.markers=List.copyOf(markers);this.beats=List.copyOf(beats);this.commit=commit;this.shape=existing;
  panel=MontageUi.column(home);
  MontageUi.label(panel,"Разметка фраз по музыке",17,MontageUi.INK).setAccessibilityHeading(true);
  MontageUi.label(panel,"Включи проект выше. Отмечай начало и конец на слух или выбери точку на волне.",14,MontageUi.SUB);
  waveStatus=MontageUi.label(panel,"Построение волны первого прохода…",14,MontageUi.SUB);
  wave=new MusicWaveView(home,point->{if(ready)seek.accept(point);});
  panel.addView(wave,new LinearLayout.LayoutParams(-1,MontageUi.dp(home,52)));
  backStep=MontageUi.button(home,"−0,1 с",false,()->step(-100)); forwardStep=MontageUi.button(home,"+0,1 с",false,()->step(100));
  MontageUi.pair(panel,backStep,forwardStep);
  atCursor=MontageUi.label(panel,"В точке сейчас: —",14,MontageUi.TEAL);
  phrase=MontageUi.label(panel,"",17,MontageUi.INK);
  range=MontageUi.label(panel,"",14,MontageUi.SUB);
  earlier=MontageUi.button(home,"Предыдущая фраза",false,()->choose(-1));
  later=MontageUi.button(home,"Следующая фраза",false,()->choose(1));
  MontageUi.pair(panel,earlier,later);
  start=MontageUi.button(home,"Начало здесь",true,()->mark(false));
  end=MontageUi.button(home,"Конец здесь",true,()->mark(true));
  MontageUi.pair(panel,start,end);
  message=MontageUi.label(panel,"",14,0xffffbd89);message.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
  save=MontageUi.add(panel,"Сохранить фразы",true,()->{
   if(!ready||closed.get())return;
   try{commit.accept(draft.result());}
   catch(IllegalArgumentException ex){message.setText(ex.getMessage());}
  });
  setReady(false);renderRow();drawWave();
 }
 void bind(LongConsumer seekProject,LongSupplier playhead){seek=seekProject;position=playhead;}
 void setReady(boolean value){
  ready=value;
  for(Button b:new Button[]{start,end,backStep,forwardStep,save})b.setEnabled(value);
  later.setEnabled(value&&index+1<draft.count());earlier.setEnabled(value&&index>0);
 }
 void at(long projectMs){
  if(closed.get())return;
  if(cursor!=projectMs){cursor=projectMs;drawWave();}
  int now=draft.active(projectMs);
  if(now!=active){
   active=now;atCursor.setText(now<0?"В точке сейчас: —":"В точке сейчас: "+draft.text(now));
  }
 }
 void analyze(){
  if(shape!=null&&shape.end()>=draft.total()-delay){waveStatus.setText("Волна первого прохода");return;}
  if(shape!=null)waveStatus.setText("Дополняю волну первого прохода…");
  var app=home.getApplicationContext();
  new Thread(()->{
   android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
   MusicWavePolicy.Envelope data=null;
   try{
    ClipAudioQuality.Result r=ClipAudioQuality.accents(app,music,draft.total()-delay,closed::get);
    if(r!=null&&r.trackPresent())data=r.waveform();
   }catch(Exception|LinkageError ignored){}
   MusicWavePolicy.Envelope result=data;
   home.runOnUiThread(()->{
    if(closed.get()||home.isDestroyed()||home.isFinishing())return;
    if(result!=null&&(shape==null||result.end()>shape.end()))shape=result;
    waveStatus.setText(shape==null?"Не удалось построить волну. Можно пользоваться шкалой и звуком проекта.":
     "Волна первого прохода · до "+MontagePolicy.clock(shape.end()+delay)+". Повтор музыки слышен в плеере.");
    drawWave();
   });
  },"andrik-lyric-wave").start();
 }
 void close(){closed.set(true);}
 private void drawWave(){wave.show(shape,delay,draft.total(),markers,beats,cursor);}
 private void choose(int delta){
  if(!ready)return;
  index=Math.max(0,Math.min(draft.count()-1,index+delta));message.setText("");renderRow();
  if(draft.from(index)>=0)seek.accept(draft.from(index));
 }
 private void step(long by){if(ready)seek.accept(position.getAsLong()+by);}
 private void mark(boolean right){
  if(!ready)return;
  long now=position.getAsLong();
  if(right)draft.end(index,now);else draft.start(index,now);
  message.setText("");renderRow();at(now);
 }
 private void renderRow(){
  phrase.setText((index+1)+"/"+draft.count()+" · "+draft.text(index));
  range.setText(clock(draft.from(index))+" → "+clock(draft.to(index)));
  earlier.setEnabled(ready&&index>0);later.setEnabled(ready&&index+1<draft.count());
 }
 private static String clock(long ms){return ms<0?"—":MontagePolicy.seconds(ms)+" с";}
}
