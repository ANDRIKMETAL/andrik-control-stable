package com.andrikmetal.eyelocal;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import java.io.File;
import java.util.Locale;
import java.util.function.Consumer;

/** Local, time-linked A/B of the exact source and exported master. */
final class MasterCompare extends LinearLayout {
 private static final int A_COLOR=0xffa4bded,B_COLOR=0xff70ecdd;
 private final Handler main=new Handler(Looper.getMainLooper());
 private final HandlerThread workerThread=new HandlerThread("andrik-master-playback",android.os.Process.THREAD_PRIORITY_AUDIO);
 private final Handler worker;
 private final PlayerPair pair;
 private final Button a,b,play,listen;
 private final TextView status,clock,summary;
 private final Switch match;
 private final SeekBar seek;
 private final Plot wave;
 private final LiveSpectrum spectrum;
 private boolean paired;
 private boolean disposed,updatingSeek,touchSeeking,preferredMatch=true;
 private int generation,shownSide=-1;

 MasterCompare(Context context){
  super(context);
  setOrientation(VERTICAL);
  workerThread.start();worker=new Handler(workerThread.getLooper());
  pair=new PlayerPair(context.getApplicationContext(),worker,this::publish);
  LinearLayout switches=new LinearLayout(context);
  a=Home.button(context,"A · Оригинал",Home.CARD,()->send(p->p.select(0)));
  b=Home.button(context,"B · Мастер",Home.CARD,()->send(p->p.select(1)));
  LayoutParams left=new LayoutParams(0,-2,1);left.rightMargin=Home.px(context,4);
  LayoutParams right=new LayoutParams(0,-2,1);right.leftMargin=Home.px(context,4);
  switches.addView(a,left);switches.addView(b,right);
  wave=new Plot(context);addView(wave,new LayoutParams(-1,Home.px(context,100)));
  seek=new SeekBar(context);
  seek.setContentDescription("Позиция в обеих версиях");
  seek.setProgressTintList(ColorStateList.valueOf(Home.ACCENT));
  seek.setThumbTintList(ColorStateList.valueOf(Home.ACCENT));
  addView(seek,new LayoutParams(-1,Home.px(context,48)));
  clock=label("",14,Home.SUBTLE);clock.setGravity(android.view.Gravity.CENTER);
  addView(switches,new LayoutParams(-1,-2));
  play=Home.button(context,"Воспроизвести",Home.MAIN_ACTION,()->send(PlayerPair::toggle));
  addView(play,new LayoutParams(-1,-2));
  listen=Home.button(context,"Сравнить A → B · по 8 с",Home.MAIN_ACTION,()->send(PlayerPair::audition));
  LayoutParams lp=new LayoutParams(-1,-2);lp.topMargin=Home.px(context,6);
  addView(listen,lp);
  match=new Switch(context);match.setText("Одинаковая громкость A/B");match.setTextColor(Color.WHITE);
  match.setMinHeight(Home.px(context,48));match.setChecked(true);
  addView(match,new LayoutParams(-1,-2));
  match.setOnCheckedChangeListener((button,checked)->{
   preferredMatch=checked;send(p->p.match(checked));
  });
  status=label("Загрузи исходник и обработай его для сравнения.",15,Home.SUBTLE);
  label("Спектр по ходу трека",14,Home.ACCENT);
  spectrum=new LiveSpectrum(context);addView(spectrum,new LayoutParams(-1,Home.px(context,88)));
  summary=label("",15,Color.WHITE);
  seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   @Override public void onStartTrackingTouch(SeekBar bar){touchSeeking=true;}
   @Override public void onProgressChanged(SeekBar bar,int value,boolean user){
    if(user&&!updatingSeek){
     showTime(value,bar.getMax());
     if(!touchSeeking)send(p->p.seek(value));
    }
   }
   @Override public void onStopTrackingTouch(SeekBar bar){
    touchSeeking=false;final int at=bar.getProgress();send(p->p.seek(at));
   }
  });
  empty();
 }
 private TextView label(String value,int sp,int color){
  TextView t=new TextView(getContext());
  t.setText(value);t.setTextSize(sp);t.setTextColor(color);t.setPadding(0,Home.px(getContext(),4),0,Home.px(getContext(),4));
  addView(t,new LayoutParams(-1,-2));return t;
 }
 /** Call on the UI thread. A may be SAF, B is the actual encoded local result. */
 void bind(Uri original,File processed,double originalLv,double processedLv,MasterAnalysis.Result before,MasterAnalysis.Result after){
  if(disposed)return;
  final int id=++generation;
  empty();
  paired=processed!=null;shownSide=-1;showSide(paired?1:0);
  listen.setVisibility(paired?VISIBLE:GONE);
  play.setBackground(Home.tapBg(getContext(),paired?Home.CARD:Home.MAIN_ACTION));
  wave.replace(before==null?null:before.waveform(),after==null?null:after.waveform());
  spectrum.replace(before==null?null:before.spectrumTimeline(),after==null?null:after.spectrumTimeline());
  summary.setText("A  "+metrics(originalLv,before)+"\nB  "+metrics(processedLv,after));
  final boolean comparable=Levels.comparable(originalLv,processedLv);
  boolean adjusted=comparable&&preferredMatch;
  match.setEnabled(comparable);
  if(original==null||processed==null){
   worker.post(pair::release);
   status.setText("Загрузи исходник и обработай его для сравнения.");
   return;
  }
  status.setText("Готовлю оба плеера…");
  worker.post(()->pair.bind(id,original,processed,originalLv,processedLv,adjusted,
    before==null?null:before.clipLevels(),after==null?null:after.clipLevels()));
 }
 void bindOriginal(Uri original,MasterAnalysis.Result before){
  if(disposed||original==null||before==null)return;
  final int id=++generation;
  empty();
  wave.replace(before.waveform(),null);
  spectrum.replace(before.spectrumTimeline(),null);
  summary.setText("A  "+metrics(before.lufsI(),before));
  status.setText("Открываю оригинал…");
  worker.post(()->pair.bind(id,original,null,before.lufsI(),Double.NaN,false,null,null));
 }
 void pause(){send(PlayerPair::pause);}
 void clear(){
  if(disposed)return;
  ++generation;empty();summary.setText("");
  wave.replace(null,null);spectrum.replace(null,null);
  status.setText("Загрузи исходник и обработай его для сравнения.");
  worker.post(pair::release);
 }
 void close(){
  if(disposed)return;
  disposed=true;++generation;empty();
  worker.post(()->{pair.release();workerThread.quitSafely();});
 }
 @Override protected void onWindowVisibilityChanged(int visibility){
  super.onWindowVisibilityChanged(visibility);
  if(visibility!=VISIBLE&&worker!=null)pause();
 }
 @Override protected void onDetachedFromWindow(){
  if(worker!=null)pause();
  super.onDetachedFromWindow();
 }
 private void empty(){
  paired=false;spectrum.update(0,0,false);
  play.setBackground(Home.tapBg(getContext(),Home.MAIN_ACTION));
  touchSeeking=false;updatingSeek=true;
  a.setEnabled(false);b.setEnabled(false);play.setEnabled(false);seek.setEnabled(false);match.setEnabled(false);
  listen.setEnabled(false);listen.setVisibility(GONE);
  textIfChanged(play,"Воспроизвести");seek.setMax(1);seek.setProgress(0);updatingSeek=false;
  shownSide=-1;showSide(0);
  showTime(0,0);
 }
 private void send(Consumer<PlayerPair> action){
  if(disposed)return;
  final int id=generation;
  worker.post(()->{if(pair.id==id)action.accept(pair);});
 }
 private void publish(State s){
  main.post(()->{
   if(disposed||generation!=s.id())return;
   a.setEnabled(s.ready());b.setEnabled(s.ready()&&paired);play.setEnabled(s.ready());seek.setEnabled(s.ready());
   listen.setEnabled(s.ready()&&paired);
   textIfChanged(listen,s.comparing()?"Остановить сравнение":
    s.duration()<Excerpt.LENGTH?"Сравнить A → B · весь фрагмент":"Сравнить A → B · по 8 с");
   showSide(s.active());
   textIfChanged(play,s.playing()?"Пауза":"Воспроизвести");
   if(!touchSeeking){
    updatingSeek=true;seek.setMax(Math.max(1,s.duration()));seek.setProgress(s.position());updatingSeek=false;
    showTime(s.position(),s.duration());
   }
   // An internal A/B resync isn't a change of playback mode or selected version.
   String msg=s.message();
   if(msg==null&&s.comparing())msg=s.active()==0?"1 из 2 · A · оригинал":"2 из 2 · B · мастер";
   if(msg==null)msg=!s.ready()?"Готовлю плеер…":
     (s.playing()?"Звучит ":"Выбрана версия ")+(s.active()==0?"A · оригинал":"B · мастер");
   textIfChanged(status,msg);
   wave.setSelectedVersion(s.active());spectrum.update(s.active(),s.position(),s.ready()&&s.playing()&&!s.seeking());
  });
 }
 private void showSide(int side){
  if(shownSide==side)return;
  shownSide=side;boolean aa=side==0;
  a.setSelected(aa);b.setSelected(!aa);
  a.setTextColor(aa?A_COLOR:Color.WHITE);b.setTextColor(!paired?Home.SUBTLE:!aa?B_COLOR:Color.WHITE);
  a.setBackground(Home.bg(getContext(),aa?Home.MAIN_ACTION:Home.CARD));
  b.setBackground(Home.bg(getContext(),aa?Home.CARD:Home.MAIN_ACTION));
 }
 private static void textIfChanged(TextView view,String value){
  if(!android.text.TextUtils.equals(view.getText(),value))view.setText(value);
 }
 private void showTime(int time,int duration){
  textIfChanged(clock,stamp(time)+" / "+stamp(duration));
  wave.setPosition(duration<=0?0:time/(float)duration);
 }
 private static String stamp(int ms){
  return String.format(Locale.ROOT,"%d:%02d",(ms/1000)/60,(ms/1000)%60);
 }
 private static String metrics(double lv,MasterAnalysis.Result r){
  double peak=r==null?Double.NaN:r.truePeakDbtp();
  return decimal(lv)+" LUFS-I   ·   "+decimal(peak)+" dBTP";
 }
 private static String decimal(double x){return Double.isFinite(x)?String.format(Locale.ROOT,"%.1f",x):"—";}
 record State(int id,boolean ready,boolean playing,boolean seeking,int active,int position,int duration,String message,boolean comparing){}

 record Excerpt(int from,int to,double a,double b){
  static final int LENGTH=8000;
  static Excerpt at(int position,int duration,MasterAnalysis.ClipLevels a,MasterAnalysis.ClipLevels b,double fullA,double fullB){
   int length=Math.min(duration,LENGTH);
   int from=Levels.clamp(position,duration-length),to=from+length;
   if(a!=null&&b!=null){
    double localA=a.integrated(from,to),localB=b.integrated(from,to);
    if(Levels.comparable(localA,localB))return new Excerpt(from,to,localA,localB);
   }
   return new Excerpt(from,to,fullA,fullB);
  }
 }

 /** Pure calculations kept separate so the audio policy can be tested on a JVM. */
 static final class Levels {
  private Levels(){}
  static boolean comparable(double a,double b){return Double.isFinite(a)&&Double.isFinite(b);}
  static float multiplier(boolean match,double a,double b,int active){
   if(!match||!comparable(a,b))return 1f;
   double delta=Math.min(a,b)-(active==0?a:b);
   return (float)Math.pow(10,delta/20);
  }
  static int clamp(int time,int duration){return Math.max(0,Math.min(time,duration));}
  static boolean drift(int a,int b,int threshold){return Math.abs((long)a-b)>threshold;}
 }

 /** MediaPlayer creation/control is entirely on one looper; UI sees immutable snapshots. */
 static final class PlayerPair {
  private static final int SEEK_WATCHDOG_MS=9000, PREPARE_WATCHDOG_MS=20000;
  private final Context app;
  private final Handler worker;
  private final Consumer<State> sink;
  private final MediaPlayer[] player=new MediaPlayer[2];
  private final boolean[] prepared=new boolean[2],waiting=new boolean[2];
  private final AudioManager audio;
  private final AudioAttributes attributes=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
   .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
  private AudioFocusRequest focus;
  private int focusGeneration;
  private final Runnable tick=this::tick;
  private final Runnable readyWatch=this::prepareTimedOut;
  private final Runnable seekWatch=this::seekTimedOut;
  private int id=-1,duration,position,selected,requested,queued=-1,correcting=-1;
  private boolean ready,playing,wantPlay,seeking,atEnd,match,dual,cursorChosen;
  private double lufsA,lufsB;
  private MasterAnalysis.ClipLevels blocksA,blocksB;
  private Excerpt excerpt;
  private long lastResync;
  PlayerPair(Context app,Handler worker,Consumer<State> sink){
   this.app=app;this.worker=worker;this.sink=sink;
   audio=app.getSystemService(AudioManager.class);
  }
  void bind(int id,Uri original,File processed,double a,double b,boolean match,
            MasterAnalysis.ClipLevels blocksA,MasterAnalysis.ClipLevels blocksB){
   release();this.id=id;this.match=match;lufsA=a;lufsB=b;dual=processed!=null;
   this.blocksA=blocksA;this.blocksB=blocksB;
   selected=requested=dual?1:0;
   try{
    if(dual&&(!processed.isFile()||processed.length()==0))throw new IllegalArgumentException("Файл мастера недоступен.");
    make(0,original);
    if(dual)make(1,Uri.fromFile(processed));
    worker.postDelayed(readyWatch,PREPARE_WATCHDOG_MS);
   }catch(Exception e){fail("Не удалось открыть оригинал или мастер. Проверь доступ к обоим файлам.");}
  }
  private void make(int side,Uri source)throws Exception{
   MediaPlayer p=new MediaPlayer();player[side]=p;
   p.setAudioAttributes(attributes);
   p.setOnPreparedListener(q->{if(player[side]==q)prepared(side);});
   p.setOnSeekCompleteListener(q->{if(player[side]==q)seekComplete(side);});
   p.setOnCompletionListener(q->{if(player[side]==q&&ready&&playing&&side==selected)finishPlayback();});
   p.setOnErrorListener((q,what,extra)->{
    if(player[side]==q)fail(side==0?"Плеер не смог открыть оригинал.":"Плеер не смог открыть мастер.");
    return true;
   });
   if("file".equals(source.getScheme())) p.setDataSource(source.getPath());
   else p.setDataSource(app,source);
   p.prepareAsync();
  }
  private void prepared(int side){
   prepared[side]=true;
   if(!prepared[0]||(dual&&!prepared[1]))return;
   worker.removeCallbacks(readyWatch);
   try{
    duration=dual?Math.min(player[0].getDuration(),player[1].getDuration()):player[0].getDuration();
    if(duration<=0){fail("Не удалось определить время обеих версий.");return;}
    ready=true;applyVolumes();report(null);
   }catch(IllegalStateException e){fail("Не удалось подготовить сравнение.");}
  }
  void toggle(){
   if(!ready)return;
   if(wantPlay||playing){pause();return;}
   wantPlay=true;
   if(atEnd){atEnd=false;seek(0);}
   else if(!seeking&&correcting<0)start();
   else report(null);
  }
  void pause(){
   wantPlay=false;excerpt=null;
   if(ready){
    if(playing)position=pos(selected);
    pausePair();abandonFocus();report(null);
   }
  }
  void audition(){
   if(!ready||!dual)return;
   if(excerpt!=null){pause();return;}
   int cursor=playing?pos(selected):position;
   if(cursor==0&&!cursorChosen&&blocksA!=null)
    cursor=blocksA.firstPassage(Excerpt.LENGTH,duration,lufsA);
   excerpt=Excerpt.at(cursor,duration,blocksA,blocksB,lufsA,lufsB);
   selected=requested=0;wantPlay=true;
   move(excerpt.from());
  }
  private void start(){
   if(!ready||!wantPlay||seeking||correcting>=0)return;
   if(!acquireFocus()){
    wantPlay=false;excerpt=null;report("Не удалось получить аудиофокус. Останови другой плеер и попробуй снова.");return;
   }
   try{
    applyVolumes();
    player[selected].start();if(dual)player[1-selected].start();
    playing=true;lastResync=SystemClock.elapsedRealtime();
    worker.removeCallbacks(tick);worker.post(tick);report(null);
   }catch(IllegalStateException e){fail("Не получилось запустить обе дорожки.");}
  }
  private boolean acquireFocus(){
   if(focus!=null)return true;
   if(audio==null)return false;
   final int token=++focusGeneration;
   AudioFocusRequest req=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
    .setAudioAttributes(attributes).setWillPauseWhenDucked(true)
    .setOnAudioFocusChangeListener(change->{if(change<0&&focus!=null&&token==focusGeneration)pause();},worker).build();
   if(audio.requestAudioFocus(req)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED)return false;
   focus=req;return true;
  }
  private void abandonFocus(){
   ++focusGeneration;
   if(focus!=null){audio.abandonAudioFocusRequest(focus);focus=null;}
  }
  private void pausePair(){
   worker.removeCallbacks(tick);
   if(playing){
    for(MediaPlayer p:player)if(p!=null)try{p.pause();}catch(IllegalStateException ignored){}
   }
   playing=false;
  }
  void match(boolean enable){match=enable;if(ready)applyVolumes();}
  private void applyVolumes(){
   if(!ready)return;
   // Mute the old side first, so A and B can't momentarily sum.
   if(dual)player[1-selected].setVolume(0,0);
   float gain=excerpt==null?Levels.multiplier(match,lufsA,lufsB,selected)
     :Levels.multiplier(match,excerpt.a(),excerpt.b(),selected);
   player[selected].setVolume(gain,gain);
  }
  void select(int side){
   if(!ready||side<0||side>1||(!dual&&side==1))return;
   excerpt=null;
   requested=side;
   if(correcting>=0)return;
   if(playing&&selected!=side&&Levels.drift(pos(side),pos(selected),80)){
    correct(side,pos(selected));return;
   }
   selected=requested;applyVolumes();report(null);
  }
  void seek(int time){
   if(!ready)return;
   cursorChosen=true;excerpt=null;move(time);
  }
  private void move(int time){
   time=Levels.clamp(time,duration);
   atEnd=false;queued=time;
   pausePair();
   if(!seeking&&correcting<0)seekQueued();
   else report(null);
  }
  private void seekQueued(){
   if(queued<0)return;
   int t=queued;queued=-1;position=t;
   if(t>=duration){
    atEnd=true;wantPlay=false;abandonFocus();report(null);return;
   }
   seeking=true;waiting[0]=true;waiting[1]=dual;
   worker.removeCallbacks(seekWatch);worker.postDelayed(seekWatch,SEEK_WATCHDOG_MS);
   try{
    player[0].seekTo(t,MediaPlayer.SEEK_CLOSEST);
    if(dual)player[1].seekTo(t,MediaPlayer.SEEK_CLOSEST);
    report(null);
   }catch(IllegalStateException e){fail("Не получилось перемотать обе дорожки.");}
  }
  private void seekComplete(int side){
   if(correcting==side){
    correcting=-1;worker.removeCallbacks(seekWatch);
    selected=requested;applyVolumes();
    if(queued>=0){seekQueued();return;}
    if(wantPlay&&!playing)start();else report(null);
    return;
   }
   if(!seeking)return;
   waiting[side]=false;
   if(waiting[0]||waiting[1])return;
   seeking=false;worker.removeCallbacks(seekWatch);
   if(queued>=0){seekQueued();return;}
   if(wantPlay)start();else report(null);
  }
  private void correct(int side,int t){
   correcting=side;lastResync=SystemClock.elapsedRealtime();
   worker.removeCallbacks(seekWatch);worker.postDelayed(seekWatch,SEEK_WATCHDOG_MS);
   try{player[side].seekTo(t,MediaPlayer.SEEK_CLOSEST);}
   catch(IllegalStateException e){fail("Не удалось синхронизировать дорожки.");}
  }
  private int pos(int side){
   try{return Levels.clamp(player[side].getCurrentPosition(),duration);}
   catch(IllegalStateException e){return position;}
  }
  private void tick(){
   if(!ready||!playing)return;
   position=pos(selected);
   int end=excerpt==null?duration:excerpt.to();
   if(position>=end){finishPlayback();return;}
   if(dual&&excerpt==null&&correcting<0&&SystemClock.elapsedRealtime()-lastResync>1200&&Levels.drift(position,pos(1-selected),110))
    correct(1-selected,position);
   if(ready&&playing){report(null);worker.postDelayed(tick,Math.min(100,Math.max(10,end-position)));}
  }
  private void finishPlayback(){
   if(excerpt!=null){
    // Both sides seek to the same point. Stop after B and leave the cursor ready for a replay.
    int from=excerpt.from();
    if(selected==0){selected=requested=1;}
    else {excerpt=null;wantPlay=false;pausePair();abandonFocus();}
    move(from);return;
   }
   wantPlay=false;atEnd=true;position=duration;
   pausePair();abandonFocus();report(null);
  }
  private void prepareTimedOut(){if(!ready)fail("Долго не удаётся открыть один из файлов.");}
  private void seekTimedOut(){if(seeking||correcting>=0)fail("Дорожки не ответили на перемотку. Открой сравнение заново.");}
  private void report(String note){
   sink.accept(new State(id,ready,playing||((seeking||correcting>=0)&&wantPlay),seeking||correcting>=0,selected,position,duration,note,excerpt!=null));
  }
  private void fail(String note){int old=id;release();id=old;report(note);}
  void release(){
   pausePair();abandonFocus();
   worker.removeCallbacks(readyWatch);worker.removeCallbacks(seekWatch);
   for(int i=0;i<2;i++){
    MediaPlayer p=player[i];player[i]=null;
    prepared[i]=false;waiting[i]=false;
    if(p!=null){p.setOnPreparedListener(null);p.setOnSeekCompleteListener(null);p.setOnCompletionListener(null);p.setOnErrorListener(null);p.release();}
   }
   ready=playing=wantPlay=seeking=atEnd=cursorChosen=false;
   excerpt=null;blocksA=blocksB=null;
   id=queued=correcting=-1;duration=position=selected=requested=0;
  }
 }

 private static final class Plot extends View {
  private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  private double[] a,b;
  private float position;
  private int active;
  Plot(Context c){
   super(c);
   setContentDescription("Волна оригинала и мастера");
  }
  void replace(double[] a,double[] b){this.a=a;this.b=b;invalidate();}
  void setPosition(float position){if(this.position!=position){this.position=position;invalidate();}}
  void setSelectedVersion(int active){if(this.active!=active){this.active=active;invalidate();}}
  @Override protected void onDraw(Canvas c){
   super.onDraw(c);
   float in=Home.px(getContext(),10),w=getWidth()-in*2,h=getHeight();
   if(w<=0||h<=0)return;
   p.setColor(Home.CARD);c.drawRoundRect(0,0,getWidth(),h,in,in,p);
   if((a==null||a.length==0)&&(b==null||b.length==0)){
    p.setColor(Home.SUBTLE);p.setTextSize(Home.px(getContext(),12));c.drawLine(in,h/2,in+w,h/2,p);return;
   }
   drawWave(c,in,w,h);
  }
  private void drawWave(Canvas c,float in,float w,float h){
   float mid=h/2,peak=mid-in;
   p.setColor(Home.BORDER);p.setStrokeWidth(1);c.drawLine(in,mid,in+w,mid,p);
   if(active==0){
    envelope(c,b,in,w,mid,peak,0x7770ecdd);envelope(c,a,in,w,mid,peak,A_COLOR);
   }else{
    envelope(c,a,in,w,mid,peak,0x77a4bded);envelope(c,b,in,w,mid,peak,B_COLOR);
   }
   p.setColor(Color.WHITE);p.setStrokeWidth(Home.px(getContext(),1));
   float x=in+w*position;c.drawLine(x,in,x,h-in,p);
  }
  private void envelope(Canvas c,double[] v,float in,float w,float mid,float peak,int color){
   if(v==null||v.length==0)return;
   int columns=Math.min((int)Math.max(1,w/2),v.length);
   p.setColor(color);p.setStrokeWidth(1.5f);
   for(int i=0;i<columns;i++){
    int from=i*v.length/columns,to=(i+1)*v.length/columns;
    double m=0;
    for(int j=from;j<to;j++)if(Double.isFinite(v[j]))m=Math.max(m,v[j]);
    float y=(float)Math.min(1,m)*peak,x=in+w*(i+.5f)/columns;
    c.drawLine(x,mid-y,x,mid+y,p);
   }
  }
 }

 /** Renders measured, time-indexed FFT bands from the selected version. No mic or capture permission. */
 private static final class LiveSpectrum extends View {
  private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  private final double[] drawn=new double[MasterAnalysis.BAND_LABELS.length];
  private final String[] ticks={"60","120","250","500","1k","2k","4k","8k","12k","+"};
  private MasterAnalysis.SpectrumTimeline a,b;
  private long checkedAt;
  private int selected,position;
  private boolean running;
  LiveSpectrum(Context c){super(c);setContentDescription("Спектр выбранной версии по частотным полосам");}
  void replace(MasterAnalysis.SpectrumTimeline a,MasterAnalysis.SpectrumTimeline b){
   this.a=a;this.b=b;
   java.util.Arrays.fill(drawn,0);
   update(0,0,false);
  }
  void update(int selected,int position,boolean running){
   this.selected=selected;this.position=position;this.running=running;
   checkedAt=SystemClock.elapsedRealtime();invalidate();
  }
  @Override protected void onDraw(Canvas c){
   super.onDraw(c);
   float pad=Home.px(getContext(),9),w=getWidth()-2*pad,h=getHeight();
   if(w<=0||h<=pad*3)return;
   float bottom=h-pad*2.6f,step=w/drawn.length;
   p.setColor(Home.CARD);c.drawRoundRect(0,0,getWidth(),h,pad,pad,p);
   p.setColor(Home.BORDER);p.setStrokeWidth(1);
   c.drawLine(pad,bottom,pad+w,bottom,p);
   c.drawLine(pad,bottom*.52f,pad+w,bottom*.52f,p);
   MasterAnalysis.SpectrumTimeline series=selected==0?a:b;
   int t=position+(running?(int)Math.min(130,SystemClock.elapsedRealtime()-checkedAt):0);
   for(int i=0;i<drawn.length;i++){
    double db=series==null?-90:series.dbAt(t,i);
    double target=Math.max(0,Math.min(1,(db+80)/72));
    drawn[i]=running?drawn[i]+(target-drawn[i])*(target>drawn[i]?.66:.26):target;
    float x=pad+step*i,top=bottom-(float)drawn[i]*(bottom-pad);
    p.setColor(selected==0?A_COLOR:B_COLOR);
    c.drawRoundRect(x+step*.16f,top,x+step*.84f,bottom,2,2,p);
    if(step>Home.px(getContext(),26)||i%2==0){
     p.setColor(Home.SUBTLE);p.setTextSize(Home.px(getContext(),10));
     c.drawText(ticks[i],x+step*.5f-p.measureText(ticks[i])*.5f,h-pad*.75f,p);
    }
   }
   if(running&&isShown())postInvalidateDelayed(33);
  }
 }
}
