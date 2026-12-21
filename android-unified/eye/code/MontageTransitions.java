package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Schedules duration-neutral, single-source picture treatments around cuts on the project clock. */
final class MontageTransitions {
 static final int CUT=0,DIP_BLACK=1,DIP_LIGHT=2,DIP_TEAL=3,
  PUSH_LEFT=4,PUSH_RIGHT=5,PUSH_UP=6,PUSH_DOWN=7,
  ZOOM_IN=8,ZOOM_OUT=9,CURTAIN_LEFT=10,CURTAIN_DOWN=11,SQUEEZE=12,TURN=13,CROSSFADE=14;
 static final int MIN_DURATION_MS=160,MAX_DURATION_MS=1200;
 private static final long MAX_PROJECT_MS=600_000;
 private static final long MIN_HALF_US=65_000;
 private static final String[] NAMES={"Склейка","Уход в чёрный","Мягкий светлый перелив","Тёмно-бирюзовый перелив",
  "Сдвиг влево","Сдвиг вправо","Сдвиг вверх","Сдвиг вниз",
  "Наезд","Отъезд","Шторка сбоку","Шторка сверху","Сжатие по горизонтали","Поворот","Наплыв (кроссфейд)"};
 record Settings(int style,int durationMs,int strength){
  static final Settings DEFAULT=new Settings(CUT,400,75);
  Settings{
   if(style<0||style>=NAMES.length)style=CUT;
   durationMs=Math.max(MIN_DURATION_MS,Math.min(MAX_DURATION_MS,durationMs));
   strength=Math.max(0,Math.min(100,strength));
  }
  boolean enabled(){return style!=CUT&&strength>0;}
 }
 record Window(long cutUs,long halfUs,Settings settings){}
 /** Curtain axis: 0 hidden, 1 horizontal, 2 vertical. Positions use normalised frame coordinates. */
 record Pose(float sx,float sy,float tx,float ty,float degrees,float tintAlpha,int tint,
             int curtainAxis,float curtainPosition,float curtainAlpha){
  static final Pose IDENTITY=new Pose(1,1,0,0,0,0,0,0,0,0);
 }
 static final class Plan {
  private final Window[] windows;
  private final long[] centers;
  private final boolean geometry,tint,curtain;
  private Plan(List<Window> value){
   windows=value.toArray(Window[]::new);centers=new long[windows.length];
   boolean g=false,t=false,c=false;
   for(int i=0;i<windows.length;i++){
    int style=windows[i].settings().style();
    centers[i]=windows[i].cutUs();g|=MontageTransitions.geometry(style);t|=MontageTransitions.tint(style);c|=MontageTransitions.curtain(style);
   }
   geometry=g;tint=t;curtain=c;
  }
  boolean active(){return windows.length!=0;}
  boolean geometry(){return geometry;}
  boolean tint(){return tint;}
  boolean curtain(){return curtain;}
  List<Window> windows(){return List.of(windows);}
  Pose at(long timeUs){
   if(!active()||timeUs<0||timeUs>MAX_PROJECT_MS*1000)return Pose.IDENTITY;
   int index=Arrays.binarySearch(centers,timeUs);
   if(index>=0)return sample(windows[index],timeUs);
   int next=-index-1;
   if(next>0&&timeUs<centers[next-1]+windows[next-1].halfUs())return sample(windows[next-1],timeUs);
   if(next<windows.length&&timeUs>centers[next]-windows[next].halfUs())return sample(windows[next],timeUs);
   return Pose.IDENTITY;
  }
 }
 private MontageTransitions(){}
 static String[] labels(){return NAMES.clone();}
 static Plan plan(List<Long> durationsMs,Settings settings){
  if(durationsMs==null)throw malformed();
  if(settings==null||!settings.enabled()||durationsMs.size()<2)return plan(durationsMs,List.of());
  return plan(durationsMs,Collections.nCopies(durationsMs.size()-1,settings));
 }
 static Plan plan(List<Long> durationsMs,List<Settings> joins){
  if(durationsMs==null||joins==null)throw malformed();
  if(joins.isEmpty())return new Plan(List.of());
  if(durationsMs.size()<2||durationsMs.size()>12||joins.size()!=durationsMs.size()-1)throw malformed();
  long total=0;
  for(Long value:durationsMs){
   if(value==null||value<1||value>MAX_PROJECT_MS-total)throw malformed();
   total+=value;
  }
  long cutMs=0;
  ArrayList<Window> result=new ArrayList<>(joins.size());
  for(int i=0;i<joins.size();i++){
   long left=durationsMs.get(i),right=durationsMs.get(i+1);cutMs+=left;
   Settings s=joins.get(i);
   if(s==null)throw malformed();
   if(!s.enabled()||s.style()==CROSSFADE)continue;
   long neighbour=Math.min(left,right);
   // No repeated bright pulses on fast cuts; white opacity is also limited below.
   if(s.style()==DIP_LIGHT&&neighbour<750)continue;
   long half=Math.min(s.durationMs()*500L,neighbour*250L);
   if(half>=MIN_HALF_US)result.add(new Window(cutMs*1000,half,s));
  }
  return new Plan(result);
 }
 private static Pose sample(Window w,long timeUs){
  long diff=timeUs-w.cutUs();
  if(Math.abs(diff)>=w.halfUs())return Pose.IDENTITY;
  float x=1-Math.abs(diff)/(float)w.halfUs();
  float q=x*x*(3-2*x);
  float strength=w.settings().strength()/100f;
  float v=q*strength;
  float side=diff<0?-1f:1f;
  int style=w.settings().style();
  return switch(style){
   case DIP_BLACK->veil(v,0x000000);
   case DIP_LIGHT->veil(.42f*v,0xfff4e3);
   case DIP_TEAL->veil(.92f*v,0x062b2e);
   case PUSH_LEFT->move(1,1,side*1.98f*v,0,0,0);
   case PUSH_RIGHT->move(1,1,-side*1.98f*v,0,0,0);
   case PUSH_UP->move(1,1,0,-side*1.98f*v,0,0);
   case PUSH_DOWN->move(1,1,0,side*1.98f*v,0,0);
   case ZOOM_IN->move(1-side*.38f*v,1-side*.38f*v,0,0,0,.24f*v);
   case ZOOM_OUT->move(1+side*.38f*v,1+side*.38f*v,0,0,0,.24f*v);
   case SQUEEZE->move(1-.88f*v,1,0,0,0,.15f*v);
   case TURN->move(1+.12f*v,1+.12f*v,0,0,16f*side*v,.28f*v);
   case CURTAIN_LEFT->new Pose(1,1,0,0,0,0,0,1,-side*2.06f*(1-q),.62f+.38f*strength);
   case CURTAIN_DOWN->new Pose(1,1,0,0,0,0,0,2,-side*2.06f*(1-q),.62f+.38f*strength);
   default->Pose.IDENTITY;
  };
 }
 private static Pose veil(float alpha,int rgb){return new Pose(1,1,0,0,0,alpha,rgb,0,0,0);}
 private static Pose move(float sx,float sy,float tx,float ty,float angle,float tint){
  return new Pose(sx,sy,tx,ty,angle,tint,0x000000,0,0,0);
 }
 private static boolean geometry(int n){return n>=PUSH_LEFT&&n<=ZOOM_OUT||n==SQUEEZE||n==TURN;}
 private static boolean tint(int n){return n>=DIP_BLACK&&n<=DIP_TEAL||n==ZOOM_IN||n==ZOOM_OUT||n==SQUEEZE||n==TURN;}
 private static boolean curtain(int n){return n==CURTAIN_LEFT||n==CURTAIN_DOWN;}
 private static IllegalArgumentException malformed(){return new IllegalArgumentException("Число переходов должно совпадать с числом склеек проекта.");}
}
