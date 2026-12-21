package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Stable clip-edge presets and a composition-time plan with disjoint windows. */
final class MontageEdgeMotion {
 static final int NONE=0,BLACK=1,TEAL=2,ZOOM_IN=3,ZOOM_OUT=4,LEFT=5,RIGHT=6,UP=7,DOWN=8,TWIST=9,BLUR=10;
 static final int MIN_MS=120,MAX_MS=1800,DEFAULT_MS=450,MAX_STYLE=BLUR;
 private static final long MAX_PROJECT_MS=600_000;
 private static final int MAX_CLIPS=12;
 private static final String[] STYLES={"Без анимации","Из чёрного / в чёрный","Тёмно-бирюзовый перелив","Наезд",
  "Отъезд","Сдвиг влево","Сдвиг вправо","Сдвиг вверх","Сдвиг вниз","Мягкий поворот","Размытие и затухание"};
 private MontageEdgeMotion(){}
 record Settings(int inStyle,int inMs,int outStyle,int outMs){
  static final Settings NONE=new Settings(0,DEFAULT_MS,0,DEFAULT_MS);
  Settings{
   inStyle=safeStyle(inStyle);outStyle=safeStyle(outStyle);
   inMs=safeMs(inMs);outMs=safeMs(outMs);
  }
  boolean active(){return inStyle!=MontageEdgeMotion.NONE||outStyle!=MontageEdgeMotion.NONE;}
 }
 record Window(int clip,boolean entrance,long fromUs,long toUs,int style){}
 record Pose(float scale,float shiftX,float shiftY,float turnDegrees,float fade,int tint,float radiusPx){
  static final Pose IDENTITY=new Pose(1,0,0,0,0,0,0);
 }
 static String[] labels(){return STYLES.clone();}
 static String label(int style){return STYLES[safeStyle(style)];}
 static int safeStyle(int style){return style>=0&&style<=MAX_STYLE?style:NONE;}
 static int safeMs(int ms){return Math.max(MIN_MS,Math.min(MAX_MS,ms));}
 static final class Plan {
  private final Window[] windows;
  private final long[] starts;
  private Plan(List<Window> windows){
   this.windows=windows.toArray(Window[]::new);
   starts=new long[this.windows.length];
   for(int i=0;i<starts.length;i++)starts[i]=this.windows[i].fromUs();
  }
  boolean active(){return windows.length>0;}
  List<Window> windows(){return List.of(windows);}
  Pose at(long timeUs){
   if(timeUs<0||windows.length==0)return Pose.IDENTITY;
   int index=Arrays.binarySearch(starts,timeUs);
   if(index<0)index=-index-2;
   if(index<0)return Pose.IDENTITY;
   Window w=windows[index];
   if(timeUs>=w.toUs())return Pose.IDENTITY;
   double phase=(timeUs-w.fromUs())/(double)(w.toUs()-w.fromUs());
   float raw=(float)(w.entrance()?1-phase:phase);
   float ease=raw*raw*(3-2*raw);
   return pose(w.style(),w.entrance(),ease);
  }
 }
 static Plan plan(List<Long> durationsMs,List<Settings> clips){
  if(durationsMs==null||clips==null||durationsMs.size()!=clips.size()||clips.size()>MAX_CLIPS)throw malformed();
  ArrayList<Window> windows=new ArrayList<>(clips.size()*2);
  long offsetMs=0;
  for(int i=0;i<clips.size();i++){
   Long duration=durationsMs.get(i);
   if(duration==null||duration<1||duration>MAX_PROJECT_MS-offsetMs)throw malformed();
   Settings settings=clips.get(i);
   if(settings!=null&&settings.active()){
    long clipUs=duration*1000;
    long in=settings.inStyle()==NONE?0:settings.inMs()*1000L;
    long out=settings.outStyle()==NONE?0:settings.outMs()*1000L;
    long wanted=in+out;
    if(wanted>clipUs){in=in*clipUs/wanted;out=clipUs-in;}
    long start=offsetMs*1000,end=start+clipUs;
    if(in>0)windows.add(new Window(i,true,start,start+in,settings.inStyle()));
    if(out>0)windows.add(new Window(i,false,end-out,end,settings.outStyle()));
   }
   offsetMs+=duration;
  }
  return new Plan(windows);
 }
 private static Pose pose(int style,boolean entrance,float q){
  if(q<=0)return Pose.IDENTITY;
  // A direction means the direction of travel both when entering and when leaving.
  float side=entrance?-1f:1f;
  return switch(style){
   case BLACK -> new Pose(1,0,0,0,q,0,0);
   case TEAL -> new Pose(1,0,0,0,q,0x073135,0);
   case ZOOM_IN -> new Pose(1+side*.31f*q,0,0,0,.81f*q,0,0);
   case ZOOM_OUT -> new Pose(1-side*.38f*q,0,0,0,.81f*q,0,0);
   case LEFT -> new Pose(1,-side*1.04f*q,0,0,0,0,0);
   case RIGHT -> new Pose(1,side*1.04f*q,0,0,0,0,0);
   case UP -> new Pose(1,0,side*1.04f*q,0,0,0,0);
   case DOWN -> new Pose(1,0,-side*1.04f*q,0,0,0,0);
   case TWIST -> new Pose(1+.12f*q,0,0,side*13.0f*q,.64f*q,0,0);
   case BLUR -> new Pose(1,0,0,0,.87f*q,0,15f*q);
   default -> Pose.IDENTITY;
  };
 }
 private static IllegalArgumentException malformed(){
  return new IllegalArgumentException("Проверь длительности клипов и настройки начала/конца.");
 }
}
