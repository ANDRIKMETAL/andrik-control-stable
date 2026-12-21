package com.andrikmetal.eyelocal;

import java.util.List;

final class TimelinePolicy {
 static final int MAX_CLIPS=12, MAX_SOURCE_EDGE=4096, CUT_FADE_SIDE_MS=180;
 static final long AUDIO_DURATION_TOLERANCE_US=500_000;
 record Input(long sourceMs,long fromMs,long toMs,int width,int height,int turn,int color,boolean keepAudio,int rate){
  Input(long sourceMs,long fromMs,long toMs,int width,int height,int turn,int color,boolean keepAudio){
   this(sourceMs,fromMs,toMs,width,height,turn,color,keepAudio,100);
  }
 }
 record Plan(long durationMs,int width,int height,boolean expectedAudio,boolean fillAudioGaps,boolean loopMusic,long musicEndMs){}
 static Plan plan(List<Input> sequence,int aspect,int quality,boolean replacingMusic,long musicUs){
  if(sequence.isEmpty()||sequence.size()>MAX_CLIPS)throw new IllegalArgumentException("Выбери от 1 до "+MAX_CLIPS+" клипов.");
  long sum=0;
  boolean anySound=false,allSound=true;
  for(Input c:sequence){
   if(c.fromMs<0||c.toMs>c.sourceMs||c.toMs<=c.fromMs||!ClipRatePolicy.valid(c.toMs-c.fromMs,c.rate))
    throw new IllegalArgumentException("Укажи корректный фрагмент для каждого клипа: минимум 0,35 с с учётом скорости.");
   if(c.width<2||c.height<2||c.width>MAX_SOURCE_EDGE||c.height>MAX_SOURCE_EDGE)
    throw new IllegalArgumentException("В проекте есть клип с недоступным размером. Максимум 4096 пикселей по каждой стороне.");
   if(!SceneGrade.valid(c.color)||c.turn<0||c.turn>3)
    throw new IllegalArgumentException("Проверь параметры клипов.");
   sum+=ClipRatePolicy.duration(c.toMs-c.fromMs,c.rate);
   anySound|=c.keepAudio;allSound&=c.keepAudio;
  }
  if(sum>MontagePolicy.MAX_MS)throw new IllegalArgumentException("Проект должен быть не длиннее 10 минут.");
  if(replacingMusic&&musicUs<MontagePolicy.MIN_MS*1000)
   throw new IllegalArgumentException("Выбери читаемый аудиофайл длительностью не меньше 0,35 с.");
  Input c=sequence.get(0);
  MontagePolicy.Plan box=MontagePolicy.plan(1000,c.width,c.height,"0","1",aspect,c.turn,false,quality,false);
  return new Plan(sum,box.width(),box.height(),replacingMusic||anySound,!replacingMusic&&anySound&&!allSound,
   replacingMusic&&musicUs<sum*1000,replacingMusic&&musicUs>=sum*1000?sum:0);
 }
 static long fadeUs(long leftDurationUs,long rightDurationUs){
  return Math.min(CUT_FADE_SIDE_MS*1000L,Math.min(leftDurationUs,rightDurationUs)/4);
 }
 static boolean audioReadback(boolean expected,boolean replaced,int trackCount,String mime,boolean sample,long actualUs,long timelineMs){
  if(!expected)return trackCount==0;
  if(trackCount!=1||!"audio/mp4a-latm".equals(mime)||!sample)return false;
  return !replaced||(actualUs>0&&Math.abs(actualUs-timelineMs*1000)<=AUDIO_DURATION_TOLERANCE_US);
 }
}
