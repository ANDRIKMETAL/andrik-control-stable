package com.andrikmetal.eyelocal;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Suggestions are source-time references, never changes to edit decisions. */
final class PartMarkerBank {
 static final int DRUMS=0,GUITAR=1,VOCALS=2,GROWL=3, CAP=96;
 static final long SOURCE_LIMIT_MS=24L*60*60*1000;
 record Mark(int kind,long sourceMs,int confidence){
  Mark{
   if(kind<DRUMS||kind>GROWL||sourceMs<0||sourceMs>=SOURCE_LIMIT_MS||confidence<0||confidence>100)throw bad();
  }
 }
 record Placed(long projectMs,int kind,int key){}
 record Range(long from,long to){
  Range{if(from<0||to<=from||to>SOURCE_LIMIT_MS)throw bad();}
 }
 private static final Comparator<Mark> ORDER=Comparator.comparingLong(Mark::sourceMs).thenComparingInt(Mark::kind)
  .thenComparing(Comparator.comparingInt(Mark::confidence).reversed());
 private static final int VERSION=1,MAX_URI=2048,MAX_TRACKS=3,MAX_TEXT=22_000;
 private PartMarkerBank(){}
 static String title(int kind){return switch(kind){case DRUMS->"Барабаны";case GUITAR->"Гитара";case VOCALS->"Вокал";case GROWL->"Возможный гроул";default->"";};}
 static String cue(int kind){return switch(kind){
  case DRUMS->"Смени план на акценте или покажи барабанщика.";
  case GUITAR->"Попробуй перейти на руки гитариста или на общий план группы.";
  case VOCALS->"Попробуй перейти на крупный план вокалиста в начале фразы.";
  case GROWL->"Если слышен гроул, попробуй крупный план вокалиста или резкую смену ракурса.";
  default->"Выбери план, который подходит музыке.";
 };}
 static List<Mark> normalize(List<Mark> source){
  if(source==null||source.size()>400||source.stream().anyMatch(x->x==null))throw bad();
  var sorted=new ArrayList<>(source);sorted.sort(ORDER);
  int[] count=new int[4];long[] previous={-1000,-1000,-1000,-1000};
  var out=new ArrayList<Mark>();
  for(var mark:sorted){
   if(mark.sourceMs()-previous[mark.kind()]<450||count[mark.kind()]>=CAP/4)continue;
   previous[mark.kind()]=mark.sourceMs();count[mark.kind()]++;out.add(mark);
  }
  return List.copyOf(out);
 }
 static Map<String,List<Mark>> keep(Map<String,List<Mark>> old,List<String> active){
  var out=new LinkedHashMap<String,List<Mark>>();
  for(String source:active)if(old.containsKey(source)&&validKey(source)&&out.size()<MAX_TRACKS)out.put(source,old.get(source));
  return Collections.unmodifiableMap(out);
 }
 static Map<String,List<Mark>> replace(Map<String,List<Mark>> old,String source,List<Mark> marks,List<String> active){
  if(!validKey(source)||!active.contains(source))return keep(old,active);
  var out=new LinkedHashMap<>(keep(old,active));
  List<Mark> next=normalize(marks);
  if(next.isEmpty())out.remove(source);else out.put(source,next);
  return Collections.unmodifiableMap(out);
 }
 static List<Placed> place(List<Mark> source,List<AudioCutTrack.Span> cuts,long offset,long total){
  if(total<=0||offset>=total||offset<0||source.isEmpty())return List.of();
  var marks=new ArrayList<Placed>();
  long at=offset;
  for(var span:cuts){
   if(at>=total||marks.size()>=CAP)break;
   long used=Math.min(span.durationMs(),total-at);
   for(int key=0;key<source.size()&&marks.size()<CAP;key++){
    var s=source.get(key);
    if(s.sourceMs()>=span.from()&&s.sourceMs()<span.from()+used)marks.add(new Placed(at+s.sourceMs()-span.from(),s.kind(),key));
   }
   at+=used;
  }
  return List.copyOf(marks);
 }
 static List<Range> visibleSource(List<AudioCutTrack.Span> cuts,long offset,long total){
  if(total<=0||offset>=total||offset<0)return List.of();
  var ordered=new ArrayList<Range>();
  long at=offset;
  for(var span:cuts){
   if(at>=total)break;
   long used=Math.min(span.durationMs(),total-at);
   long end=Math.min(span.from()+used,SOURCE_LIMIT_MS);
   if(span.from()<end)ordered.add(new Range(span.from(),end));
   at+=used;
  }
  ordered.sort(Comparator.comparingLong(Range::from));
  var merged=new ArrayList<Range>();
  for(var span:ordered){
   if(!merged.isEmpty()){
    Range prev=merged.get(merged.size()-1);
    if(span.from()<=prev.to()){merged.set(merged.size()-1,new Range(prev.from(),Math.max(prev.to(),span.to())));continue;}
   }
   merged.add(span);
  }
  return List.copyOf(merged);
 }
 static String encode(Map<String,List<Mark>> bank){
  if(bank.isEmpty())return "";
  var out=new StringBuilder().append(VERSION);
  for(var row:bank.entrySet()){
   if(!validKey(row.getKey()))continue;
   var marks=normalize(row.getValue());
   if(marks.isEmpty())continue;
   out.append('\n').append(Base64.getUrlEncoder().withoutPadding().encodeToString(row.getKey().getBytes(StandardCharsets.UTF_8))).append('|');
   for(int i=0;i<marks.size();i++){
    var mark=marks.get(i);if(i>0)out.append(';');
    out.append(mark.kind()).append(',').append(mark.sourceMs()).append(',').append(mark.confidence());
   }
  }
  if(out.length()>MAX_TEXT)throw bad();
  return out.toString();
 }
 static Map<String,List<Mark>> decode(String encoded){
  if(encoded==null||encoded.isEmpty()||encoded.length()>MAX_TEXT)return Map.of();
  try{
   var lines=encoded.split("\\n",-1);
   if(lines.length>MAX_TRACKS+1||!Integer.toString(VERSION).equals(lines[0]))return Map.of();
   var out=new LinkedHashMap<String,List<Mark>>();
   for(int i=1;i<lines.length;i++){
    String[] row=lines[i].split("\\|",-1);
    if(row.length!=2)throw bad();
    String key=new String(Base64.getUrlDecoder().decode(row[0]),StandardCharsets.UTF_8);
    if(!validKey(key)||out.containsKey(key))throw bad();
    var items=row[1].split(";",-1);if(items.length>CAP)throw bad();
    var marks=new ArrayList<Mark>();
    for(String item:items){
     var values=item.split(",",-1);if(values.length!=3)throw bad();
     marks.add(new Mark(Integer.parseInt(values[0]),Long.parseLong(values[1]),Integer.parseInt(values[2])));
    }
    out.put(key,normalize(marks));
   }
   return Collections.unmodifiableMap(out);
  }catch(IllegalArgumentException ex){return Map.of();}
 }
 private static boolean validKey(String key){return key!=null&&key.startsWith("content://")&&key.length()<=MAX_URI&&key.length()>10;}
 private static IllegalArgumentException bad(){return new IllegalArgumentException("Недоступные автометки");}
}
