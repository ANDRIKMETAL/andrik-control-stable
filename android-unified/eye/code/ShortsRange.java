package com.andrikmetal.eyelocal;

/** Exact source timestamps for a Short; never silently shorten a user-entered interval. */
final class ShortsRange {
 private ShortsRange(){}
 static final long MAX_MS=ShortsFraming.MAX_SECONDS*1000L;
 static long initialEnd(long sourceMs,int defaultSeconds){
  return Math.min(sourceMs,Math.max(1,Math.min(defaultSeconds,ShortsFraming.MAX_SECONDS))*1000L);
 }
 static MasterPolicy.Window parse(long sourceMs,String from,String to){
  if(sourceMs<MasterPolicy.MIN_MS)throw new IllegalArgumentException("Клип короче 0,35 с.");
  if(Compat166.blank(from)||Compat166.blank(to))throw new IllegalArgumentException("Укажи начало и конец в секундах.");
  long a=position(from),b=position(to);
  if(a<0||b>sourceMs)throw new IllegalArgumentException("Укажи границы от 0 до "+MontagePolicy.seconds(sourceMs)+" с.");
  if(b<=a)throw new IllegalArgumentException("Конец должен быть позже начала.");
  if(b-a<MasterPolicy.MIN_MS)throw new IllegalArgumentException("Минимальная длительность: 0,35 с.");
  if(b-a>MAX_MS)throw new IllegalArgumentException("Максимальная длительность: "+ShortsFraming.MAX_SECONDS+" с.");
  return new MasterPolicy.Window(a,b);
 }
 private static long position(String input){
  String value=input.trim();
  int colon=value.indexOf(':');
  try{
   if(colon<0)return MasterPolicy.parse(value);
   if(value.matches("[0-9]{1,6}:[0-5][0-9]([,.][0-9]{1,3})?"))
    return Long.parseLong(value.substring(0,colon))*60_000L+MasterPolicy.parse(value.substring(colon+1));
  }catch(IllegalArgumentException ex){/* Explain both supported forms. */}
  throw new IllegalArgumentException("Введи секунды (64) или минуты и секунды (1:04).");
 }
}
