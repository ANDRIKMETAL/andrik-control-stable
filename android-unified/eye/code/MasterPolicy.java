package com.andrikmetal.eyelocal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

final class MasterPolicy {
 private MasterPolicy(){}
 static final long MIN_MS=350, MAX_MS=600_000, MAX_SHIFT_MS=2000;
 record Window(long start,long end) {long length(){return end-start;}}
 record Tracks(Window video,Window audio){}
 record Region(float left,float top,float right,float bottom){
  Region{
   if(!Float.isFinite(left)||!Float.isFinite(top)||!Float.isFinite(right)||!Float.isFinite(bottom)||
      left<0||top<0||right>1||bottom>1||right-left<0.015f||bottom-top<0.015f)
    throw new IllegalArgumentException("Выдели область чуть больше.");
  }
 }
 static Window range(long limit,String start,String end){
  return window(limit,parse(start),parse(end));
 }
 static Window window(long limit,long a,long b){
  if(a<0||b>limit||a>b||b-a<MIN_MS)throw new IllegalArgumentException("Укажи отрезок от 0,35 с внутри видео.");
  return new Window(a,b);
 }
 static long parse(String value){
  String number=value.trim().replace(',','.');
  if(!number.matches("[+-]?[0-9]{1,6}(\\.[0-9]{1,3})?"))
   throw new IllegalArgumentException("Введи секунды, например 1,250.");
  return new BigDecimal(number).movePointRight(3).setScale(0,RoundingMode.UNNECESSARY).longValueExact();
 }
 static Tracks sync(long duration,long shiftMs){
  if(shiftMs < -MAX_SHIFT_MS || shiftMs > MAX_SHIFT_MS || shiftMs==0)
   throw new IllegalArgumentException("Укажи ненулевой сдвиг от −2 до +2 секунд.");
  long offset=Math.abs(shiftMs);
  if(duration-offset<MIN_MS)throw new IllegalArgumentException("Сдвиг слишком большой для этого клипа.");
  // Positive means video appears later (at t, earlier video is paired with later audio).
  return shiftMs>0 ? new Tracks(new Window(0,duration-offset),new Window(offset,duration))
                   : new Tracks(new Window(offset,duration),new Window(0,duration-offset));
 }
 static int hqBitrate(int w,int h,int source){
  if(w<=0||h<=0)throw new IllegalArgumentException("Размер видео неизвестен.");
  long pixels=(long)w*h;
  long target=pixels<1_000_000?8_000_000:pixels<3_000_000?18_000_000:35_000_000;
  return (int)Math.min(50_000_000,Math.max(target,source));
 }
 static String seconds(long ms){
  return String.format(Locale.ROOT,"%.3f",ms/1000.);
 }
}
