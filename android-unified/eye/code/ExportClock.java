package com.andrikmetal.eyelocal;

import java.util.Locale;

final class ExportClock {
 private ExportClock(){}
 static long estimate(long phaseMillis,int percent){
  if(phaseMillis<5000||percent<10||percent>=100)return -1;
  long left=Math.round(phaseMillis*(100.0-percent)/percent);
  return left<=86_400_000L?left:-1;
 }
 static String time(long millis){
  long secs=Math.max(0,millis)/1000, hours=secs/3600;
  return hours>0?String.format(Locale.ROOT,"%d:%02d:%02d",hours,secs/60%60,secs%60)
   :String.format(Locale.ROOT,"%d:%02d",secs/60,secs%60);
 }
}
