package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

/** Constant-frame-rate raster remap of the complete selected source interval. */
final class ReverseClipPolicy {
 static final long MIN_MS=350;
 static final long FREE_FLOOR=128L*1024*1024;
 static final int FPS=30, MAX_LONG=1280, MAX_SHORT=720;
 record Size(int width,int height){}
 static Size size(int w,int h){
  if(w<2||h<2)throw new IllegalArgumentException("Некорректный размер видео.");
  double scale=Math.min(1,Math.min(MAX_LONG/(double)Math.max(w,h),MAX_SHORT/(double)Math.min(w,h)));
  return new Size(Math.max(2,((int)(w*scale))&~1),Math.max(2,((int)(h*scale))&~1));
 }
 static int count(long from,long to){
  if(from<0||to<=from||to>Long.MAX_VALUE/1000||to-from<MIN_MS)
   throw new IllegalArgumentException("Для обратного хода выдели не меньше 0,35 секунды.");
  long duration=to-from;
  long frames=(duration*FPS+999)/1000;
  if(frames>Integer.MAX_VALUE)throw new IllegalArgumentException("Не удалось рассчитать кадры клипа.");
  return (int)frames;
 }
 static int bitRate(Size s){return Math.max(500_000,Math.min(8_000_000,s.width*s.height*6));}
 static long requiredFreeBytes(Size size,long from,long to){
  count(from,to);
  long estimated=((to-from)*bitRate(size)+7999)/8000;
  return FREE_FLOOR+estimated+estimated/8+1_048_576;
 }
 static long outputUs(int i){return (long)i*1_000_000/FPS;}
 static long sourceUs(long from,long to,int i){
  int frames=count(from,to);
  if(i<0||i>=frames)throw new IllegalArgumentException("Неверный номер кадра.");
  // Divide before multiplying so long intervals cannot overflow the timestamp product.
  double interval=(to-from)*1000.0/frames;
  return to*1000-(long)((i+.5)*interval);
 }
 static List<ReframePolicy.Key> shiftKeys(List<ReframePolicy.Key> source,long from,long to){
  // Effects, including zoom, keep their timeline direction; only the underlying video reverses.
  if(source.isEmpty())return List.of();
  var result=new ArrayList<ReframePolicy.Key>();
  for(var key:source)if(key.ms()>=from&&key.ms()<=to)
   result.add(new ReframePolicy.Key(key.ms()-from,key.zoom(),key.x(),key.y()));
  if(result.size()<ReframePolicy.CAP&&(result.isEmpty()||result.get(0).ms()>0))
   result.add(0,poseKey(source,from,0));
  if(result.size()<ReframePolicy.CAP&&result.get(result.size()-1).ms()<to-from)
   result.add(poseKey(source,to,to-from));
  return List.copyOf(result);
 }
 private static ReframePolicy.Key poseKey(List<ReframePolicy.Key> keys,long source,long target){
  var pose=ReframePolicy.at(keys,source);int zoom=Math.round(100*pose.scale());
  if(zoom==100)return new ReframePolicy.Key(target,100,0,0);
  float room=Math.abs(pose.scale()-1);
  return new ReframePolicy.Key(target,zoom,Math.max(-100,Math.min(100,Math.round(-100*pose.tx()/room))),
   Math.max(-100,Math.min(100,Math.round(100*pose.ty()/room))));
 }
}
