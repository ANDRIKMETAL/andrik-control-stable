package com.andrikmetal.eyelocal;

final class ClipRatePolicy {
 private static final int[] SPEEDS={50,75,100,125,150,200};
 static String[] labels(){return new String[]{"0,5×","0,75×","1×","1,25×","1,5×","2×"};}
 static int at(int index){
  if(index<0||index>=SPEEDS.length)throw new IllegalArgumentException("Такая скорость недоступна.");
  return SPEEDS[index];
 }
 static int index(int speed){
  for(int i=0;i<SPEEDS.length;i++)if(SPEEDS[i]==speed)return i;
  return 2;
 }
 static int sanitize(int speed){return at(index(speed));}
 static long duration(long sourceMs,int speed){
  if(sourceMs<0||sourceMs>MontagePolicy.MAX_MS||sanitize(speed)!=speed)throw new IllegalArgumentException("Проверь длительность и скорость клипа.");
  return (sourceMs*100+speed/2)/speed;
 }
 static long sourceOffset(long projectOffset,int speed){
  if(projectOffset<0||projectOffset>MontagePolicy.MAX_MS||sanitize(speed)!=speed)throw new IllegalArgumentException();
  return (projectOffset*speed+50)/100;
 }
 static long minSource(int speed){return Math.max(MontagePolicy.MIN_MS,(MontagePolicy.MIN_MS*sanitize(speed)+99)/100);}
 static long maxSource(int speed){return Math.min(MontagePolicy.MAX_MS,MontagePolicy.MAX_MS*sanitize(speed)/100);}
 static boolean valid(long span,int speed){return sanitize(speed)==speed&&span>=minSource(speed)&&span<=maxSource(speed);}
}
