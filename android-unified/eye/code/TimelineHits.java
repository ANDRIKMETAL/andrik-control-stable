package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

/** Map source-transient times onto audible spans, including reorder, trims and track offset. */
final class TimelineHits {
 private TimelineHits(){}
 static List<Long> place(List<Long> source,List<AudioCutTrack.Span> cuts,long offset,long total){
  if(offset<0||offset>=total||source.isEmpty())return List.of();
  ArrayList<Long> hits=new ArrayList<>();
  long at=offset;
  for(var span:cuts){
   if(at>=total)break;
   long used=Math.min(span.durationMs(),total-at);
   for(long hit:source)if(hit>=span.from()&&hit<span.from()+used)hits.add(at+hit-span.from());
   at+=used;
  }
  return AccentPolicy.ordered(hits);
 }
}
