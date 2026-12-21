package com.andrikmetal.eyelocal;

import java.util.Arrays;

/** Small, streaming mono windows on the absolute source clock; no buffering an entire recording. */
final class AudioMarkerResampler {
 static final int RATE=16_000, WINDOW=15_600, HOP=8_000;
 private static final long NS_PER_MS=1_000_000L, SAMPLE_NS=62_500L, HOP_NS=HOP*SAMPLE_NS;
 private static final long BREAK_NS=25*NS_PER_MS;
 private static final int MIN_PADDED=12_000;
 @FunctionalInterface interface Sink { boolean accept(long startMs,float[] window)throws Exception; }
 private final long from,to;
 private final Sink sink;
 private final float[] window=new float[WINDOW];
 private long next,previous=Long.MIN_VALUE,windowStart,lastCovered,realEnd;
 private float last;
 private int fill,delivered;
 private boolean stopped;
 AudioMarkerResampler(long fromMs,long toMs,Sink sink){
  if(fromMs<0||toMs<=fromMs||toMs>86_400_000L)throw new IllegalArgumentException("Проверь участок анализа.");
  this.from=fromMs*NS_PER_MS;this.to=toMs*NS_PER_MS;this.sink=sink;
  next=from;lastCovered=from;
 }
 /** Mono at its actual frame timestamp, which can include decoder preroll. */
 void add(float sample,long timestampNs)throws Exception{
  if(stopped||timestampNs<=previous)return;
  float value=Float.isFinite(sample)?Math.max(-1f,Math.min(1f,sample)):0f;
  if(timestampNs<from){last=value;previous=timestampNs;return;}
  if(previous==Long.MIN_VALUE||timestampNs-previous>BREAK_NS){
   if(timestampNs>next+2*NS_PER_MS){
    // Align to the next half-second grid point rather than manufacturing samples over a discontinuity.
    long ahead=timestampNs-from;
    next=from+((ahead+HOP_NS-1)/HOP_NS)*HOP_NS;
    fill=0;
   }
   previous=timestampNs;last=value;
  }
  while(!stopped&&next<=timestampNs&&next<to){
   float part=previous>=timestampNs?0f:Math.max(0f,Math.min(1f,(next-previous)/(float)(timestampNs-previous)));
   float resampled=last+(value-last)*part;
   if(fill==0)windowStart=next;
   window[fill++]=resampled;next+=SAMPLE_NS;realEnd=next;
   if(fill==WINDOW){
    offer(realEnd);
    if(!stopped){System.arraycopy(window,HOP,window,0,WINDOW-HOP);fill=WINDOW-HOP;windowStart+=HOP_NS;}
   }
  }
  previous=timestampNs;last=value;
 }
 /** Only pad a substantially real final window; only its real samples count toward coverage. */
 void finish()throws Exception{
  if(stopped||fill<MIN_PADDED)return;
  Arrays.fill(window,fill,WINDOW,0f);
  offer(realEnd);fill=0;
 }
 private void offer(long actualEnd)throws Exception{
  delivered++;lastCovered=Math.max(lastCovered,Math.min(to,actualEnd));
  if(!sink.accept(windowStart/NS_PER_MS,window))stopped=true;
 }
 long analyzedToMs(){return (lastCovered+NS_PER_MS-1)/NS_PER_MS;}
 int windows(){return delivered;}
 boolean stopped(){return stopped;}
 /** A mild Butterworth anti-aliasing stage before resampling rates above 16 kHz. */
 static final class LowPass {
  private final double b0,b1,a1,a2;
  private final boolean enabled;
  private double x1,x2,y1,y2;
  LowPass(int rate){
   enabled=rate>RATE;
   double omega=2*Math.PI*7350/Math.max(RATE,rate);
   double cos=Math.cos(omega),alpha=Math.sin(omega)/Math.sqrt(2);
   b0=(1-cos)/(2*(1+alpha));b1=b0*2;
   a1=-2*cos/(1+alpha);a2=(1-alpha)/(1+alpha);
  }
  float filter(float value){
   if(!enabled)return value;
   double y=b0*value+b1*x1+b0*x2-a1*y1-a2*y2;
   x2=x1;x1=value;y2=y1;y1=y;
   return (float)y;
  }
  void reset(){x1=x2=y1=y2=0;}
 }
}
