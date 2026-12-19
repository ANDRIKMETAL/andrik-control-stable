package com.andrikmetal.eyelocal;

import java.util.Locale;

final class PlaybackClock {
 private PlaybackClock(){}
 static int bounded(long position,long duration){
  return (int)Math.min(Integer.MAX_VALUE,Math.min(Math.max(0L,duration),Math.max(0L,position)));
 }
 static String stamp(long position){
  long s=Math.max(0L,position)/1000;
  return String.format(Locale.ROOT,"%02d:%02d",s/60,s%60);
 }
 static String duration(long duration){
  return String.format(Locale.ROOT,"%.2f с",Math.max(0L,duration)/1000.0);
 }
 static String timeline(long position,long duration){
  return stamp(bounded(position,duration))+" / "+stamp(duration);
 }
}
