package com.andrikmetal.eyelocal;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.InputType;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.window.OnBackInvokedDispatcher;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** Phone UI for offline ANDRIK mastering; decoding, DSP and export live in MasterBackend. */
public final class MasteringActivity extends Activity {
 static final String ENTRY_ALBUM="entry.album";
 private boolean directAlbum;
 private Button quickAuto;
 private TextView listenStep;
 private static final int PICK_AUDIO=101, PICK_ALBUM=102, PICK_REFERENCE=103, PICK_AND_MASTER=104, PICK_ALBUM_MASTER=105, PICK_ALBUM_COVER=106, PICK_TRACK_COVER=107;
 private static final int[] RATES={0,44100,48000,96000};
 private static final int[] BITRATES={128,192,256,320};
 private static final double[] TARGETS={-9,-10,-12,-14,-16};
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private final List<View> controls=new ArrayList<>();
 private static final String[] TABS={"Плеер","Авто","Профи","Ещё"};
 private final LinearLayout[] pages=new LinearLayout[6];
 private final Button[] tabs=new Button[4];
 private int pageIndex=-1;
 private ScrollView scroll,railScroll;
 private LinearLayout root,header,taskBar,rail,nav,navSecond;
 private boolean landscape;
 private Button exportNav;
 private TextView loudnessCard, peakCard, rangeCard, trackTitle;
 private LinearLayout content;
 private TextView sourceLabel, inputMeasurements, referenceLabel, resultText, status, log;
 private ProgressBar progress;
 private Button stop;
 private Spinner preset, intensity, mode, tracks, format, rate, bitrate, target;
 private CheckBox normalize, limit, dither, folderAuto;
 private NumberField customTarget, ceiling;
 private Group eq,bass,high,compression,dynamic,deEss,width,ms,saturation,presence;
 private MasterDsp.Settings profileDsp;
 private int loadedSlot=-1;
 private MasterBackend backend;
 private MasterCompare compare;
 private ShortTermChart shortTerm;
 private MasterEqGraph eqGraph;
 private StudioEqPanel console;
 private boolean graphEditing;
 private MasterBackend.Source source;
 private MasterBackend.Scan analysis,reference;
 private List<MasterBackend.Source> album=List.of();
 private Uri albumUri;
 private File compareFile;
 private List<MasterBackend.Source> albumMasterItems=List.of();
 private Spinner albumMasterTarget,albumMasterPeak,albumMasterFormat;
 private CheckBox albumMasterContrast;
 private TextView albumMasterSelection,albumMasterReport,albumCoverLabel,albumTrackLabel;
 private Spinner albumTrackChoice;
 private EditText albumArtist,albumName,albumYear,albumGenre;
 private CheckBox albumAutoNumbers;
 private CoverChoice albumCover;
 private Uri pendingTrackCover;
 private final java.util.Map<Uri,CoverChoice> trackCovers=new java.util.HashMap<>();
 private final java.util.Map<Uri,Integer> trackNumbers=new java.util.HashMap<>();
 private record CoverChoice(String name,Uri uri,String mime,int width,int height,android.graphics.Bitmap preview){}
 private android.widget.ImageView albumCoverPreview,albumTrackCoverPreview;
 private static final double[] ALBUM_TARGETS={-12,-14,-15,-16,-18};
 private static final double[] ALBUM_PEAKS={-1,-1.5,-2};
 private static final MasterBackend.Format[] ALBUM_FORMATS={MasterBackend.Format.WAV24,MasterBackend.Format.FLAC,MasterBackend.Format.MP3,MasterBackend.Format.WAV16};
 private AtomicBoolean active;
 private long started, lastProgress;
 private boolean spinnerChanging, destroyed, albumMasterJob;
 private SharedPreferences prefs;

