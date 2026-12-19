package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

final class ProjectPreviewPolicy {
 record Window(long start,long end){}
 static Window window(long total,long center,int zoom){
  if(total<1||total>MontagePolicy.MAX_MS||zoom<0||zoom>4)throw new IllegalArgumentException("Invalid timeline length");
  long span=Math.min(total,Math.max(3_000,(total+(1<<zoom)-1)/(1<<zoom)));
  long start=Math.max(0,Math.min(total-span,center-span/2));
  return new Window(start,start+span);
 }
 static List<Long> cuts(List<Long> lengths){
  if(lengths.isEmpty()||lengths.size()>TimelinePolicy.MAX_CLIPS)throw new IllegalArgumentException("Invalid timeline clips");
  ArrayList<Long> ends=new ArrayList<>(lengths.size()+1);long at=0;ends.add(0L);
  for(long length:lengths){
   if(length<MontagePolicy.MIN_MS||length>MontagePolicy.MAX_MS-at)throw new IllegalArgumentException("Invalid clip length");
   at+=length;ends.add(at);
  }
  return List.copyOf(ends);
 }
 static long nearbyCut(List<Long> cuts,long position,boolean forward){
  if(forward){for(long cut:cuts)if(cut>position+40)return cut;return cuts.get(cuts.size()-1);}
  for(int i=cuts.size()-1;i>=0;i--)if(cuts.get(i)<position-40)return cuts.get(i);
  return cuts.get(0);
 }
 static boolean audioLoopAllowed(long totalMs,long audioUs){
  return totalMs>0&&totalMs<=MontagePolicy.MAX_MS&&audioUs>0&&audioUs>=(totalMs*1000L+255)/256;
 }
}
