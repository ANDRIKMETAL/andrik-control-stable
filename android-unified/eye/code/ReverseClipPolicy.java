package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

/** Bounded, constant-frame-rate raster remap of a selected source interval. */
final class ReverseClipPolicy {
 static final long MAX_MS=30_000;
 static final int FPS=30, MAX_LONG=1280, MAX_SHORT=720;
 record Size(int width,int height){}
 static Size size(int w,int h){
  if(w<2||h<2)throw new IllegalArgumentException("Некорректный размер видео.");
  double scale=Math.min(1,Math.min(MAX_LONG/(double)Math.max(w,h),MAX_SHORT/(double)Math.min(w,h)));
  return new Size(Math.max(2,((int)(w*scale))&~1),Math.max(2,((int)(h*scale))&~1));
 }
 static int count(long from,long to){
  if(from<0||to<=from||to>Long.MAX_VALUE/1000||to-from<350||to-from>MAX_MS)
   throw new IllegalArgumentException("Для обратного хода выдели от 0,35 до 30 секунд.");
  return (int)(((to-from)*FPS+999)/1000);
 }
 static long outputUs(int i){return (long)i*1_000_000/FPS;}
 static long sourceUs(long from,long to,int i){
  int frames=count(from,to);
  if(i<0||i>=frames)throw new IllegalArgumentException("Неверный номер кадра.");
  // Probe at the center of each equal source interval, from right to left.
  return to*1000-(2L*i+1)*(to-from)*1000/(2L*frames);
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
  return new ReframePolicy.Key(target,zoom,Math.max(-100,Math.min(100,Math.round(-100*pose.tx()/(pose.scale()-1)))),
   Math.max(-100,Math.min(100,Math.round(100*pose.ty()/(pose.scale()-1)))));
 }
}
