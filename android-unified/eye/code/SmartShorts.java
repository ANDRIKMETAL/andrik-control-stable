package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.CancellationSignal;
import android.widget.*;
import java.util.List;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Local, bounded suggestions. Selection is explicit; nothing is encoded while comparing. */
final class SmartShorts extends LinearLayout {
 static final int PICK=152;
 private final Home home;
 private final TextView status;
 private final LinearLayout cards;
 private final Button analyze,lengthButton;
 private final CheckBox fit,punch;
 private final ProgressBar progress;
 private final ThreadPoolExecutor worker=new ThreadPoolExecutor(0,1,4,TimeUnit.SECONDS,
  new LinkedBlockingDeque<>(1),r->new Thread(r,"eye-smart-shorts"),new ThreadPoolExecutor.DiscardOldestPolicy());
 private CancellationSignal scanning;
 private Uri input;
 private int seconds=30;
 private int picker=-1;
 private ProjectPreview preview;
 SmartShorts(Home h){
  super(h);home=h;setOrientation(VERTICAL);
  TextView heading=text(this,"Smart Shorts · до трёх вариантов");heading.setTextColor(Home.ACCENT);
  heading.setAccessibilityHeading(true);
  VideoWidePair sourceRow=new VideoWidePair(h);addView(sourceRow,new LayoutParams(-1,-2));
  Button choose=Home.button(h,"Выбрать клип для сравнения",Home.CARD,this::pick);sourceRow.cell(choose);
  lengthButton=Home.button(h,"Длительность: 30 с",Home.CARD,this::pickLength);sourceRow.cell(lengthButton);
  VideoWidePair optionsRow=new VideoWidePair(h);addView(optionsRow,new LayoutParams(-1,-2));
  fit=new CheckBox(h);fit.setText("Весь кадр · с полями");fit.setTextColor(Home.SUBTLE);fit.setMinHeight(px(48));optionsRow.cell(fit);
  punch=new CheckBox(h);punch.setText("Автоудар · зум на сильных акцентах");punch.setTextColor(Home.SUBTLE);punch.setMinHeight(px(48));optionsRow.cell(punch);
  analyze=Home.button(h,"Подобрать варианты",Home.MAIN_ACTION,()->{if(scanning==null)start();else cancelScan(true);});addView(analyze);analyze.setEnabled(false);
  progress=new ProgressBar(h,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);
  progress.setContentDescription("Ход подбора Shorts");addView(progress,new LayoutParams(-1,px(8)));progress.setVisibility(GONE);
  status=text(this,"Выбери исходный клип. Подбор вариантов по сменам кадров. Автоподгонка учитывает композицию каждого плана, если не выбран весь кадр.");
  status.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
  cards=new LinearLayout(home);cards.setOrientation(VERTICAL);addView(cards);
 }
 private void pickLength(){
  if(scanning!=null)return;
  int[] allowed=ShortCandidates.durations();
  String[] names=new String[allowed.length];int index=0;
  for(int i=0;i<allowed.length;i++){names[i]=allowed[i]+" с";if(allowed[i]==seconds)index=i;}
  new AlertDialog.Builder(home).setTitle("Длительность каждого варианта").setSingleChoiceItems(names,index,(d,i)->{
   seconds=allowed[i];lengthButton.setText("Длительность: "+seconds+" с");
   cards.removeAllViews();status.setText(input==null?"Выбери исходный клип.":"Нажми «Подобрать варианты».");d.dismiss();
  }).setNegativeButton("Отмена",null).show();
 }
 private int px(int dp){return Home.px(home,dp);}
 private TextView text(LinearLayout into,String value){
  TextView t=new TextView(home);t.setText(value);t.setTextColor(Home.SUBTLE);t.setTextSize(14);
  t.setPadding(0,px(7),0,px(7));into.addView(t);return t;
 }
 private boolean visible(){return "shorts".equals(home.activePanel)&&!home.isFinishing()&&!home.isDestroyed();}
 private boolean idle(){return !home.film.busy&&!home.reading&&!home.modelBusy();}
 private void pick(){
  if(!idle()||scanning!=null){home.msg("Дождись завершения текущей обработки.");return;}
  picker=home.generation;
  ClipSourcePicker.show(home,PICK,PICK,1,()->{picker=-1;});
 }
 void picked(int result,Intent data){
  int token=picker;picker=-1;
  if(token!=home.generation||result!=android.app.Activity.RESULT_OK||data==null||!visible())return;
  Uri uri=data.getData();
  if(uri==null||!"content".equals(uri.getScheme())||!idle())return;
  input=uri;punch.setEnabled(true);punch.setText("Автоудар · зум на сильных акцентах");cards.removeAllViews();status.setText("Клип выбран. Задай длительность и подбери варианты.");analyze.setEnabled(true);
 }
 private void start(){
  if(input==null||!visible()||!idle()){home.msg("Сначала заверши текущую обработку.");return;}
  if(!home.powerReady())return;
  closePreview();cards.removeAllViews();
  int length=seconds;Uri uri=input;CancellationSignal token=new CancellationSignal();scanning=token;
  progress.setProgress(0);progress.setVisibility(VISIBLE);analyze.setText("Отменить подбор");status.setText("Ищу смены планов для вариантов…");
  worker.execute(()->{
   Film.Meta meta=null;SceneCutPolicy.Report report=null;String error=null;
   try{
    token.throwIfCanceled();
    meta=new Film.Meta(home.getApplicationContext(),uri);
    if(meta.ms<length*1000L)error="Исходник короче "+length+" с. Выбери меньшую длительность.";
    else if(meta.ms>Integer.MAX_VALUE||meta.w>4096||meta.h>4096)error="Выбери доступный клип с кадром не больше 4096 пикселей по стороне.";
    else if(meta.ms>length*1000L)report=SceneCutScan.scan(home.getApplicationContext(),uri,meta.ms,token,(done,total)->{
     if(done==total||done%5==0)home.runOnUiThread(()->{
      if(scanning==token&&!token.isCanceled())progress.setProgress(100*done/Math.max(1,total),true);
     });
    });
   }catch(android.os.OperationCanceledException ignored){}
   catch(Exception|OutOfMemoryError problem){if(meta==null)error="Не удалось прочитать исходный клип.";}
   Film.Meta got=meta;SceneCutPolicy.Report info=report;String issue=error;
   home.runOnUiThread(()->{
    if(scanning!=token)return;
    cancelScan(false);
    if(!visible()||!uri.equals(input))return;
    if(got==null||issue!=null){status.setText(issue!=null?issue:"Не удалось прочитать исходный клип.");return;}
    showOptions(uri,got,length,info);
   });
  });
 }
 private void showOptions(Uri uri,Film.Meta meta,int length,SceneCutPolicy.Report report){
  punch.setEnabled(meta.audio);
  if(!meta.audio){punch.setChecked(false);punch.setText("Автоудар недоступен · клип без звука");}
  else punch.setText("Автоудар · зум на сильных акцентах");
  List<ShortCandidates.Option> options=ShortCandidates.choose(meta.ms,length,report==null?List.of():report.cuts());
  if(options.isEmpty()){status.setText("Нет фрагмента нужной длительности.");return;}
  status.setText("Вариантов: "+options.size()+" · "+length+" с · 9:16. "+
    (report==null||report.usable()==0?"Разметка по времени, без подтверждённых смен кадров."
     :"Выборка до "+MontagePolicy.clock(report.lastMs())+", шаг "+MontagePolicy.seconds(report.stepMs())+" с. Содержание и лица не анализировались."));
  for(var option:options){
   LinearLayout card=new LinearLayout(home);card.setOrientation(VERTICAL);card.setPadding(px(9),px(6),px(9),px(8));card.setBackground(Home.bg(home,Home.CARD));
   text(card,MontagePolicy.clock(option.from())+" → "+MontagePolicy.clock(option.to())+
    "\n"+(option.scene()?"Начало у вероятной смены кадра":"Предложение по времени"));
   VideoWidePair commands=new VideoWidePair(home);card.addView(commands,new LayoutParams(-1,-2));
   commands.cell(Home.button(home,"Предпросмотр фрагмента",Home.CARD,()->preview(uri,option)));
   commands.cell(Home.button(home,"Экспортировать этот вариант",Home.MAIN_ACTION,()->{
    if(!visible()||!uri.equals(input)||!idle()){home.msg("Дождись завершения текущей обработки.");return;}
    if(!home.powerReady())return;
    closePreview();
    home.film.renderShort(new Film.ShortRecipe(uri,option.from(),option.to(),0,fit.isChecked(),0,false,meta.audio&&punch.isChecked()),meta,null);
   }));
   LayoutParams lp=new LayoutParams(-1,-2);lp.bottomMargin=px(8);cards.addView(card,lp);
  }
 }
 private void preview(Uri uri,ShortCandidates.Option plan){
  if(!visible()||!uri.equals(input)||!idle())return;
  closePreview();if(home.resultPlayer!=null)home.resultPlayer.hidePreview();
  var clip=new Film.Clip(uri,plan.from(),plan.to(),0,0,false,100,100,List.of());
  preview=new ProjectPreview(home,List.of(clip),null,MontagePolicy.VERTICAL,false,false,100,0,false,100,List.of(),List.of());
  preview.show();
 }
 private void cancelScan(boolean note){
  if(scanning!=null){scanning.cancel();scanning=null;if(note)status.setText("Подбор остановлен.");}
  worker.getQueue().clear();progress.setVisibility(GONE);analyze.setText("Подобрать варианты");
 }
 boolean analyzing(){return scanning!=null&&!scanning.isCanceled();}
 void closePreview(){if(preview!=null){preview.dismiss();preview=null;}}
 void stop(){cancelScan(true);closePreview();}
 void close(){stop();worker.shutdownNow();}
}
