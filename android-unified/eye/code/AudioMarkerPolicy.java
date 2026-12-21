package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Turns bounded local classifier evidence into approximate starts, not per-window labels or separated stems. */
final class AudioMarkerPolicy {
 static final int MAX_MARKS=96, MAX_PER_TYPE=24;
 static final long MAX_RANGE_MS=600_000;
 private static final long MAX_OFFSET_MS=86_400_000;
 enum Type { DRUMS, GUITAR, VOCALS, GROWL }
 record Mark(Type type,long sourceMs,int confidence){}
 private static final Type[] TYPES=Type.values();
 private static final float[] ENTER={.32f,.34f,.36f,.35f}, RELEASE={.18f,.18f,.20f,.22f};
 private static final long[] MERGE_MS={1600,1800,1800,2100};
 private AudioMarkerPolicy(){}
 static final class Detector {
  private final long from,to;
  private final Gate[] gates={new Gate(),new Gate(),new Gate(),new Gate()};
  private final ArrayList<Mark> output=new ArrayList<>(MAX_MARKS);
  private long lastWindow=-1;
  Detector(long fromMs,long toMs){
   if(fromMs<0||toMs<=fromMs||toMs>MAX_OFFSET_MS||toMs-fromMs>MAX_RANGE_MS)
    throw new IllegalArgumentException("Проверь время музыкальной разметки.");
   from=fromMs;to=toMs;
  }
  void accept(long windowStartMs,float drums,float guitar,float vocals,float speech){
   accept(windowStartMs,drums,guitar,vocals,speech,0);
  }
  void accept(long windowStartMs,float drums,float guitar,float vocals,float speech,float drumAttack){
   accept(windowStartMs,drums,guitar,vocals,speech,drumAttack,0);
  }
  void accept(long windowStartMs,float drums,float guitar,float vocals,float speech,float drumAttack,float growl){
   if(windowStartMs<from||windowStartMs>=to||windowStartMs<=lastWindow)return;
   if(lastWindow>=0&&windowStartMs-lastWindow>1250)for(Gate g:gates)g.dropRun();
   lastWindow=windowStartMs;
   float drum=probability(drums),attack=probability(drumAttack);
   float sing=probability(vocals),spoken=probability(speech);
   // Stronger evidence for speech is an ambiguity guard, not a way to identify a lead vocal track.
   if(spoken>=.60f&&spoken>sing+.19f)sing=0;
   // Optional broadband transient evidence corroborates, but cannot create a mark without the model.
   float reinforced=drum>=.26f&&attack>.65f?Math.min(1f,drum+.10f*(attack-.65f)/.35f):drum;
   step(0,windowStartMs,reinforced,drum);
   step(1,windowStartMs,probability(guitar),probability(guitar));
   step(2,windowStartMs,sing,sing);
   step(3,windowStartMs,probability(growl),probability(growl));
  }
  private void step(int index,long now,float score,float evidence){
   Gate g=gates[index];
   if(g.active){
    if(score<RELEASE[index]){
     if(++g.below>=2)g.dropRun();
    }else g.below=0;
    return;
   }
   if(score<ENTER[index]){g.pending=-1;g.pendingEvidence=0;return;}
   if(g.pending<0||now-g.pending>900){
    g.pending=now;g.pendingEvidence=evidence;
    return;
   }
   // The estimate stays within the first strong window. It has subsecond uncertainty.
   long observed=Math.max(from,Math.min(to-1,g.pending+250));
   float confidence=(g.pendingEvidence+evidence)*.5f;
   g.active=true;g.below=0;g.pending=-1;g.pendingEvidence=0;
   if(g.last>=0&&observed-g.last<MERGE_MS[index]){
    if(g.outputIndex>=0&&Math.round(confidence*100)>output.get(g.outputIndex).confidence()){
     Mark earlier=output.get(g.outputIndex);
     output.set(g.outputIndex,new Mark(earlier.type(),earlier.sourceMs(),Math.round(confidence*100)));
    }
    return;
   }
   if(g.count>=MAX_PER_TYPE||output.size()>=MAX_MARKS)return;
   g.last=observed;g.outputIndex=output.size();g.count++;
   output.add(new Mark(TYPES[index],observed,Math.round(probability(confidence)*100)));
  }
  List<Mark> finish(){
   var sorted=new ArrayList<>(output);
   sorted.sort(Comparator.comparingLong(Mark::sourceMs).thenComparing(Mark::type));
   return List.copyOf(sorted);
  }
 }
 private static float probability(float value){return Float.isFinite(value)?Math.max(0,Math.min(1,value)):0;}
 private static final class Gate {
  long pending=-1,last=-1;float pendingEvidence;
  int below,count,outputIndex=-1;
  boolean active;
  void dropRun(){pending=-1;pendingEvidence=0;below=0;active=false;}
 }
}
