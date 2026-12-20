package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

/** Energy-transient suggestions, not beat grid, tempo or musical phrase inference. */
final class AccentPolicy {
 static final int CAP=64, WINDOW_MS=20;
 private static final long SCAN_MS=600_000, GAP_MS=160;
 record Accent(long time,double strength){}
 record Position(int clip,long offset){}
 private final double[] energy=new double[(int)(SCAN_MS/WINDOW_MS)];
 private final int[] frames=new int[energy.length];
 void accept(long timestampUs,double energySum,int channels){
  if(timestampUs<0||timestampUs>=SCAN_MS*1000||channels<1||!Double.isFinite(energySum)||energySum<0)return;
  int i=(int)(timestampUs/(WINDOW_MS*1000));
  energy[i]+=energySum/channels;frames[i]++;
 }
 private ArrayList<Accent> peaks(long readMs){
  int limit=(int)Math.min(energy.length,Math.max(0,readMs/WINDOW_MS));
  double[] rms=new double[limit];
  for(int i=0;i<limit;i++)if(frames[i]>0)rms[i]=Math.sqrt(energy[i]/frames[i]);
  ArrayList<Accent> peaks=new ArrayList<>();
  double sum=0;
  for(int i=0;i<limit;i++){
   if(i>=7){
    double before=sum/7,current=rms[i],previous=rms[i-1];
    if(current>=Math.max(.009,before*1.52)&&current>=previous*1.26&&current-before>=.007)
     peaks.add(new Accent(i*(long)WINDOW_MS,(current-before)*Math.min(3,current/Math.max(.009,before))));
    sum-=rms[i-7];
   }
   sum+=rms[i];
  }
  return peaks;
 }
 List<Long> finish(long readMs){return pick(readMs,CAP);}
 List<Long> rhythm(long readMs){return pick(Math.min(readMs,BeatGrid.SCAN_MS),600);}
 private List<Long> pick(long readMs,int cap){
  ArrayList<Accent> peaks=peaks(readMs);
  peaks.sort(Comparator.comparingDouble(Accent::strength).reversed().thenComparingLong(Accent::time));
  TreeSet<Long> kept=new TreeSet<>();
  for(Accent next:peaks){
   Long low=kept.floor(next.time),high=kept.ceiling(next.time);
   if(low!=null&&next.time-low<GAP_MS||high!=null&&high-next.time<GAP_MS)continue;
   kept.add(next.time);
   if(kept.size()==cap)break;
  }
  return List.copyOf(kept);
 }
 static Position locate(List<Long> lengths,long time){
  if(time<0||time>=SCAN_MS)return null;
  long offset=time;
  for(int i=0;i<lengths.size();i++){
   long len=lengths.get(i);
   if(len<MontagePolicy.MIN_MS||len>SCAN_MS)return null;
   if(offset<len)return new Position(i,offset);
   offset-=len;
  }
  return null;
 }
 static List<Long> ordered(List<Long> marks){
  return List.copyOf(marks.stream().filter(t->t!=null&&t>=0&&t<SCAN_MS).distinct().sorted().limit(CAP).collect(java.util.stream.Collectors.toList()));
 }
 static String encode(List<Long> marks){
  StringBuilder out=new StringBuilder();for(long t:ordered(marks)){if(out.length()>0)out.append(',');out.append(t);}return out.toString();
 }
 static List<Long> decode(String value){
  if(value==null||value.isEmpty()||value.length()>CAP*7)return List.of();
  ArrayList<Long> parsed=new ArrayList<>();
  for(String entry:value.split(",",-1)){
   if(!entry.matches("[0-9]{1,6}"))return List.of();
   parsed.add(Long.parseLong(entry));
  }
  return ordered(parsed);
 }
}
