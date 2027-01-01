package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

/** Maps detected horizontal subject bounds to a portrait window. Missing evidence keeps the whole shot. */
final class ShortsFraming {
 static final int MAX_SECONDS=60;
 static final double ASPECT=9.0/16;
 static final long STEP_MS=750;
 static final int PAN_SPEED_MIN=1,PAN_SPEED_DEFAULT=4,PAN_SPEED_MAX=12;
 static final int PAN_AMPLITUDE_DEFAULT=100;
 static int panAmplitude(int percent){return Math.max(0,Math.min(100,percent));}
 static int panSpeed(int ticks){return Math.max(PAN_SPEED_MIN,Math.min(PAN_SPEED_MAX,ticks));}
 static double panMultiplier(int ticks){return panSpeed(ticks)/4.0;}
 record Sample(long ms,double left,double right){
  static Sample unknown(long ms){return new Sample(ms,0,1);}
 }
 record View(double center,double width){}
 record Transform(float sx,float sy,float tx){}
 private ShortsFraming(){}

 static long[] times(long length){
  if(length<350||length>MAX_SECONDS*1000L)throw new IllegalArgumentException("Invalid Shorts duration");
  int count=(int)((length-2)/STEP_MS)+2;
  long[] times=new long[count];
  for(int i=1;i<count;i++)times[i]=Math.min(i*STEP_MS,length-1);
  return times;
 }
 static View window(double aspect,double left,double right){
  if(!Double.isFinite(left)||!Double.isFinite(right)||left<0||right>1||right<=left)return new View(.5,1);
  double width=Math.min(1,Math.max(ASPECT/aspect,(right-left)*1.12));
  double center=Math.max(width/2,Math.min(1-width/2,(left+right)/2));
  return new View(center,width);
 }

 /** At each sample include both neighbors. This lets cuts and brief misses expand the window
  * before the boundary instead of panning between two people and clipping both. */
 static List<View> windows(double aspect,List<Sample> samples){
  ArrayList<View> out=new ArrayList<>(samples.size());
  for(int i=0;i<samples.size();i++){
   double left=1,right=0;
   for(int j=Math.max(0,i-1);j<=Math.min(samples.size()-1,i+1);j++){
    left=Math.min(left,samples.get(j).left); right=Math.max(right,samples.get(j).right);
   }
   out.add(window(aspect,left,right));
  }
  return List.copyOf(out);
 }
 static View at(long[] times,List<View> views,double ms){
  if(views.isEmpty())return new View(.5,1);
  int lo=0,hi=times.length-1;
  if(ms<=times[lo])return views.get(lo);
  if(ms>=times[hi])return views.get(hi);
  while(hi-lo>1){int m=(hi+lo)>>>1;if(times[m]<=ms)lo=m;else hi=m;}
  double f=(ms-times[lo])/(times[hi]-times[lo]);
  f*=f*(3-2*f);
  View a=views.get(lo),b=views.get(hi);
  return new View(a.center+f*(b.center-a.center),a.width+f*(b.width-a.width));
 }
 static boolean canPan(int width,int height){return height>0&&width/(double)height>ASPECT;}
 /** Complete round trips around every twelve seconds, with a soft turn at both edges. */
 static View panorama(double sourceAspect,long durationMs,double elapsedMs){
  return panorama(sourceAspect,durationMs,elapsedMs,PAN_SPEED_DEFAULT);
 }
 /** Speed changes the crop motion only. A partial final sweep is allowed. */
 static View panorama(double sourceAspect,long durationMs,double elapsedMs,int speedTicks){
  return panorama(sourceAspect,durationMs,elapsedMs,speedTicks,PAN_AMPLITUDE_DEFAULT);
 }
 /** Scale the existing excursion symmetrically about the center, without changing crop size or period. */
 static View panorama(double sourceAspect,long durationMs,double elapsedMs,int speedTicks,int amplitudePercent){
  if(sourceAspect<=ASPECT)return new View(.5,1);
  double width=ASPECT/sourceAspect;
  long cycles=Math.max(1,Math.round(durationMs/12_000.0));
  double lap=cycles*panMultiplier(speedTicks)*Math.max(0,Math.min(1,elapsedMs/Math.max(1,durationMs)));
  double phase=(1-Math.cos(2*Math.PI*lap))/2;
  return new View(.5+(1-width)*(phase-.5)*panAmplitude(amplitudePercent)/100.0,width);
 }
 static Transform transform(double sourceAspect,View w){
  double sx=Math.min(1/w.width,sourceAspect/ASPECT);
  double sy=Math.min(1,sx*ASPECT/sourceAspect);
  return new Transform((float)sx,(float)sy,(float)((1-2*w.center)*sx));
 }
}
