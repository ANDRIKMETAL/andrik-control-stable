package com.andrikmetal.eyelocal;

final class TimelineMixPolicy {
 /** Keep a predictable, fixed balance across the entire project; no automatic ducking. */
 record Plan(boolean keepClips,int clipMaster,int musicGain,int denominator){
  int clip(int clipGain){return keepClips?percent(clipGain)*clipMaster/denominator:0;}
 }
 static Plan plan(boolean hasMusic,boolean mix,int peakClip,int clipMaster,int requestedMusic){
  boolean keep=!hasMusic||mix;
  int original=keep?percent(clipMaster):0;
  int music=hasMusic?percent(requestedMusic):0;
  int peak=percent(peakClip)*original/100;
  int scale=peak==0||music==0?100:Math.max(100,((peak+music)*100+97)/98);
  return new Plan(keep,original,music*100/scale,scale);
 }
 static int percent(int n){return Math.max(0,Math.min(100,n));}
}
