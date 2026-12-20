package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Sparse detector for hard cuts only. Returned times are sample brackets, not exact frame numbers. */
final class SceneCutPolicy {
 static final int CAP=40, SAMPLE_CAP=280;
 static final long MIN_STEP_MS=350;
 record Cut(long beforeMs,long afterMs,int strength){}
 record Report(long stepMs,long lastMs,int planned,int attempted,int usable,int missed,int informative,int totalCuts,List<Cut> cuts){}
 static long step(long duration){
  if(duration<1||duration>Integer.MAX_VALUE)throw new IllegalArgumentException("Invalid clip duration");
  return Math.max(MIN_STEP_MS,(duration+SAMPLE_CAP-1)/SAMPLE_CAP);
 }
 static Report analyze(long step,int planned,List<SceneSelection.Frame> frames){
  if(step<MIN_STEP_MS||frames.size()>SAMPLE_CAP||planned<frames.size()||planned>SAMPLE_CAP)throw new IllegalArgumentException();
  int usable=0,info=0;
  for(SceneSelection.Frame f:frames){
   if(f!=null&&f.pixels()!=null&&f.pixels().length==SceneSelection.SAMPLES)usable++;
   if(SceneSelection.informative(f))info++;
  }
  ArrayList<Cut> found=new ArrayList<>();
  for(int n=1;n+1<frames.size();n++){
   var before=frames.get(n-1);var after=frames.get(n);var check=frames.get(n+1);
   if(!SceneSelection.informative(before)||!SceneSelection.informative(after)||!SceneSelection.informative(check)||
      after.ms()-before.ms()!=step||check.ms()-after.ms()!=step)continue;
   int edge=SceneSelection.distance(before,after);
   if(edge<38)continue;
   int drift=SceneSelection.distance(after,check),different=SceneSelection.distance(before,check);
   // A brief flash, quick return, or continually moving texture does not establish a stable new shot.
   if(drift>Math.min(26,edge/2)||different<Math.max(28,edge*2/3))continue;
   if(n>=2){
    var earlier=frames.get(n-2);
    // The trailing edge of a one-sample flash also looks like a cut unless we look back.
    if(SceneSelection.informative(earlier)&&before.ms()-earlier.ms()==step&&
       SceneSelection.distance(earlier,before)>=edge*2/3&&SceneSelection.distance(earlier,after)<=Math.min(25,edge/2))continue;
   }
   found.add(new Cut(before.ms(),after.ms(),edge*4-drift*2));
  }
  int total=found.size();
  if(total>CAP){
   found.sort(Comparator.comparingInt(Cut::strength).reversed().thenComparingLong(Cut::afterMs));
   found.subList(CAP,found.size()).clear();
   found.sort(Comparator.comparingLong(Cut::afterMs));
  }
  return new Report(step,frames.isEmpty()?0:(frames.size()-1)*step,planned,frames.size(),usable,
                    frames.size()-usable,info,total,List.copyOf(found));
 }
}
