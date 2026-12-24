package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.content.ContentUris;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.IOException;
import java.util.concurrent.CancellationException;

/** Foreground, user-approved orchestration over the studio's existing renderer. No screen clicks. */
final class EyeAgentPanel {
 private final Home ui;
 private final Handler main=new Handler(Looper.getMainLooper());
 private final TextView report;
 private final Button start,check,reset,open;
 private EyeAgentState job;
 private CancellationSignal cancel;
 private boolean working,rendering,closed,storageError;
 private int epoch;
 private static final String KEY="eye_agent_task_v1";
 EyeAgentPanel(Home ui,LinearLayout box){
  this.ui=ui;
  report=new TextView(ui);report.setTextSize(15);report.setTextColor(Home.SUBTLE);report.setTextIsSelectable(true);
  report.setPadding(Home.px(ui,12),Home.px(ui,12),Home.px(ui,12),Home.px(ui,12));report.setBackground(Home.bg(ui,Home.CARD));box.addView(report);
  box.addView(Home.button(ui,"EYE Agent · составить план",Home.MAIN_ACTION,()->propose(ui.command.getText().toString())));
  start=Home.button(ui,"Выполнить подтверждённый план",Home.MAIN_ACTION,this::start);box.addView(start);
  check=Home.button(ui,"Продолжить / проверить результат",Home.CARD,this::resume);box.addView(check);
  open=Home.button(ui,"Открыть проверенный Shorts",Home.CARD,this::open);box.addView(open);
  box.addView(Home.button(ui,"Пауза EYE Agent",0xff773149,this::pause));
  reset=Home.button(ui,"Новый план",Home.CARD,this::reset);box.addView(reset);
  if(LocalInference.INCLUDED)box.addView(Home.button(ui,"Разобрать с Qwen · необязательно",Home.CARD,this::qwen));
  try{
   String s=ui.memory().getString(KEY,"");
   if(!s.isEmpty()){
    job=EyeAgentState.restore(s);
    if(job.stage()==EyeAgentState.Stage.RUNNING||job.stage()==EyeAgentState.Stage.VERIFY){
     persist(job.stage(EyeAgentState.Stage.PAUSED,"Прервано. Проверь сохранённый результат перед повтором."));
    }
   }
  }catch(Exception e){storageError=true;}
  refresh();
 }
 private boolean alive(){return !closed&&!ui.isFinishing()&&!ui.isDestroyed();}
 private void persist(EyeAgentState next){
  if(!ui.memory().edit().putString(KEY,next.json()).commit()){
   storageError=true;throw new IllegalStateException("Не удалось сохранить состояние. Выполнение остановлено.");
  }
  job=next;refresh();
 }
 private void refresh(){
  if(!alive())return;
  String s=storageError?"Журнал недоступен. Запуск заблокирован до сброса.":job==null?"EYE AGENT · локально\nНапример: сделай шортс на 40 секунд, панорама 0,5×, проверь звук и сохрани.":job.plan().description()+"\n\n"+switch(job.stage()){
   case PLANNED->"1/4 · План составлен. Выбери папку исходников, затем продолжи.";
   case READY->"2/4 · Исходник проверен. Жду подтверждения запуска.";
   case RUNNING->"3/4 · Экспорт в процессе. Не закрывай приложение.";
   case PAUSED->"Пауза · сначала проверяется, был ли уже сохранён результат.";
   case VERIFY->"4/4 · Читаю готовый MP4 и проверяю звук.";
   case DONE->"✓ Выполнено и проверено.";
   case BLOCKED->"Задача остановлена без подтверждения результата.";
  }+(job.proof().isBlank()?"":"\n"+job.proof());
  report.setText(s);
  boolean idle=!working&&!rendering&&!ui.film.busy&&!storageError;
  start.setEnabled(idle&&job!=null&&job.stage()==EyeAgentState.Stage.READY);
  check.setEnabled(idle&&job!=null&&job.stage()!=EyeAgentState.Stage.DONE);
  open.setEnabled(idle&&job!=null&&job.stage()==EyeAgentState.Stage.DONE);
  reset.setEnabled(!working&&!rendering&&!ui.film.busy);
 }
 void show(){refresh();}
 private boolean available(){
  if(!alive()||storageError||working||rendering||ui.film.busy||ui.reading||ui.modelBusy()){
   ui.msg("Сначала заверши текущую задачу.");return false;
  }
  return ui.powerReady();
 }
 private String error(Exception e,String fallback){return e instanceof IOException&&e.getMessage()!=null?e.getMessage():fallback;}
 void propose(String raw){
  if(!available())return;
  if(job!=null&&job.stage()!=EyeAgentState.Stage.DONE){ui.msg("Есть сохранённая задача. Продолжи её или нажми «Новый план».");return;}
  try{
   var p=EyeAgentPlan.parse(raw);persist(EyeAgentState.create(p));ui.recordTask("EYE Agent: план создан");find();
  }catch(IllegalArgumentException e){ui.msg(e.getMessage());}catch(Exception e){ui.msg("Не удалось сохранить план.");}
 }
 private void qwen(){
  if(!available())return;
  if(job!=null&&job.stage()!=EyeAgentState.Stage.DONE){ui.msg("Сначала закончи предыдущую задачу.");return;}
  String raw=ui.command.getText().toString();
  if(!EyeAgentPlan.safeRequest(raw)){ui.msg("Команда не входит в безопасный набор студии.");return;}
  if(ui.localModel==null)ui.localModel=new LocalInference(ui);
  if(!ui.localModel.isReady()){ui.msg("Qwen не установлена. Обычный планировщик работает и без модели.");return;}
  int g=++epoch;
  ui.msg("Qwen предлагает план; выполнение только после подтверждения.");
  String prompt="Преобразуй запрос только в одну строку: сделай шортс на N секунд, панорама X×, проверь звук и сохрани. N 1–60; если панорама не нужна, опусти её; если запрос не про Shorts, ответь НЕТ. Не додумывай параметры. Запрос: "+raw;
  ui.localModel.ask(prompt,(ok,reply)->{
   if(!alive()||g!=epoch)return;
   if(!ok){ui.msg("Qwen не подготовила план.");return;}
   try{
    EyeAgentPlan.parse(reply);
    new AlertDialog.Builder(ui).setTitle("Предложение Qwen").setMessage(reply)
     .setPositiveButton("Принять план",(d,i)->{if(g==epoch){ui.command.setText(reply);propose(reply);}})
     .setNegativeButton("Отмена",null).show();
   }catch(Exception e){ui.msg("Предложение не прошло строгую проверку. Введи команду вручную.");}
  });
 }
 private void begin(){working=true;ui.reading=true;cancel=new CancellationSignal();refresh();}
 private void end(CancellationSignal t){if(cancel==t){cancel=null;working=false;ui.reading=false;}refresh();}
 private boolean valid(int g,CancellationSignal t){return alive()&&g==epoch&&!t.isCanceled();}
 private void find(){
  if(job==null||job.stage()!=EyeAgentState.Stage.PLANNED||!available())return;
  Uri folder=ui.clipFolder();
  if(folder==null){ui.msg("Выбери папку клипов, затем нажми «Продолжить».");ui.agentChooseFolder();return;}
  final EyeAgentState initial=job;int g=++epoch;begin();var token=cancel;
  new Thread(()->{
   try{
    var entry=LatestClip.find(ui.getContentResolver(),folder,token);var meta=new Film.Meta(ui,entry.uri());token.throwIfCanceled();
    long len=initial.plan().seconds()*1000L;
    if(meta.ms<len)throw new IOException("Последний клип короче "+initial.plan().seconds()+" секунд. Уменьши длительность.");
    if(initial.plan().requireAudio()&&!meta.audio)throw new IOException("У последнего клипа нет звуковой дорожки.");
    if(initial.plan().framing()==EyeAgentPlan.Framing.PANORAMA&&!ShortsFraming.canPan(meta.w,meta.h))throw new IOException("У исходника нет запаса ширины для панорамы.");
    var bound=initial.bound(entry.uri().toString(),entry.modified(),len,meta.audio);
    ui.runOnUiThread(()->{
     end(token);if(!valid(g,token))return;
     if(!folder.equals(ui.clipFolder())){ui.msg("Папка изменилась. Выбери исходник заново.");return;}
     try{persist(bound);ui.msg("Исходник: "+ui.safeDisplay(entry.name())+" · "+meta+"\nПроверь план и нажми «Выполнить подтверждённый план».");}
     catch(Exception e){ui.msg("Журнал недоступен, экспорт не запущен.");}
    });
   }catch(Exception e){ui.runOnUiThread(()->{end(token);if(valid(g,token))ui.msg(error(e,"Не удалось проверить исходник."));});}
  },"eye-agent-source").start();
 }
 private record Source(Film.Meta meta,String name){}
 private Source source(EyeAgentState s,CancellationSignal t)throws Exception{
  Uri folder=ui.clipFolder(),uri=Uri.parse(s.source());
  if(folder==null||!LocalMediaScan.isChild(folder,uri))throw new IOException("Исходная папка или доступ изменились.");
  try(Cursor c=ui.getContentResolver().query(uri,new String[]{DocumentsContract.Document.COLUMN_LAST_MODIFIED,DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null,t)){
   if(c==null||!c.moveToFirst()||c.getLong(0)!=s.modified())throw new IOException("Исходник изменился. Создай новый план.");
   String name=c.getString(1);Film.Meta m=new Film.Meta(ui,uri);
   if(m.ms<s.length()||m.audio!=s.audio()||s.plan().framing()==EyeAgentPlan.Framing.PANORAMA&&!ShortsFraming.canPan(m.w,m.h))throw new IOException("Параметры исходника изменились.");
   return new Source(m,name);
  }
 }
 private record Found(Uri uri,boolean pending){}
 private Found output(EyeAgentState s,CancellationSignal t)throws Exception{
  Uri collection=MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
  Bundle args=new Bundle();args.putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION,"_display_name=? AND relative_path=? AND owner_package_name=? AND is_trashed=0");
  args.putStringArray(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,new String[]{s.fileName(),"Movies/ANDRIK/",ui.getPackageName()});
  args.putInt(MediaStore.QUERY_ARG_MATCH_PENDING,MediaStore.MATCH_INCLUDE);
  try(Cursor c=ui.getContentResolver().query(collection,new String[]{"_id","is_pending"},args,t)){
   if(c==null)throw new IOException("Хранилище не ответило.");
   if(!c.moveToFirst())return null;
   var f=new Found(ContentUris.withAppendedId(collection,c.getLong(0)),c.getInt(1)!=0);
   if(c.moveToNext())throw new IOException("Найдено несколько результатов. Повторный экспорт заблокирован.");
   return f;
  }
 }
 private void start(){
  if(!available()||job==null||job.stage()!=EyeAgentState.Stage.READY)return;
  var initial=job;int g=++epoch;begin();var token=cancel;
  new Thread(()->{
   try{
    if(output(initial,token)!=null)throw new IOException("У этой задачи уже есть файл. Нажми «Продолжить / проверить результат».");
    var src=source(initial,token);
    ui.runOnUiThread(()->{
     end(token);if(!valid(g,token))return;
     new AlertDialog.Builder(ui).setTitle("Подтверди локальный экспорт")
      .setMessage(ui.safeDisplay(src.name())+"\n"+initial.plan().description()+"\nИсходник не меняется. Никаких отправок.")
      .setPositiveButton("Выполнить",(d,i)->recheckAndLaunch(initial,g)).setNegativeButton("Отмена",null).show();
    });
   }catch(Exception e){ui.runOnUiThread(()->{end(token);if(valid(g,token))ui.msg(error(e,"Не удалось подтвердить исходник."));});}
  },"eye-agent-confirm").start();
 }
 private void recheckAndLaunch(EyeAgentState initial,int g){
  if(g!=epoch||job!=initial||!available())return;
  begin();var token=cancel;
  new Thread(()->{
   try{
    if(output(initial,token)!=null)throw new IOException("Результат уже существует. Проверь его, не повторяй экспорт.");
    Source src=source(initial,token);
    ui.runOnUiThread(()->{end(token);if(valid(g,token))launch(initial,src.meta(),g);});
   }catch(Exception e){ui.runOnUiThread(()->{end(token);if(valid(g,token))ui.msg(error(e,"Исходник не подтверждён."));});}
  },"eye-agent-recheck").start();
 }
 private void launch(EyeAgentState s,Film.Meta meta,int g){
  if(!alive()||g!=epoch||job!=s||!available())return;
  try{
   persist(s.stage(EyeAgentState.Stage.RUNNING,""));rendering=true;refresh();
   int mode=s.plan().framing()==EyeAgentPlan.Framing.PANORAMA?4:s.plan().framing()==EyeAgentPlan.Framing.CENTER?1:0;
   var recipe=new Film.ShortRecipe(Uri.parse(s.source()),0,s.length(),mode,false,0,false,false,s.plan().panTicks());
   ui.film.renderAgentShort(recipe,meta,s.fileName(),out->{
    if(!alive()||g!=epoch)return;
    rendering=false;reconcile();
   });
   main.postDelayed(()->watch(g),500);
  }catch(Exception e){rendering=false;try{persist(job.stage(EyeAgentState.Stage.PAUSED,"Экспорт не подтверждён."));}catch(Exception ignored){}ui.msg("Не удалось запустить экспорт.");}
 }
 private void watch(int g){
  if(!alive()||g!=epoch||!rendering)return;
  if(ui.film.busy){main.postDelayed(()->watch(g),500);return;}
  rendering=false;reconcile();
 }
 private void resume(){
  if(!available()||job==null)return;
  if(job.stage()==EyeAgentState.Stage.PLANNED){find();return;}
  if(job.stage()!=EyeAgentState.Stage.DONE)reconcile();
 }
 private void reconcile(){
  if(!alive()||working||ui.film.busy||job==null||job.source().isEmpty())return;
  final EyeAgentState initial;
  try{
   initial=job.stage(EyeAgentState.Stage.VERIFY,"Проверяю состояние сохранённого файла.");
   persist(initial);
  }catch(Exception e){ui.msg("Не удалось сохранить состояние проверки.");return;}
  int g=++epoch;begin();var token=cancel;
  new Thread(()->{
   try{
    Found f=output(initial,token);
    if(f==null){
     source(initial,token);
     ui.runOnUiThread(()->{end(token);if(valid(g,token)){try{persist(initial.stage(EyeAgentState.Stage.READY,"Готового файла нет. Повтор возможен только по подтверждению."));}catch(Exception e){ui.msg("Журнал недоступен. Повтор заблокирован.");}}});
     return;
    }
    if(f.pending())throw new IOException("Есть незавершённая запись Android. Повтор заблокирован, чтобы не создать дубликат.");
    var proof=EyeAgentEvidence.verify(ui,f.uri(),initial.length(),initial.audio(),()->token.isCanceled()||!ui.powerLimit().isEmpty());
    if(initial.audio()&&proof.peak()==0){
     source(initial,token);
     if(EyeAgentEvidence.audioPeak(ui,Uri.parse(initial.source()),initial.length(),token::isCanceled)>0)
      throw new IOException("В исходнике есть сигнал, но результат полностью тихий.");
    }
    ui.runOnUiThread(()->{end(token);if(!valid(g,token))return;
     try{persist(initial.done(f.uri().toString(),proof.display()));ui.recordTask("EYE Agent: результат проверен");ui.showVideoResult(f.uri(),proof.ms());ui.msg("✓ EYE Agent: готово, MP4 и звук проверены.");}
     catch(Exception e){ui.msg("Файл сохранён, но журнал не записался. Проверь его вручную.");}
    });
   }catch(Exception e){ui.runOnUiThread(()->{end(token);if(valid(g,token)){
    try{persist(initial.stage(EyeAgentState.Stage.BLOCKED,error(e,"Результат не подтверждён. Не повторяю экспорт автоматически.")));}catch(Exception ignored){}
   }});}
  },"eye-agent-verify").start();
 }
 void pause(){
  epoch++;if(cancel!=null)cancel.cancel();
  if(rendering){rendering=false;ui.film.stop();}
  if(job!=null&&(job.stage()==EyeAgentState.Stage.RUNNING||job.stage()==EyeAgentState.Stage.VERIFY)){
   try{persist(job.stage(EyeAgentState.Stage.PAUSED,"Пауза. При продолжении сначала проверю сохранённый файл."));}catch(Exception ignored){}
  }
  refresh();
 }
 void close(){pause();closed=true;main.removeCallbacksAndMessages(null);}
 private void open(){if(job!=null&&job.stage()==EyeAgentState.Stage.DONE)ui.showVideoResult(Uri.parse(job.output()),job.length());}
 private void reset(){
  if(working||rendering||ui.film.busy)return;
  new AlertDialog.Builder(ui).setTitle("Новый план?")
   .setMessage("Сбросится только журнал задачи. Исходники и сохранённые ролики останутся.")
   .setPositiveButton("Новый план",(d,i)->{
    if(working||rendering||ui.film.busy)return;
    if(ui.memory().edit().remove(KEY).commit()){epoch++;job=null;storageError=false;refresh();}
   }).setNegativeButton("Отмена",null).show();
 }
}
