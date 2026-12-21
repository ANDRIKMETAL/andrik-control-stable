package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

/** A real overlap consumes time once. Independent audio, text and markers retain project time. */
final class CrossfadeTimeline {
 static final int MIN_MS=160;
 record Join(int outgoing,long startMs,int durationMs){
  int incoming(){return outgoing+1;}
  long endMs(){return startMs+durationMs;}
 }
 record Plan(List<Long> lengths,List<Long> starts,List<Long> visible,List<Integer> tails,List<Join> joins,long totalMs){
  boolean active(){return !joins.isEmpty();}
  int head(int clip){return clip==0?0:tails.get(clip-1);}
  int tail(int clip){return tails.get(clip);}
  boolean inOverlap(long ms){
   for(var join:joins)if(ms>=join.startMs()&&ms<join.endMs())return true;
   return false;
  }
  List<Long> cuts(){
   ArrayList<Long> all=new ArrayList<>(starts);all.add(totalMs);return List.copyOf(all);
  }
  TimelinePolicy.Plan adjust(TimelinePolicy.Plan base,boolean music,long musicUs){
   if(!active())return base;
   return new TimelinePolicy.Plan(totalMs,base.width(),base.height(),base.expectedAudio(),base.fillAudioGaps(),
    music&&musicUs<totalMs*1000,music&&musicUs>=totalMs*1000?totalMs:0);
  }
 }
 private CrossfadeTimeline(){}
 static Plan plan(List<Long> lengths,List<MontageTransitions.Settings> settings){
  if(!settings.isEmpty()&&settings.size()!=lengths.size()-1)throw new IllegalArgumentException("Проверь склейки проекта.");
  ArrayList<Long> starts=new ArrayList<>(),visible=new ArrayList<>();
  ArrayList<Integer> tails=new ArrayList<>();
  ArrayList<Join> joins=new ArrayList<>();
  long at=0;
  for(int i=0;i<lengths.size();i++){
   long len=lengths.get(i);
   starts.add(at);
   var option=i>=settings.size()?null:settings.get(i);
   int tail=0;
   if(option!=null&&option.enabled()&&option.style()==MontageTransitions.CROSSFADE){
    long next=lengths.get(i+1);
    // Keep room for another overlap at the other end and at least 0.35 s on each clip.
    long max=Math.max(0,Math.min(len,next)-MontagePolicy.MIN_MS)/2;
    tail=(int)Math.min(option.durationMs(),max);
    if(tail<MIN_MS)tail=0;
   }
   long cut=at+len-tail;
   if(tail>0)joins.add(new Join(i,cut,tail));
   visible.add(len-tail);tails.add(tail);at=cut;
  }
  return new Plan(List.copyOf(lengths),List.copyOf(starts),List.copyOf(visible),List.copyOf(tails),List.copyOf(joins),at);
 }
 static float incomingAlpha(long presentationUs,long durationUs){
  return Math.max(0f,Math.min(1f,(float)((double)presentationUs/Math.max(1,durationUs))));
 }
}
