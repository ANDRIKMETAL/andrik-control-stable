package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

/** Ordered source intervals on one music track; edited tracks always butt-join and never loop. */
final class AudioCutTrack {
 static final int MAX_PIECES=24;
 static final long MIN_MS=100;
 private static final long MAX_PROJECT_MS=600_000;
 private static final long MAX_SOURCE_MS=Long.MAX_VALUE/1000;
 private static final int MAX_ENCODED=1024;
 record Span(long from,long to){
  Span{
   if(from<0||to<=from||to>MAX_SOURCE_MS)throw bounds();
  }
  long durationMs(){return to-from;}
 }
 private AudioCutTrack(){}
 static List<Span> single(long sourceMs){
  if(sourceMs<MIN_MS||sourceMs>MAX_SOURCE_MS)throw bounds();
  return List.of(new Span(0,sourceMs));
 }
 static List<Span> validate(List<Span> track,long sourceMs){
  if(sourceMs<MIN_MS||sourceMs>MAX_SOURCE_MS)throw bounds();
  return checked(track,sourceMs);
 }
 static List<Span> trim(List<Span> track,int index,long from,long to,long sourceMs){
  ArrayList<Span> next=new ArrayList<>(validate(track,sourceMs));
  checkIndex(index,next.size());
  next.set(index,new Span(from,to));
  return validate(next,sourceMs);
 }
 static List<Span> split(List<Span> track,int index,long atSourceMs){
  ArrayList<Span> next=new ArrayList<>(checked(track,MAX_SOURCE_MS));
  checkIndex(index,next.size());
  if(next.size()>=MAX_PIECES)throw new IllegalArgumentException("На дорожке не больше 24 фрагментов.");
  Span old=next.get(index);
  if(atSourceMs<old.from()+MIN_MS||atSourceMs>old.to()-MIN_MS)
   throw new IllegalArgumentException("Оставь не меньше 0,1 с по обе стороны разреза.");
  next.set(index,new Span(old.from(),atSourceMs));
  next.add(index+1,new Span(atSourceMs,old.to()));
  return List.copyOf(next);
 }
 static List<Span> delete(List<Span> track,int index){
  ArrayList<Span> next=new ArrayList<>(checked(track,MAX_SOURCE_MS));
  checkIndex(index,next.size());
  if(next.size()==1)throw new IllegalArgumentException("Чтобы удалить последний фрагмент, убери музыку из проекта.");
  next.remove(index);
  return List.copyOf(next);
 }
 /** Destination is the desired final index, not an insertion gap in the previous list. */
 static List<Span> move(List<Span> track,int from,int to){
  ArrayList<Span> next=new ArrayList<>(checked(track,MAX_SOURCE_MS));
  checkIndex(from,next.size());checkIndex(to,next.size());
  if(from!=to)next.add(to,next.remove(from));
  return List.copyOf(next);
 }
 /** Collapse redundant cuts only when the two neighbouring spans are contiguous in the source. */
 static List<Span> join(List<Span> track,int first){
  ArrayList<Span> next=new ArrayList<>(checked(track,MAX_SOURCE_MS));
  checkIndex(first,next.size());
  if(first+1>=next.size())throw new IllegalArgumentException("После этого фрагмента нет другого.");
  Span a=next.get(first),b=next.get(first+1);
  if(a.to()!=b.from())throw new IllegalArgumentException("На выходе фрагменты уже идут встык; в исходнике между ними нет общей границы.");
  next.set(first,new Span(a.from(),b.to()));next.remove(first+1);
  return List.copyOf(next);
 }
 /** Render-only projection: the final slice can be shorter than the interactive 100ms minimum. */
 static List<Span> fit(List<Span> track,long projectMs,long delayMs){
  if(projectMs<=0||projectMs>MAX_PROJECT_MS||delayMs<0||delayMs>=projectMs)
   throw new IllegalArgumentException("Проверь положение дорожки в проекте.");
  long left=projectMs-delayMs;
  ArrayList<Span> result=new ArrayList<>();
  for(Span span:checked(track,MAX_SOURCE_MS)){
   if(left<=0)break;
   long used=Math.min(span.durationMs(),left);
   result.add(new Span(span.from(),span.from()+used));
   left-=used;
  }
  return List.copyOf(result);
 }
 static long duration(List<Span> track){
  long total=0;
  for(Span span:track)total=Math.addExact(total,span.durationMs());
  return total;
 }
 /** A boundary belongs to the next piece; leading delay and empty tail return -1. */
 static long sourceAt(List<Span> track,long projectTimeMs,long delayMs){
  if(delayMs<0||projectTimeMs<delayMs)return -1;
  long offset=projectTimeMs-delayMs;
  for(Span span:track) {
   if(offset<span.durationMs())return span.from()+offset;
   offset-=span.durationMs();
  }
  return -1;
 }
 static String encode(List<Span> track){
  StringBuilder out=new StringBuilder();
  for(Span span:checked(track,MAX_SOURCE_MS)){
   if(out.length()!=0)out.append(';');
   out.append(span.from()).append(',').append(span.to());
  }
  return out.toString();
 }
 static List<Span> decode(String value){
  if(value==null||value.isEmpty())return List.of();
  if(value.length()>MAX_ENCODED)throw bounds();
  String[] rows=value.split(";",-1);
  if(rows.length>MAX_PIECES)throw bounds();
  ArrayList<Span> spans=new ArrayList<>(rows.length);
  for(String row:rows){
   int split=row.indexOf(',');
   if(split<=0||split>=row.length()-1||row.indexOf(',',split+1)>=0)throw bounds();
   spans.add(new Span(decimal(row.substring(0,split)),decimal(row.substring(split+1))));
  }
  return checked(spans,MAX_SOURCE_MS);
 }
 private static long decimal(String value){
  if(value.length()>16)throw bounds();
  for(int i=0;i<value.length();i++)if(value.charAt(i)<'0'||value.charAt(i)>'9')throw bounds();
  return Long.parseLong(value);
 }
 private static List<Span> checked(List<Span> spans,long source){
  if(spans==null||spans.size()>MAX_PIECES)throw bounds();
  for(Span s:spans)if(s==null||s.durationMs()<MIN_MS||s.to()>source)throw bounds();
  return List.copyOf(spans);
 }
 private static void checkIndex(int index,int length){if(index<0||index>=length)throw bounds();}
 private static IllegalArgumentException bounds(){return new IllegalArgumentException("Проверь границы фрагмента музыки: не меньше 0,1 с внутри исходника.");}
}
