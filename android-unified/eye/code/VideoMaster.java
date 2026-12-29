package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.CancellationSignal;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Locale;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Technical tools for one video; project editing belongs to the Montage panel. */
final class VideoMaster extends LinearLayout {
 static final int PICK=151;
 final Home home;
 final TextView label;
 final ArrayList<Button> tools=new ArrayList<>();
 Uri input,output;
 Film.Meta meta;
 long comparisonRawStart;
 int generation;
 AlertDialog playback;
 CancellationSignal checking;
 Button scanButton;
 final LinearLayout scanBox;
 private VideoWidePair toolPair;
 TextView scanStatus;
 ProgressBar scanProgress;
 private record Cue(QcGuidance.Kind kind,long first,long last) {}
 private record QcThumb(long ms,ImageView view){}
 private final ArrayList<QcThumb> qcThumbs=new ArrayList<>();
 private List<Cue> qcCues=List.of();
 private Uri qcSource;
 private Film.Meta qcMeta;
 private LinearLayout qcRows;
 private int qcPage;
 private CancellationSignal qcLoading;
 private final ThreadPoolExecutor qcWorker=new ThreadPoolExecutor(0,1,4,TimeUnit.SECONDS,
  new ArrayBlockingQueue<>(1),r->new Thread(r,"eye-qc-thumbnails"),new ThreadPoolExecutor.DiscardOldestPolicy());

