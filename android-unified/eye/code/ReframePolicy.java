package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Store positions in source time; calculate each render frame in project time. */
final class ReframePolicy {
 static final int CAP=8;
 static final Pose IDENTITY=new Pose(1,0,0);
 record Key(long ms,int zoom,int x,int y){
  Key {
   if(ms<0||ms>Long.MAX_VALUE/1000||zoom<100||zoom>300||Math.abs((long)x)>100||Math.abs((long)y)>100)
    throw new IllegalArgumentException("Проверь время и положение кадра.");
  }
 }
 record Pose(float scale,float tx,float ty){}
 record Span(long from,long to,int rate,List<Key> keys){
  Span {
   if(from<0||to<=from||to>Long.MAX_VALUE/1000||!ClipRatePolicy.valid(to-from,rate))
    throw new IllegalArgumentException("Проверь границы клипа.");
   keys=List.copyOf(keys);
  }
  long lengthUs(){return ((to-from)*100_000+rate/2)/rate;}
 }
 static List<Key> edit(List<Key> keys,Key old,Key next){
  ArrayList<Key> copy=new ArrayList<>(keys);
  if(old!=null&&!copy.remove(old))throw new IllegalArgumentException("Такой точки больше нет.");
  if(next!=null){
   if(copy.size()>=CAP)throw new IllegalArgumentException("Максимум 8 точек на клип.");
   if(copy.stream().anyMatch(k->k.ms()==next.ms()))throw new IllegalArgumentException("В это время уже есть точка.");
   copy.add(next);
  }
  copy.sort(Comparator.comparingLong(Key::ms));
  return List.copyOf(copy);
 }
 static String encode(List<Key> keys){
  StringBuilder b=new StringBuilder();
  for(Key k:keys)b.append(k.ms()).append(',').append(k.zoom()).append(',').append(k.x()).append(',').append(k.y()).append(';');
  return b.toString();
 }
 static List<Key> decode(String source,long maxTime){
  List<Key> out=List.of();
  if(source==null||source.length()>512)return out;
  for(String row:source.split(";")){
   String[] p=row.split(",",-1);
   if(p.length!=4)continue;
   try{
    Key k=new Key(Long.parseLong(p[0]),Integer.parseInt(p[1]),Integer.parseInt(p[2]),Integer.parseInt(p[3]));
    if(k.ms()<=maxTime)out=edit(out,null,k);
   }catch(IllegalArgumentException ignored){}
  }
  return out;
 }
 static long sourceAt(long from,long to,int rate,long clipMs){
  if(clipMs<0||clipMs>ClipRatePolicy.duration(to-from,rate))throw new IllegalArgumentException("Время должно быть внутри клипа.");
  return Math.min(to,from+ClipRatePolicy.sourceOffset(clipMs,rate));
 }
 static Pose at(List<Key> keys,double sourceMs){
  if(keys.isEmpty())return IDENTITY;
  Key left=keys.get(0);
  if(sourceMs<=left.ms())return pose(left.zoom(),left.x(),left.y());
  for(int n=1;n<keys.size();n++){
   Key right=keys.get(n);
   if(sourceMs<=right.ms()){
    double f=(sourceMs-left.ms())/(right.ms()-left.ms());
    f=f*f*(3-2*f);
    return pose(left.zoom()+f*(right.zoom()-left.zoom()),left.x()+f*(right.x()-left.x()),left.y()+f*(right.y()-left.y()));
   }
   left=right;
  }
  return pose(left.zoom(),left.x(),left.y());
 }
 private static Pose pose(double zoom,double x,double y){
  float s=(float)(zoom/100);
  // Positive focus X means right; positive focus Y means down (GL Y points up).
  return new Pose(s,(float)(-(s-1)*x/100),(float)((s-1)*y/100));
 }
 static Pose frame(List<Span> spans,long projectUs){
  long remaining=Math.max(0,projectUs);
  for(int i=0;i<spans.size();i++){
   Span s=spans.get(i);
   if(remaining<s.lengthUs()||i==spans.size()-1){
    double source=Math.min(s.to(),s.from()+remaining*s.rate()/100_000.0);
    return at(s.keys(),source);
   }
   remaining-=s.lengthUs();
  }
  return IDENTITY;
 }
}
