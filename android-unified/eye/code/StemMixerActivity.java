package com.andrikmetal.eyelocal;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class StemMixerActivity extends Activity {
 static final int PAPER=0xff0a1219,CARD=0xff141e27,EDGE=0xff2a3844,TEXT=0xffe9f1f3,DIM=0xffa4b5c3,AQUA=0xff68ddd0;
 static final int[] INK={0xff83e7d4,0xfffdac75,0xffffa794,0xff98a8ff,0xffdab0f6,0xffa0cf86};
 static final String[] TAG={"VOX","GTR","DRM","BAS","KEY","AUX"};
 private static final int SPLIT=18,INSERT=24,IMPORT=30,IMPORT_SCNET=51,IMPORT_SPLEETER=52;
 private final Handler h=new Handler(Looper.getMainLooper());
 private final ExecutorService work=Executors.newSingleThreadExecutor();
 private StemSession session; private StemSession.Lane[] lanes;
 private volatile StemMix.Levels levels; private final float[] db=new float[6];private final boolean[] muted=new boolean[6];
 private int solo=-1;private long cursor=0,end=0;private final StemTransport transport=new StemTransport();
 private AtomicBoolean job;private boolean dead;private Uri suggested;
 private LinearLayout stack,body,controls;private TextView clk,msg;private Button play,whole,cancel;
 private ProgressBar jobProgress;private ScrollView scroll;private final Wave[] band=new Wave[7];
 private final Button[] soloBtn=new Button[6],muteBtn=new Button[6];private final TextView[] gainText=new TextView[6];
 private AudioManager am;private AudioFocusRequest focus;
 private final Runnable tick=new Runnable(){public void run(){if(dead)return;if(transport.running){cursor=transport.frame;paintTime();}h.postDelayed(this,85);}};
 @Override public void onCreate(Bundle b){super.onCreate(b);wide=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;session=new StemSession(this);suggested=getIntent().getData();
  am=getSystemService(AudioManager.class);focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
    .setAudioAttributes(transport.attrs).setOnAudioFocusChangeListener(change->{if(change<0)pause();},h).build();
  var ui=getSharedPreferences("stemMixerView152",0);simple=ui.contains("simple")?ui.getBoolean("simple",true):!StemSession.has(session.load());if(!ui.contains("simple"))setSimple(simple);
  if(b!=null){simple=b.getBoolean("simple",simple);pendingSplitMode=b.getInt("pendingSplitMode",4);manualLanes=b.getBoolean("manualLanes");cursor=b.getLong("frame");solo=b.getInt("solo",-1);active=b.getInt("active",0);markA=b.getLong("a",-1);markB=b.getLong("b",-1);span=b.getLong("span",Long.MAX_VALUE);origin=b.getLong("origin",0);insertLane=b.getInt("insertLane",-1);insertAt=b.getLong("insertAt",0);}
  stack=col();stack.setBackgroundColor(PAPER);setContentView(stack);
  stack.setOnApplyWindowInsetsListener((v,in)->{Insets s=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(s.left,s.top,s.right,s.bottom);return in;});
  stack.requestApplyInsets();refresh();h.post(tick);
 }
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putBoolean("simple",simple);b.putInt("pendingSplitMode",pendingSplitMode);b.putBoolean("manualLanes",manualLanes);b.putLong("frame",cursor);b.putInt("solo",solo);b.putInt("active",active);b.putLong("a",markA);b.putLong("b",markB);b.putLong("span",span);b.putLong("origin",origin);b.putInt("insertLane",insertLane);b.putLong("insertAt",insertAt);}
 @Override public void onConfigurationChanged(android.content.res.Configuration config){super.onConfigurationChanged(config);
  boolean next=config.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;if(next==wide||stack==null||lanes==null)return;
  String status=msg==null?"":msg.getText().toString();boolean ind=jobProgress==null||jobProgress.isIndeterminate();int n=jobProgress==null?0:jobProgress.getProgress();
  wide=next;if(transport.running)cursor=transport.frame;buildConsole(0);hint(status);
  // Rebuild only Views. No decode, model run, PCM reopen, focus request or transaction on rotation.
  if(job!=null){enabled(body,false);enabled(controls,false);jobProgress.setIndeterminate(ind);if(!ind)jobProgress.setProgress(n);
   jobProgress.setVisibility(View.VISIBLE);cancel.setVisibility(View.VISIBLE);}
 }
 @Override protected void onStop(){pause();super.onStop();}
 @Override protected void onDestroy(){dead=true;h.removeCallbacks(tick);if(job!=null)job.set(true);transport.close();work.shutdownNow();peaksWork.shutdownNow();super.onDestroy();}
 private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
 private LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
 private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 private void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
 private void skin(View v,int fill,int outline,int rad){GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setStroke(dp(1),outline);g.setCornerRadius(dp(rad));v.setBackground(g);}
 private TextView label(String t,float size,int ink,boolean bold){TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setTextColor(ink);
  v.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));v.setGravity(Gravity.CENTER_VERTICAL);return v;}
 private Button btn(String t,int ink,Runnable action){Button b=new Button(this);b.setAllCaps(false);b.setText(t);b.setTextColor(ink);b.setTextSize(13);b.setTypeface(Typeface.DEFAULT_BOLD);
  b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setMinimumHeight(0);pad(b,4,0);skin(b,0xff1a2731,EDGE,8);
  b.setOnClickListener(v->action.run());return b;}
 private void w(LinearLayout l,View v,int x,int y){l.addView(v,new LinearLayout.LayoutParams(x<0?x:dp(x),y<0?y:dp(y)));}
 private void fill(LinearLayout r,View v,int y){r.addView(v,new LinearLayout.LayoutParams(0,y<0?y:dp(y),1));}
 private void gap(LinearLayout row,int x){w(row,new View(this),x,1);}
 private void vgap(LinearLayout c,int y){w(c,new View(this),1,y);}
 private boolean simple;
 private SeekBar simpleSeek;private boolean scrubbing;private String sourceTitle="";
 private final SeekBar[] simpleFaders=new SeekBar[6];
 private void setSimple(boolean value){simple=value;getSharedPreferences("stemMixerView152",0).edit().putBoolean("simple",value).apply();}
 private void switchView(boolean value){if(job!=null||simple==value)return;if(transport.running)cursor=transport.frame;setSimple(value);scrubbing=false;buildConsole(0);}
 private String songTitle(){String key=session.prefs.getString("source_key","");StemLibrary.Entry entry=StemLibrary.validKey(key)?session.library.get(key):null;
  if(entry!=null&&!Compat166.blank(entry.title()))return entry.title();
  String first="";int n=0;for(int i=0;i<6;i++)if(hasLane(i)){n++;if(first.isEmpty()&&!Compat166.blank(lanes[i].name()))first=lanes[i].name();}
  if(n==0)return "Выбери песню";if(first.isEmpty())return "Микс из фрагментов";return n==1||session.hasAutomaticMix()?first:first+"  +"+(n-1);
 }
 private void resetFaders(){if(job!=null||end<=0)return;new AlertDialog.Builder(this).setTitle("Сбросить уровни?")
   .setMessage("Все фейдеры станут на 0 дБ, Mute и Solo выключатся. Правки на таймлайне останутся.")
   .setNegativeButton("Отмена",null).setPositiveButton("Сбросить",(d,v)->{solo=-1;for(int i=0;i<6;i++)if(hasLane(i)){
     db[i]=0;muted[i]=false;session.setGain(i,0);session.setMute(i,false);if(simpleFaders[i]!=null)simpleFaders[i].setProgress(240);}
    sync();hint("Уровни сброшены. Монтаж сохранён.");}).show();}
 private void buildSimple(int offset){
  stack.removeAllViews();Arrays.fill(laneRows,null);Arrays.fill(icons,null);Arrays.fill(band,null);Arrays.fill(soloBtn,null);Arrays.fill(muteBtn,null);Arrays.fill(gainText,null);Arrays.fill(simpleFaders,null);
  inspector=null;selText=null;undo=redo=paste=null;overview=null;simpleSeek=null;scrubbing=false;
  LinearLayout bar=row();pad(bar,10,2);w(stack,bar,-1,50);Button back=btn("‹",TEXT,this::back);back.setContentDescription("Назад");w(bar,back,40,42);gap(bar,8);
  LinearLayout branding=col();fill(bar,branding,-2);w(branding,label("ANDRIK   /   AUDIO LAB",9,AQUA,true),-1,-2);w(branding,label("Микшер",20,TEXT,true),-1,-2);
  Button adv=btn("Монтаж ▸",AQUA,()->switchView(false));adv.setContentDescription("Открыть монтажный стол");w(bar,adv,87,38);gap(bar,5);
  Button info=btn("⋯",DIM,this::modelInfo);info.setContentDescription("Информация о разделении и модели");w(bar,info,39,38);
  LinearLayout dock=stack;if(wide){dock=row();dock.setGravity(Gravity.TOP);stack.addView(dock,new LinearLayout.LayoutParams(-1,0,1));}
  controls=col();pad(controls,9,6);skin(controls,0xff12212d,EDGE,10);
  if(wide){ScrollView playerScroll=new ScrollView(this);w(dock,playerScroll,Math.max(207,Math.min(295,getResources().getConfiguration().screenWidthDp/3)),-1);playerScroll.addView(controls);}
  else{LinearLayout frame=col();pad(frame,10,2);w(stack,frame,-1,-2);w(frame,controls,-1,-2);}
  w(controls,label("ТРЕК   /   "+sessionMode(),10,AQUA,true),-1,18);TextView title=label(sourceTitle,16,TEXT,true);styleText(title,16);title.setContentDescription("Название трека: "+sourceTitle);w(controls,title,-1,25);
  overview=new Wave(-2);w(controls,overview,-1,wide?35:34);simpleSeek=new SeekBar(this);simpleSeek.setContentDescription("Перемотка песни");simpleSeek.setMax(10000);simpleSeek.setProgressTintList(ColorStateList.valueOf(AQUA));simpleSeek.setThumbTintList(ColorStateList.valueOf(AQUA));state(simpleSeek,end>0);w(controls,simpleSeek,-1,32);
  simpleSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){scrubbing=true;}
   public void onProgressChanged(SeekBar s,int p,boolean u){if(u&&job==null){long f=Math.round(end*p/10000d);if(scrubbing)clk.setText(time(f)+" / "+time(end));else seek(f);}}
   public void onStopTrackingTouch(SeekBar s){scrubbing=false;seek(Math.round(end*s.getProgress()/10000d));}});
  LinearLayout tr=row();w(controls,tr,-1,42);play=btn("▶",AQUA,this::toggle);play.setContentDescription("Воспроизвести или поставить на паузу");w(tr,play,44,38);gap(tr,7);
  clk=label("",13,TEXT,true);clk.setTypeface(Typeface.MONOSPACE);fill(tr,clk,38);whole=btn("Весь микс",AQUA,()->{solo=-1;sync();});w(tr,whole,80,37);
  LinearLayout sessions=row();vgap(controls,4);w(controls,sessions,-1,39);Button next=btn("＋ Новая песня",AQUA,this::split);next.setContentDescription("Разделить MP3 / WAV  ·  ИИ");fill(sessions,next,37);gap(sessions,4);
  Button lib=btn("Готовые",AQUA,this::savedSongs);lib.setContentDescription("Готовые партии");fill(sessions,lib,37);if(!wide){gap(sessions,4);Button reset=btn("Сброс",DIM,this::resetFaders);reset.setContentDescription("Сбросить уровни микшера");state(reset,end>0);w(sessions,reset,65,37);}
  if(wide){Button reset=btn("↶  Сброс уровней",DIM,this::resetFaders);reset.setContentDescription("Сбросить уровни микшера");state(reset,end>0);vgap(controls,4);w(controls,reset,-1,34);}
  scroll=new ScrollView(this);dock.addView(scroll,wide?new LinearLayout.LayoutParams(0,-1,1):new LinearLayout.LayoutParams(-1,0,1));body=col();pad(body,10,5);scroll.addView(body);
  int count=0;for(int i=0;i<6;i++)if(hasLane(i))count++;w(body,label(count==0?"ПАРТИИ":"ПАРТИИ   /   "+count,10,DIM,true),-1,22);
  for(int i=0;i<6;i++)if(visibleLane(i))simpleLane(i);
  LinearLayout foot=col();pad(foot,9,4);foot.setBackgroundColor(0xff101b24);w(stack,foot,-1,-2);
  LinearLayout out=row();w(foot,out,-1,40);Button save=btn("↓  Сохранить микс · WAV",AQUA,()->export(-1));save.setContentDescription("Экспорт микса · WAV");state(save,end>0);fill(out,save,37);
  cancel=btn("Отмена",0xfffba996,()->{if(job!=null){job.set(true);hint("Отменяю…");}});gap(out,5);w(out,cancel,76,37);cancel.setVisibility(View.GONE);
  msg=label(end==0?"1. Нажмите «Новая песня». 2. Выберите способ разделения. 3. Настройте уровни и сохраните микс.":"Нажми инструмент для Mute. Solo оставляет одну партию.",11,DIM,false);msg.setMaxLines(2);w(foot,msg,-1,-2);
  jobProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);jobProgress.setMax(100);jobProgress.setProgressTintList(ColorStateList.valueOf(AQUA));jobProgress.setIndeterminateTintList(ColorStateList.valueOf(AQUA));jobProgress.setVisibility(View.GONE);w(foot,jobProgress,-1,5);
  sync();paintTime();scroll.post(()->{if(!dead&&simple)scroll.scrollTo(0,offset);});
 }
 private void simpleLane(int i){boolean loaded=hasLane(i);LinearLayout card=row();pad(card,5,1);skin(card,CARD,EDGE,8);w(body,card,-1,loaded?65:44);vgap(body,4);
  StemInstrumentIcon icon=new StemInstrumentIcon(this,i,INK[i]);icons[i]=icon;w(card,icon,40,40);gap(card,4);
  icon.setContentDescription(loaded?"Заглушить: "+laneName(i):"Добавить файл: "+laneName(i));icon.setOnClickListener(v->{if(job!=null)return;if(!loaded){active=i;picker(IMPORT+i);return;}muted[i]=!muted[i];session.setMute(i,muted[i]);sync();});
  LinearLayout lane=col();fill(card,lane,-2);LinearLayout top=row();w(lane,top,-1,loaded?30:37);TextView title=label(laneName(i),15,INK[i],true);fill(top,title,30);
  if(!loaded){Button add=btn("+ Файл",INK[i],()->{active=i;picker(IMPORT+i);});w(top,add,67,34);return;}
  gainText[i]=label("",12,TEXT,true);gainText[i].setGravity(Gravity.CENTER);w(top,gainText[i],60,30);
  soloBtn[i]=btn("Solo",INK[i],()->{if(job!=null)return;solo=solo==i?-1:i;sync();});soloBtn[i].setContentDescription("Соло: "+laneName(i));w(top,soloBtn[i],42,28);
  SeekBar f=new SeekBar(this);simpleFaders[i]=f;f.setContentDescription("Громкость: "+laneName(i));f.setMax(360);f.setProgress(Math.round((db[i]+24)*10));f.setProgressTintList(ColorStateList.valueOf(INK[i]));f.setThumbTintList(ColorStateList.valueOf(INK[i]));w(lane,f,-1,31);
  f.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}
   public void onProgressChanged(SeekBar s,int p,boolean u){if(u&&job==null){db[i]=(p-240)/10f;session.setGain(i,db[i]);sync();}}});
  gap(card,6);Button dl=btn("↓",INK[i],()->export(i));dl.setTextSize(20);dl.setContentDescription("Сохранить WAV: "+laneName(i));w(card,dl,42,42);
 }
 private boolean wide,manualLanes,showSix;private int toolIndex;private int active=0,insertLane=-1;private long markA=-1,markB=-1,origin=0,span=Long.MAX_VALUE,insertAt;
 private StemEdits.Clip copied;private StemEdits.Plan plan;
 private final StemInstrumentIcon[] icons=new StemInstrumentIcon[6];
 private final ExecutorService peaksWork=Executors.newSingleThreadExecutor();
 private final Map<File,byte[]> fine=new HashMap<>();private final Set<File> pendingFine=new HashSet<>(),wantedFine=new HashSet<>();
 private final long[] baseFrames=new long[6];private long waveGeneration=0;private Wave overview;private final LinearLayout[] laneRows=new LinearLayout[6];private LinearLayout inspector;private TextView selText;private Button undo,redo,paste;
 private boolean sixLanes(){return showSix;}
 private boolean visibleLane(int i){return baseLane(i)||sixLanes()||hasLane(i);}
 private int visibleCount(){int n=0;for(int i=0;i<6;i++)if(visibleLane(i))n++;return n;}
 private boolean selection(){return markA>=0&&markB>markA;}
 private boolean hasLane(int i){if(lanes[i].file()!=null)return true;for(var c:plan.clips())if(c.lane()==i)return true;return false;}
 private boolean rangeMuted(int i){if(!selection())return false;for(var r:plan.regions())if(r.lane()==i&&r.from()==markA&&r.to()==markB&&r.kind()==StemEdits.Kind.MUTE)return true;return false;}
 private static String precise(long f){long ms=Math.round(f*1000d/StemMix.RATE);return String.format(Locale.ROOT,"%d:%02d.%03d",ms/60000,ms/1000%60,ms%1000);}
 private void styleText(TextView t,float size){t.setTextSize(size);t.setMaxLines(1);t.setEllipsize(android.text.TextUtils.TruncateAt.END);}
 private void hint(String s){if(msg!=null)msg.setText(s);}
 private void state(View v,boolean yes){if(v!=null){v.setEnabled(yes);v.setAlpha(yes?1:.40f);}}
 private Button tool(LinearLayout r,String image,String caption,String desc,Runnable a){
  Button t=btn(image+"\n"+caption,TEXT,a);android.text.SpannableString s=new android.text.SpannableString(image+"\n"+caption);
  s.setSpan(new android.text.style.RelativeSizeSpan(1.65f),0,image.length(),0);s.setSpan(new android.text.style.ForegroundColorSpan(AQUA),0,image.length(),0);
  t.setText(s);t.setTextSize(10.5f);t.setGravity(Gravity.CENTER);t.setMaxLines(2);t.setContentDescription(desc);t.setIncludeFontPadding(false);
  if(wide){if(toolIndex++%4==0){LinearLayout line=row();w(r,line,-1,43);}LinearLayout line=(LinearLayout)r.getChildAt(r.getChildCount()-1);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(41),1);lp.setMargins(dp(1),0,dp(1),0);line.addView(t,lp);
  }else{w(r,t,53,48);gap(r,4);}return t;
 }
 private void refresh(){
  int offset=scroll==null?0:scroll.getScrollY();lanes=session.load();plan=session.edits();currentSplitMode=session.activeSpleeterStems();if(currentSplitMode==0)currentSplitMode=4;showSix=manualLanes||currentSplitMode==4&&(hasLane(1)||hasLane(4)||(!session.hasAutomaticMix()&&StemSession.has(lanes)));end=session.editedDuration(lanes);cursor=Math.min(cursor,end);
  if(markA>end)markA=-1;if(markB>end)markB=-1;
  for(int i=0;i<6;i++){db[i]=lanes[i].db();muted[i]=lanes[i].mute();baseFrames[i]=lanes[i].file()==null?0:lanes[i].file().length()/8;}
  if(solo>=0&&(solo>=6||!hasLane(solo)))solo=-1;
  if(active<0||active>5||!visibleLane(active))active=0;
  if(!hasLane(active)&&end>0){for(int i=0;i<6;i++)if(hasLane(i)){active=i;break;}}
  if(span==Long.MAX_VALUE||span<=1||span>end)span=Math.max(1,end);origin=Math.max(0,Math.min(origin,end-span));
  sourceTitle=songTitle();waveGeneration++;buildConsole(offset);
 }
 private void buildConsole(int offset){
  if(simple){buildSimple(offset);return;}schedulePeaks();simpleSeek=null;scrubbing=false;Arrays.fill(simpleFaders,null);final boolean land=wide;toolIndex=0;
  stack.removeAllViews();LinearLayout bar=row();pad(bar,10,land?0:3);w(stack,bar,-1,land?44:50);
  Button back=btn("‹",TEXT,this::back);back.setContentDescription("Назад");w(bar,back,40,42);gap(bar,10);
  LinearLayout name=col();fill(bar,name,-2);w(name,label("ANDRIK  /  "+sessionMode(),land?8:10,AQUA,true),-1,-2);w(name,label("Монтаж партий",land?16:20,TEXT,true),-1,-2);
  Button switcher=btn("Микшер",AQUA,()->switchView(true));switcher.setContentDescription("Открыть простой микшер");w(bar,switcher,61,38);gap(bar,4);
  Button export=btn("WAV ↑",AQUA,()->export(-1));export.setContentDescription("Экспорт микса · WAV");state(export,end>0);w(bar,export,61,40);gap(bar,5);
  Button menu=btn("⋯",DIM,this::modelInfo);menu.setContentDescription("Информация о разделении и модели");w(bar,menu,40,40);
  controls=col();pad(controls,land?4:10,0);if(land){gap(bar,7);bar.addView(controls,new LinearLayout.LayoutParams(0,-2,1.35f));}else w(stack,controls,-1,-2);
  LinearLayout tr=row();w(controls,tr,-1,land?42:46);play=btn("▶",AQUA,this::toggle);play.setContentDescription("Воспроизвести или поставить на паузу");w(tr,play,44,40);gap(tr,8);
  clk=label("",15,TEXT,true);clk.setTypeface(Typeface.MONOSPACE);fill(tr,clk,42);
  whole=btn("Весь микс",AQUA,()->{solo=-1;sync();});w(tr,whole,82,40);
  LinearLayout dock=stack;if(land){dock=row();dock.setGravity(Gravity.TOP);stack.addView(dock,new LinearLayout.LayoutParams(-1,0,1));}
  scroll=new ScrollView(this);scroll.setFillViewport(false);dock.addView(scroll,land?new LinearLayout.LayoutParams(0,-1,1):new LinearLayout.LayoutParams(-1,0,1));body=col();pad(body,10,3);scroll.addView(body);
  LinearLayout summary=row();w(body,summary,-1,land?31:46);TextView master=label("МИКС",10,AQUA,true);master.setGravity(Gravity.CENTER);w(summary,master,46,land?29:44);
  overview=new Wave(-2);fill(summary,overview,land?29:44);
  LinearLayout ruler=row();w(body,ruler,-1,land?21:27);w(ruler,label(" ВРЕМЯ",9,DIM,true),46,land?21:27);band[6]=new Wave(-1);fill(ruler,band[6],land?21:26);
  Arrays.fill(laneRows,null);Arrays.fill(icons,null);Arrays.fill(band,0,6,null);
  for(int i=0;i<6;i++)if(visibleLane(i))channel(i);
  inspector=col();if(!land){vgap(body,5);w(body,inspector,-1,-2);}renderInspector();
  // Give spare portrait height to the waveforms, not the fixed hit-targets or bottom palette.
  scroll.addOnLayoutChangeListener((vv,l,t,r,b,ol,ot,orr,ob)->{if(b-t>0&&b-t!=ob-ot)sizeLanes(land?Math.max(dp(33),Math.min(dp(57),(b-t-dp(58))/visibleCount())):Math.max(dp(48),Math.min(dp(70),(b-t-dp(130))/visibleCount())));});
  LinearLayout foot=col();pad(foot,land?4:9,land?2:5);foot.setBackgroundColor(0xff101b24);
  if(land){ScrollView rail=new ScrollView(this);rail.setFillViewport(true);rail.setContentDescription("Панель монтажа справа");w(dock,rail,Math.max(207,Math.min(249,getResources().getConfiguration().screenWidthDp/3)), -1);rail.addView(foot);w(foot,inspector,-1,-2);}
  else w(stack,foot,-1,-2);
  LinearLayout selectionBar=row();w(foot,selectionBar,-1,land?39:30);selText=label("",land?10.5f:12,TEXT,true);fill(selectionBar,selText,land?38:27);
  Button exact=btn("Время…",AQUA,this::exactRange);exact.setContentDescription("Точный диапазон");w(selectionBar,exact,72,29);
  LinearLayout kit=land?col():row();if(land){w(foot,kit,-1,-2);}else{HorizontalScrollView tools=new HorizontalScrollView(this);tools.setHorizontalScrollBarEnabled(false);w(foot,tools,-1,55);tools.addView(kit);}kit.setGravity(Gravity.CENTER_VERTICAL);
  tool(kit,"A","Начало","Поставить начало A",()->setMark(true));tool(kit,"B","Конец","Поставить конец B",()->setMark(false));
  tool(kit,"↗","Вход","Нарастание в диапазоне",()->region(active,StemEdits.Kind.FADE_IN));
  tool(kit,"↘","Уход","Затухание в диапазоне",()->region(active,StemEdits.Kind.FADE_OUT));
  tool(kit,"▣","Копия","Копировать диапазон",this::copyRange);paste=tool(kit,"⊞","Вставка","Вставить у курсора",this::pasteAt);
  tool(kit,"＋","Файл","Наложить файл у курсора",this::insertFile);undo=tool(kit,"↶","Назад","Отменить правку",()->history(false));redo=tool(kit,"↷","Вперёд","Повторить правку",()->history(true));
  tool(kit,"×","Снять","Снять выделение",()->{markA=markB=-1;sync();});
  tool(kit,"⊕","Ближе","Увеличить шкалу",()->scaleWindow(2,cursor,.5));tool(kit,"⊖","Дальше","Уменьшить шкалу",()->scaleWindow(.5,cursor,.5));
  LinearLayout files=row();w(foot,files,-1,42);
  Button split=btn("✦  Разделить",AQUA,this::split);split.setContentDescription("Разделить MP3 / WAV  ·  ИИ");fill(files,split,37);gap(files,5);
  Button saved=btn("▤  Готовые",AQUA,this::savedSongs);saved.setContentDescription("Готовые партии");fill(files,saved,37);gap(files,5);
  cancel=btn("Отмена",0xfffba996,()->{if(job!=null){job.set(true);hint("Отменяю…");}});w(files,cancel,77,37);cancel.setVisibility(View.GONE);
  msg=label(end==0?"Раздели песню или добавь файл на дорожку.":"Выдели A–B и нажми инструмент слева, чтобы приглушить только этот фрагмент.",11,DIM,false);msg.setMaxLines(2);w(foot,msg,-1,-2);
  jobProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);jobProgress.setMax(100);jobProgress.setProgressTintList(ColorStateList.valueOf(AQUA));jobProgress.setIndeterminateTintList(ColorStateList.valueOf(AQUA));jobProgress.setVisibility(View.GONE);w(foot,jobProgress,-1,5);
  sync();paintTime();scroll.post(()->{if(!dead)scroll.scrollTo(0,offset);});
 }
 private int initialLaneHeight(){int h=getResources().getConfiguration().screenHeightDp;
  return wide?Math.max(33,Math.min(57,(h-108)/visibleCount())):Math.max(48,Math.min(70,(h-366)/visibleCount()));}
 private void sizeLanes(int pixels){for(int i=0;i<6;i++)if(laneRows[i]!=null){ViewGroup.LayoutParams lp=laneRows[i].getLayoutParams();
   if(lp.height!=pixels){lp.height=pixels;laneRows[i].setLayoutParams(lp);}ViewGroup.LayoutParams wp=band[i].getLayoutParams();if(wp.height!=pixels-dp(3)){wp.height=pixels-dp(3);band[i].setLayoutParams(wp);}}}
 private void channel(int i){LinearLayout r=row();laneRows[i]=r;w(body,r,-1,initialLaneHeight());StemInstrumentIcon icon=new StemInstrumentIcon(this,i,INK[i]);icons[i]=icon;w(r,icon,44,wide?-1:44);gap(r,2);
  icon.setContentDescription(hasLane(i)?"Заглушить: "+laneName(i):"Добавить файл: "+laneName(i));
  icon.setOnClickListener(v->{choose(i);if(!hasLane(i)){picker(IMPORT+i);return;}
   if(selection()){region(i,StemEdits.Kind.MUTE);return;}muted[i]=!muted[i];session.setMute(i,muted[i]);sync();hint((muted[i]?"Заглушена вся дорожка: ":"Включена дорожка: ")+laneName(i));});
  icon.setOnLongClickListener(v->{choose(i);if(hasLane(i))laneMenu(i);else picker(IMPORT+i);return true;});
  band[i]=new Wave(i);fill(r,band[i],initialLaneHeight()-3);
 }
 private void choose(int i){if(i<0||i>5||!visibleLane(i)||i==active)return;active=i;renderInspector();sync();}
 private void renderInspector(){
  if(inspector==null)return;inspector.removeAllViews();int i=active;LinearLayout line=row();pad(line,6,0);skin(line,CARD,EDGE,8);w(inspector,line,-1,wide?35:45);
  TextView title=label(laneName(i),13,INK[i],true);styleText(title,13);if(wide)fill(line,title,32);else w(line,title,64,43);
  Arrays.fill(gainText,null);Arrays.fill(soloBtn,null);Arrays.fill(muteBtn,null);
  if(hasLane(i)){soloBtn[i]=btn("Solo",INK[i],()->{solo=solo==i?-1:i;sync();});soloBtn[i].setContentDescription("Соло: "+laneName(i));w(line,soloBtn[i],42,36);
   LinearLayout gainLine=line;if(wide){gainLine=row();w(inspector,gainLine,-1,26);}
   gainText[i]=label("",10,INK[i],true);gainText[i].setGravity(Gravity.CENTER);w(gainLine,gainText[i],51,wide?26:36);
   SeekBar f=new SeekBar(this);f.setContentDescription("Громкость: "+laneName(i));f.setMax(72);f.setProgress(Math.round((db[i]+24)*2));f.setProgressTintList(ColorStateList.valueOf(INK[i]));f.setThumbTintList(ColorStateList.valueOf(INK[i]));fill(gainLine,f,wide?26:40);
   f.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){if(u){db[i]=p*.5f-24;session.setGain(i,db[i]);sync();}}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
   Button more=btn("⋯",DIM,()->laneMenu(i));more.setContentDescription("Действия: "+laneName(i));w(line,more,39,36);
  }else{Button add=btn("+  Добавить файл",INK[i],()->picker(IMPORT+i));fill(line,add,36);}
 }
 private void sync(){levels=new StemMix.Levels(db,muted,solo);waveGeneration++;
  for(int i=0;i<6;i++){
   if(gainText[i]!=null)gainText[i].setText(String.format(Locale.ROOT,"%+.1f дБ",db[i]));
   if(soloBtn[i]!=null){boolean s=solo==i;skin(soloBtn[i],s?INK[i]:0xff19252f,s?INK[i]:EDGE,7);soloBtn[i].setTextColor(s?PAPER:INK[i]);soloBtn[i].setSelected(s);}
   boolean on=solo>=0?solo==i:!muted[i];if(icons[i]!=null){icons[i].look(on,hasLane(i),i==active&&!simple,!simple&&rangeMuted(i));icons[i].setStateDescription(!hasLane(i)?"Пустая дорожка":!simple&&rangeMuted(i)?"Выделение заглушено":on?"Звучит":"Не звучит");}
  }
  whole.setText(solo<0?"Весь микс":"Снять Solo");whole.setSelected(solo<0);
  if(selText!=null)selText.setText(selection()?"A "+precise(markA)+(wide?"\nB ":"   B ")+precise(markB):markA>=0?"A "+precise(markA)+" · поставь B":"Весь трек · диапазон не выбран");
  state(undo,session.canUndoEdit());state(redo,session.canRedoEdit());state(paste,copied!=null&&copied.file().isFile());
  repaint();
 }
 private void repaint(){if(overview!=null)overview.invalidate();for(Wave v:band)if(v!=null)v.invalidate();}
 private void history(boolean forward){if(job!=null)return;pause();try{boolean ok=forward?session.redoEdit():session.undoEdit();if(ok){refresh();hint(forward?"Правка возвращена.":"Правка отменена.");}}catch(Exception e){hint(error(e));}}
 private static String error(Exception e){return e.getMessage()!=null?e.getMessage():"Не удалось сохранить правку.";}
 private void region(int i,StemEdits.Kind k){if(job!=null)return;if(!selection()){hint("Сначала отметь начало A и конец B.");return;}if(!hasLane(i)){hint("На этой дорожке ещё нет звука.");return;}pause();
  try{boolean restore=k==StemEdits.Kind.MUTE&&rangeMuted(i);session.addRegion(i,markA,markB,k);refresh();hint(laneName(i)+": "+(k==StemEdits.Kind.MUTE?(restore?"звук возвращён":"тишина"):k==StemEdits.Kind.FADE_IN?"нарастание":"затухание")+" · "+precise(markA)+" – "+precise(markB));}catch(Exception e){hint(error(e));}}
 private void setMark(boolean a){if(job!=null||end<=0)return;pause();if(a){markA=cursor;if(markB<=markA)markB=-1;}else if(markA<0||cursor<=markA){hint("Конец B должен быть правее начала A.");return;}else markB=cursor;sync();}
 private static long parseTime(String input){String t=input.trim().replace(',','.');if(!t.matches("(?:[0-9]+:)?[0-9]+(?:\\.[0-9]{1,3})?"))throw new IllegalArgumentException();
  String[] s=t.split(":");double x=Double.parseDouble(s[s.length-1]);if(s.length==2){if(x>=60)throw new IllegalArgumentException();x+=60*Double.parseDouble(s[0]);}return Math.round(x*StemMix.RATE);}
 private void exactRange(){if(job!=null||end<=0){hint("Сначала добавь аудио.");return;}pause();LinearLayout box=col();pad(box,18,3);
  EditText a=new EditText(this),b=new EditText(this);for(EditText t:new EditText[]{a,b}){t.setSingleLine(true);t.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);}
  a.setContentDescription("Начало диапазона");b.setContentDescription("Конец диапазона");long first=markA>=0?markA:Math.min(cursor,Math.max(0,end-1));a.setText(precise(first));b.setText(precise(selection()?markB:Math.min(end,first+2L*StemMix.RATE)));
  w(box,label("A · начало   (секунды или мин:сек.мс)",12,DIM,false),-1,-2);w(box,a,-1,46);w(box,label("B · конец",12,DIM,false),-1,-2);w(box,b,-1,46);
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Диапазон A–B").setView(box).setNegativeButton("Отмена",null).setPositiveButton("Выделить",null).create();d.show();d.getButton(-1).setOnClickListener(v->{try{long start=parseTime(a.getText().toString()),stop=parseTime(b.getText().toString());if(Math.abs(stop-end)<=22)stop=end;
   if(start<0||stop<=start||stop>end)throw new IllegalArgumentException();markA=start;markB=stop;seek(start);sync();d.dismiss();
   }catch(IllegalArgumentException ex){b.setError("Нужно: 0 ≤ A < B ≤ "+precise(end));}});
 }
 private void copyRange(){if(job!=null||!selection()||!hasLane(active)){hint("Выбери дорожку и диапазон A–B.");return;}int i=active;long a=markA,b=markB;
  run("Копирую фрагмент…",c->{copied=session.copyClip(i,a,b,c::get,this::report);return "Скопировано: "+laneName(i)+". Поставь курсор и нажми «Вставка».";},false);}
 private void pasteAt(){if(job!=null||copied==null)return;pause();try{session.pasteClip(active,cursor,copied);refresh();hint("Наложено у "+precise(cursor)+": "+laneName(active));}catch(Exception e){hint(error(e));}}
 private void insertFile(){if(job!=null)return;insertLane=active;insertAt=cursor;picker(INSERT);}
 private void scaleWindow(double factor,long anchor,double fx){if(end<=0||job!=null)return;long min=Math.min(end,Math.max(1,StemMix.RATE/2));span=Math.max(min,Math.min(end,Math.round(span/factor)));
  origin=Math.max(0,Math.min(end-span,anchor-(long)(span*Math.max(0,Math.min(1,fx)))));repaint();}
 private void schedulePeaks(){wantedFine.clear();for(var l:lanes)if(l.file()!=null)wantedFine.add(l.file());for(var c:plan.clips())wantedFine.add(c.clip().file());
  fine.keySet().retainAll(wantedFine);for(File f:wantedFine){if(fine.containsKey(f)||!pendingFine.add(f))continue;
   peaksWork.execute(()->{byte[] p=null;try{p=StemWaveDetail.get(f,()->Thread.currentThread().isInterrupted());}catch(Exception ignored){}final byte[] result=p;
    h.post(()->{pendingFine.remove(f);if(dead||!wantedFine.contains(f)||result==null)return;fine.put(f,result);waveGeneration++;repaint();});});}}
 static String time(long frame){long sec=frame/StemMix.RATE;return String.format(Locale.ROOT,"%d:%02d",sec/60,sec%60);}
 private void paintTime(){if(transport.running&&span<end&&(cursor<origin||cursor>=origin+span))origin=Math.max(0,Math.min(end-span,cursor-span/8));if(!scrubbing){clk.setText(time(cursor)+" / "+time(end));if(simpleSeek!=null)simpleSeek.setProgress(end<=0?0:(int)Math.round(cursor*10000d/end));}play.setText(transport.running?"Ⅱ":"▶");repaint();}
 private void pause(){if(transport.running)cursor=transport.frame;transport.stop();if(am!=null&&focus!=null)am.abandonAudioFocusRequest(focus);if(clk!=null)paintTime();}
 private void toggle(){if(job!=null)return;if(transport.running){pause();return;}if(end==0){msg.setText("Сначала добавь партии.");return;}
  if(cursor>=end)cursor=0;if(am!=null&&am.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){msg.setText("Аудиовыход занят.");return;}
  transport.start(StemSession.paths(lanes),cursor,plan,()->levels,(at,error)->{cursor=at;if(error!=null)msg.setText(error);if(am!=null)am.abandonAudioFocusRequest(focus);paintTime();});paintTime();}
 private void seek(long frame){if(job!=null)return;boolean playing=transport.running;pause();cursor=Math.max(0,Math.min(end,frame));paintTime();if(playing&&cursor<end)toggle();}
 private class Wave extends View {
  final int i;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final java.util.ArrayList<Path> shapes=new java.util.ArrayList<>();final java.util.ArrayList<Integer> inks=new java.util.ArrayList<>();
  final ScaleGestureDetector sg;final int slop;float downX,downY,lastX;boolean dragged,multi;long cached=-1,co,cs;int cw,ch;
  Wave(int lane){super(StemMixerActivity.this);i=lane;setClickable(true);setFocusable(true);
   setContentDescription(i==-2?"Общий обзор партий":i<0?"Шкала времени":"Волна и перемотка: "+laneName(i));
   slop=ViewConfiguration.get(StemMixerActivity.this).getScaledTouchSlop();sg=new ScaleGestureDetector(StemMixerActivity.this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
    @Override public boolean onScaleBegin(ScaleGestureDetector d){multi=true;return true;}
    @Override public boolean onScale(ScaleGestureDetector d){float fx=d.getFocusX()/Math.max(1,getWidth());long anchor=origin+(long)(span*fx);scaleWindow(d.getScaleFactor(),anchor,fx);return true;}
   });sg.setQuickScaleEnabled(false);
  }
  long o(){return i==-2?0:origin;}long s(){return i==-2?Math.max(1,end):Math.max(1,span);}
  float x(long at){return (float)((at-o())/(double)s()*getWidth());}
  private void sourceShape(int lane,File f,byte[] coarse,long fileFrom,long tlFrom,long len,float center,float maxH){
   if(len<=0||tlFrom>=o()+s()||tlFrom+len<=o())return;
   float x0=Math.max(0,x(tlFrom)),x1=Math.min(getWidth(),x(tlFrom+len));int li=Math.max(0,(int)x0),ri=Math.min(getWidth(),(int)Math.ceil(x1));if(ri<=li)return;
   byte[] detail=fine.get(f),data=detail==null?coarse:detail;if(data==null||data.length==0)return;
   double stride=detail==null?len/(double)data.length:StemWaveDetail.FRAMES;long off=detail==null?0:fileFrom;
   Path bars=new Path();int step=Math.max(1,dp(1));for(int px=li;px<ri;px+=step){
    double t=o()+px/(double)getWidth()*s()-tlFrom,t1=o()+Math.min(ri,px+step)/(double)getWidth()*s()-tlFrom;
    int a=Math.max(0,Math.min(data.length-1,(int)Math.floor((off+Math.max(0,t))/stride)));
    int b=Math.max(a+1,Math.min(data.length,(int)Math.ceil((off+Math.min(len,t1))/stride)));int val=0;
    for(int k=a;k<b;k++)val=Math.max(val,data[k]&255);if(val==0)continue;float v=Math.max(.6f,(val/255f)*maxH);
    bars.addRect(px,center-v,Math.min(ri,px+step),center+v,Path.Direction.CW);
   }shapes.add(bars);boolean on=solo>=0?solo==lane:!muted[lane];inks.add((INK[lane]&0xffffff)|((on?(i==-2?205:237):68)<<24));
  }
  private void buildShapes(){shapes.clear();inks.clear();float h=getHeight();int slot=0,count=visibleCount();for(int j=0;j<6;j++){if(!visibleLane(j)||i>=0&&j!=i)continue;
    float center=i==-2?h*(slot+++.5f)/count:h*.59f,amplitude=i==-2?h/(2f*count):h*.36f;
    if(baseFrames[j]>0)sourceShape(j,lanes[j].file(),lanes[j].peaks(),0,0,baseFrames[j],center,amplitude);
    for(var cp:plan.clips())if(cp.lane()==j){var clip=cp.clip();sourceShape(j,clip.file(),clip.peaks(),clip.start(),cp.at(),clip.length(),center,amplitude);}
   }cached=waveGeneration;co=o();cs=s();cw=getWidth();ch=getHeight();}
  private void words(Canvas c,String t,float a,float b,float size,int ink){p.setColor(ink);p.setTextSize(dp(size));p.setTypeface(Typeface.create("sans-serif-medium",0));c.drawText(t,a,b,p);}
  private void stripe(Canvas c,float x,int h,int color,float thick){p.setColor(color);p.setStrokeWidth(thick);c.drawLine(x,0,x,h,p);p.setStrokeWidth(1);}
  @Override protected void onDraw(Canvas c){int wid=getWidth(),hei=getHeight();if(wid<=0||hei<=0)return;
   p.setStyle(Paint.Style.FILL);p.setColor(i==active&&i>=0?0xff1a2a34:i==-1?PAPER:0xff111c25);c.drawRoundRect(0,0,wid,hei,dp(5),dp(5),p);
   if(i>=0&&active==i){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));p.setColor((INK[i]&0xffffff)|0x88000000);c.drawRoundRect(1,1,wid-1,hei-1,dp(5),dp(5),p);p.setStyle(Paint.Style.FILL);p.setStrokeWidth(1);}
   if(i==-2||i>=0){if(cached!=waveGeneration||co!=o()||cs!=s()||cw!=wid||ch!=hei)buildShapes();
    for(int k=0;k<shapes.size();k++){p.setColor(inks.get(k));c.drawPath(shapes.get(k),p);}
   }
   if(end>0&&i!=-2){double interval=s()/(double)StemMix.RATE/Math.max(2,wid/(double)dp(58));double step=1;
    for(double d:new double[]{.05,.1,.2,.5,1,2,5,10,15,30,60,120,300,600,900}){step=d;if(d>=interval)break;}
    long grid=Math.max(1,Math.round(step*StemMix.RATE)),at=(o()/grid)*grid;for(;at<=o()+s();at+=grid){float pos=x(at);if(pos<-.1f||pos>wid)continue;stripe(c,pos,hei,0x443d505d,1f);
     if(i==-1){String t=step<1?String.format(Locale.ROOT,"%.2f",at/(double)StemMix.RATE):time(at);
      words(c,t,pos+dp(2),hei*.69f,9,DIM);}}
   }
   if(i>=0){for(var cp:plan.clips())if(cp.lane()==i){float a=x(cp.at()),b=x(cp.at()+cp.clip().length());p.setColor(INK[i]);c.drawRect(Math.max(0,a),hei-dp(3),Math.min(wid,b),hei-dp(1),p);}
    for(var r:plan.regions())if(r.lane()==i&&r.from()<o()+s()&&r.to()>o()){
     float a=x(r.from()),b=x(r.to());boolean mute=r.kind()==StemEdits.Kind.MUTE;
     if(mute){p.setColor(0xe510151c);c.drawRect(a,1,b,hei-1,p);p.setColor(0x88798996);c.drawLine(a,hei*.59f,b,hei*.59f,p);
      if(b-a>dp(34))words(c,"MUTE",Math.max(2,a)+3,hei-4,9,DIM);
     }else{boolean up=r.kind()==StemEdits.Kind.FADE_IN;Path wedge=new Path();wedge.moveTo(a,2);wedge.lineTo(b,2);wedge.lineTo(up?a:b,hei-2);wedge.close();p.setColor(0xa5071019);c.drawPath(wedge,p);
      p.setColor(INK[i]);p.setStrokeWidth(dp(1));c.drawLine(a,up?hei-2:2,b,up?2:hei-2,p);}
    }
    words(c,laneName(i)+(!hasLane(i)?"   ·   пусто":""),dp(5),dp(11),9,hasLane(i)?INK[i]:DIM);
   }
   if(end<=0){if(i==-2)words(c,"Здесь появятся волны партий",dp(8),hei*.63f,11,DIM);if(i==-1)words(c,"0:00",dp(4),hei*.68f,10,DIM);return;}
   if(!simple&&i==-2&&span<end){p.setColor(0x69232d3e);c.drawRect(0,0,x(origin),hei,p);c.drawRect(x(origin+span),0,wid,hei,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));p.setColor(AQUA);c.drawRect(x(origin),1,x(origin+span),hei-1,p);p.setStyle(Paint.Style.FILL);}
   if(!simple&&markA>=0){float a=x(markA);if(selection()){float b=x(markB);p.setColor(0x234dddd0);c.drawRect(a,0,b,hei,p);stripe(c,b,hei,0xff69d8c6,dp(1));}
    stripe(c,a,hei,0xff69d8c6,dp(1));}
   float pos=Math.max(-dp(2),Math.min(wid+dp(2),x(cursor)));stripe(c,pos,hei,0xfffbf4e4,dp(1.3f));
  }
  @Override public boolean onTouchEvent(MotionEvent e){if(job!=null||!isEnabled())return false;sg.onTouchEvent(e);int act=e.getActionMasked();
   if(act==MotionEvent.ACTION_DOWN){downX=lastX=e.getX();downY=e.getY();dragged=multi=false;getParent().requestDisallowInterceptTouchEvent(true);return true;}
   if(act==MotionEvent.ACTION_POINTER_DOWN){multi=true;return true;}
   if(act==MotionEvent.ACTION_MOVE&&!multi){float dx=e.getX()-downX,dy=e.getY()-downY;
    if(!dragged&&Math.abs(dy)>slop&&Math.abs(dy)>Math.abs(dx)){getParent().requestDisallowInterceptTouchEvent(false);dragged=true;return true;}
    if(Math.abs(dx)>slop)dragged=true;if(dragged&&span<end&&Math.abs(dx)>=Math.abs(dy)){
     long shift=Math.round((lastX-e.getX())*(i==-2?-end:span)/(double)Math.max(1,getWidth()));origin=Math.max(0,Math.min(end-span,origin+shift));repaint();}
    lastX=e.getX();return true;}
   if(act==MotionEvent.ACTION_UP){getParent().requestDisallowInterceptTouchEvent(false);if(!dragged&&!multi){performClick();long dest=o()+Math.round(s()*Math.max(0,Math.min(1,e.getX()/Math.max(1,getWidth()))));
     if(i==-2&&span<end)origin=Math.max(0,Math.min(end-span,dest-span/2));seek(dest);}return true;}
   if(act==MotionEvent.ACTION_CANCEL)getParent().requestDisallowInterceptTouchEvent(false);return true;
  }
  @Override public boolean performClick(){super.performClick();if(i>=0)choose(i);return true;}
 }
 private void picker(int request){if(job!=null)return;pause();Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*");
  try{startActivityForResult(pick,request);}catch(ActivityNotFoundException e){msg.setText("Приложение «Файлы» не найдено.");}}
 private void savedSongs(){if(job!=null)return;pause();var entries=session.savedSongs();
  if(entries.isEmpty()){new AlertDialog.Builder(this).setTitle("Готовые партии").setMessage("После разделения песня появится здесь. Повторно ИИ не запустится. Если уже разделил песню в старой версии, её готовые партии будут сохранены при открытии микшера.").setPositiveButton("Закрыть",null).show();return;}
  String[] names=new String[entries.size()];for(int i=0;i<names.length;i++){var e=entries.get(i);names[i]=e.title()+" · "+StemLibrary.modeLabel(e.key())+(StemLibrary.legacyKey(e.key())?" (прежний микс)":"")+" · "+time(e.frames())+" · "+String.format(Locale.ROOT,"%.0f МБ",e.bytes()/1048576d);}
  new AlertDialog.Builder(this).setTitle("Готовые партии · "+entries.size()).setItems(names,(d,i)->openSaved(entries.get(i).key()))
   .setNegativeButton("Закрыть",null).setNeutralButton("Удалить запись",(d,i)->chooseDelete(entries,names)).show();
 }
 private void openSaved(String key){run("Открываю готовые партии…",c->{StemMix.check(c::get);if(!session.openSaved(key))throw new IOException("Готовые партии недоступны. Выбери исходник снова.");return "Открыто из памяти телефона · без ИИ.";},true);}
 private void chooseDelete(List<StemLibrary.Entry> entries,String[] names){
  new AlertDialog.Builder(this).setTitle("Удалить сохранённую запись").setItems(names,(d,i)->{
   var e=entries.get(i);new AlertDialog.Builder(this).setTitle("Удалить сохранённые партии?").setMessage(e.title()+"\nОригинал и экспортированные файлы не изменятся. Если эта песня уже в микшере, текущие партии останутся до смены песни.")
    .setNegativeButton("Отмена",null).setPositiveButton("Удалить",(q,v)->run("Удаляю запись…",c->{StemMix.check(c::get);session.deleteSaved(e.key());return "Запись удалена. Исходник сохранён.";},false)).show();
  }).setNegativeButton("Отмена",null).show();
 }
 private int pendingSplitMode=4,currentSplitMode=4;
 private String laneName(int i){if(currentSplitMode==2&&i==5)return "Инструментал";if(currentSplitMode==5&&i==4)return "Фортепиано";return StemMix.NAMES[i];}
 private boolean baseLane(int i){return currentSplitMode==2?i==0||i==5:currentSplitMode==5?i!=1:i!=1&&i!=4;}
 private String sessionMode(){return sixLanes()?"СТУДИЯ · 6":currentSplitMode==2?"ВОКАЛ + ИНСТРУМЕНТАЛ":currentSplitMode==5?"БЫСТРЫЙ · 5":"ТОЧНЫЙ · 4";}
 private void split(){if(job!=null)return;pause();int last=getSharedPreferences("stemMixerView152",0).getInt("lastEngine",currentSplitMode);
  if(last!=2&&last!=5)last=4;final int[] choice={last};LinearLayout box=col();pad(box,12,5);RadioGroup modes=new RadioGroup(this);
  int[] counts={5,4,2};String[] captions={"Быстрый · 5 партий   /   Spleeter","Точный · 4 партии   /   SCNet","Вокал + инструментал · 2   /   Spleeter"};
  for(int j=0;j<counts.length;j++){RadioButton opt=new RadioButton(this);opt.setId(View.generateViewId());opt.setTag(counts[j]);opt.setText(captions[j]);opt.setTextSize(15);modes.addView(opt,new RadioGroup.LayoutParams(-1,dp(43)));if(counts[j]==last)modes.check(opt.getId());}
  w(box,modes,-1,-2);TextView detail=label("",13,TEXT,false);w(box,detail,-1,-2);Runnable update=()->{int n=choice[0];boolean installed=n==4?ScnetModelStore.path(getFilesDir()).isFile():SpleeterStore.installed(getFilesDir());
   String tracks=n==5?"Вокал, ударные, бас, фортепиано и остальные инструменты. Гитара входит в «Остальное».":n==2?"Вокал и аккомпанемент. Spleeter анализирует пять партий и объединяет инструменты; этот выбор не ускоряет анализ.":"Вокал, ударные, бас и остальные инструменты. Без отдельной гитары и клавиш.";
   String download=installed?"Файлы модели уже на телефоне.":n==4?"Для нового разделения нужен проверенный файл SCNet (~13 МБ). Импортируй его через меню «Модели разделения».":"Для нового разделения нужен проверенный набор Spleeter (~98 МБ). Импортируй пять файлов через меню «Модели разделения».";
   detail.setText(tracks+"\n\n"+download+" Песня обрабатывается на телефоне, без отправки аудио. До 15 минут.\n\nГотовый результат для этой песни и режима откроется без повторного разделения.");};
  modes.setOnCheckedChangeListener((g,id)->{View v=g.findViewById(id);if(v!=null){choice[0]=(int)v.getTag();update.run();}});update.run();
  ScrollView wrapper=new ScrollView(this);wrapper.addView(box);AlertDialog.Builder d=new AlertDialog.Builder(this).setTitle("Как разделить песню?").setView(wrapper).setNegativeButton("Отмена",null)
   .setPositiveButton("Выбрать песню",(q,v)->{pendingSplitMode=choice[0];picker(SPLIT);});
  if(suggested!=null&&"content".equals(suggested.getScheme()))d.setNeutralButton("Текущий трек",(q,v)->{pendingSplitMode=choice[0];beginSplit(suggested);});d.show();update.run();
 }
 private void beginSplit(Uri u){final int mode=pendingSplitMode;run("Ищу готовые партии…",c->{boolean reused=mode==4?session.split(u,c::get,this::report):session.splitSpleeter(u,mode,c::get,this::report);
  getSharedPreferences("stemMixerView152",0).edit().putInt("lastEngine",mode).apply();return reused?"Открыто из памяти телефона · без ИИ.":"Готово. Дорожек: "+mode+". Сохранено на телефоне.";},true);}
 private void chooseModelFile(boolean spleeter){
  if(job!=null)return;pause();
  Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
    .putExtra(Intent.EXTRA_LOCAL_ONLY,true).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,spleeter);
  try{startActivityForResult(pick,spleeter?IMPORT_SPLEETER:IMPORT_SCNET);}
  catch(ActivityNotFoundException e){hint("Приложение «Файлы» не найдено.");}
 }
 private void importedModel(boolean spleeter,Intent data){
  List<Uri> uris=new ArrayList<>();ClipData clip=data.getClipData();
  if(clip!=null)for(int i=0;i<clip.getItemCount();i++){Uri u=clip.getItemAt(i).getUri();if(u!=null)uris.add(u);}
  else if(data.getData()!=null)uris.add(data.getData());
  if(uris.isEmpty()||uris.size()>(spleeter?5:1)||uris.stream().anyMatch(u->!"content".equals(u.getScheme()))){hint("Выбери ONNX-файлы через «Файлы».");return;}
  run("Проверяю локальную модель…",c->{
   for(Uri u:uris){
    try(InputStream input=getContentResolver().openInputStream(u)){
     if(input==null)throw new IOException("Файл не прочитан.");
     if(spleeter)SpleeterStore.importModel(getFilesDir(),input,c::get,n->report("Импортирую ONNX · "+(n/1_000_000)+" МБ"));
     else ScnetModelStore.importModel(ScnetModelStore.path(getFilesDir()),input,c::get,n->report("Импортирую SCNet · "+(n/1_000_000)+" МБ"));
    }
   }
   if(spleeter&&!SpleeterStore.installed(getFilesDir()))return "Файлы проверены. Импортируй остальные ONNX-файлы набора Spleeter.";
   return "Модель проверена и установлена. Можно разделить песню.";
  },false);
 }
 protected void onActivityResult(int r,int result,Intent data){
  super.onActivityResult(r,result,data);
  if(result!=RESULT_OK||data==null||job!=null)return;
  if(r==IMPORT_SCNET||r==IMPORT_SPLEETER){importedModel(r==IMPORT_SPLEETER,data);return;}
  Uri u=data.getData();if(u==null||!"content".equals(u.getScheme())){hint("Выбери файл через «Файлы».");return;}
  if(r==SPLIT)beginSplit(u);else if(r==INSERT&&insertLane>=0&&insertLane<6){int lane=insertLane;long at=insertAt;insertLane=-1;run("Добавляю фрагмент…",c->{session.importAt(lane,at,u,c::get,this::report);return "Файл наложен у "+precise(at)+": "+laneName(lane);},false);}else if(r>=IMPORT&&r<IMPORT+6)run("Читаю партию…",c->{session.loadLane(r-IMPORT,u,c::get,this::report);return "Добавлено: "+laneName(r-IMPORT);},false);
 }
 private void laneMenu(int i){if(job!=null)return;new AlertDialog.Builder(this).setTitle(laneName(i)+" · "+lanes[i].name())
  .setItems(new String[]{"Заменить файл","Экспорт партии · WAV Float","Сбросить громкость","Убрать из микшера"},(d,v)->{
   if(v==0)picker(IMPORT+i);if(v==1)export(i);if(v==2){pause();session.setGain(i,0);refresh();}
   if(v==3)new AlertDialog.Builder(this).setMessage("Убрать партию из микшера? Исходный файл останется.")
    .setNegativeButton("Отмена",null).setPositiveButton("Убрать",(q,w)->run("Убираю…",c->{session.remove(i);return "Партия убрана.";},false)).show();
  }).show();}
 private void export(int which){if(job!=null||end==0)return;
  if(which<0){boolean any=false;for(int i=0;i<6;i++)any|=hasLane(i)&&!muted[i];if(!any){msg.setText("Все партии заглушены. Отключи Mute хотя бы у одной.");return;}}
  new AlertDialog.Builder(this).setTitle(which<0?"Экспорт микса":"Экспорт партии")
   .setMessage(which<0?"WAV 24 бит в Music/ANDRIK Studio/MASTERING. Диапазоны, вставки, нарастания, затухания, громкость и Mute применятся. Solo используется только для прослушивания.":"Партия с правками таймлайна, до регулятора громкости, WAV Float32 в Music/ANDRIK Studio/MASTERING/STEMS.")
   .setNegativeButton("Отмена",null).setPositiveButton("Сохранить",(d,v)->{StemMix.Levels l=levels;StemSession.Lane[] s=lanes;
    run("Готовлю WAV…",c->{session.export(s,l,which,c::get,this::report);return which<0?"WAV сохранён: Music/ANDRIK Studio/MASTERING":"Партия сохранена: Music/ANDRIK Studio/MASTERING/STEMS";},false);}).show();}
 private void notice(boolean spleeter){int raw=spleeter?R.raw.spleeter_notice:R.raw.scnet_notice;String text;
  try(InputStream in=getResources().openRawResource(raw);BufferedReader r=new BufferedReader(new InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8))){
   StringBuilder buf=new StringBuilder();String line;while((line=r.readLine())!=null)buf.append(line).append('\n');text=buf.toString();
  }catch(IOException e){hint("Не удалось открыть встроенный текст лицензии.");return;}
  ScrollView sc=new ScrollView(this);TextView terms=label(text,13,TEXT,false);pad(terms,16,6);terms.setTextIsSelectable(true);sc.addView(terms);
  new AlertDialog.Builder(this).setTitle(spleeter?"Spleeter · авторы и лицензии":"SCNet · авторы и лицензии").setView(sc).setPositiveButton("Закрыть",null).show();
 }
 private void modelInfo(){if(job!=null)return;File file=ScnetModelStore.path(getFilesDir());LinearLayout details=col();pad(details,14,5);
  String text="SCNet извлекает четыре партии. Spleeter извлекает пять или объединяет инструменты в сопровождение. Гитара отдельно не извлекается. В плотном миксе инструменты могут просачиваться друг в друга.\n\n"
   +(file.isFile()?"SCNet (~13 МБ): на телефоне.":"SCNet (~13 МБ): не установлена.")+"\n"+(SpleeterStore.installed(getFilesDir())?"Spleeter (~98 МБ): на телефоне.":"Spleeter (~98 МБ): не установлена.")+
   "\n\nSpleeter: веса Deezer (MIT), инструменты конвертации ONNX (Apache-2.0). Подробности доступны ниже. Для работы без интернета импортируй точные файлы указанных версий; проверка SHA-256 обязательна.";
  w(details,label(text,13,TEXT,false),-1,-2);vgap(details,4);LinearLayout licenses=row();w(details,licenses,-1,38);
  fill(licenses,btn("Лицензия SCNet",DIM,()->notice(false)),36);gap(licenses,4);fill(licenses,btn("Лицензия Spleeter",AQUA,()->notice(true)),36);
  final AlertDialog[] opened={null};
  w(details,btn("Импорт SCNet (.onnx)",AQUA,()->{if(opened[0]!=null)opened[0].dismiss();chooseModelFile(false);}),-1,45);
  w(details,btn("Импорт Spleeter (5 файлов .onnx)",AQUA,()->{if(opened[0]!=null)opened[0].dismiss();chooseModelFile(true);}),-1,45);
  ScrollView scroller=new ScrollView(this);scroller.addView(details);
  AlertDialog.Builder d=new AlertDialog.Builder(this).setTitle("Модели разделения").setView(scroller).setPositiveButton("Закрыть",null);
  if(!sixLanes())d.setNegativeButton("Ручные дорожки +",(q,v)->{manualLanes=true;showSix=true;buildConsole(0);hint("Можно добавить гитару и клавиши отдельными аудиофайлами.");});
  else if(manualLanes&&(currentSplitMode!=4||!hasLane(1)&&!hasLane(4))&&session.hasAutomaticMix())d.setNegativeButton("По режиму · "+currentSplitMode,(q,v)->{manualLanes=false;showSix=false;active=0;buildConsole(0);});
  boolean sc=file.isFile(),sp=SpleeterStore.installed(getFilesDir());if(sc||sp)d.setNeutralButton("Удалить модель…",(q,v)->{
   if(sc&&sp)new AlertDialog.Builder(this).setTitle("Какую модель удалить?").setItems(new String[]{"SCNet · 13 МБ","Spleeter · 98 МБ"},(qq,idx)->removeModel(idx==1)).setNegativeButton("Отмена",null).show();
   else removeModel(sp);});opened[0]=d.show();}
 private void removeModel(boolean spleeter){if(job!=null)return;String model=spleeter?"Spleeter":"SCNet";
  new AlertDialog.Builder(this).setTitle("Удалить "+model+"?").setMessage("Сотрутся только файлы модели. Песни и готовые дорожки останутся.")
   .setNegativeButton("Отмена",null).setPositiveButton("Удалить",(q,w)->run("Удаляю "+model+"…",c->{StemMix.check(c::get);File sc=ScnetModelStore.path(getFilesDir());
    if(!(spleeter?SpleeterStore.remove(getFilesDir()):!sc.exists()||sc.delete()))throw new IOException("Не удалось удалить все файлы модели.");
    return model+" удалена. Готовые дорожки сохранены.";},false)).show();}
 interface Task {String execute(AtomicBoolean cancel)throws Exception;}
 private void run(String text,Task task,boolean reset){
  if(job!=null)return;pause();AtomicBoolean flag=new AtomicBoolean();job=flag;cancel.setVisibility(View.VISIBLE);enabled(body,false);enabled(controls,false);msg.setText(text);jobProgress.setIndeterminate(true);jobProgress.setVisibility(View.VISIBLE);
  work.execute(()->{String result;boolean ok=false;boolean lock=false;
   try{lock=StemSession.JOB.tryLock();if(!lock)throw new IOException("Другой микшер уже обрабатывает файл.");session.sweep();StemMix.check(flag::get);
    result=task.execute(flag);ok=true;}catch(CancellationException e){result="Отменено. Оригиналы сохранены.";}
   catch(Exception|LinkageError|OutOfMemoryError e){String m=e.getLocalizedMessage();result=m==null||Compat166.blank(m)?"Не удалось обработать файл. Проверь свободную память.":m;}
   finally{if(lock)StemSession.JOB.unlock();}
   final String out=result;final boolean success=ok;h.post(()->{if(dead)return;if(job==flag)job=null;if(reset&&success){setSimple(true);manualLanes=false;solo=-1;cursor=0;span=Long.MAX_VALUE;origin=0;active=0;markA=markB=-1;copied=null;}refresh();msg.setText(out);});
  });
 }
 private static void enabled(View v,boolean yes){v.setEnabled(yes);if(v instanceof ViewGroup g)for(int k=0;k<g.getChildCount();k++)enabled(g.getChildAt(k),yes);}
 private void report(String t){h.post(()->{if(!dead&&job!=null&&!job.get()){msg.setText(t);int percent=StemProgress.percent(t);jobProgress.setIndeterminate(percent<0);if(percent>=0)jobProgress.setProgress(percent);}});}
 private void back(){if(job==null){finish();return;}new AlertDialog.Builder(this).setTitle("Остановить обработку?").setNegativeButton("Продолжить",null)
  .setPositiveButton("Остановить",(d,i)->{if(job!=null)job.set(true);}).show();}
 @Override public void onBackPressed(){back();}
}
