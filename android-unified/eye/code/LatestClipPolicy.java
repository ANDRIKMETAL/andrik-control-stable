package com.andrikmetal.eyelocal;

import java.util.Locale;
import java.util.regex.Pattern;

final class LatestClipPolicy {
 private static final Pattern COMMAND=Pattern.compile("^(?:андрик )?(?:(?:возьми|найди|выбери|открой) )?последн(?:ий|ее|юю) (?:клип|ролик|видео|запись)(?: (?:из папки|из выбранной папки))?(?: (?:и )?проверь (?:качество|клип|видео)(?: (?:и )?исправь (?:дефекты|недочеты))?)?(?: (?:и )?(?:сделай|собери) (?:вертикальный )?(?:шортс|shorts)(?: на (?:[0-9]{1,2}|[а-я]+(?: [а-я]+)?) (?:секунд[аыу]?|сек|с))?)?(?: (?:и )?покажи (?:результат|его|шортс))?$");

 private LatestClipPolicy(){}

 static boolean matches(String clean){return (clean.contains(" шортс")||clean.contains(" shorts"))&&COMMAND.matcher(clean).matches();}
 static boolean repairsRequested(String clean){return clean.contains(" исправь дефекты")||clean.contains(" исправь недочеты");}

 static boolean generated(String name){
  return name!=null&&name.matches("(?i)ANDRIK_(?:[0-9]{13}_[a-f0-9]{8}|AGENT_[a-f0-9]{32})[.]mp4");
 }

 static boolean video(String type,String name){
  if(type==null||name==null||generated(name))return false;
  String lower=name.toLowerCase(Locale.ROOT);
  return type.startsWith("video/")||("application/octet-stream".equals(type)&&
    (lower.endsWith(".mp4")||lower.endsWith(".mov")||lower.endsWith(".m4v")||lower.endsWith(".webm")||lower.endsWith(".mkv")));
 }

 static boolean newer(long a,String aId,long b,String bId){
  return a>b||(a==b&&aId.compareTo(bId)<0);
 }
}
