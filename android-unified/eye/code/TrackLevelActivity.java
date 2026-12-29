package com.andrikmetal.eyelocal;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.view.*;
import android.window.OnBackInvokedDispatcher;
import android.widget.*;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;

public final class TrackLevelActivity extends Activity {
 private static final int PICK_FOLDER=1;
 private final AtomicBoolean canceled=new AtomicBoolean();
 private boolean running;
 private TextView status,results;
 private Button choose,stop;
 private ProgressBar progress;
 private RadioGroup formats,targets;
 private final LinkedHashMap<Integer,TrackLoudness.Goal> goals=new LinkedHashMap<>();
 private RadioButton mp3,wav;
 private LinearLayout content,root,sheet,settings,output;
 private ScrollView scroll,resultsScroll;
 private boolean landscape;

 @Override protected void onCreate(Bundle state){
  super.onCreate(state);
  root=new LinearLayout(this);root.setBackgroundColor(Home.PAGE);
  scroll=new ScrollView(this);scroll.setFillViewport(true);
  resultsScroll=new ScrollView(this);resultsScroll.setFillViewport(true);
  resultsScroll.setContentDescription("Обработка и результаты");
  sheet=new LinearLayout(this);sheet.setOrientation(LinearLayout.VERTICAL);scroll.addView(sheet);
  settings=new LinearLayout(this);settings.setOrientation(LinearLayout.VERTICAL);
  output=new LinearLayout(this);output.setOrientation(LinearLayout.VERTICAL);
  sheet.addView(settings,new LinearLayout.LayoutParams(-1,-2));sheet.addView(output,new LinearLayout.LayoutParams(-1,-2));
  content=settings;int pad=Home.px(this,16);sheet.setPadding(pad,pad,pad,pad);
  root.addView(scroll,new LinearLayout.LayoutParams(-1,-1));setContentView(root);
  root.setOnApplyWindowInsetsListener((v,insets)->{
   Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
   v.setPadding(i.left,i.top,i.right,i.bottom);return insets;
  });root.requestApplyInsets();
  if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
    OnBackInvokedDispatcher.PRIORITY_DEFAULT,this::back);
  button("Назад",Home.CARD,this::back);
  text("Выровнять громкость папки",24,Color.WHITE).setTypeface(Typeface.DEFAULT_BOLD);
  text("1. Выберите громкость",18,Home.ACCENT);
  targets=new RadioGroup(this);targets.setOrientation(RadioGroup.HORIZONTAL);
  var prefs=getSharedPreferences("andrik_track_loudness",MODE_PRIVATE);
  var saved=TrackLoudness.Goal.stored(prefs.getInt("goal",TrackLoudness.Goal.DEFAULT.lufs));
  for(var goal:TrackLoudness.Goal.values()){
   RadioButton target=option(goal.label());
   targets.addView(target,new RadioGroup.LayoutParams(0,-2,1));
   goals.put(target.getId(),goal);
   if(goal==saved)targets.check(target.getId());
  }
  content.addView(targets);
  text("Выбери папку с музыкой. Обрабатываются файлы в самой папке, без подпапок. Исходники не меняются.",15,Home.SUBTLE);
  text("2. Формат готовых копий",15,Home.SUBTLE);
  formats=new RadioGroup(this);formats.setOrientation(RadioGroup.VERTICAL);
  mp3=option("MP3 · 320 кбит/с");wav=option("WAV · 24 бит");
  formats.addView(mp3);formats.addView(wav);
  boolean available=TrackMp3.available();
  mp3.setEnabled(available);formats.check(available?mp3.getId():wav.getId());
  if(!available)text("Кодировщик MP3 не загрузился. В этой среде доступен WAV.",14,Home.SUBTLE);
  content.addView(formats);
  content=output;
  text("3. Выберите папку и обработайте песни",16,Home.ACCENT);
  choose=button("Выбрать папку с треками",Home.MAIN_ACTION,this::pick);
  stop=button("Остановить обработку",Home.CARD,()->{canceled.set(true);stop.setEnabled(false);status.setText("Останавливаю…");});
  stop.setVisibility(View.GONE);
  progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  content.addView(progress,new LinearLayout.LayoutParams(-1,-2));progress.setVisibility(View.GONE);
  status=text(destinationText(saved),15,Home.SUBTLE);
  targets.setOnCheckedChangeListener((group,id)->{
   var goal=goals.get(id);
   if(!running&&goal!=null){
    prefs.edit().putInt("goal",goal.lufs).apply();
    status.setText(destinationText(goal));
   }
  });
  results=text("",15,Color.WHITE);arrange(getResources().getConfiguration());
 }
 @Override public void onConfigurationChanged(Configuration cfg){
  super.onConfigurationChanged(cfg);arrange(cfg);
 }
 private void arrange(Configuration cfg){
  boolean wide=cfg.orientation==Configuration.ORIENTATION_LANDSCAPE && cfg.screenWidthDp>=560;
  if(root==null||wide==landscape)return;landscape=wide;
  int pad=Home.px(this,wide?12:16);
  if(wide){
   sheet.removeView(output);
   resultsScroll.addView(output,new ScrollView.LayoutParams(-1,-2));
   resultsScroll.setBackgroundColor(Home.CARD);
   scroll.setLayoutParams(new LinearLayout.LayoutParams(0,-1,1));
   root.addView(resultsScroll,new LinearLayout.LayoutParams(0,-1,1));
   output.setPadding(pad,pad,pad,pad);
  }else{
   resultsScroll.removeView(output);root.removeView(resultsScroll);
   sheet.addView(output,new LinearLayout.LayoutParams(-1,-2));
   output.setPadding(0,0,0,0);scroll.setLayoutParams(new LinearLayout.LayoutParams(-1,-1));
  }
  sheet.setPadding(pad,pad,pad,pad);root.requestLayout();
 }
 private RadioButton option(String label){
  RadioButton b=new RadioButton(this);b.setId(View.generateViewId());b.setText(label);
  b.setTextSize(15);b.setTextColor(Color.WHITE);b.setMinHeight(Home.px(this,48));
  return b;
 }
 private static String destinationText(TrackLoudness.Goal goal){
  return "Результат: "+TrackLevelBatch.destination(goal);
 }
 private void enableTargets(boolean enabled){
  for(int i=0;i<targets.getChildCount();i++)targets.getChildAt(i).setEnabled(enabled);
 }
 private TextView text(String value,int size,int color){
  TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
  t.setPadding(0,Home.px(this,8),0,Home.px(this,8));content.addView(t);return t;
 }
 private Button button(String value,int color,Runnable f){
  Button b=Home.button(this,value,color,f);
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,Home.px(this,4),0,Home.px(this,4));content.addView(b,p);return b;
 }
 private void pick(){
  try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),PICK_FOLDER);}
  catch(ActivityNotFoundException e){status.setText("Не удалось открыть системный выбор папки.");}
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==PICK_FOLDER&&result==RESULT_OK&&data!=null&&data.getData()!=null&&!running)start(data.getData());
 }
 private void start(Uri folder){
  TrackLevelBatch.Kind kind=mp3.isChecked()?TrackLevelBatch.Kind.MP3:TrackLevelBatch.Kind.WAV;
  var goal=goals.getOrDefault(targets.getCheckedRadioButtonId(),TrackLoudness.Goal.DEFAULT);
  mp3.setEnabled(false);wav.setEnabled(false);enableTargets(false);
  running=true;canceled.set(false);choose.setEnabled(false);results.setText("");
  stop.setEnabled(true);stop.setVisibility(View.VISIBLE);
  progress.setVisibility(View.VISIBLE);progress.setIndeterminate(true);
  status.setText("Читаю папку · "+goal.label()+"…");
  getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  Context app=getApplicationContext();
  new Thread(()->{
   int saved=0,reached=0,failed=0;
   String finalNote="";
   try{
    List<TrackLevelBatch.Track> tracks=TrackLevelBatch.list(app,folder,canceled::get);
    ui(()->{progress.setIndeterminate(false);progress.setMax(Math.max(1,tracks.size()));progress.setProgress(0);});
    if(tracks.isEmpty())finalNote="В папке нет поддерживаемых аудиофайлов.";
    for(int i=0;i<tracks.size();i++){
     TrackLoudness.check(canceled::get);
     TrackLevelBatch.Track track=tracks.get(i);
     final int number=i+1,count=tracks.size();
     ui(()->{if(!canceled.get())status.setText(number+" / "+count+" · "+track.name()+"\nЦель: "+goal.label());});
     String row;
     try{
      TrackLoudness.Result r=TrackLevelBatch.process(app,track,kind,goal,canceled::get);
      saved++;if(r.reached(goal))reached++;
      row=String.format(Locale.ROOT,"%s\n%.1f → %.1f LUFS%s\n\n",
       track.name(),r.before(),r.after(),r.reached(goal)?"": " · цель не достигнута");
     }catch(CancellationException stop){throw stop;}
     catch(Exception error){
      failed++;
      row=track.name()+"\nПропущен: "+reason(error)+"\n\n";
     }
     String entry=row;
     ui(()->{progress.setProgress(number);results.append(entry);});
    }
   }catch(CancellationException e){finalNote="Обработка остановлена. Готовые копии сохранены.";}
   catch(Exception e){finalNote="Не удалось обработать папку: "+reason(e);}
   int ok=saved,hit=reached,errors=failed;String note=finalNote;
   ui(()->finishBatch(ok,hit,errors,note,goal));
  },"andrik-track-loudness").start();
 }
 private static String reason(Exception e){
  String message=e.getLocalizedMessage();
  return message==null||Compat166.blank(message)?"файл не читается или его формат не поддерживается":message;
 }
 private void ui(Runnable r){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())r.run();});}
 private void finishBatch(int saved,int reached,int errors,String note,TrackLoudness.Goal goal){
  running=false;enableTargets(true);mp3.setEnabled(TrackMp3.available());wav.setEnabled(true);choose.setEnabled(true);stop.setVisibility(View.GONE);progress.setVisibility(View.GONE);
  getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  status.setText((note.isEmpty()?"Готово.":note)+"\nСохранено: "+saved+" · около "+goal.label()+": "+reached+
    " · пропущено: "+errors+"\n"+destinationText(goal));
 }
 private void back(){
  if(!running){finish();return;}
  new AlertDialog.Builder(this).setTitle("Остановить выравнивание?")
    .setMessage("Готовые копии останутся, исходники не изменятся.")
    .setPositiveButton("Остановить",(d,i)->{canceled.set(true);stop.setEnabled(false);status.setText("Останавливаю…");})
    .setNegativeButton("Продолжить",null).show();
 }
 @SuppressWarnings("deprecation") @Override public void onBackPressed(){back();}
 @Override protected void onDestroy(){canceled.set(true);super.onDestroy();}
}