 VideoMaster(Home h){
  super(h);home=h;setOrientation(VERTICAL);
  GuidedUi.step(this,"1. Выберите видео");
  label=caption("Выберите файл, затем проверьте его или улучшите изображение.");
  button("Выбрать исходник",Home.MAIN_ACTION,this::pick,false);
  button("Открыть последнее готовое видео",Home.CARD,home::play,false);
  GuidedUi.step(this,"2. Проверьте или исправьте видео");
  button("Проверить фрагмент",Home.CARD,this::fragment,true);
  button("Размыть область",Home.CARD,this::blur,true);
  button("Цвет по таймкодам",Home.CARD,this::color,true);
  button("Сдвинуть видео относительно звука",Home.CARD,this::sync,true);
  button("Сравнить до и после",Home.CARD,this::compare,true);
  button("Экспорт Мастер HQ",Home.MAIN_ACTION,this::hq,true);
  scanButton=button("Проверить клип по таймкодам",Home.MAIN_ACTION,this::diagnose,true);
  button("Найти смену сцен",Home.CARD,this::findSceneCuts,true);
  scanBox=new LinearLayout(home);scanBox.setOrientation(VERTICAL);addView(scanBox,new LayoutParams(-1,-2));
  refresh();
 }
 TextView caption(String s){
  TextView t=new TextView(home);t.setText(s);t.setTextColor(Home.SUBTLE);t.setTextSize(14);
  t.setPadding(0,px(6),0,px(12));addView(t);return t;
 }
 Button button(String t,int c,Runnable run,boolean needsInput){
  Button b=Home.button(home,t,c,run);
  if(toolPair==null||toolPair.getChildCount()==2){toolPair=new VideoWidePair(home);addView(toolPair,new LayoutParams(-1,-2));}
  LayoutParams lp=new LayoutParams(-1,-2);lp.bottomMargin=px(8);toolPair.addView(b,lp);
  if(needsInput)tools.add(b);return b;
 }
 void refresh(){
  for(Button b:tools){
   boolean enabled=meta!=null&&checking==null;
   b.setEnabled(enabled);b.setAlpha(enabled?1f:.55f);
  }
 }
 int px(int d){return Home.px(home,d);}
 boolean valid(){return !home.isDestroyed()&&!home.isFinishing();}
 void pick(){
  if(home.film.busy){home.msg("Дождись завершения текущего задания.");return;}
  ClipSourcePicker.show(home,PICK,PICK,1,()->{});
 }
 void open(Uri uri){
  if(uri==null||!"content".equals(uri.getScheme()))return;
  releasePreview();cancelDiagnosis(false);resetQcReport();scanBox.removeAllViews();scanStatus=null;scanProgress=null;
  int request=++generation;
  label.setText("Читаю исходник…");
  input=null;output=null;meta=null;refresh();
  new Thread(()->{
   try{
    Film.Meta got=new Film.Meta(home,uri);
    home.runOnUiThread(()->{
     if(!valid()||request!=generation)return;
     input=uri;meta=got;label.setText(got.toString());refresh();
    });
   }catch(Exception e){home.runOnUiThread(()->{if(valid()&&request==generation)label.setText("Этот файл не удалось открыть. Выбери другое локальное видео.");});}
  },"eye-master-open").start();
 }
 void releasePreview(){
  if(playback!=null){playback.dismiss();playback=null;}
 }
 LinearLayout fields(){
  LinearLayout box=new LinearLayout(home);box.setOrientation(VERTICAL);
  box.setPadding(px(22),px(6),px(22),px(10));box.setFocusableInTouchMode(true);return box;
 }
 void note(LinearLayout box,String s){
  TextView t=new TextView(home);t.setText(s);t.setTextSize(14);t.setPadding(0,px(3),0,px(6));box.addView(t);
 }
 EditText seconds(LinearLayout box,String title,String value,boolean signed){
  note(box,title);
  EditText e=new EditText(home);e.setSingleLine(true);e.setContentDescription(title);
  e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL|
   (signed?android.text.InputType.TYPE_NUMBER_FLAG_SIGNED:0));
  e.setText(value);box.addView(e);return e;
 }
 interface Apply{boolean run();}
 void form(String title,LinearLayout content,String action,Apply onOk){
  TextView error=new TextView(home);error.setTextColor(0xffdf765f);error.setPadding(0,px(6),0,0);content.addView(error);
  ScrollView scroll=new ScrollView(home);scroll.setFillViewport(false);scroll.addView(content);
  AlertDialog d=new AlertDialog.Builder(home).setTitle(title).setView(scroll).setNegativeButton("Отмена",null).setPositiveButton(action,null).create();
  d.show();
  if(d.getWindow()!=null)d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
  content.requestFocus();
  d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   try{if(onOk.run())d.dismiss();}catch(IllegalArgumentException ex){error.setText(ex.getMessage());}
  });
 }
 void fragment(){
  if(meta==null)return;
  LinearLayout box=fields();note(box,"Просмотр без экспорта. Можно выбрать весь ролик или короткий отрезок.");
  EditText a=seconds(box,"От, с","0",false),b=seconds(box,"До, с",MasterPolicy.seconds(Math.min(meta.ms,10000)),false);
  form("Проверить фрагмент",box,"Смотреть",()->{
   MasterPolicy.Window w=MasterPolicy.range(meta.ms,a.getText().toString(),b.getText().toString());
   play("Проверка фрагмента",input,null,w.start(),w.end(),0);
   return true;
  });
 }
 void color(){
  if(meta==null)return;
  LinearLayout box=fields();note(box,"Коррекция действует только в выбранном интервале. Размер кадра не изменится.");
  EditText a=seconds(box,"От, с","0",false),b=seconds(box,"До, с",MasterPolicy.seconds(meta.ms),false);
  RadioGroup options=new RadioGroup(home);
  String[] names={"Светлее","Контрастнее","Теплее"};
  for(int j=0;j<names.length;j++){
   RadioButton item=new RadioButton(home);item.setId(200+j);item.setText(names[j]);item.setMinHeight(px(48));options.addView(item);
  }
  options.check(200);box.addView(options);
  form("Цвет по таймкодам",box,"Экспорт копии",()->render(null,MasterPolicy.range(meta.ms,a.getText().toString(),b.getText().toString()),options.getCheckedRadioButtonId()-199,0,false));
 }
 void sync(){
  if(meta==null)return;
  if(!meta.audio){home.msg("В исходнике нет звуковой дорожки.");return;}
  LinearLayout box=fields();
  note(box,"Плюс задерживает видео, минус сдвигает его раньше. На краях останется только общая часть видео и звука. Исходник не меняется.");
  EditText value=seconds(box,"Сдвиг видео, от −2 до +2 с","0,100",true);
  form("Сдвиг видео",box,"Экспорт копии",()->{
   long shift=MasterPolicy.parse(value.getText().toString());MasterPolicy.sync(meta.ms,shift);
   return render(null,null,0,shift,false);
  });
 }
 void hq(){
  if(meta==null)return;
  int bitrate=MasterPolicy.hqBitrate(meta.w,meta.h,meta.bitrate);
  new AlertDialog.Builder(home).setTitle("Мастер HQ")
   .setMessage("H.264 / AAC, без увеличения разрешения. Целевой битрейт "+(bitrate/1_000_000)+" Мбит/с. Копия может занять больше места. Качество исходника не восстанавливается.")
   .setNegativeButton("Отмена",null).setPositiveButton("Экспорт копии",(d,v)->render(null,null,0,0,true)).show();
 }
 void blur(){
  if(meta==null)return;
  int request=generation;Uri selected=input;long middle=meta.ms/2;
  home.msg("Готовлю кадр для выбора области…");
  new Thread(()->{
   Bitmap bitmap=null;
   try(MediaMetadataRetriever r=new MediaMetadataRetriever()){
    r.setDataSource(home,selected);
    bitmap=r.getScaledFrameAtTime(middle*1000L,MediaMetadataRetriever.OPTION_CLOSEST,640,640);
    if(bitmap!=null&&bitmap.getConfig()==Bitmap.Config.HARDWARE){
     Bitmap soft=bitmap.copy(Bitmap.Config.ARGB_8888,false);bitmap.recycle();bitmap=soft;
    }
   }catch(Exception|OutOfMemoryError ignored){}
   Bitmap frame=bitmap;
   home.runOnUiThread(()->{
    if(!valid()||request!=generation||!"video-master".equals(home.activePanel)){if(frame!=null)frame.recycle();return;}
    if(frame==null){home.msg("Не удалось получить кадр для выбора области.");return;}
    LinearLayout box=fields();
    note(box,"Проведи пальцем по кадру, выделяя область. Размытие применяется там же во всём видео без обрезки.");
    RegionView view=new RegionView(frame);box.addView(view,new LayoutParams(-1,px(280)));
    form("Выбор области размытия",box,"Экспорт копии",()->render(view.area(),null,0,0,false));
   });
  },"eye-master-region").start();
 }
 boolean render(MasterPolicy.Region area,MasterPolicy.Window timed,int look,long shift,boolean hq){
  if(meta==null)return false;
  final int request=generation;
  long offset=shift<0?-shift:0;
  return home.film.exportMaster(input,meta,area,timed,look,shift,hq,result->{
   if(request!=generation)return;
   output=result;comparisonRawStart=offset;
  });
 }
 void compare(){
  if(meta==null)return;
  if(output==null){home.msg("Сначала сохрани копию в Video Master.");return;}
  play("До и после · переключай источник",input,output,comparisonRawStart,meta.ms,comparisonRawStart);
 }
 void previewShortSource(Uri uri,MasterPolicy.Window range){
  play("Проверка отрезка · исходник",uri,null,range.start(),range.end(),0,range.start(),true);
 }
 void play(String title,Uri before,Uri after,long from,long until,long rawOffset){
  play(title,before,after,from,until,rawOffset,from,false);
 }
 private void play(String title,Uri before,Uri after,long from,long until,long rawOffset,long initial,boolean absolute){
  releasePreview();
  LinearLayout box=fields();VideoView player=new VideoView(home);
  VideoWidePair pair=new VideoWidePair(home,true);box.addView(pair,new LayoutParams(-1,-2));
  FrameLayout screen=new FrameLayout(home);screen.setBackgroundColor(0xff080b10);pair.cell(screen);
  screen.addView(player,new FrameLayout.LayoutParams(-1,-1,android.view.Gravity.CENTER));
  LinearLayout controls=MontageUi.column(home);pair.cell(controls);
  TextView status=new TextView(home);controls.addView(status);
  SeekBar bar=new SeekBar(home);bar.setContentDescription("Позиция видео");controls.addView(bar);
  Button toggle=Home.button(home,"Пауза / Продолжить",Home.CARD,()->{if(player.isPlaying())player.pause();else player.start();});controls.addView(toggle);
  final long[] bounds={from,until};
  final boolean[] comparison={false};
  final long[] desired={initial};
  final MediaPlayer[] prepared={null};
  java.util.function.IntConsumer seekTo=position->{
   if(absolute&&prepared[0]!=null)prepared[0].seekTo(position,MediaPlayer.SEEK_CLOSEST);
   else player.seekTo(position);
  };
  final boolean[] seeking={false};
  android.os.Handler h=new android.os.Handler(android.os.Looper.getMainLooper());
  final Runnable update=new Runnable(){
   public void run(){
    int now=player.getCurrentPosition();
    if(now>=bounds[1]){player.pause();seekTo.accept((int)bounds[0]);now=(int)bounds[0];}
    if(!seeking[0])bar.setProgress(Math.max(0,now-(int)bounds[0]));
    status.setText(absolute?clock(now)+"  ·  "+clock(bounds[0])+" – "+clock(bounds[1]):
     MasterPolicy.seconds(Math.max(0,now-bounds[0]))+" / "+MasterPolicy.seconds(bounds[1]-bounds[0])+" с");
    h.postDelayed(this,200);
   }
  };
  bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar s,int p,boolean user){if(user&&(absolute?!seeking[0]:seeking[0]))seekTo.accept((int)bounds[0]+p);}
   public void onStartTrackingTouch(SeekBar s){seeking[0]=true;}
   public void onStopTrackingTouch(SeekBar s){seekTo.accept((int)bounds[0]+s.getProgress());seeking[0]=false;}
  });
  player.setOnPreparedListener(mp->{
   prepared[0]=mp;
   if(comparison[0])bounds[1]=Math.min(player.getDuration(),until-from);
   bar.setMax((int)Math.max(1,bounds[1]-bounds[0]));
   int start=(int)Math.min(desired[0],Math.max(bounds[0],bounds[1]-50));
   if(absolute&&start>0){
    mp.setOnSeekCompleteListener(m->{if(playback!=null&&prepared[0]==m){m.setOnSeekCompleteListener(null);player.start();}});
    seekTo.accept(start);
   }else{seekTo.accept(start);player.start();}
  });
  player.setOnErrorListener((mp,a,b)->{status.setText("Телефон не смог воспроизвести это видео.");return true;});
  if(after!=null){
   Button swap=new Button(home);
   swap.setText("Сейчас: До · показать После");
   swap.setOnClickListener(v->{
    int pos=player.getCurrentPosition();comparison[0]=!comparison[0];
    if(comparison[0]){
     bounds[0]=0;bounds[1]=until-from;desired[0]=Math.max(0,pos-rawOffset);
    }else{
     bounds[0]=from;bounds[1]=until;desired[0]=Math.max(from,pos+rawOffset);
    }
    player.setVideoURI(comparison[0]?after:before);
    swap.setText(comparison[0]?"Сейчас: После · показать До":"Сейчас: До · показать После");
   });controls.addView(swap);
  }
  ScrollView viewport=new ScrollView(home);viewport.addView(box);
  AlertDialog d=new AlertDialog.Builder(home).setTitle(title).setView(viewport).setNegativeButton("Закрыть",null).create();
  d.setOnDismissListener(dialog->{h.removeCallbacks(update);prepared[0]=null;player.stopPlayback();if(playback==d){playback=null;resumeQcThumbs();}});
  playback=d;d.show();player.setVideoURI(before);h.post(update);
 }
 void cancelDiagnosis(boolean notify){
  pauseQcThumbs();
  if(checking==null||checking.isCanceled())return;
  checking.cancel();
  if(notify&&scanStatus!=null)scanStatus.setText("Останавливаю проверку…");
 }
 private TextView scanText(String message,boolean heading){
  TextView t=new TextView(home);t.setText(message);t.setTextSize(heading?16:14);
  t.setTextColor(heading?Home.ACCENT:Home.SUBTLE);t.setPadding(0,px(8),0,px(8));
  if(heading){t.setTypeface(Typeface.DEFAULT_BOLD);t.setAccessibilityHeading(true);}
  scanBox.addView(t);
  return t;
 }
 private void revealReport(){
  scanBox.post(()->{if("video-master".equals(home.activePanel)&&scanBox.getHeight()>0)
   scanBox.requestRectangleOnScreen(new Rect(0,0,scanBox.getWidth(),Math.min(scanBox.getHeight(),px(150))),false);});
 }
 static String clock(long ms){
  ms=Math.max(0,ms);
  return String.format(Locale.ROOT,"%02d:%02d.%03d",ms/60000,ms/1000%60,ms%1000);
 }
 private void phase(CancellationSignal token,String text,int progress){
  if(token==checking&&!token.isCanceled()&&scanStatus!=null&&scanProgress!=null){
   scanStatus.setText(text);scanProgress.setProgress(progress,true);
  }
 }
 private void checkCue(Uri original,Film.Meta data,Cue cue){
  if(!original.equals(input))return;
  pauseQcThumbs();
  long at=Math.min(cue.first(),Math.max(0,data.ms-60));
  long from=Math.max(0,at-1500);
  long until=Math.min(data.ms,Math.max(at+4000,cue.last()+1200));
  play(cue.kind().label+" · "+clock(cue.first()),original,null,from,until,0,at,true);
 }
 private void viewReport(Uri original,Film.Meta data,ClipFrameScan.Result video,ClipAudioQuality.Result audio,String details){
  scanBox.removeAllViews();scanStatus=null;scanProgress=null;
  scanText("Проверка по таймкодам",true);
  String picture=(video==null||video.frames()==0)?"Кадры не удалось прочитать.":
   "Видео: "+video.frames()+"/"+video.attempted()+" кадров · шаг "+MasterPolicy.seconds(video.stepMs())+" с"
    +(video.complete()?" по всему клипу.":" · проверка до "+clock(video.coveredMs())+".");
  String sound=!data.audio?"Аудиодорожки нет.":audio==null||!audio.trackPresent()||audio.analyzedMs()<=0
   ?"Аудио не удалось проверить.":"Аудио: "+clock(audio.startedMs())+" – "+clock(audio.analyzedMs())+
    (!audio.complete()||audio.startedMs()>500||audio.analyzedMs()+500<data.ms?" · не весь клип.":".");
  scanText(picture+"\n"+sound+"\nИсходник не изменён. Таймкоды приблизительные, короткие дефекты могут быть пропущены.",false);
  ArrayList<Cue> cues=new ArrayList<>();
  if(video!=null)for(var f:video.findings()){
   QcGuidance.Kind kind=switch(f.kind()){
    case BLACK->QcGuidance.Kind.BLACK;
    case WHITE->QcGuidance.Kind.WHITE;
    case FREEZE->QcGuidance.Kind.FREEZE;
    case BRIGHTNESS_JUMP->QcGuidance.Kind.JUMP;
   };
   cues.add(new Cue(kind,f.startMs(),f.endMs()));
  }
  if(audio!=null)for(var f:audio.findings()){
   QcGuidance.Kind kind=switch(f.kind()){
    case SILENCE->QcGuidance.Kind.SILENCE;
    case CLIPPING->QcGuidance.Kind.CLIPPING;
   };
   cues.add(new Cue(kind,f.startMs(),f.endMs()));
  }
  cues.sort(Comparator.comparingLong(Cue::first));
  if(cues.isEmpty()){
   if((video!=null&&video.frames()>0)||(audio!=null&&audio.analyzedMs()>0))scanText("В проверенных участках замечаний нет.",false);
  }else{
   scanText("Кадр рядом с отметкой помогает найти место. Замечания приблизительные: паузы и затемнения могут быть задуманы.",false);
   qcCues=List.copyOf(cues.subList(0,Math.min(QcGuidance.CAP,cues.size())));
   qcSource=original;qcMeta=data;qcPage=0;
   qcRows=new LinearLayout(home);qcRows.setOrientation(VERTICAL);scanBox.addView(qcRows);
   showQcPage();
   if(cues.size()>QcGuidance.CAP||(video!=null&&video.truncated()))scanText("Показано до 40 отметок.",false);
  }
  if(details!=null) {
   Button technical=Home.button(home,"Технические параметры",Home.CARD,()->
    new AlertDialog.Builder(home).setTitle("Дорожки исходника").setMessage(details).setPositiveButton("Закрыть",null).show());
   scanBox.addView(technical,new LayoutParams(-1,-2));
  }
  revealReport();
 }
 boolean diagnosing(){return checking!=null&&!checking.isCanceled();}
 void diagnose(){
  if(meta==null||checking!=null)return;
  if(home.film.busy){home.msg("Дождись завершения текущего задания.");return;}
  if(!home.powerReady())return;
  resetQcReport();
  CancellationSignal token=new CancellationSignal();checking=token;
  Uri original=input;Film.Meta data=meta;int request=generation;
  scanBox.removeAllViews();
  scanStatus=scanText("Читаю кадры…",true);
  scanProgress=new ProgressBar(home,null,android.R.attr.progressBarStyleHorizontal);
  scanProgress.setMax(100);
  scanProgress.setContentDescription("Ход проверки клипа");
  scanProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(Home.ACCENT));
  scanBox.addView(scanProgress,new LayoutParams(-1,px(10)));
  Button cancel=Home.button(home,"Отменить проверку",Home.CARD,()->cancelDiagnosis(true));
  LayoutParams lp=new LayoutParams(-1,-2);lp.topMargin=px(8);scanBox.addView(cancel,lp);
  refresh();revealReport();
  new Thread(()->{
   ClipFrameScan.Result video=null;
   ClipAudioQuality.Result audio=null;
   try{
    video=ClipFrameScan.scan(home.getApplicationContext(),original,data.ms,token,(done,total)->{
     if(done==total||done%4==0)home.runOnUiThread(()->phase(token,"Кадры: "+done+" / "+total,(data.audio?75:100)*done/Math.max(1,total)));
    });
   }catch(Exception|OutOfMemoryError unavailable){}
   if(data.audio&&!token.isCanceled()){
    home.runOnUiThread(()->phase(token,"Проверяю звуковую дорожку…",80));
    try{audio=ClipAudioQuality.analyze(home.getApplicationContext(),original,data.ms,token::isCanceled);}
    catch(Exception|OutOfMemoryError unavailable){}
   }
   String trackNote=null;
   if(!token.isCanceled())try{trackNote=home.film.trackDetails(original,data).toString();}catch(RuntimeException ignored){}
   String details=trackNote;
   ClipFrameScan.Result frames=video;ClipAudioQuality.Result sound=audio;
   home.runOnUiThread(()->{
    if(checking!=token)return;
    checking=null;
    if(!valid())return;
    refresh();
    if(request!=generation)return;
    if(token.isCanceled()||!"video-master".equals(home.activePanel)){
     scanBox.removeAllViews();scanStatus=null;scanProgress=null;scanText("Проверка остановлена.",false);return;
    }
    home.recordTask("Проверка клипа по таймкодам");
    viewReport(original,data,frames,sound,details);
   });
  },"eye-master-quality").start();
 }
 private void resetQcReport(){
  pauseQcThumbs();qcRows=null;qcCues=List.of();qcThumbs.clear();qcSource=null;qcMeta=null;
 }
 void pauseQcThumbs(){
  if(qcLoading!=null){qcLoading.cancel();qcLoading=null;}
  qcWorker.getQueue().clear();
 }
 void closeQc(){resetQcReport();qcWorker.shutdownNow();}
 void resumeQcThumbs(){
  if(playback!=null||qcLoading!=null||qcRows==null||qcSource==null||!qcSource.equals(input)||
    !"video-master".equals(home.activePanel)||!valid()||qcWorker.isShutdown())return;
  List<QcThumb> pending=qcThumbs.stream().filter(t->t.view().getDrawable()==null).collect(java.util.stream.Collectors.toUnmodifiableList());
  if(pending.isEmpty())return;
  Uri original=qcSource;
  CancellationSignal token=new CancellationSignal();qcLoading=token;
  qcWorker.execute(()->{
   try(MediaMetadataRetriever source=new MediaMetadataRetriever()){
    if(token.isCanceled())return;
    source.setDataSource(home.getApplicationContext(),original);
    for(QcThumb target:pending){
     if(token.isCanceled())break;
     Bitmap image=null;
     try{image=source.getScaledFrameAtTime(target.ms()*1000L,MediaMetadataRetriever.OPTION_CLOSEST,112,112);}
     catch(RuntimeException ignored){}
     Bitmap frame=image;
     if(frame!=null)home.runOnUiThread(()->{
      if(token==qcLoading&&!token.isCanceled()&&valid()&&original.equals(input)&&"video-master".equals(home.activePanel))
       target.view().setImageBitmap(frame);
      else frame.recycle();
     });
    }
   }catch(java.io.IOException|RuntimeException|OutOfMemoryError unavailable){}
   finally{home.runOnUiThread(()->{if(qcLoading==token)qcLoading=null;});}
  });
 }
 private void showQcPage(){
  if(qcRows==null||qcMeta==null||qcSource==null)return;
  pauseQcThumbs();
  qcThumbs.clear();qcRows.removeAllViews();
  int pages=QcGuidance.pages(qcCues.size());
  qcPage=Math.max(0,Math.min(pages-1,qcPage));
  int offset=qcPage*QcGuidance.PAGE;
  Uri original=qcSource;Film.Meta data=qcMeta;
  for(Cue cue:qcCues.subList(offset,Math.min(qcCues.size(),offset+QcGuidance.PAGE))){
   String timecode=clock(cue.first())+(cue.last()>cue.first()?" – "+clock(cue.last()):"");
   LinearLayout card=new LinearLayout(home);card.setOrientation(VERTICAL);
   card.setBackground(Home.bg(home,Home.CARD));card.setPadding(px(11),px(9),px(11),px(6));
   LinearLayout header=new LinearLayout(home);header.setGravity(android.view.Gravity.CENTER_VERTICAL);card.addView(header);
   ImageView picture=new ImageView(home);picture.setBackgroundColor(0xff102636);picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
   picture.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
   LayoutParams image=new LayoutParams(px(82),px(66));image.setMarginEnd(px(10));header.addView(picture,image);
   long ms=QcGuidance.previewFrame(cue.first(),cue.last(),data.ms);
   if(ms>=0)qcThumbs.add(new QcThumb(ms,picture));
   TextView heading=new TextView(home);heading.setText(timecode+"\n"+cue.kind().label);
   heading.setTextColor(Home.ACCENT);heading.setTextSize(15);heading.setTypeface(Typeface.DEFAULT_BOLD);
   header.addView(heading,new LayoutParams(0,-2,1));
   note(card,cue.kind().hint);
   Button open=Home.button(home,"Посмотреть фрагмент",Home.MAIN_ACTION,()->checkCue(original,data,cue));
   open.setContentDescription("Посмотреть "+cue.kind().label+" · "+timecode);card.addView(open);
   LayoutParams row=new LayoutParams(-1,-2);row.bottomMargin=px(8);qcRows.addView(card,row);
  }
  if(pages>1){
   note(qcRows,"Страница "+(qcPage+1)+" из "+pages);
   LinearLayout bar=new LinearLayout(home);qcRows.addView(bar);
   Button previous=Home.button(home,"‹ Назад",Home.CARD,()->{qcPage--;showQcPage();revealReport();});
   Button next=Home.button(home,"Дальше ›",Home.CARD,()->{qcPage++;showQcPage();revealReport();});
   previous.setEnabled(qcPage>0);next.setEnabled(qcPage+1<pages);
   bar.addView(previous,new LayoutParams(0,-2,1));bar.addView(next,new LayoutParams(0,-2,1));
  }
  resumeQcThumbs();
 }
 private void findSceneCuts(){
  if(meta==null||checking!=null)return;
  if(home.film.busy){home.msg("Дождись завершения текущего задания.");return;}
  if(!home.powerReady())return;
  resetQcReport();
  releasePreview();
  CancellationSignal token=new CancellationSignal();checking=token;
  Uri original=input;Film.Meta data=meta;int request=generation;
  scanBox.removeAllViews();
  scanStatus=scanText("Ищу резкие смены планов…",true);
  scanProgress=new ProgressBar(home,null,android.R.attr.progressBarStyleHorizontal);
  scanProgress.setMax(100);
  scanProgress.setContentDescription("Ход поиска смены сцен");
  scanProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(Home.ACCENT));
  scanBox.addView(scanProgress,new LayoutParams(-1,px(10)));
  Button cancel=Home.button(home,"Отменить поиск",Home.CARD,()->cancelDiagnosis(true));
  LayoutParams lp=new LayoutParams(-1,-2);lp.topMargin=px(8);scanBox.addView(cancel,lp);
  refresh();revealReport();
  new Thread(()->{
   SceneCutPolicy.Report report=null;
   try{
    report=SceneCutScan.scan(home.getApplicationContext(),original,data.ms,token,(done,total)->{
     if(done==total||done%4==0)
      home.runOnUiThread(()->phase(token,"Проверяю кадры: "+done+" / "+total,100*done/Math.max(1,total)));
    });
   }catch(Exception|OutOfMemoryError unavailable){}
   SceneCutPolicy.Report result=report;
   home.runOnUiThread(()->{
    if(checking!=token)return;
    checking=null;
    if(!valid())return;
    refresh();
    if(request!=generation)return;
    scanBox.removeAllViews();scanStatus=null;scanProgress=null;
    if(token.isCanceled()||!"video-master".equals(home.activePanel)){scanText("Поиск остановлен.",false);return;}
    if(result==null){scanText("Не удалось прочитать кадры для поиска сцен.",false);return;}
    home.recordTask("Поиск смены сцен");
    showSceneCuts(original,data,result);
   });
  },"eye-master-scenes").start();
 }
 private void showSceneCuts(Uri original,Film.Meta data,SceneCutPolicy.Report result){
  scanText("Возможные смены сцен",true);
  scanText("Кадры: "+result.usable()+" из "+result.attempted()+" попыток ("+result.planned()+" запланировано) · шаг "+MasterPolicy.seconds(result.stepMs())+
   " с. Последняя точка выборки: "+clock(result.lastMs())+
   (result.attempted()<result.planned()?" · не весь ролик.":".")+
   (result.missed()>0?" Пропусков: "+result.missed()+".":"")+
   "\nЭто интервалы между кадрами, а не точные точки монтажа. Плавные переходы и очень короткие планы могут быть пропущены.",false);
  if(result.informative()<3)scanText("Недостаточно читаемых кадров для уверенного вывода.",false);
  else if(result.cuts().isEmpty())scanText("В выборке резких смен планов не найдено.",false);
  else{
   scanText("Нажми интервал, чтобы посмотреть кадры до и после возможной склейки.",false);
   for(var cut:result.cuts()){
    Button row=Home.button(home,clock(cut.beforeMs())+" – "+clock(cut.afterMs())+"  ›",Home.CARD,()->{
     if(!original.equals(input))return;
     long from=Math.max(0,cut.beforeMs()-1000),end=Math.min(data.ms,cut.afterMs()+1800);
     play("Смена сцены · "+clock(cut.afterMs()),original,null,from,end,0,cut.beforeMs(),true);
    });
    LayoutParams lp=new LayoutParams(-1,-2);lp.bottomMargin=px(6);scanBox.addView(row,lp);
   }
   if(result.totalCuts()>result.cuts().size())scanText("Показано 40 самых выраженных изменений из "+result.totalCuts()+".",false);
  }
  revealReport();
 }
 private final class RegionView extends View {
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
  final Bitmap frame;
  final RectF rect=new RectF();
  float ax,ay,bx=.19f,by=.12f;
  RegionView(Bitmap bitmap){super(home);frame=bitmap;setContentDescription("Кадр. Проведи по нему для выбора прямоугольника.");setClickable(true);}
  @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
   float s=Math.min((float)w/frame.getWidth(),(float)h/frame.getHeight());
   float rw=s*frame.getWidth(),rh=s*frame.getHeight();
   rect.set((w-rw)/2,(h-rh)/2,(w+rw)/2,(h+rh)/2);
  }
  @Override protected void onDraw(Canvas c){
   p.setColor(0xff081623);p.setStyle(Paint.Style.FILL);c.drawRect(0,0,getWidth(),getHeight(),p);
   c.drawBitmap(frame,null,rect,p);
   RectF selection=new RectF(rect.left+Math.min(ax,bx)*rect.width(),rect.top+Math.min(ay,by)*rect.height(),rect.left+Math.max(ax,bx)*rect.width(),rect.top+Math.max(ay,by)*rect.height());
   p.setColor(0x555ce6cf);c.drawRect(selection,p);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(px(2));p.setColor(0xff5ce6cf);c.drawRect(selection,p);p.setStyle(Paint.Style.FILL);
  }
  float fraction(float value,float base,float range){return Math.max(0f,Math.min(1f,(value-base)/Math.max(1f,range)));}
  @Override public boolean onTouchEvent(MotionEvent e){
   float x=fraction(e.getX(),rect.left,rect.width()),y=fraction(e.getY(),rect.top,rect.height());
   switch(e.getActionMasked()){
    case MotionEvent.ACTION_DOWN:{getParent().requestDisallowInterceptTouchEvent(true);ax=bx=x;ay=by=y;invalidate();return true;}
    case MotionEvent.ACTION_MOVE:
    case MotionEvent.ACTION_UP:{
     bx=x;by=y;if(e.getActionMasked()==MotionEvent.ACTION_UP){getParent().requestDisallowInterceptTouchEvent(false);performClick();}
     invalidate();return true;
    }
    case MotionEvent.ACTION_CANCEL:{getParent().requestDisallowInterceptTouchEvent(false);return true;}
    default:return true;
   }
  }
  @Override public boolean performClick(){return super.performClick();}
  MasterPolicy.Region area(){return new MasterPolicy.Region(Math.min(ax,bx),Math.min(ay,by),Math.max(ax,bx),Math.max(ay,by));}
  @Override protected void onDetachedFromWindow(){if(!frame.isRecycled())frame.recycle();super.onDetachedFromWindow();}
 }
}
