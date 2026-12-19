package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

final class TimelineDragPolicy {
 record Range(long from,long to){}
 static Range trim(long source,Range range,boolean start,long wanted){
  return trim(source,range,start,wanted,100);
 }
 static Range trim(long source,Range range,boolean start,long wanted,int speed){
  long min=ClipRatePolicy.minSource(speed),max=ClipRatePolicy.maxSource(speed);
  if(source<min||range.from<0||range.to>source||range.to-range.from<min)throw new IllegalArgumentException();
  if(start)return new Range(clamp(wanted,Math.max(0,range.to-max),range.to-min),range.to);
  long maximum=range.from+Math.min(max,source-range.from);
  return new Range(range.from,clamp(wanted,range.from+min,maximum));
 }
 static long offset(long total,long desired){return clamp(desired,0,Math.max(0,total-MontagePolicy.MIN_MS));}
 static long delta(long span,double pixels,double width){return width>0?Math.round(span*pixels/width):0;}
 static int insertion(int count,int from,int target,boolean after){
  if(from<0||target<0||from>=count||target>=count)throw new IllegalArgumentException();
  int index=target+(after?1:0);
  return index<=from?index:index-1;
 }
 static List<Long> musicPieces(long totalMs,long delayMs,long sourceUs){
  if(totalMs<MontagePolicy.MIN_MS||totalMs>MontagePolicy.MAX_MS||delayMs!=offset(totalMs,delayMs)||sourceUs<MontagePolicy.MIN_MS*1000)
   throw new IllegalArgumentException("Проверь положение и длительность музыки.");
  long left=(totalMs-delayMs)*1000;
  if(sourceUs<(left+255)/256)throw new IllegalArgumentException("Выбери более длинную музыку для этого проекта.");
  ArrayList<Long> pieces=new ArrayList<>();
  while(left>0){
   long us=Math.min(left,sourceUs);
   // Media3 clipping uses milliseconds. Drop only the final sub-ms remainder.
   if(us<1000)break;
   pieces.add(us);left-=us;
  }
  return List.copyOf(pieces);
 }
 private static long clamp(long value,long a,long b){return Math.max(a,Math.min(b,value));}
}
