package com.andrikmetal.eyelocal;

import java.util.Locale;

final class LatestClipPolicy {

 private LatestClipPolicy(){}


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
