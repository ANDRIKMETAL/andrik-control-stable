package com.andrikmetal.eyelocal;

import android.graphics.Bitmap;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.IntStream;

/** Controls for the effect picker; samples and final edits use the same staged settings. */
final class MontageEffectDialogs {
 interface VideoApply {void accept(int mode,int intensity,boolean applyUnlocked);}
 interface EdgeApply {void accept(MontageEdgeMotion.Settings motion,boolean all);}
 private MontageEffectDialogs(){}
 private static final String[] STRENGTH={"Мягко","Умеренно","Выраженно"};
 private static final int[] POWER={35,65,100};
 private static final int[] TIMES={200,360,450,550,750,1000,1200,1800};
 private static final String[] TIME_LABELS={"0,20 с","0,36 с","0,45 с","0,55 с","0,75 с","1,00 с","1,20 с","1,80 с"};
 private static Spinner choice(Home home,LinearLayout box,String title,String[] labels){
  LinearLayout row=new LinearLayout(home);row.setGravity(android.view.Gravity.CENTER_VERTICAL);
  var text=MontageUi.label(row,title,14,MontageUi.SUB);
  text.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  var field=new Spinner(home,Spinner.MODE_DIALOG);
  field.setContentDescription(title);field.setMinimumHeight(MontageUi.dp(home,44));
  var rows=new ArrayAdapter<>(home,android.R.layout.simple_spinner_item,labels);
  rows.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);field.setAdapter(rows);
  row.addView(field,new LinearLayout.LayoutParams(-2,-2));box.addView(row,new LinearLayout.LayoutParams(-1,-2));return field;
 }
 private static CheckBox all(Home home,MontageEffectGallery g){
  var all=new CheckBox(home);all.setText("Ко всем незакреплённым клипам");all.setTextColor(MontageUi.INK);
  all.setMinHeight(MontageUi.dp(home,44));g.controls.addView(all);return all;
 }
 private static void watch(Spinner field,Runnable update){
  var previous=new int[]{field.getSelectedItemPosition()};
  field.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
   @Override public void onItemSelected(AdapterView<?> view,View child,int selected,long id){
    if(previous[0]!=selected){previous[0]=selected;update.run();}
   }
   @Override public void onNothingSelected(AdapterView<?> view){}
  });
 }
 private static void tabs(Home home,LinearLayout controls,String[] names,int initial,java.util.function.IntConsumer onSelect){
  var scroller=new HorizontalScrollView(home);scroller.setHorizontalScrollBarEnabled(false);
  var tabs=new LinearLayout(home);scroller.addView(tabs);controls.addView(scroller,0,new LinearLayout.LayoutParams(-1,-2));
  var buttons=new ArrayList<android.widget.Button>();
  for(int n=0;n<names.length;n++){
   final int id=n;
   var b=MontageUi.button(home,names[n],initial==n,()->{
    for(int i=0;i<buttons.size();i++){buttons.get(i).setSelected(i==id);MontageUi.style(buttons.get(i),i==id);}
    onSelect.accept(id);
   });
   b.setSelected(initial==n);buttons.add(b);var p=new LinearLayout.LayoutParams(-2,-2);p.setMarginEnd(MontageUi.dp(home,4));tabs.addView(b,p);
  }
  scroller.post(()->{if(initial>=0&&initial<buttons.size())scroller.scrollTo(buttons.get(initial).getLeft(),0);});
 }
 static MontageEffectGallery video(Home home,int initialMode,int initialStrength,Bitmap art,
   BiFunction<Integer,Integer,MontageEffectGallery.Sample> preview,VideoApply result,Runnable close){
  var selected=new int[]{MontageVideoFxPolicy.safeMode(initialMode),MontageVideoFxPolicy.safeIntensity(initialStrength)};
  var applyAll=new boolean[]{false};
  var g=new MontageEffectGallery(home,"Видеоэффекты",art,null,()->result.accept(selected[0],selected[1],applyAll[0]),close);
  Spinner power=choice(home,g.controls,"Интенсивность",STRENGTH);
  power.setSelection(selected[1]-1);power.setEnabled(selected[0]!=0);
  CheckBox apply=all(home,g);apply.setOnCheckedChangeListener((b,x)->applyAll[0]=x);
  var names=MontageVideoFxPolicy.names();
  String[] categories={"Все","Цвет","Фактура и оптика","Движение"};
  tabs(home,g.controls,categories,0,i->g.gallery(names,i==0?ids(names.length):MontageVideoFxPolicy.modesForGroup(i),selected[0],0,
   id->{selected[0]=id;power.setEnabled(id!=0);}));
  g.gallery(names,ids(names.length),selected[0],0,id->{selected[0]=id;power.setEnabled(id!=0);});
  watch(power,()->{selected[1]=Math.max(1,power.getSelectedItemPosition()+1);g.queue();});
  g.preview(id->preview.apply(selected[0],selected[1]));return g;
 }
 static MontageEffectGallery edge(Home home,MontageEdgeMotion.Settings initial,Bitmap art,
   BiFunction<MontageEdgeMotion.Settings,Boolean,MontageEffectGallery.Sample> preview,EdgeApply result,Runnable close){
  var values=new int[]{initial.inStyle(),initial.inMs(),initial.outStyle(),initial.outMs()};
  var side=new int[]{0};
  var applyAll=new boolean[]{false};
  var g=new MontageEffectGallery(home,"Анимации клипа",art,null,()->result.accept(motion(values),applyAll[0]),close);
  Spinner inTime=choice(home,g.controls,"Время входа",TIME_LABELS),outTime=choice(home,g.controls,"Время выхода",TIME_LABELS);
  var controls=new Spinner[]{inTime,outTime};
  inTime.setSelection(closest(initial.inMs(),TIMES));outTime.setSelection(closest(initial.outMs(),TIMES));
  inTime.setEnabled(values[0]!=0);outTime.setEnabled(values[2]!=0);
  ((View)outTime.getParent()).setVisibility(View.GONE);
  CheckBox apply=all(home,g);apply.setOnCheckedChangeListener((b,x)->applyAll[0]=x);
  var names=MontageEdgeMotion.labels();
  java.util.function.IntConsumer select=id->{values[side[0]*2]=id;controls[side[0]].setEnabled(id!=0);};
  g.gallery(names,ids(names.length),values[0],1,select);
  tabs(home,g.controls,new String[]{"Появление","Уход"},0,i->{
   side[0]=i;g.reset();
   ((View)inTime.getParent()).setVisibility(i==0?View.VISIBLE:View.GONE);
   ((View)outTime.getParent()).setVisibility(i==1?View.VISIBLE:View.GONE);
   g.gallery(names,ids(names.length),values[i*2],1,select);
  });
  watch(inTime,()->{values[1]=TIMES[Math.max(0,inTime.getSelectedItemPosition())];if(side[0]==0)g.queue();});
  watch(outTime,()->{values[3]=TIMES[Math.max(0,outTime.getSelectedItemPosition())];if(side[0]==1)g.queue();});
  g.preview(id->preview.apply(motion(values),side[0]==0));return g;
 }
 private static MontageEdgeMotion.Settings motion(int[] values){
  return new MontageEdgeMotion.Settings(values[0],values[1],values[2],values[3]);
 }
 static MontageEffectGallery transition(Home home,String title,MontageTransitions.Settings initial,boolean inherit,Bitmap a,Bitmap b,
  Function<MontageTransitions.Settings,MontageEffectGallery.Sample> preview,Consumer<MontageTransitions.Settings> result,Runnable close){
  var labels=MontageTransitions.labels();
  var names=new String[labels.length+1];names[0]="Как в проекте";System.arraycopy(labels,0,names,1,labels.length);
  var values=new int[]{initial==null?0:initial.style()+1,initial==null?360:initial.durationMs(),initial==null?65:initial.strength()};
  var g=new MontageEffectGallery(home,title,a,b,()->result.accept(transition(values)),close);
  int[] validTimes=Arrays.copyOf(TIMES,TIMES.length-1);
  Spinner time=choice(home,g.controls,"Длительность",Arrays.copyOf(TIME_LABELS,validTimes.length));
  time.setSelection(closest(values[1],validTimes));
  Spinner power=choice(home,g.controls,"Интенсивность",STRENGTH);power.setSelection(closest(values[2],POWER));
  time.setEnabled(values[0]>1);power.setEnabled(values[0]>1&&values[0]!=MontageTransitions.CROSSFADE+1);
  g.gallery(names,IntStream.range(inherit?0:1,names.length).toArray(),values[0],2,id->{
   values[0]=id;time.setEnabled(id>1);power.setEnabled(id>1&&id!=MontageTransitions.CROSSFADE+1);
  });
  watch(time,()->{values[1]=validTimes[Math.max(0,time.getSelectedItemPosition())];g.queue();});
  watch(power,()->{values[2]=POWER[Math.max(0,power.getSelectedItemPosition())];g.queue();});
  g.preview(id->preview.apply(transition(values)));return g;
 }
 private static MontageTransitions.Settings transition(int[] values){
  int mode=values[0]-1;
  return mode<0?null:mode==0?MontageTransitions.Settings.DEFAULT:new MontageTransitions.Settings(mode,values[1],values[2]);
 }
 private static int[] ids(int count){return IntStream.range(0,count).toArray();}
 private static int closest(int value,int[] options){
  int best=0;
  for(int n=1;n<options.length;n++)if(Math.abs(options[n]-value)<Math.abs(options[best]-value))best=n;
  return best;
 }
}
