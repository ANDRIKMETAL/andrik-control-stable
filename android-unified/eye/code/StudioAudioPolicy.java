package com.andrikmetal.eyelocal;

final class StudioAudioPolicy {
 static final int MAX_FADE_MS=10_000, MIN_EFFECT_MS=40;
 record Mix(TimelineMixPolicy.Plan soundtrack,int effectGain){}
 static int fadeMs(int value){return Math.max(0,Math.min(MAX_FADE_MS,value));}
 static float ramp(long relativeUs,long wholeUs,long fadeInUs,long fadeOutUs){
  if(relativeUs<0||relativeUs>=wholeUs)return 0f;
  double left=fadeInUs<=0?1d:relativeUs/(double)fadeInUs;
  double right=fadeOutUs<=0?1d:(wholeUs-relativeUs)/(double)fadeOutUs;
  return (float)Math.min(1d,Math.min(left,right));
 }
 static Mix mix(boolean hasMusic,boolean keepOriginal,int peak,int clipGain,int musicGain,int effectGain){
  TimelineMixPolicy.Plan previous=TimelineMixPolicy.plan(hasMusic,keepOriginal,peak,clipGain,musicGain);
  int fx=TimelineMixPolicy.percent(effectGain);
  if(fx==0)return new Mix(previous,0);
  int original=previous.clip(peak),music=previous.musicGain();
  int total=original+music+fx;
  if((original==0&&music==0)||total<=98)return new Mix(previous,fx);
  return new Mix(new TimelineMixPolicy.Plan(previous.keepClips(),previous.clipMaster(),music*98/total,
   (previous.denominator()*total+97)/98),fx*98/total);
 }
 static long effectEnd(long start,long end,long offset,long total,long sourceUs){
  if(start<0||end-start<MIN_EFFECT_MS||offset<0||offset>=total||sourceUs/1000<end||total-offset<MIN_EFFECT_MS)
   throw new IllegalArgumentException("Проверь границы звукового эффекта и его положение в проекте.");
  return Math.min(end,start+total-offset);
 }
}
