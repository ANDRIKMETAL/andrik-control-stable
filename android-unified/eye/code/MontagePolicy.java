package com.andrikmetal.eyelocal;

import java.math.BigDecimal;
import java.util.Locale;

final class MontagePolicy {
 static final long MIN_MS=350, MAX_MS=600_000;
 static final int FIT_SOURCE=0, VERTICAL=1, HORIZONTAL=2, SQUARE=3;
 record Plan(long start,long end,int width,int height,int turn,boolean mute,boolean crop){}
 static long milliseconds(String entered) {
  String s=entered.trim().replace(',','.');
  if(!s.matches("[0-9]{1,9}(\\.[0-9]{1,3})?"))throw new IllegalArgumentException("Введи время в секундах, например 12,5 (до 3 цифр после запятой).");
  return new BigDecimal(s).movePointRight(3).longValueExact();
 }
 static boolean canSplit(long start,long split,long end) {
  return start>=0&&split>=start&&split<=end&&split-start>=MIN_MS&&end-split>=MIN_MS;
 }
 static String seconds(long ms) {
  return BigDecimal.valueOf(ms,3).stripTrailingZeros().toPlainString().replace('.',',');
 }
 static String clock(long ms) {
  return String.format(Locale.ROOT,"%02d:%02d.%03d",ms/60_000,(ms/1000)%60,ms%1000);
 }
 static Plan plan(long sourceMs,int sourceWidth,int sourceHeight,String from,String to,int aspect,int turn,boolean mute,int quality,boolean crop) {
  long start=milliseconds(from),end=milliseconds(to);
  if(start>=end||end>sourceMs||end-start<MIN_MS||end-start>MAX_MS)
   throw new IllegalArgumentException("Проверь начало и конец: фрагмент должен быть внутри видео, от 0,35 с до 10 минут.");
  if(aspect<0||aspect>SQUARE||turn<0||turn>3||(quality!=720&&quality!=1080)||sourceWidth<2||sourceHeight<2)
   throw new IllegalArgumentException("Проверь формат и разрешение видео.");
  int w=turn%2==0?sourceWidth:sourceHeight,h=turn%2==0?sourceHeight:sourceWidth;
  int longSide=quality*16/9;
  if(aspect==VERTICAL){w=quality;h=longSide;}
  else if(aspect==HORIZONTAL){w=longSide;h=quality;}
  else if(aspect==SQUARE){w=quality;h=quality;}
  else {
   double scale=Math.min(1.,Math.min((double)longSide/Math.max(w,h),(double)quality/Math.min(w,h)));
   w=Math.max(2,((int)Math.floor(w*scale+.000001))&~1);
   h=Math.max(2,((int)Math.floor(h*scale+.000001))&~1);
  }
  return new Plan(start,end,w,h,turn,mute,aspect!=FIT_SOURCE&&crop);
 }
}