 @Override protected void onCreate(Bundle state){
  super.onCreate(state);
  directAlbum=getIntent()!=null&&getIntent().getBooleanExtra(ENTRY_ALBUM,false);
  backend=new MasterBackend(getApplicationContext());
  prefs=getSharedPreferences("andrik_mastering",MODE_PRIVATE);
  scroll=new ScrollView(this);
  scroll.setBackgroundColor(Home.PAGE);scroll.setFillViewport(true);
  content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);
  int pad=Home.px(this,16);content.setPadding(pad,pad,pad,pad);scroll.addView(content);
  root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(Home.PAGE);
  header=new LinearLayout(this);header.setOrientation(LinearLayout.VERTICAL);
  header.setPadding(pad,Home.px(this,4),pad,Home.px(this,3));
  LinearLayout heading=new LinearLayout(this);heading.setGravity(android.view.Gravity.CENTER_VERTICAL);
  Button back=Home.button(this,"Назад",Home.CARD,this::back);
  heading.addView(back,new LinearLayout.LayoutParams(-2,-2));
  TextView title=new TextView(this);title.setText("Мастеринг");title.setTextColor(Color.WHITE);
  title.setTextSize(21);title.setTypeface(Typeface.DEFAULT_BOLD);
  title.setPadding(Home.px(this,12),0,0,0);heading.addView(title,new LinearLayout.LayoutParams(0,-2,1));
  header.addView(heading,new LinearLayout.LayoutParams(-1,-2));
  trackTitle=text(header,"ANDRIK STUDIO",14,Home.SUBTLE);trackTitle.setMaxLines(2);
  trackTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
  nav=new LinearLayout(this);navSecond=new LinearLayout(this);
  for(int i=0;i<tabs.length;i++){
   final int page=i;
   Button b=new Button(this);b.setAllCaps(false);b.setText(TABS[i]);b.setTextSize(14);
   b.setMinWidth(0);b.setMinimumWidth(0);b.setMinimumHeight(Home.px(this,48));
   b.setPadding(Home.px(this,2),0,Home.px(this,2),0);
   b.setOnClickListener(v->showPage(page));tabs[i]=b;
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);
   lp.setMargins(0,0,Home.px(this,i==tabs.length-1?0:4),0);
   nav.addView(b,lp);
  }
  header.addView(nav,new LinearLayout.LayoutParams(-1,-2));
  header.addView(navSecond,new LinearLayout.LayoutParams(-1,-2));navSecond.setVisibility(View.GONE);
  railScroll=new ScrollView(this);railScroll.setFillViewport(true);railScroll.setBackgroundColor(Home.CARD);
  railScroll.setContentDescription("Панель мастеринга слева");
  rail=new LinearLayout(this);rail.setOrientation(LinearLayout.VERTICAL);railScroll.addView(rail);
  root.addView(header,new LinearLayout.LayoutParams(-1,-2));
  root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  taskBar=new LinearLayout(this);taskBar.setOrientation(LinearLayout.VERTICAL);
  taskBar.setBackgroundColor(Home.CARD);taskBar.setPadding(pad,0,pad,0);root.addView(taskBar,new LinearLayout.LayoutParams(-1,-2));
  setContentView(root);
  root.setOnApplyWindowInsetsListener((v,insets)->{
   Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
   v.setPadding(i.left,i.top,i.right,i.bottom);return insets;
  });root.requestApplyInsets();
  if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
   OnBackInvokedDispatcher.PRIORITY_DEFAULT,this::back);


  progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  progress.setMax(1000);progress.setProgressTintList(ColorStateList.valueOf(Home.ACCENT));
  progress.setVisibility(View.GONE);taskBar.addView(progress,new LinearLayout.LayoutParams(-1,-2));
  status=text(taskBar,"Выбери трек или папку, чтобы начать.",15,Home.ACCENT);
  status.setMaxLines(3);status.setEllipsize(android.text.TextUtils.TruncateAt.END);
  stop=button(taskBar,"Отменить обработку",Home.CARD,this::cancel,false);stop.setVisibility(View.GONE);
  exportNav=button(taskBar,"Экспорт MP3, WAV или FLAC",Home.MAIN_ACTION,()->showPage(4),false);
  for(int i=0;i<pages.length;i++){
   pages[i]=new LinearLayout(this);pages[i].setOrientation(LinearLayout.VERTICAL);
   content.addView(pages[i],new LinearLayout.LayoutParams(-1,-2));
  }

  LinearLayout load=pages[0];
  GuidedUi.step(load,"1. Выберите трек");
  button(load,"Выбрать трек",Home.MAIN_ACTION,()->pick(PICK_AUDIO),true);
  sourceLabel=text(load,"Трек не выбран. Оригинал не изменится.",15,Home.SUBTLE);
  GuidedUi.step(load,"2. Улучшите звук");
  quickAuto=button(load,"Улучшить автоматически",Home.MAIN_ACTION,this::auto,true);
  quickAuto.setVisibility(View.GONE);
  text(load,"Студия сама подберёт настройки. Если нужно, измените профиль во вкладке «Авто».",13,Home.SUBTLE);
  listenStep=GuidedUi.step(load,"3. Сравните оригинал и результат, затем сохраните");
  listenStep.setVisibility(View.GONE);
  compare=new MasterCompare(this);
  load.addView(compare,new LinearLayout.LayoutParams(-1,-2));compare.setVisibility(View.GONE);
  resultText=text(load,"",15,Home.SUBTLE);resultText.setVisibility(View.GONE);
  button(load,"Мастеринг альбома",Home.CARD,()->showPage(5),true);
  LinearLayout loadMore=section(load,"Другие инструменты",false);
  button(loadMore,"Микшер партий · разделить песню",Home.CARD,this::openStemMixer,true);
  button(loadMore,"Настроить автомастеринг",Home.CARD,()->showPage(1),true);
  button(loadMore,"Ручная настройка (Профи)",Home.CARD,()->showPage(2),true);
  button(loadMore,"Подробный анализ",Home.CARD,()->showPage(3),true);
  button(loadMore,"Выбрать папку с треками",Home.CARD,()->pick(PICK_ALBUM),true);
  tracks=spinner(load,null,new String[0]);tracks.setVisibility(View.GONE);
  tracks.setOnItemSelectedListener(selected(i->{
   if(!spinnerChanging && active==null && i>=0 && i<album.size()
      && (source==null || !album.get(i).uri().equals(source.uri()))) {
    select(album.get(i)); analyze();
   }
  }));

  LinearLayout measure=section(pages[3],"Анализ трека",true);
  LinearLayout cards=new LinearLayout(this);
  loudnessCard=readout(cards,"LUFS-I");peakCard=readout(cards,"dBTP");rangeCard=readout(cards,"LRA");
  measure.addView(cards,new LinearLayout.LayoutParams(-1,-2));
  button(measure,"Измерить выбранный трек",Home.CARD,this::analyze,true);
  inputMeasurements=text(measure,"Здесь появятся громкость, пики, динамика и баланс.",15,Home.SUBTLE);
  shortTerm=new ShortTermChart();shortTerm.setVisibility(View.GONE);
  measure.addView(shortTerm,new LinearLayout.LayoutParams(-1,Home.px(this,130)));

  LinearLayout automatic=pages[1];
  text(automatic,"Настройки автомастеринга",22,Color.WHITE).setTypeface(Typeface.DEFAULT_BOLD);
  text(automatic,"Студия измеряет трек и уточняет настройки профиля с помощью ИИ на телефоне. Сравни один отрывок до и после в плеере.",15,Home.SUBTLE);
  preset=spinner(automatic,"Профиль",MasterPresets.NAMES);
  intensity=spinner(automatic,"Интенсивность",new String[]{"Мягкий","Сбалансированный","Интенсивный"});
  intensity.setSelection(Math.max(0,Math.min(2,prefs.getInt("intensity",1))));
  intensity.setOnItemSelectedListener(selected(i->prefs.edit().putInt("intensity",i).apply()));
  button(automatic,"Сделать мастер",Home.MAIN_ACTION,this::auto,true);
  text(automatic,"Для заметной разницы попробуй ANDRIK Signature и режим «Интенсивный». Каждый расчёт начинается с выбранного профиля.",14,Home.SUBTLE);
  LinearLayout autoMore=section(automatic,"Сравнить с эталонным треком",false);
  button(autoMore,"Выбрать эталонный трек",Home.CARD,()->pick(PICK_REFERENCE),true);
  button(autoMore,"Убрать эталон",Home.CARD,()->{reference=null;showReference();},true);
  referenceLabel=text(autoMore,"Эталон не выбран. При выборе автомастеринг сможет сравнить баланс и динамику.",15,Home.SUBTLE);

  LinearLayout manual=pages[2];
  button(manual,"Прослушать текущую обработку",Home.MAIN_ACTION,()->render(false),true);
  console=new StudioEqPanel(this,new StudioEqPanel.Adjust(){
   public void changed(long value){updateEqGraph();}
   public void tone(boolean low,double db){
    Group group=low?bass:high;
    graphEditing=true;try{group.put(db!=0,db);}finally{graphEditing=false;}
    updateEqGraph();
   }
  });
  manual.addView(console,new LinearLayout.LayoutParams(-1,-2));controls.add(console);
  button(manual,"Микшер партий",Home.CARD,this::openStemMixer,true);
  LinearLayout tone=section(manual,"Параметрический EQ · точно",false);
  tone.setPadding(Home.px(this,10),Home.px(this,3),Home.px(this,10),Home.px(this,6));
  tone.setBackground(Home.bg(this,Home.CARD));
  CheckBox eqOn=check(tone,"Параметрический эквалайзер",false);
  eqOn.setTypeface(Typeface.DEFAULT_BOLD);
  eqGraph=new MasterEqGraph(this,(hz,gain)->{
   graphEditing=true;
   try{eq.fields[0].put(hz);eq.fields[2].put(gain);}
   finally{graphEditing=false;}
   updateEqGraph();
  });
  tone.addView(eqGraph,new LinearLayout.LayoutParams(-1,Home.px(this,140)));controls.add(eqGraph);
  text(tone,"Перетащи точку: вправо — выше частота, вверх — громче. Больше Q — у́же полоса.",12,Home.SUBTLE);
  LinearLayout bell=new LinearLayout(this);
  boolean wide=getResources().getConfiguration().screenWidthDp>=330
   &&getResources().getConfiguration().fontScale<=1.35f;
  bell.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
  tone.addView(bell,new LinearLayout.LayoutParams(-1,-2));
  NumberField frequency=number(bell,n("Частота, Гц",20,20000),wide);
  // Accept saved legacy values (the DSP has always clamped them before processing).
  NumberField range=number(bell,n("Ширина (Q)",.2,12),wide);
  NumberField gain=number(bell,n("Усиление, дБ",-18,18),wide);
  eq=new Group(eqOn,bell,new NumberField[]{frequency,range,gain});
  bass=group(tone,"Низкие частоты · 120 Гц",n("Низкая полка, дБ",-12,12));
  presence=group(tone,"Вокал и гитары · 2,4 кГц",n("Присутствие, дБ",-6,6));
  high=group(tone,"Высокие частоты · верхняя полка",n("Высокая полка, дБ",-12,12));
  watchEq();

  LinearLayout dynamics=section(manual,"Динамика",false);
  compression=group(dynamics,"Многополосная компрессия",
   n("Порог полос, dBFS",-60,0),n("Коэффициент :1",1,12));
  dynamic=group(dynamics,"Динамический эквалайзер",
   n("Частота, Гц",20,20000),n("Порог, dBFS",-60,0),n("Макс. ослабление, дБ",0,18));
  deEss=group(dynamics,"De-esser",
   n("Частота, Гц",2000,16000),n("Порог, dBFS",-60,0),n("Макс. ослабление, дБ",0,18));
  LinearLayout stereo=section(manual,"Стерео и сатурация",false);
  width=group(stereo,"Стереоширина",n("Множитель (1 = исходная)",0,2));
  ms=group(stereo,"Mid / Side",n("Центр, дБ",-12,12),n("Боковые каналы, дБ",-12,12));
  saturation=group(stereo,"Мягкая сатурация",n("Интенсивность (0–1)",0,1));
  LinearLayout levels=section(manual,"Громкость и лимитер",false);
  normalize=check(levels,"Двухпроходная нормализация",true);
  limit=check(levels,"Защита True Peak / лимитер",true);
  target=spinner(levels,"Целевая громкость",new String[]{"−9 LUFS","−10 LUFS","−12 LUFS","−14 LUFS","−16 LUFS","Ввести значение"});
  customTarget=number(levels,n("Пользовательская цель, LUFS",-30,-4));
  ceiling=number(levels,n("Потолок True Peak, dBTP",-6,0));
  LinearLayout profiles=section(manual,"Сохранение профиля",false);
  button(profiles,"Сохранить настройки профиля",Home.CARD,this::savePreset,true);
  button(profiles,"Сбросить профиль к заводскому",Home.CARD,this::resetPreset,true);
  target.setOnItemSelectedListener(selected(i->customTarget.row.setVisibility(i==TARGETS.length?View.VISIBLE:View.GONE)));

  LinearLayout albums=section(pages[3],"Альбомный мастеринг",false);
  text(albums,"Индивидуальный режим выравнивает каждый трек отдельно. Альбомный режим использует общее усиление, чтобы сохранить разницу громкости композиций там, где это допускает потолок пиков.",15,Home.SUBTLE);
  mode=spinner(albums,"Режим обработки папки",new String[]{"Индивидуально","Альбом: сохранить разницу громкости"});
  button(albums,"Выбрать папку с треками",Home.CARD,()->pick(PICK_ALBUM),true);

  LinearLayout exporting=pages[4];
  text(exporting,"4. Сохраните готовый трек",22,Color.WHITE).setTypeface(Typeface.DEFAULT_BOLD);
  GuidedUi.note(exporting,"Выберите формат. MP3 удобен для прослушивания, FLAC и WAV — для сохранения без потерь.");
  format=spinner(exporting,"Формат готовой копии",new String[]{"WAV 16 бит","WAV 24 бит","WAV 32-bit Float","FLAC","MP3"});
  button(exporting,"Экспортировать выбранный трек",Home.MAIN_ACTION,()->render(true),true);
  text(exporting,"Готовая копия: Music / ANDRIK Studio / MASTERING. Оригинал остаётся неизменным.",14,Home.SUBTLE);
  LinearLayout exportMore=section(exporting,"Дополнительные настройки экспорта",false);
  rate=spinner(exportMore,"Частота дискретизации",new String[]{"Исходная","44,1 кГц","48 кГц","96 кГц"});
  bitrate=spinner(exportMore,"Битрейт MP3",new String[]{"128 кбит/с","192 кбит/с","256 кбит/с","320 кбит/с"});
  format.setOnItemSelectedListener(selected(i->bitrate.setEnabled(active==null && i==4)));
  dither=check(exportMore,"TPDF-дизеринг для целочисленного PCM",true);
  text(exportMore,"Повышение частоты или битности не восстанавливает детали оригинала.",14,Home.SUBTLE);
  LinearLayout folderMore=section(exporting,"Экспорт папки и журнал",false);
  folderAuto=check(folderMore,"Подобрать «Авто» для каждого трека папки",false);
  folderAuto.setVisibility(View.GONE);
  button(folderMore,"Экспортировать всю папку",Home.CARD,this::exportAlbum,true);
  text(folderMore,"Журнал текущей сессии",16,Home.ACCENT);
  log=text(folderMore,prefs.getString("lastLog","Пока нет обработанных файлов."),14,Home.SUBTLE);

  setupAlbumMaster(pages[5]);

  int index=Math.max(0,Math.min(MasterPresets.NAMES.length-1,prefs.getInt("slot",0)));
  preset.setSelection(index);loadPreset(index);
  preset.setOnItemSelectedListener(selected(i->{
   if(i!=loadedSlot){prefs.edit().putInt("slot",i).apply();loadPreset(i);}
  }));
  showPage(directAlbum?5:0);arrange(getResources().getConfiguration());
 }
 @Override public void onConfigurationChanged(Configuration cfg){
  super.onConfigurationChanged(cfg);arrange(cfg);
 }
 private void arrange(Configuration cfg){
  // The actual scroll / player and all numeric editors always remain attached;
  // detaching MasterCompare would release its playback state.
  boolean wide=cfg.orientation==Configuration.ORIENTATION_LANDSCAPE && cfg.screenWidthDp>=560;
  if(root==null || landscape==wide)return;
  landscape=wide;
  if(wide){
   root.removeView(header);root.removeView(taskBar);
   root.setOrientation(LinearLayout.HORIZONTAL);
   scroll.setLayoutParams(new LinearLayout.LayoutParams(0,-1,1));
   rail.addView(header,new LinearLayout.LayoutParams(-1,-2));
   rail.addView(taskBar,new LinearLayout.LayoutParams(-1,-2));
   root.addView(railScroll,0,new LinearLayout.LayoutParams(Home.px(this,Math.min(290,Math.max(216,cfg.screenWidthDp*30/100))),-1));
  }else{
   rail.removeView(header);rail.removeView(taskBar);root.removeView(railScroll);
   root.setOrientation(LinearLayout.VERTICAL);
   scroll.setLayoutParams(new LinearLayout.LayoutParams(-1,0,1));
   root.addView(header,0,new LinearLayout.LayoutParams(-1,-2));
   root.addView(taskBar,new LinearLayout.LayoutParams(-1,-2));
  }
  for(int i=2;i<tabs.length;i++){
   Button b=tabs[i];((LinearLayout)b.getParent()).removeView(b);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);
   lp.rightMargin=Home.px(this,i==tabs.length-1?0:4);(wide?navSecond:nav).addView(b,lp);
  }
  navSecond.setVisibility(wide&&pageIndex>0&&pageIndex<4?View.VISIBLE:View.GONE);
  int pad=Home.px(this,wide?10:16);
  header.setPadding(pad,Home.px(this,4),pad,Home.px(this,3));
  taskBar.setPadding(pad,0,pad,0);
  content.setPadding(pad,pad,pad,pad);root.requestLayout();
 }
 private TextView readout(LinearLayout row,String unit){
  TextView t=new TextView(this);t.setText("—\n"+unit);t.setTextColor(Home.ACCENT);
  t.setTextSize(16);t.setGravity(android.view.Gravity.CENTER);
  t.setPadding(0,Home.px(this,8),0,Home.px(this,8));
  t.setBackground(Home.bg(this,Home.CARD));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);
  lp.setMargins(Home.px(this,2),0,Home.px(this,2),0);row.addView(t,lp);return t;
 }
 private void setupAlbumMaster(LinearLayout page){
  text(page,"Мастеринг альбома",23,Color.WHITE).setTypeface(Typeface.DEFAULT_BOLD);
  GuidedUi.step(page,"1. Выберите папку альбома");
  button(page,"Выбрать папку альбома",Home.MAIN_ACTION,()->pick(PICK_ALBUM_MASTER),true);
  albumMasterSelection=text(page,"Папка альбома не выбрана.",14,Home.SUBTLE);
  GuidedUi.step(page,"2. Выберите формат готовых песен");
  albumMasterFormat=spinner(page,"Формат альбома",new String[]{"WAV 24 бит · мастер","FLAC · без потерь","MP3 320 кбит/с","WAV 16 бит"});
  albumMasterFormat.setSelection(Math.max(0,Math.min(ALBUM_FORMATS.length-1,prefs.getInt("album163.format",0))));
  albumMasterFormat.setOnItemSelectedListener(selected(i->prefs.edit().putInt("album163.format",i).apply()));
  GuidedUi.note(page,"ANDRIK Signature · сбалансированный звук. Студия проанализирует все песни, рассчитает индивидуальные настройки и сохранит отдельные копии.");
  LinearLayout albumAdvanced=section(page,"Дополнительные настройки громкости",false);
  albumMasterTarget=spinner(albumAdvanced,"Цель альбома",new String[]{"−12 LUFS","−14 LUFS","−15 LUFS","−16 LUFS","−18 LUFS"});
  albumMasterTarget.setSelection(Math.max(0,Math.min(ALBUM_TARGETS.length-1,prefs.getInt("album163.target",1))));
  albumMasterTarget.setOnItemSelectedListener(selected(i->prefs.edit().putInt("album163.target",i).apply()));
  albumMasterPeak=spinner(albumAdvanced,"Потолок True Peak альбома",new String[]{"−1 dBTP","−1,5 dBTP","−2 dBTP"});
  albumMasterPeak.setSelection(Math.max(0,Math.min(ALBUM_PEAKS.length-1,prefs.getInt("album163.peak",1))));
  albumMasterPeak.setOnItemSelectedListener(selected(i->prefs.edit().putInt("album163.peak",i).apply()));
  albumMasterContrast=check(albumAdvanced,"Сохранить естественную разницу громкости песен",prefs.getBoolean("album163.contrast",true));
  albumMasterContrast.setOnCheckedChangeListener((b,on)->prefs.edit().putBoolean("album163.contrast",on).apply());
  text(albumAdvanced,"При включении тихие композиции сохраняют более мягкую подачу. При выключении треки стремятся к одной цели. Защита пиков имеет приоритет.",14,Home.SUBTLE);
  LinearLayout tags=section(page,"Теги и обложки альбома",false);
  text(tags,"Пустое поле сохраняет поддерживаемый исходный тег. Общая обложка встраивается во все треки, индивидуальная имеет приоритет. MP3/FLAC лучше всего поддерживают теги; у WAV показ обложки зависит от плеера.",14,Home.SUBTLE);
  albumArtist=albumTagField(tags,"Исполнитель","");
  albumName=albumTagField(tags,"Название альбома","Оставить исходное");
  albumYear=albumTagField(tags,"Год выпуска","Например 2027");
  albumYear.setInputType(InputType.TYPE_CLASS_NUMBER);
  albumGenre=albumTagField(tags,"Жанр","Например Melodic Metal");
  albumCoverPreview=albumArtPreview(tags);
  albumCoverLabel=text(tags,"Общая обложка: исходные изображения сохраняются",14,Home.SUBTLE);
  button(tags,"Выбрать обложку альбома",Home.CARD,()->pick(PICK_ALBUM_COVER),true);
  button(tags,"Убрать общую обложку",Home.CARD,()->{albumCover=null;updateAlbumTags();},true);
  albumAutoNumbers=check(tags,"Пронумеровать песни по порядку списка",false);
  albumAutoNumbers.setOnCheckedChangeListener((b,on)->updateAlbumTags());
  albumTrackChoice=spinner(tags,"Отдельная песня",new String[]{"Сначала выбери папку"});
  albumTrackChoice.setOnItemSelectedListener(selected(i->updateAlbumTags()));
  albumTrackCoverPreview=albumArtPreview(tags);
  albumTrackLabel=text(tags,"Выбери папку альбома.",14,Home.SUBTLE);
  button(tags,"Индивидуальная обложка песни",Home.CARD,()->{
   var selected=albumTrack();if(selected==null){alert("Выбери папку альбома","Сначала выбери альбом.");return;}
   pendingTrackCover=selected.uri();pick(PICK_TRACK_COVER);
  },true);
  button(tags,"Убрать индивидуальную обложку",Home.CARD,()->{
   var selected=albumTrack();if(selected!=null){trackCovers.remove(selected.uri());updateAlbumTags();}
  },true);
  button(tags,"Номер выбранной песни",Home.CARD,this::editAlbumTrackNumber,true);
  text(tags,"True Peak — расчётное измерение. Максимум контролируется после записи готовой копии.",13,Home.SUBTLE);
  GuidedUi.step(page,"3. Обработайте альбом");
  button(page,"Обработать весь альбом",Home.MAIN_ACTION,()->runAlbumMaster(true),true);
  button(page,"Проанализировать весь альбом",Home.CARD,()->runAlbumMaster(false),true);
  text(page,"Отчёт · до / после",19,Home.ACCENT).setTypeface(Typeface.DEFAULT_BOLD);
  albumMasterReport=text(page,prefs.getString("album163.report","Будут показаны показатели каждого трека и результат контрольного измерения."),15,Color.WHITE);
  albumMasterReport.setTextIsSelectable(true);
  button(page,"Скопировать отчёт",Home.CARD,()->{
   android.content.ClipboardManager c=getSystemService(android.content.ClipboardManager.class);
   if(c!=null){c.setPrimaryClip(android.content.ClipData.newPlainText("ANDRIK Album Master",albumMasterReport.getText()));status.setText("Отчёт скопирован.");}
  },true);
 }
 private android.widget.ImageView albumArtPreview(LinearLayout parent){
  var image=new android.widget.ImageView(this);image.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
  image.setContentDescription("Предпросмотр выбранной обложки");
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(Home.px(this,152),Home.px(this,152));
  lp.gravity=android.view.Gravity.CENTER_HORIZONTAL;parent.addView(image,lp);image.setVisibility(View.GONE);return image;
 }
 private static void setArtPreview(android.widget.ImageView view,CoverChoice art){
  if(view==null)return;view.setImageBitmap(art==null?null:art.preview());view.setVisibility(art==null?View.GONE:View.VISIBLE);
 }
 private EditText albumTagField(LinearLayout parent,String title,String hint){
  text(parent,title,14,Home.SUBTLE);
  EditText e=new EditText(this);e.setSingleLine(true);e.setTextColor(Color.WHITE);
  e.setHintTextColor(Home.SUBTLE);e.setHint(hint);e.setContentDescription(title);
  e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
  e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(250)});
  parent.addView(e,new LinearLayout.LayoutParams(-1,-2));controls.add(e);return e;
 }
 private MasterBackend.Source albumTrack(){
  if(albumTrackChoice==null||albumMasterItems.isEmpty())return null;
  int i=albumTrackChoice.getSelectedItemPosition();
  return i>=0&&i<albumMasterItems.size()?albumMasterItems.get(i):null;
 }
 private void updateAlbumTags(){
  if(albumCoverLabel!=null)albumCoverLabel.setText(albumCover==null?"Общая обложка: исходные изображения сохраняются":"Общая обложка: "+albumCover.name()+" · "+albumCover.width()+"×"+albumCover.height());
  setArtPreview(albumCoverPreview,albumCover);
  if(albumTrackLabel==null)return;
  var item=albumTrack();if(item==null){albumTrackLabel.setText("Выбери папку альбома.");setArtPreview(albumTrackCoverPreview,null);return;}
  CoverChoice art=trackCovers.get(item.uri());Integer no=trackNumbers.get(item.uri());
  setArtPreview(albumTrackCoverPreview,art==null?albumCover:art);
  albumTrackLabel.setText("Обложка: "+(art!=null?art.name():albumCover!=null?"общая для альбома":"исходная")
    +"\nНомер: "+(no!=null?no.toString():albumAutoNumbers.isChecked()?Integer.toString(position(albumTrackChoice)+1):"исходный"));
 }
 private void editAlbumTrackNumber(){
  var item=albumTrack();if(item==null){alert("Выбери папку альбома","Сначала выбери альбом.");return;}
  EditText number=new EditText(this);number.setSingleLine(true);number.setHint("Пусто = по общему правилу");
  number.setInputType(InputType.TYPE_CLASS_NUMBER);
  Integer old=trackNumbers.get(item.uri());if(old!=null)number.setText(Integer.toString(old));
  var d=new AlertDialog.Builder(this).setTitle("Номер · "+item.name()).setView(number)
    .setNegativeButton("Отмена",null).setPositiveButton("Сохранить",null).create();
  d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   String raw=Compat166.strip(number.getText().toString());
   if(raw.isEmpty())trackNumbers.remove(item.uri());
   else try{int n=Integer.parseInt(raw);if(n<1||n>9999)throw new NumberFormatException();trackNumbers.put(item.uri(),n);}
   catch(NumberFormatException e){number.setError("Номер от 1 до 9999");return;}
   updateAlbumTags();d.dismiss();
  }));d.show();
 }
 private CoverChoice readAlbumCover(Uri uri,AtomicBoolean ct)throws java.io.IOException{
  String name="Обложка";
  try(android.database.Cursor c=getContentResolver().query(uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){
   if(c!=null&&c.moveToFirst()&&c.getString(0)!=null)name=c.getString(0);
  }catch(RuntimeException ignored){}
  byte[] bytes;
  try(java.io.InputStream in=getContentResolver().openInputStream(uri)){
   if(in==null)throw new java.io.IOException("Не удалось открыть обложку.");
   java.io.ByteArrayOutputStream data=new java.io.ByteArrayOutputStream();
   byte[] buffer=new byte[65536];int n;
   while((n=in.read(buffer))!=-1){TrackLoudness.check(ct::get);if(data.size()+n>8*1024*1024)throw new java.io.IOException("Обложка больше 8 МБ.");data.write(buffer,0,n);}
   bytes=data.toByteArray();
  }
  android.graphics.BitmapFactory.Options info=new android.graphics.BitmapFactory.Options();info.inJustDecodeBounds=true;
  android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length,info);
  if(!("image/jpeg".equals(info.outMimeType)||"image/png".equals(info.outMimeType))||info.outWidth<1||info.outHeight<1||
      info.outWidth>8000||info.outHeight>8000||(long)info.outWidth*info.outHeight>36_000_000L)
   throw new java.io.IOException("Выбери корректную обложку JPG или PNG (до 8 МБ и 36 Мп).");
  android.graphics.BitmapFactory.Options small=new android.graphics.BitmapFactory.Options();
  small.inSampleSize=1;while(Math.max(info.outWidth,info.outHeight)/small.inSampleSize>512)small.inSampleSize*=2;
  android.graphics.Bitmap preview=android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length,small);
  if(preview==null)throw new java.io.IOException("Обложка не читается.");
  return new CoverChoice(name,uri,info.outMimeType,info.outWidth,info.outHeight,preview);
 }
 static int albumNameOrder(String a,String b){
  var pattern=java.util.regex.Pattern.compile("^([0-9]+)");
  var x=pattern.matcher(a);var y=pattern.matcher(b);boolean xn=x.find(),yn=y.find();
  if(xn!=yn)return xn?-1:1;
  if(xn){int c=new java.math.BigInteger(x.group(1)).compareTo(new java.math.BigInteger(y.group(1)));if(c!=0)return c;}
  return String.CASE_INSENSITIVE_ORDER.compare(a,b);
 }
 private static String tagText(EditText e){String x=Compat166.strip(e.getText().toString());return x.isEmpty()?null:x;}
 private void runAlbumMaster(boolean export){
  if(active!=null)return;
  if(albumMasterItems.size()<2){pick(PICK_ALBUM_MASTER);return;}
  List<MasterBackend.Source> items=List.copyOf(albumMasterItems);
  double target=ALBUM_TARGETS[position(albumMasterTarget)],peak=ALBUM_PEAKS[position(albumMasterPeak)];
  boolean contrast=albumMasterContrast.isChecked();
  MasterBackend.Format output=ALBUM_FORMATS[position(albumMasterFormat)];
  String artist=tagText(albumArtist),name=tagText(albumName),year=tagText(albumYear),genre=tagText(albumGenre);
  if(export&&year!=null&&!year.matches("[1-9][0-9]{3}")){albumYear.setError("Год: 4 цифры");alert("Проверь год","Укажи четырёхзначный год или оставь поле пустым.");return;}
  List<AlbumTags163.Edit> edits=new ArrayList<>();
  for(int i=0;i<items.size();i++){
   Uri uri=items.get(i).uri();CoverChoice art=trackCovers.getOrDefault(uri,albumCover);
   Integer override=trackNumbers.get(uri);
   String no=override!=null?override.toString():albumAutoNumbers.isChecked()?(i+1)+"/"+items.size():null;
   edits.add(new AlbumTags163.Edit(null,artist,name,year,genre,no,art==null?null:art.uri()));
  }
  String id=export?AlbumMaster.runId():null;
  String heading="ANDRIK Signature · Сбалансированный"
    +"\nЦентр "+metric(target," LUFS")+" · потолок "+metric(peak," dBTP")
    +" · "+(contrast?"с контрастом":"одинаковая цель")+" · "+output
    +(export?"\nMusic/ANDRIK Studio/MASTERING/ALBUM/"+id+"/":"")
    +(export?"\nТеги: "+(artist!=null?artist+" · ":"")+(name!=null?name+" · ":"")+(year!=null?year+" · ":"")+(genre!=null?genre+" · ":"")+"остальные поддерживаемые поля сохраняются."
      +(albumCover!=null?"\nОбщая обложка: "+albumCover.name():""):"");
  albumMasterJob=true;
  albumReport(heading+"\n\nАнализ начинается…");
  work("Анализирую весь альбом",(ct,p)->{
   List<MasterBackend.Scan> baseline=new ArrayList<>();
   List<Integer> positions=new ArrayList<>();
   List<String> rows=new ArrayList<>();
   for(int i=0;i<items.size();i++)rows.add((i+1)+". "+items.get(i).name()+"\nОжидает анализа.");
   int total=items.size();int failed=0,saved=0,limited=0;
   double scanPart=export?.4:1;
   for(int i=0;i<total;i++){
    TrackLoudness.check(ct::get);
    final int index=i;
    MasterBackend.Source item=items.get(i);
    try{
     MasterBackend.Scan x=backend.analyze(item,ct::get,(stage,f)->p.at(
       "Альбом · анализ "+(index+1)+"/"+total+" · "+stage,f<0?-1:scanPart*(index+f)/total));
     if(!Double.isFinite(x.stats().lufsI())||!Double.isFinite(x.stats().truePeakDbtp()))throw new java.io.IOException("Нет измеримой громкости.");
     baseline.add(x);positions.add(i);rows.set(i,albumRow(i,item.name(),x.stats(),Double.NaN,null,"Измерен."));
    }catch(CancellationException stop){throw stop;}
     catch(Exception error){failed++;rows.set(i,(i+1)+". "+item.name()+"\nОшибка анализа: "+reason(error));}
    String snapshot=albumTable(heading,rows,"Анализ: "+(i+1)+"/"+total);
    main(()->albumReport(snapshot));
   }
   if(baseline.size()<2)return new AlbumMasterUiResult(albumTable(heading,rows,"Нужны минимум две измеримые композиции. Экспорт не выполнялся."),"Альбом не обработан: недостаточно измеримых треков.");
   List<AlbumMaster.Track> plan=AlbumMaster.plan(baseline,target,peak,contrast,output);
   for(int i=0;i<plan.size();i++){
    AlbumMaster.Track track=plan.get(i);int index=positions.get(i);
    rows.set(index,albumRow(index,track.scan().source().name(),track.scan().stats(),track.options().target(),null,"Готов к обработке. "+toneSummary(track.options().dsp())));
   }
   String measured=albumTable(heading,rows,"Сравнительный анализ: "+baseline.size()+"/"+total+". "+(failed>0?"Ошибок: "+failed+". ":"")+"Индивидуальные цели рассчитаны.");
   main(()->albumReport(measured));
   if(!export)return new AlbumMasterUiResult(measured,"Анализ альбома готов: "+baseline.size()+"/"+total+".");
   for(int i=0;i<plan.size();i++){
    TrackLoudness.check(ct::get);
    final int sequence=i,index=positions.get(i);
    AlbumMaster.Track track=plan.get(i);MasterBackend.Render result=null;
    try{
     result=backend.renderAlbumMaster(track,id,edits.get(index),ct::get,(stage,f)->p.at(
       "Альбом · мастер "+(sequence+1)+"/"+plan.size()+" · "+stage,
       f<0?-1:scanPart+(1-scanPart)*(sequence+f)/plan.size()));
     if(result.saved()==null)throw new java.io.IOException("Нет сохранённой копии.");
     saved++;
     boolean reached=Math.abs(result.after().lufsI()-track.options().target())<=.5;
     if(!reached)limited++;
     String verdict=reached?"Сохранён · цель достигнута.":"Сохранён · цель не достигнута, измеренный уровень указан.";
     rows.set(index,albumRow(index,track.scan().source().name(),result.before().stats(),track.options().target(),result.after(),verdict+" "+toneSummary(result.applied().dsp())));
    }catch(CancellationException stop){throw stop;}
     catch(Exception error){failed++;rows.set(index,albumRow(index,track.scan().source().name(),track.scan().stats(),track.options().target(),null,"Ошибка экспорта: "+reason(error)));}
    finally{deleteTemp(result);}
    String snapshot=albumTable(heading,rows,"Сохранено "+saved+"/"+total+" · ошибок "+failed+" · отклонений цели "+limited);
    main(()->albumReport(snapshot));
   }
   String result="Сохранено "+saved+" из "+total+" · ошибок "+failed+" · отклонений цели "+limited+".";
   return new AlbumMasterUiResult(albumTable(heading,rows,result),result);
  },done->{albumMasterJob=false;albumReport(done.report());status.setText(done.status());appendLog(done.status());});
 }
 private record AlbumMasterUiResult(String report,String status){}
 private static String albumTable(String heading,List<String> rows,String summary){
  return heading+"\n\n"+summary+"\n\n"+String.join("\n\n",rows);
 }
 private static String albumRow(int index,String name,MasterAnalysis.Result before,double target,MasterAnalysis.Result after,String state){
  return (index+1)+". "+name
   +"\nLUFS-I: "+metric(before.lufsI(),"")+" → "+(after==null?"—":metric(after.lufsI(),""))+(Double.isFinite(target)?"  (цель "+metric(target,"")+")":"")
   +"\ndBTP: "+metric(before.truePeakDbtp(),"")+" → "+(after==null?"—":metric(after.truePeakDbtp(),""))
   +"\nLRA: "+metric(before.lra(),"")+" → "+(after==null?"—":metric(after.lra(),""))
   +"\n"+state;
 }
 private void albumReport(String value){
  albumMasterReport.setText(value);
  prefs.edit().putString("album163.report",value).apply();
 }
 private void showPage(int page){
  if(pageIndex==page)return;
  pageIndex=page;
  for(int i=0;i<pages.length;i++)pages[i].setVisibility(i==page?View.VISIBLE:View.GONE);
  for(int i=0;i<tabs.length;i++){
   boolean on=i==page;Button b=tabs[i];b.setSelected(on);
   b.setTextColor(on?Home.ACCENT:Color.WHITE);
   var bg=Home.bg(this,on?Home.MAIN_ACTION:Home.CARD);
   if(on)bg.setStroke(Home.px(this,2),Home.ACCENT);b.setBackground(bg);
  }
  nav.setVisibility(page>0&&page<4?View.VISIBLE:View.GONE);
  navSecond.setVisibility(landscape&&page>0&&page<4?View.VISIBLE:View.GONE);
  refreshGuidedActions();
  if(page==4)folderAuto.setVisibility(!album.isEmpty()&&position(mode)==0?View.VISIBLE:View.GONE);
  scroll.scrollTo(0,0);
  // Marshal the scroll after layout as hidden pages may have had a different height.
  scroll.post(()->{if(pageIndex==page)scroll.scrollTo(0,0);});
 }

 private void refreshGuidedActions(){
  boolean selected=source!=null;
  if(quickAuto!=null){quickAuto.setVisibility(selected?View.VISIBLE:View.GONE);quickAuto.setEnabled(selected&&active==null);}
  if(listenStep!=null){listenStep.setVisibility(selected?View.VISIBLE:View.GONE);listenStep.setText(compareFile==null?"Прослушайте исходник или нажмите «Улучшить автоматически»":"3. Сравните оригинал и результат, затем сохраните");}
  if(exportNav!=null)exportNav.setVisibility(pageIndex>=4||pageIndex==0&&compareFile==null?View.GONE:View.VISIBLE);
 }
 private LinearLayout section(LinearLayout parent,String title,boolean open){
  LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);
  body.setPadding(Home.px(this,6),0,Home.px(this,6),Home.px(this,9));
  button(parent,(open?"−  ":"+  ")+title,Home.CARD,()->{},false).setOnClickListener(v->{
   boolean show=body.getVisibility()!=View.VISIBLE;
   body.setVisibility(show?View.VISIBLE:View.GONE);
   ((Button)v).setText((show?"−  ":"+  ")+title);
   v.setContentDescription(title+(show?", развёрнуто":", свёрнуто"));
  });
  body.setVisibility(open?View.VISIBLE:View.GONE);
  parent.addView(body,new LinearLayout.LayoutParams(-1,-2));return body;
 }
 private TextView text(LinearLayout in,String value,int size,int color){
  TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
  t.setPadding(0,Home.px(this,6),0,Home.px(this,7));in.addView(t,new LinearLayout.LayoutParams(-1,-2));return t;
 }
 private Button button(LinearLayout in,String name,int color,Runnable action,boolean disableWhileWorking){
  Button b=Home.button(this,name,color,action);
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,Home.px(this,4),0,Home.px(this,4));
  in.addView(b,p);if(disableWhileWorking)controls.add(b);return b;
 }
 private CheckBox check(LinearLayout in,String title,boolean initial){
  CheckBox b=new CheckBox(this);b.setText(title);b.setTextSize(15);b.setTextColor(Color.WHITE);
  b.setButtonTintList(ColorStateList.valueOf(Home.ACCENT));b.setChecked(initial);b.setMinHeight(Home.px(this,48));
  in.addView(b,new LinearLayout.LayoutParams(-1,-2));controls.add(b);return b;
 }
 private Spinner spinner(LinearLayout in,String title,String[] names){
  if(title!=null)text(in,title,14,Home.SUBTLE);
  Spinner s=new Spinner(this,Spinner.MODE_DROPDOWN);
  s.setMinimumHeight(Home.px(this,48));s.setContentDescription(title==null?"Трек в папке":title);
  s.setBackgroundTintList(ColorStateList.valueOf(Home.ACCENT));s.setPopupBackgroundDrawable(Home.bg(this,Home.PAGE));
  spinnerItems(s,names);in.addView(s,new LinearLayout.LayoutParams(-1,-2));controls.add(s);return s;
 }
 private void spinnerItems(Spinner s,String[] names){
  ArrayAdapter<String> a=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,names){
   @Override public View getView(int i,View old,android.view.ViewGroup g){
    View v=super.getView(i,old,g);if(v instanceof TextView t){t.setTextColor(Color.WHITE);t.setTextSize(16);}
    return v;
   }
   @Override public View getDropDownView(int i,View old,android.view.ViewGroup g){
    View v=super.getDropDownView(i,old,g);
    if(v instanceof TextView t){
     boolean current=i==s.getSelectedItemPosition();
     t.setBackgroundColor(current?Home.MAIN_ACTION:Home.PAGE);
     t.setTextColor(current?Home.ACCENT:Color.WHITE);
    }
    return v;
   }
  };
  a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);
 }
 private AdapterView.OnItemSelectedListener selected(Consumer<Integer> consumer){
  return new AdapterView.OnItemSelectedListener(){
   @Override public void onItemSelected(AdapterView<?> v,View row,int n,long id){consumer.accept(n);}
   @Override public void onNothingSelected(AdapterView<?> v){}
  };
 }
 private record Spec(String label,double min,double max){}
 private static Spec n(String label,double min,double max){return new Spec(label,min,max);}
 private record NumberField(LinearLayout row,EditText input,Spec spec){
  void put(double value){input.setText(numberText(value));}
  double read(){
   try{
    double value=Double.parseDouble(Compat166.strip(input.getText().toString()).replace(',','.'));
    if(Double.isFinite(value)&&value>=spec.min&&value<=spec.max)return value;
   }catch(NumberFormatException ignored){}
   String range="От "+numberText(spec.min)+" до "+numberText(spec.max);
   input.setError(range);
   throw new IllegalArgumentException(spec.label+": "+range.toLowerCase(Locale.ROOT));
  }
 }
 private NumberField number(LinearLayout in,Spec spec){return number(in,spec,false);}
 private NumberField number(LinearLayout in,Spec spec,boolean compact){
  LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.VERTICAL);
  TextView label=text(row,spec.label,compact?12:14,Home.SUBTLE);
  if(compact)label.setPadding(0,Home.px(this,4),0,0);
  EditText e=new EditText(this);e.setSingleLine(true);e.setTextColor(Color.WHITE);
  e.setBackgroundTintList(ColorStateList.valueOf(Home.ACCENT));
  e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL|InputType.TYPE_NUMBER_FLAG_SIGNED);
  e.setContentDescription(spec.label);e.setMinHeight(Home.px(this,48));row.addView(e,new LinearLayout.LayoutParams(-1,-2));
  LinearLayout.LayoutParams lp=compact?new LinearLayout.LayoutParams(0,-2,1):new LinearLayout.LayoutParams(-1,-2);
  if(compact)lp.rightMargin=Home.px(this,4);
  in.addView(row,lp);controls.add(e);return new NumberField(row,e,spec);
 }
 private record Group(CheckBox enabled,LinearLayout body,NumberField[] fields){
  void put(boolean on,double... values){
   enabled.setChecked(on);body.setVisibility(on?View.VISIBLE:View.GONE);
   for(int i=0;i<values.length;i++)fields[i].put(values[i]);
  }
  double get(int i,double neutral,boolean all){return all||enabled.isChecked()?fields[i].read():neutral;}
 }
 private Group group(LinearLayout in,String title,Spec... specs){
  CheckBox on=check(in,title,false);
  LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);
  body.setPadding(Home.px(this,12),0,0,Home.px(this,8));in.addView(body);
  NumberField[] fields=new NumberField[specs.length];for(int i=0;i<specs.length;i++)fields[i]=number(body,specs[i]);
  body.setVisibility(View.GONE);
  on.setOnCheckedChangeListener((b,v)->body.setVisibility(v?View.VISIBLE:View.GONE));return new Group(on,body,fields);
 }
 private void watchEq(){
  for(Group group:new Group[]{eq,bass,high,presence}){
   group.enabled.setOnCheckedChangeListener((b,on)->{
    group.body.setVisibility(on?View.VISIBLE:View.GONE);updateEqGraph();
   });
   for(NumberField field:group.fields)field.input.addTextChangedListener(new TextWatcher(){
    @Override public void beforeTextChanged(CharSequence s,int start,int count,int after){}
    @Override public void onTextChanged(CharSequence s,int start,int before,int count){}
    @Override public void afterTextChanged(Editable s){if(!graphEditing)updateEqGraph();}
   });
  }
 }
 private double graphValue(NumberField field,double fallback){
  try{
   double value=Double.parseDouble(Compat166.strip(field.input.getText().toString()).replace(',','.'));
   return Double.isFinite(value)?value:fallback;
  }catch(NumberFormatException ignored){return fallback;}
 }
 private void openStemMixer(){
  Intent i=new Intent(this,StemMixerActivity.class);
  if(source!=null)i.setData(source.uri());startActivity(i);
 }
 private void updateEqGraph(){
  if(eqGraph==null||eq==null||bass==null||high==null||presence==null||graphEditing)return;
  int nativeRate=analysis==null?48000:analysis.stats().rate();
  double center=graphValue(eq.fields[0],1000),q=graphValue(eq.fields[1],1),gain=graphValue(eq.fields[2],0);
  double lo=bass.enabled.isChecked()?graphValue(bass.fields[0],0):0;
  double hi=high.enabled.isChecked()?graphValue(high.fields[0],0):0;
  double pr=presence.enabled.isChecked()?graphValue(presence.fields[0],0):0;
  long studio=console.state();
  eqGraph.update(nativeRate,center,q,gain,lo,hi,pr,eq.enabled.isChecked(),studio);
  console.update(nativeRate,analysis==null?null:analysis.stats().bandDb(),
   new MasterDsp.EqShape(nativeRate,center,q,eq.enabled.isChecked()?gain:0,lo,hi,pr,studio),lo,hi);
 }
 private static String numberText(double value){
  if(value==(long)value)return Long.toString((long)value);
  return Double.toString(value);
 }
 private static int match(int[] array,int val,int fallback){for(int i=0;i<array.length;i++)if(array[i]==val)return i;return fallback;}
 private static int position(Spinner s){return Math.max(0,s.getSelectedItemPosition());}
 private MasterDsp.Settings readDsp(boolean all){
  MasterDsp.Settings neutral=MasterDsp.Settings.neutral();
  return new MasterDsp.Settings(
   eq.get(0,neutral.eqHz(),all),eq.get(1,neutral.eqQ(),all),eq.get(2,0,all),bass.get(0,0,all),high.get(0,0,all),
   compression.get(0,neutral.compThresholdDb(),all),compression.get(1,1,all),
   dynamic.get(0,neutral.dynamicHz(),all),dynamic.get(1,neutral.dynamicThresholdDb(),all),dynamic.get(2,0,all),
   deEss.get(0,neutral.deEssHz(),all),deEss.get(1,neutral.deEssThresholdDb(),all),deEss.get(2,0,all),
   width.get(0,1,all),ms.get(0,0,all),ms.get(1,0,all),saturation.get(0,0,all),presence.get(0,0,all),console.state());
 }
 private MasterBackend.Options options(boolean all){
  MasterDsp.Settings settings=readDsp(all);
  int ti=position(target),fi=position(format),ri=position(rate);
  double goal=ti<TARGETS.length?TARGETS[ti]:customTarget.read();
  MasterBackend.Format selected=MasterBackend.Format.values()[fi];
  int selectedRate=RATES[ri];
  if(selected==MasterBackend.Format.MP3 && selectedRate==96000)
   throw new IllegalArgumentException("Для MP3 выбери 44,1 или 48 кГц. Для 96 кГц подойдёт WAV или FLAC.");
  return new MasterBackend.Options(settings,goal,ceiling.read(),normalize.isChecked(),limit.isChecked(),
   dither.isChecked()&&selected!=MasterBackend.Format.WAV32&&selected!=MasterBackend.Format.MP3,
   selected,selectedRate,BITRATES[position(bitrate)]);
 }
 private void applyOptions(MasterBackend.Options o){
  MasterDsp.Settings d=o.dsp();console.state(d.studio());
  eq.put(d.eqDb()!=0,d.eqHz(),d.eqQ(),d.eqDb());
  bass.put(d.bassDb()!=0,d.bassDb());high.put(d.trebleDb()!=0,d.trebleDb());
  presence.put(d.presenceDb()!=0,d.presenceDb());
  compression.put(d.compRatio()!=1,d.compThresholdDb(),d.compRatio());
  dynamic.put(d.dynamicDepthDb()!=0,d.dynamicHz(),d.dynamicThresholdDb(),d.dynamicDepthDb());
  deEss.put(d.deEssDepthDb()!=0,d.deEssHz(),d.deEssThresholdDb(),d.deEssDepthDb());
  width.put(d.width()!=1,d.width());ms.put(d.midDb()!=0||d.sideDb()!=0,d.midDb(),d.sideDb());
  saturation.put(d.saturation()!=0,d.saturation());
  normalize.setChecked(o.normalize());limit.setChecked(o.limit());dither.setChecked(o.dither());
  int index=TARGETS.length;for(int i=0;i<TARGETS.length;i++)if(TARGETS[i]==o.target())index=i;
  customTarget.put(o.target());target.setSelection(index);
  customTarget.row.setVisibility(index==TARGETS.length?View.VISIBLE:View.GONE);
  ceiling.put(o.ceiling());format.setSelection(o.format().ordinal());
  rate.setSelection(match(RATES,o.rate(),0));bitrate.setSelection(match(BITRATES,o.bitrate(),BITRATES.length-1));
  bitrate.setEnabled(active==null && o.format()==MasterBackend.Format.MP3);updateEqGraph();
 }
 private MasterBackend.Options readPreset(int slot){
  MasterBackend.Options fallback=MasterPresets.preset(slot);
  return MasterPresets.decode(prefs.getString("profile."+slot,""),fallback);
 }
 // New controls are appended so existing saved bypass masks keep their meaning.
 private Group[] tools(){return new Group[]{eq,bass,high,compression,dynamic,deEss,width,ms,saturation,presence};}
 private int mask(){
  int bits=0;Group[] groups=tools();
  for(int i=0;i<groups.length;i++)if(groups[i].enabled().isChecked())bits|=1<<i;
  return bits;
 }
 private void loadPreset(int slot){
  loadedSlot=slot;
  var profile=readPreset(slot);
  profileDsp=profile.dsp();
  applyOptions(profile);
  int bits=prefs.getInt("tools."+slot,-1);
  if(bits<0)return;
  Group[] groups=tools();
  for(int i=0;i<groups.length;i++){
   boolean on=(bits&(1<<i))!=0;
   groups[i].enabled().setChecked(on);
   groups[i].body().setVisibility(on?View.VISIBLE:View.GONE);
  }
  try{profileDsp=readDsp(false);}
  catch(IllegalArgumentException invalid){profileDsp=MasterPresets.preset(slot).dsp();}
 }
 private void savePreset(){
  MasterBackend.Options o;
  try{o=options(true);}catch(IllegalArgumentException ex){alert("Проверь настройки профиля",reason(ex));return;}
  int i=position(preset);
  prefs.edit().putString("profile."+i,MasterPresets.encode(o)).putInt("tools."+i,mask()).putInt("slot",i).apply();
  profileDsp=readDsp(false);
  status.setText("Сохранён профиль: "+MasterPresets.NAMES[i]);
 }
 private void resetPreset(){
  if(active!=null)return;
  int i=position(preset);
  new AlertDialog.Builder(this).setTitle("Сбросить "+MasterPresets.NAMES[i]+"?")
   .setMessage("Сохранённые настройки этого профиля заменятся заводскими.")
   .setPositiveButton("Сбросить",(d,n)->{
    prefs.edit().remove("profile."+i).remove("tools."+i).apply();loadPreset(i);
    status.setText("Профиль восстановлен.");
   }).setNegativeButton("Отмена",null).show();
 }
 private MasterBackend.Options readOptions(){
  try{return options(false);}
  catch(IllegalArgumentException ex){status.setText("Проверь настройки: "+reason(ex));alert("Проверь настройки",reason(ex));return null;}
 }
 private void pick(int kind){
  if(active!=null)return;
  boolean folder=kind==PICK_ALBUM||kind==PICK_ALBUM_MASTER;
  Intent i=new Intent(folder?Intent.ACTION_OPEN_DOCUMENT_TREE:Intent.ACTION_OPEN_DOCUMENT);
  if(!folder){boolean cover=kind==PICK_ALBUM_COVER||kind==PICK_TRACK_COVER;
   i.setType(cover?"image/*":"audio/*");i.addCategory(Intent.CATEGORY_OPENABLE);
   if(cover)i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/jpeg","image/png"});
  }
  i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
  try{startActivityForResult(i,kind);}
  catch(ActivityNotFoundException e){alert("Не удалось открыть «Файлы»","Выбор аудио недоступен на этом устройстве.");}
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(result!=RESULT_OK||data==null||data.getData()==null||active!=null)return;
  Uri uri=data.getData();
  if(request==PICK_AUDIO||request==PICK_AND_MASTER)work("Открываю трек",(ct,p)->backend.source(uri),s->{
   album=List.of();albumUri=null;tracks.setVisibility(View.GONE);select(s);
   if(request==PICK_AND_MASTER)auto();else analyze();
  });
  if(request==PICK_ALBUM)work("Читаю папку",(ct,p)->backend.folder(uri,ct::get),items->{
   if(items.isEmpty()){alert("Нет треков","В этой папке не найдено поддерживаемых аудиофайлов.");return;}
   album=List.copyOf(items);albumUri=uri;select(album.get(0));
   String[] names=new String[album.size()];for(int j=0;j<names.length;j++)names[j]=album.get(j).name();
   spinnerChanging=true;spinnerItems(tracks,names);tracks.setSelection(0);tracks.setVisibility(View.VISIBLE);spinnerChanging=false;
   analyze();
  });
  if(request==PICK_ALBUM_MASTER)work("Читаю папку альбома",(ct,p)->backend.folder(uri,ct::get),items->{
   if(items.size()<2){alert("Нужны минимум две композиции","Выбери папку с альбомом. Поддерживаются MP3, WAV, FLAC и другие аудиофайлы.");return;}
   List<MasterBackend.Source> ordered=new ArrayList<>(items);
   ordered.sort((a,b)->albumNameOrder(a.name(),b.name()));
   albumMasterItems=List.copyOf(ordered);trackCovers.clear();trackNumbers.clear();pendingTrackCover=null;
   String[] namesForTags=new String[ordered.size()];for(int j=0;j<ordered.size();j++)namesForTags[j]=(j+1)+". "+ordered.get(j).name();
   spinnerItems(albumTrackChoice,namesForTags);albumTrackChoice.setSelection(0);updateAlbumTags();
   StringBuilder names=new StringBuilder("Выбрано: "+items.size()+" треков");
   for(int j=0;j<ordered.size();j++)names.append("\n").append(j+1).append(". ").append(ordered.get(j).name());
   albumMasterSelection.setText(names.toString());
   status.setText("Альбом выбран. Можно начать анализ.");showPage(5);
  });
  if(request==PICK_ALBUM_COVER||request==PICK_TRACK_COVER){
   Uri track=pendingTrackCover;pendingTrackCover=null;
   work("Открываю обложку",(ct,p)->readAlbumCover(uri,ct),art->{
    if(request==PICK_ALBUM_COVER)albumCover=art;
    else if(track!=null&&albumMasterItems.stream().anyMatch(x->x.uri().equals(track)))trackCovers.put(track,art);
    updateAlbumTags();status.setText("Обложка выбрана.");
   });
  }
  if(request==PICK_REFERENCE)work("Анализирую эталон",(ct,p)->backend.analyze(backend.source(uri),ct::get,p),r->{
   reference=r;showReference();status.setText("Эталон готов: "+r.source().name());
  });
 }
 private void select(MasterBackend.Source s){
  clearCompare();source=s;analysis=null;refreshGuidedActions();sourceLabel.setText(album.isEmpty()?"Обработка на телефоне. Исходник не меняется.":"В папке "+album.size()+" треков. Выбери трек для прослушивания.");
  compare.setVisibility(View.VISIBLE);
  trackTitle.setText(s.name());
  inputMeasurements.setText("Трек ещё не измерен.");shortTerm.update(null);updateEqGraph();
  loudnessCard.setText("—\nLUFS-I");peakCard.setText("—\ndBTP");rangeCard.setText("—\nLRA");
  resultText.setText("");resultText.setVisibility(View.GONE);
 }
 private void analyze(){
  if(!requireSource()||active!=null)return;
  MasterBackend.Source selected=source;
  work("Анализирую "+selected.name(),(ct,p)->backend.analyze(selected,ct::get,p),scan->{
   analysis=scan;showMeasurements();compare.bindOriginal(selected.uri(),scan.stats());status.setText("Анализ готов: "+scan.source().name());
  });
 }
 private void showMeasurements(){
  if(analysis==null)return;
  MasterAnalysis.Result stats=analysis.stats();
  loudnessCard.setText(metric(stats.lufsI(),"")+"\nLUFS-I");
  peakCard.setText(metric(stats.truePeakDbtp(),"")+"\ndBTP");
  rangeCard.setText(metric(stats.lra(),"")+"\nLU LRA");
  inputMeasurements.setText(analysis.properties()+"\n\n"+measure(stats,true));
  shortTerm.update(analysis.stats());updateEqGraph();
  showReference();
 }
 private void showReference(){
  if(reference==null){referenceLabel.setText("Эталон не выбран. При выборе автомастеринг сможет сравнить баланс и динамику.");return;}
  MasterAnalysis.Result r=reference.stats();
  StringBuilder t=new StringBuilder(reference.source().name()).append("\n").append(measure(r,false));
  if(analysis!=null){
   MasterAnalysis.Result a=analysis.stats();
   t.append("\nРазница выбранного трека и эталона (трек − эталон): ")
    .append(metric(a.lufsI()-r.lufsI()," LU")).append(" по громкости, ")
    .append(metric(a.lra()-r.lra()," LU")).append(" по LRA.");
   double[] old=a.bandDb(),ref=r.bandDb();String[] labels=MasterAnalysis.BAND_LABELS;
   t.append("\nБаланс по полосам:\n");
   for(int i=0;i<Math.min(labels.length,Math.min(old.length,ref.length));i++)
    t.append(labels[i]).append(": ").append(metric(old[i]-ref[i]," дБ")).append(i%2==0?"    ":"\n");
  }
  referenceLabel.setText(t.toString());
 }
 private static String measure(MasterAnalysis.Result a,boolean details){
  double[] bands=a.bandDb();String[] labels=MasterAnalysis.BAND_LABELS;
  String s=metric(a.lufsI()," LUFS-I")+"  ·  "+metric(a.truePeakDbtp()," dBTP")+
   "\nДинамика: "+metric(a.lra()," LU LRA")+"  ·  "+metric(a.crestDb()," дБ пик / RMS")+
   "\nБаланс: "+bands(bands,labels);
  if(!details)return s;
  s+="\nМакс. LUFS-S (3 с): "+metric(a.lufsSMax()," LUFS")+
   "\nRMS: "+metric(a.rmsDbfs()," dBFS")+
   "\nСтерео: корреляция "+metric(a.phaseCorrelation(),"")+"  ·  относительная ширина "+metric(a.stereoWidth(),"")+
   "\nКлиппинг: "+a.clippedSamples()+" семплов у полной шкалы"+
   "\n"+String.format(Locale.ROOT,"%d:%02d · %d Гц · %d канал(а)",(long)a.durationSeconds()/60,(long)a.durationSeconds()%60,a.rate(),a.channels());
  if(!a.recommendations().isEmpty())s+="\n\nРекомендации:\n• "+String.join("\n• ",a.recommendations());
  return s;
 }
 private static String bands(double[] v,String[] labels){
  StringBuilder b=new StringBuilder();
  for(int i=0;i<Math.min(v.length,labels.length);i++){
   if(i!=0)b.append(i%2==0?"\n":"    ");
   b.append(labels[i]).append(": ").append(metric(v[i]," дБ"));
  }
  return b.toString();
 }
 private static String metric(double value,String unit){return Double.isFinite(value)?String.format(Locale.ROOT,"%.1f%s",value,unit):"—";}

 private final class ShortTermChart extends View{
  private final Paint stroke=new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path line=new Path();
  private double[] values=new double[0];
  private long seconds;
  ShortTermChart(){super(MasteringActivity.this);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);}
  void update(MasterAnalysis.Result stats){
   values=stats==null?new double[0]:stats.lufsSTimeline();seconds=stats==null?0:(long)stats.durationSeconds();
   setVisibility(values.length<2?GONE:VISIBLE);
   setContentDescription("График кратковременной громкости за "+clock(seconds)+
    (stats==null?"":". Максимум "+metric(stats.lufsSMax()," LUFS")));
   invalidate();
  }
  @Override protected void onDraw(Canvas c){
   super.onDraw(c);
   if(values.length<2)return;
   int w=getWidth(),h=getHeight(),pad=Home.px(MasteringActivity.this,9),text=Home.px(MasteringActivity.this,11);
   float left=pad,top=text+4*pad/3f,right=w-pad,bottom=h-2*pad-3;
   if(right<=left||bottom<=top)return;
   double lo=Double.POSITIVE_INFINITY,hi=Double.NEGATIVE_INFINITY;
   for(double d:values)if(Double.isFinite(d)){lo=Math.min(lo,d);hi=Math.max(hi,d);}
   if(!Double.isFinite(lo)||!Double.isFinite(hi))return;
   double spread=Math.max(4,hi-lo);lo-=1;hi=lo+spread+2;
   stroke.setStyle(Paint.Style.FILL);stroke.setColor(Home.CARD);c.drawRect(0,0,w,h,stroke);
   stroke.setColor(Home.SUBTLE);stroke.setTextSize(text);
   c.drawText("LUFS-S · окно 3 с",pad,text+pad,stroke);
   String scale=String.format(Locale.ROOT,"%.0f…%.0f",lo,hi);
   c.drawText(scale,right-stroke.measureText(scale),text+pad,stroke);
   c.drawText("0:00",pad,h-pad/2f,stroke);
   String end=clock(seconds);c.drawText(end,right-stroke.measureText(end),h-pad/2f,stroke);
   stroke.setColor(Home.BORDER);stroke.setStrokeWidth(1);
   c.drawLine(left,top,right,top,stroke);c.drawLine(left,(top+bottom)/2,right,(top+bottom)/2,stroke);
   c.drawLine(left,bottom,right,bottom,stroke);
   line.reset();boolean start=true;
   for(int i=0;i<values.length;i++){
    double d=values[i];
    if(!Double.isFinite(d)){start=true;continue;}
    float x=left+(right-left)*i/Math.max(1,values.length-1);
    float y=(float)(bottom-(bottom-top)*(d-lo)/(hi-lo));
    if(start){line.moveTo(x,y);start=false;}else line.lineTo(x,y);
   }
   stroke.setColor(Home.ACCENT);stroke.setStyle(Paint.Style.STROKE);
   stroke.setStrokeWidth(Math.max(2,Home.px(MasteringActivity.this,2)));c.drawPath(line,stroke);
   stroke.setStyle(Paint.Style.FILL);
  }
 }

 private MasterBackend.Auto autoPlan(){
  var app=getApplicationContext();
  return new MasterBackend.Auto(position(intensity),reference==null?null:reference.stats(),(raw,stats,cancel)->{
   if(stats.durationSeconds()<3)return MasterContent.Hints.NONE;
   try(var model=YamnetClassifier.open(app)){
    return MasterContent.analyze(raw,stats,model::music,cancel);
   }
  });
 }
 private void auto(){
  if(active!=null)return;
  if(source==null){pick(PICK_AND_MASTER);return;}
  MasterBackend.Options o=readOptions();if(o==null)return;
  MasterBackend.Source selected=source;
  MasterBackend.Options profile=o.withDsp(profileDsp);
  MasterBackend.Auto plan=autoPlan();
  String label=MasterPresets.NAMES[loadedSlot]+" · "+intensity.getSelectedItem();
  work("Рассчитываю автомастеринг",(ct,p)->backend.renderAuto(selected,profile,plan,false,ct::get,p),r->{
   applyOptions(r.applied());
   folderAuto.setChecked(!album.isEmpty()&&position(mode)==0);
   present(r,false,label+"\n"+modelNote(r.hints()));
  });
 }
 private static String modelNote(MasterContent.Hints hints){
  if(hints.windows()==0)return "Настройка по измерениям без ИИ";
  if(!hints.used())return "YAMNet не распознал устойчивый стиль. Настройка по измерениям";
  List<String> cues=new ArrayList<>();
  if(hints.rock()>0)cues.add("рок");
  if(hints.electronic()>0)cues.add("электроника");
  if(hints.vocals()>0)cues.add("вокал");
  if(hints.acoustic()>0)cues.add("акустика");
  return "ИИ · YAMNet учёл признаки ("+String.join(", ",cues)+")";
 }
 private void render(boolean save){
  if(!requireSource()||active!=null)return;
  MasterBackend.Options o=readOptions();if(o==null)return;
  MasterBackend.Source selected=source;
  work(save?"Экспортирую "+selected.name():"Готовлю сравнение",(ct,p)->
   backend.render(selected,o,save,ct::get,p),r->{
    if(!save)folderAuto.setChecked(false);
    present(r,save,save?"Экспорт":"Предпросмотр");
   });
 }
 private void present(MasterBackend.Render r,boolean saved,String label){
  clearCompare();analysis=r.before();showMeasurements();
  compareFile=r.file();
  MasterAnalysis.Result a=r.before().stats(),b=r.after();
  if(compareFile!=null&&compareFile.isFile())compare.bind(r.before().source().uri(),compareFile,a.lufsI(),b.lufsI(),a,b);
  String delta=label+"\n"+r.before().source().name()+
   "\n"+toneSummary(r.applied().dsp())+
   "\nГромкость: "+metric(a.lufsI(),"")+" → "+metric(b.lufsI()," LUFS-I")+
   "\nTrue Peak: "+metric(a.truePeakDbtp(),"")+" → "+metric(b.truePeakDbtp()," dBTP")+
   "\nLRA: "+metric(a.lra(),"")+" → "+metric(b.lra()," LU");
  if(saved&&r.saved()!=null)delta+="\nСохранена отдельная копия.";
  resultText.setText(delta);resultText.setVisibility(View.VISIBLE);if(!saved){showPage(0);scroll.scrollTo(0,0);}refreshGuidedActions();status.setText(saved?"Файл экспортирован.":"Обработанная версия готова к сравнению.");
  appendLog(delta);
 }
 private static String toneSummary(MasterDsp.Settings d){
  return String.format(Locale.ROOT,"Низ %+.1f дБ · 2,4 кГц %+.1f дБ · верх %+.1f дБ",d.bassDb(),d.presenceDb(),d.trebleDb());
 }
 private record AlbumResult(int saved,int failed,int total){}
 private void exportAlbum(){
  if(active!=null)return;
  if(album.isEmpty()||albumUri==null){alert("Выбери папку","Открой «Плеер» и выбери папку с треками.");return;}
  MasterBackend.Options settings=readOptions();if(settings==null)return;
  List<MasterBackend.Source> items=List.copyOf(album);
  boolean linked=position(mode)==1;
  MasterBackend.Auto plan=!linked&&folderAuto.isChecked()?autoPlan():null;
  MasterBackend.Options profile=settings.withDsp(profileDsp);
  work("Готовлю очередь из "+items.size()+" треков",(ct,p)->{
   final int total=items.size();int ok=0,bad=0;
   List<MasterBackend.Scan> baseline=new ArrayList<>();
   List<MasterBackend.Source> approved=new ArrayList<>();
   if(linked){
    for(int i=0;i<total;i++){
     if(ct.get())throw new CancellationException();
     int idx=i;
     MasterBackend.Source s=items.get(i);
     p.at("Альбом · анализ "+(i+1)+"/"+total+" · "+s.name(),i/(2d*total));
     try{
      MasterBackend.Scan a=backend.analyze(s,ct::get,(stage,f)->p.at(
       "Альбом · анализ "+(idx+1)+"/"+total+" · "+stage,(idx+Math.max(0,f))/(2d*total)));
      baseline.add(a);approved.add(s);
     }catch(CancellationException stop){throw stop;}
     catch(Exception error){bad++;String entry=s.name()+"\nПропущен: "+reason(error);main(()->appendLog(entry));}
    }
   }else approved.addAll(items);
   double shift=linked&&!baseline.isEmpty()?backend.albumShift(baseline,settings):0;
   int size=approved.size();double base=linked?.5:0;
   for(int i=0;i<size;i++){
    if(ct.get())throw new CancellationException();
    int idx=i;
    MasterBackend.Source s=approved.get(i);
    MasterBackend.Progress sub=(stage,f)->p.at("Альбом · экспорт "+(idx+1)+"/"+size+" · "+stage,
     base+(idx+Math.max(0,f))*(1-base)/Math.max(1,size));
    p.at("Альбом · "+(i+1)+"/"+size+" · "+s.name(),base+i*(1-base)/Math.max(1,size));
    MasterBackend.Render result=null;
    try{
     if(linked)result=backend.renderAlbum(s,settings,shift,true,ct::get,sub);
     else if(plan!=null)result=backend.renderAuto(s,profile,plan,true,ct::get,sub);
     else result=backend.render(s,settings,true,ct::get,sub);
     if(result.saved()==null)throw new IllegalStateException("Нет сохранённого файла.");
     ok++;
     String entry=s.name()+"\n"+metric(result.before().stats().lufsI(),"")+" → "+metric(result.after().lufsI()," LUFS-I")+
      "  ·  "+metric(result.after().truePeakDbtp()," dBTP");
     main(()->appendLog(entry));
    }catch(CancellationException stop){throw stop;}
    catch(Exception error){bad++;String entry=s.name()+"\nНе экспортирован: "+reason(error);main(()->appendLog(entry));}
    finally{deleteTemp(result);}
   }
   return new AlbumResult(ok,bad,total);
  },finished->{
   String text="Папка обработана. Сохранено: "+finished.saved()+" из "+finished.total()+"; ошибок: "+finished.failed()+".";
   status.setText(text);appendLog(text);
  });
 }
 private boolean requireSource(){
  if(source!=null)return true;
  alert("Нет исходника","Открой «Плеер» и выбери трек или папку.");return false;
 }
 private void appendLog(String line){
  String old=log.getText().toString();
  if(old.equals("Пока нет обработанных файлов."))old="";
  String next=line+"\n\n"+old;
  if(next.length()>48000)next=next.substring(0,48000);
  log.setText(next);prefs.edit().putString("lastLog",next).apply();
 }
 private void clearCompare(){
  if(compare!=null)compare.clear();
  if(compareFile!=null){compareFile.delete();compareFile=null;}
 }
 private static void deleteTemp(MasterBackend.Render r){if(r!=null&&r.file()!=null)r.file().delete();}
 private static void cleanUndelivered(Object o){
  if(o instanceof MasterBackend.Render r)deleteTemp(r);
 }

 @FunctionalInterface private interface Job<T>{T run(AtomicBoolean cancel,MasterBackend.Progress progress)throws Exception;}
 private <T> void work(String banner,Job<T> job,Consumer<T> done){
  if(active!=null||destroyed)return;
  AtomicBoolean token=new AtomicBoolean();active=token;
  started=SystemClock.elapsedRealtime();lastProgress=0;
  setWorking(true);status.setText(banner);
  worker.execute(()->{
   T produced=null;
   try{
    produced=job.run(token,(stage,f)->workerProgress(token,stage,f));
    if(token.get())throw new CancellationException();
    T value=produced;
    runOnUiThread(()->{
     if(destroyed||isFinishing()||active!=token||token.get()){
      cleanUndelivered(value);
      if(!destroyed&&!isFinishing()&&active==token)finishFailure(token,null,true);
      return;
     }
     active=null;setWorking(false);done.accept(value);
    });
   }catch(CancellationException e){cleanUndelivered(produced);main(()->finishFailure(token,null,true));}
   catch(Exception e){cleanUndelivered(produced);main(()->finishFailure(token,e,token.get()));}
  });
 }
 private void workerProgress(AtomicBoolean token,String stage,double fraction){
  long now=SystemClock.elapsedRealtime();
  if(now-lastProgress<170&&fraction<1)return;lastProgress=now;
  main(()->{
   if(active!=token||token.get())return;
   boolean known=Double.isFinite(fraction)&&fraction>=0;
   progress.setIndeterminate(!known);
   String tail="";
   if(known){
    double p=Math.max(0,Math.min(1,fraction));
    progress.setProgress((int)Math.round(1000*p));
    tail=" · "+Math.round(100*p)+"%";
    if(p>=.03&&p<.99){
     double remaining=(now-started)*(1-p)/p/1000;
     if(remaining>=1&&remaining<36000)tail+=" · ≈ "+clock((long)Math.ceil(remaining));
    }
   }
   status.setText((stage==null||Compat166.blank(stage)?"Обрабатываю…":stage)+tail);
  });
 }
 private static String clock(long seconds){return String.format(Locale.ROOT,"%d:%02d",seconds/60,seconds%60);}
 private void finishFailure(AtomicBoolean token,Exception error,boolean canceled){
  if(active!=token)return;
  active=null;setWorking(false);
  if(albumMasterJob){albumMasterJob=false;albumReport((canceled?"Остановлено · готовые копии сохранены.":"Обработка прервана: "+reason(error))+"\n\n"+albumMasterReport.getText());}
  if(canceled){status.setText("Остановлено. Уже сохранённые копии остались.");appendLog("Обработка остановлена.");return;}
  String line="Ошибка: "+reason(error);status.setText(line);appendLog(line);alert("Не удалось обработать",reason(error));
 }
 private static String reason(Exception error){
  String text=error==null?null:error.getLocalizedMessage();
  return text==null||Compat166.blank(text)?"Файл недоступен, не читается или его формат не поддерживается.":text;
 }
 private void setWorking(boolean working){
  for(View view:controls)view.setEnabled(!working);
  if(!working)bitrate.setEnabled(position(format)==4);
  refreshGuidedActions();
  stop.setVisibility(working?View.VISIBLE:View.GONE);stop.setEnabled(working);
  progress.setVisibility(working?View.VISIBLE:View.GONE);progress.setIndeterminate(working);progress.setProgress(0);
  if(working){if(compare!=null)compare.pause();getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
  else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
 }
 private void cancel(){
  if(active==null)return;
  active.set(true);stop.setEnabled(false);status.setText("Останавливаю…");
 }
 private void alert(String title,String message){
  if(!destroyed&&!isFinishing())new AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("ОК",null).show();
 }
 private void main(Runnable run){
  runOnUiThread(()->{if(!destroyed&&!isFinishing()&&!isDestroyed())run.run();});
 }
 private void back(){
  if(active==null&&pageIndex==5&&directAlbum){finish();return;}
  if(active==null&&pageIndex>0){showPage(0);return;}
  if(active==null){finish();return;}
  new AlertDialog.Builder(this).setTitle("Остановить обработку?")
   .setMessage("Готовые копии останутся, оригиналы не изменятся.")
   .setPositiveButton("Остановить",(d,i)->cancel()).setNegativeButton("Продолжить",null).show();
 }
 @SuppressWarnings("deprecation") @Override public void onBackPressed(){back();}
 @Override protected void onPause(){if(compare!=null)compare.pause();super.onPause();}
 @Override protected void onDestroy(){
  destroyed=true;if(active!=null)active.set(true);worker.shutdown();
  if(compare!=null)compare.close();if(compareFile!=null)compareFile.delete();
  super.onDestroy();
 }
}
