package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A disposable edit session. Project titles change only after one valid commit. */
final class LyricTimingPolicy {
 private final List<TitleTrackPolicy.Cue> source;
 private final long[] starts,ends;
 private final long total;
 LyricTimingPolicy(List<TitleTrackPolicy.Cue> styleSeeds,long total){this(styleSeeds,total,false);}
 LyricTimingPolicy(List<TitleTrackPolicy.Cue> styleSeeds,long total,boolean keepTiming){
  source=List.copyOf(styleSeeds);
  if(source.isEmpty()||source.size()>TitleTrackPolicy.LYRIC_CAP||total<MontagePolicy.MIN_MS||total>MontagePolicy.MAX_MS)
   throw new IllegalArgumentException("Проверь длительность проекта и число фраз.");
  starts=new long[source.size()];ends=new long[source.size()];
  Arrays.fill(starts,-1L);Arrays.fill(ends,-1L);this.total=total;
  if(keepTiming)for(int i=0;i<source.size();i++){
   var cue=source.get(i);if(cue.to()<=total){starts[i]=cue.from();ends[i]=cue.to();}
  }
 }
 int count(){return source.size();}
 long total(){return total;}
 String text(int index){return source.get(index).text();}
 long from(int index){return starts[index];}
 long to(int index){return ends[index];}
 void start(int index,long now){starts[index]=Math.max(0,Math.min(total-1,now));}
 void end(int index,long now){ends[index]=Math.max(0,Math.min(total,now>=total-1?total:now));}
 int active(long now){
  for(int i=0;i<source.size();i++)if(starts[i]>=0&&now>=starts[i]&&now<ends[i])return i;
  return -1;
 }
 List<TitleTrackPolicy.Cue> result(){
  ArrayList<TitleTrackPolicy.Cue> cues=new ArrayList<>(source.size());long last=0;
  for(int i=0;i<source.size();i++){
   if(starts[i]<0||ends[i]<0)throw new IllegalArgumentException("Отметь начало и конец фразы "+(i+1)+".");
   if(ends[i]-starts[i]<MontagePolicy.MIN_MS)
    throw new IllegalArgumentException("Фраза "+(i+1)+" должна длиться не меньше 0,35 с.");
   if(starts[i]<last)throw new IllegalArgumentException("Фраза "+(i+1)+" пересекает предыдущую. Исправь начало.");
   var t=source.get(i);
   cues.add(TitleTrackPolicy.checked(t.text(),starts[i],ends[i],t.position(),total,t.motion(),t.speed(),t.strength(),t.direction(),t.color(),t.font(),t.look()));
   last=ends[i];
  }
  return List.copyOf(cues);
 }
}
