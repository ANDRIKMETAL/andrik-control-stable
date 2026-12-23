package com.andrikmetal.eyelocal;

import java.util.Locale;
import java.util.regex.Pattern;

/** Estimates only the remaining separation chunks from actual device timings. */
final class StemProgress {
 private long last; private int doneBefore; private double average;
 private static final Pattern P=Pattern.compile("([0-9]{1,3})%");
 StemProgress(long started){last=started;}
 String update(int done,int total,long now){
  if(done>doneBefore){double ms=Math.max(1,now-last)/(double)(done-doneBefore);
   // Initial model setup can take longer. Weight recent chunks most heavily.
   average=doneBefore==0?ms:average*.6+ms*.4;last=now;doneBefore=done;}
  int percent=total<=0?0:Math.min(100,Math.max(0,done*100/total));
  String t="Разделение · "+percent+"% · "+done+"/"+total;
  if(done>=total)return t+" · завершаю";
  if(done<2)return t+" · оцениваю время";
  long seconds=Math.max(1,(long)Math.ceil(average*(total-done)/1000));
  return t+" · ≈ "+String.format(Locale.ROOT,"%d:%02d",seconds/60,seconds%60);
 }
 static int percent(String text){var m=P.matcher(text);return m.find()?Math.min(100,Integer.parseInt(m.group(1))):-1;}
}
