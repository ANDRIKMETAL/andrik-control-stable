package com.andrikmetal.eyelocal;

final class FastTrimPolicy {
 static final long ROUNDING_US=500;
 static final long VIDEO_TOLERANCE_US=50_000, AUDIO_TOLERANCE_US=60_000;
 record Bounds(long fromUs,long endUs,boolean toEof) {
  long lengthUs(){return endUs-fromUs;}
 }
 static boolean plain(boolean sameFormat,boolean originalSize,int rate,int turn,int color,boolean mute,int clipGain,int masterGain,boolean extra,boolean manualExport){
  return sameFormat&&originalSize&&rate==100&&turn==0&&color==0&&!mute&&clipGain==100&&masterGain==100&&!extra&&!manualExport;
 }
 static boolean matches(long expected,long actual,long tolerance){
  return expected>=0&&actual>=0&&Math.abs(expected-actual)<=tolerance;
 }
 static Bounds bounds(long fromMs,long endMs,long mediaMs,long measuredEndUs,long startKeyUs,long endKeyUs){
  if(fromMs<0||endMs<=fromMs||endMs>mediaMs||(fromMs==0&&endMs==mediaMs))
   throw new IllegalArgumentException("Для копирования выбери неполный фрагмент одного клипа.");
  if(!matches(fromMs*1000,startKeyUs,ROUNDING_US))
   throw new IllegalArgumentException("Начало должно совпасть с ключевым кадром. "+suggest(startKeyUs));
  boolean eof=endMs==mediaMs;
  if(eof&&!matches(endMs*1000,measuredEndUs,VIDEO_TOLERANCE_US))
   throw new IllegalArgumentException("Длительности контейнера и видеодорожки различаются. Используй обычный экспорт.");
  if(!eof&&!matches(endMs*1000,endKeyUs,ROUNDING_US))
   throw new IllegalArgumentException("Конец должен совпасть с ключевым кадром. "+suggest(endKeyUs));
  long end=eof?measuredEndUs:endKeyUs;
  if(end-startKeyUs<MontagePolicy.MIN_MS*1000-ROUNDING_US||end-startKeyUs>(MontagePolicy.MAX_MS*1000+ROUNDING_US))
   throw new IllegalArgumentException("Проверь длительность фрагмента.");
  return new Bounds(startKeyUs,end,eof);
 }
 private static String suggest(long us){
  return us<0?"Используй обычный экспорт.":"Ближайшая точка: "+MontagePolicy.seconds((us+500)/1000)+" с. Или используй обычный экспорт.";
 }
 static boolean output(long length,long containerUs,long videoUs,long firstVideoUs,boolean sync,boolean audio,long audioUs,long firstAudioUs){
  return sync&&matches(length,containerUs,VIDEO_TOLERANCE_US)&&matches(length,videoUs,VIDEO_TOLERANCE_US)
   &&matches(0,firstVideoUs,ROUNDING_US)
   &&(!audio||(matches(length,audioUs,AUDIO_TOLERANCE_US)&&matches(0,firstAudioUs,AUDIO_TOLERANCE_US)));
 }
}
