package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Consumer;

/** Curated effect settings, separate from the renderer and project mutation. */
final class MontageEffectDialogs {
 interface VideoApply {void accept(int mode,int intensity,boolean applyUnlocked);}
 private MontageEffectDialogs(){}
 private static final String[] STRENGTH={"Мягко","Умеренно","Выраженно"};
 private static final int[] POWER={35,65,100};
 private static final int[] TIMES={200,360,550,750,1000};
 private static final String[] TIME_LABELS={"0,20 с","0,36 с","0,55 с","0,75 с","1,00 с"};
 private static LinearLayout panel(Home home,ScrollView scroll){
  LinearLayout box=MontageUi.column(home);
  int margin=MontageUi.dp(home,16);box.setPadding(margin,0,margin,margin);scroll.addView(box);return box;
 }
 private static ArrayAdapter<String> rows(Home home,String[] labels){
  var rows=new ArrayAdapter<>(home,android.R.layout.simple_spinner_item,labels);
  rows.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);return rows;
 }
 private static Spinner choice(Home home,LinearLayout box,String title,String[] labels){
  MontageUi.label(box,title,14,MontageUi.SUB);
  Spinner field=new Spinner(home,Spinner.MODE_DIALOG);
  field.setContentDescription(title);field.setMinimumHeight(MontageUi.dp(home,52));
  field.setAdapter(rows(home,labels));box.addView(field,new LinearLayout.LayoutParams(-1,-2));return field;
 }
 static void video(Home home,int initialMode,int initialStrength,VideoApply result){
  String[] names=MontageVideoFxPolicy.names();
  var groups=new LinkedHashMap<String,List<Integer>>();
  for(int n=0;n<names.length;n++)groups.computeIfAbsent(String.valueOf(MontageVideoFxPolicy.group(n)),k->new ArrayList<>()).add(n);
  var categories=new ArrayList<>(groups.keySet());
  var scroll=new ScrollView(home);var box=panel(home,scroll);
  MontageUi.label(box,"Эффект попадёт в предпросмотр проекта и MP4. «Открыть клип» по-прежнему показывает исходник.",14,MontageUi.SUB);
  Spinner group=choice(home,box,"Категория",categories.toArray(new String[0]));
  Spinner mode=choice(home,box,"Эффект",new String[0]);
  Spinner power=choice(home,box,"Интенсивность",STRENGTH);
  power.setSelection(MontageVideoFxPolicy.safeIntensity(initialStrength)-1);
  CheckBox applyAll=new CheckBox(home);applyAll.setText("Применить ко всем незакреплённым клипам");
  applyAll.setTextColor(MontageUi.INK);applyAll.setMinHeight(MontageUi.dp(home,48));box.addView(applyAll);
  int current=MontageVideoFxPolicy.safeMode(initialMode),initialGroup=categories.indexOf(String.valueOf(MontageVideoFxPolicy.group(current)));
  if(initialGroup<0)initialGroup=0;
  int[] shown={initialGroup};
  Consumer<Integer> load=g->{
   List<Integer> ids=groups.get(categories.get(g));
   mode.setAdapter(rows(home,ids.stream().map(i->names[i]).toArray(String[]::new)));
   mode.setSelection(Math.max(0,ids.indexOf(current)));shown[0]=g;
  };
  load.accept(initialGroup);group.setSelection(initialGroup);
  group.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
   @Override public void onItemSelected(AdapterView<?> view,View child,int selected,long id){if(shown[0]!=selected)load.accept(selected);}
   @Override public void onNothingSelected(AdapterView<?> view){}
  });
  new AlertDialog.Builder(home).setTitle("Видеоэффекты").setView(scroll).setNegativeButton("Отмена",null)
   .setPositiveButton("Применить",(dialog,which)->{
    var list=groups.get(categories.get(shown[0]));
    int index=mode.getSelectedItemPosition();
    if(index>=0&&index<list.size())result.accept(list.get(index),Math.max(1,power.getSelectedItemPosition()+1),applyAll.isChecked());
   }).show();
 }
 interface EdgeApply {void accept(MontageEdgeMotion.Settings motion,boolean all);}
 static void edge(Home home,MontageEdgeMotion.Settings initial,EdgeApply result){
  var scroll=new ScrollView(home);var box=panel(home,scroll);
  MontageUi.label(box,"Вход и выход настраиваются отдельно. Анимации не сдвигают клип или звук. На коротком клипе эффекты сокращаются.",14,MontageUi.SUB);
  String[] styles=MontageEdgeMotion.labels();
  Spinner in=choice(home,box,"Вход клипа",styles),inTime=choice(home,box,"Длительность входа",TIME_LABELS);
  Spinner out=choice(home,box,"Выход клипа",styles),outTime=choice(home,box,"Длительность выхода",TIME_LABELS);
  in.setSelection(initial.inStyle());out.setSelection(initial.outStyle());
  inTime.setSelection(closestTime(initial.inMs()));outTime.setSelection(closestTime(initial.outMs()));
  connectTime(in,inTime);connectTime(out,outTime);
  var all=new CheckBox(home);all.setText("Применить к незакреплённым клипам");
  all.setTextColor(MontageUi.INK);all.setMinHeight(MontageUi.dp(home,48));box.addView(all);
  new AlertDialog.Builder(home).setTitle("Появление и уход клипа").setView(scroll).setNegativeButton("Отмена",null)
   .setPositiveButton("Применить",(dialog,which)->{
    int a=Math.max(0,in.getSelectedItemPosition()),b=Math.max(0,out.getSelectedItemPosition());
    result.accept(new MontageEdgeMotion.Settings(a,a==0?0:TIMES[Math.max(0,inTime.getSelectedItemPosition())],
     b,b==0?0:TIMES[Math.max(0,outTime.getSelectedItemPosition())]),all.isChecked());
   }).show();
 }
 private static int closestTime(int ms){
  int value=ms<=0?360:ms,best=0;
  for(int n=1;n<TIMES.length;n++)if(Math.abs(TIMES[n]-value)<Math.abs(TIMES[best]-value))best=n;
  return best;
 }
 private static void connectTime(Spinner mode,Spinner time){
  time.setEnabled(mode.getSelectedItemPosition()>0);
  mode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
   @Override public void onItemSelected(AdapterView<?> view,View child,int selected,long id){time.setEnabled(selected>0);}
   @Override public void onNothingSelected(AdapterView<?> view){time.setEnabled(false);}
  });
 }
 static void transition(Home home,String title,MontageTransitions.Settings initial,boolean inherit,Consumer<MontageTransitions.Settings> result){
  var scroll=new ScrollView(home);var box=panel(home,scroll);
  MontageUi.label(box,"Наплыв накладывает конец клипа на начало следующего и сокращает видео на длину перекрытия. Музыка и метки остаются на своих местах. На этой склейке наплыв заменяет анимации входа и выхода.",14,MontageUi.SUB);
  String[] styles=MontageTransitions.labels();
  if(inherit){
   String[] all=new String[styles.length+1];all[0]="Как в проекте";System.arraycopy(styles,0,all,1,styles.length);styles=all;
  }
  Spinner mode=choice(home,box,"Тип перехода",styles);
  mode.setSelection(initial==null?0:initial.style()+(inherit?1:0));
  Spinner duration=choice(home,box,"Длительность",TIME_LABELS);
  int desired=initial==null?360:initial.durationMs(),best=0;
  for(int i=1;i<TIMES.length;i++)if(Math.abs(TIMES[i]-desired)<Math.abs(TIMES[best]-desired))best=i;
  duration.setSelection(best);
  Spinner power=choice(home,box,"Интенсивность",STRENGTH);
  int strength=initial==null?65:initial.strength(),nearest=0;
  for(int n=1;n<POWER.length;n++)if(Math.abs(POWER[n]-strength)<Math.abs(POWER[nearest]-strength))nearest=n;
  power.setSelection(nearest);
  mode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
   @Override public void onItemSelected(AdapterView<?> view,View child,int selected,long id){
    boolean edit=selected>(inherit?1:0);duration.setEnabled(edit);power.setEnabled(edit&&selected-(inherit?1:0)!=MontageTransitions.CROSSFADE);
   }
   @Override public void onNothingSelected(AdapterView<?> view){}
  });
  new AlertDialog.Builder(home).setTitle(title).setView(scroll).setNegativeButton("Отмена",null)
   .setPositiveButton("Применить",(dialog,which)->{
    int style=mode.getSelectedItemPosition()-(inherit?1:0);
    if(style<0)result.accept(null);
    else if(style==0)result.accept(MontageTransitions.Settings.DEFAULT);
    else result.accept(new MontageTransitions.Settings(style,TIMES[Math.max(0,duration.getSelectedItemPosition())],
      POWER[Math.max(0,power.getSelectedItemPosition())]));
   }).show();
 }
}
