package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

final class ShortCandidates {
 static final int CAP=3;
 private static final int[] SECONDS={15,20,30,45,60};
 record Option(long from,long to,boolean scene){}
 static int[] durations(){return SECONDS.clone();}
 static List<Option> choose(long duration,int seconds,List<SceneCutPolicy.Cut> cuts){
  long span=seconds*1000L;
  if(java.util.Arrays.binarySearch(SECONDS,seconds)<0||duration<span||duration>Integer.MAX_VALUE)return List.of();
  ArrayList<Option> result=new ArrayList<>(CAP);
  var ranked=cuts.stream().sorted(Comparator.comparingInt(SceneCutPolicy.Cut::strength).reversed().thenComparingLong(SceneCutPolicy.Cut::afterMs)).collect(java.util.stream.Collectors.toUnmodifiableList());
  long limit=duration-span;
  for(var cut:ranked){
   long at=cut.afterMs();
   if(at<=0||at>limit)continue;
   offer(result,at,span,true);
   if(result.size()==CAP)break;
  }
  TreeSet<Long> points=new TreeSet<>();
  points.add(0L);points.add(limit/2);points.add(limit);
  for(var option:result){
   if(option.from()>=span)points.add(option.from()-span);
   if(option.to()<=limit)points.add(option.to());
  }
  // Fill the longest remaining gaps first, keeping all exported candidates non-overlapping.
  while(result.size()<CAP){
   long best=-1,separation=-1;
   for(long from:points){
    if(!free(result,from,span))continue;
    long d=limit/2-Math.abs(from-limit/2);
    if(!result.isEmpty()){
     d=Long.MAX_VALUE;
     for(var used:result)d=Math.min(d,Math.abs(used.from()-from));
    }
    if(d>separation){best=from;separation=d;}
   }
   if(best<0)break;
   offer(result,best,span,false);
   if(best>=span)points.add(best-span);
   if(best+span<=limit)points.add(best+span);
  }
  result.sort(Comparator.comparingLong(Option::from));
  return List.copyOf(result);
 }
 private static void offer(List<Option> choices,long from,long span,boolean scene){
  if(free(choices,from,span))choices.add(new Option(from,from+span,scene));
 }
 private static boolean free(List<Option> choices,long from,long span){
  return choices.stream().noneMatch(o->from<o.to()&&o.from()<from+span);
 }
}
