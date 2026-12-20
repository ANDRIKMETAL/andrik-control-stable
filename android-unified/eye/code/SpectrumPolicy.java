package com.andrikmetal.eyelocal;

import java.util.Arrays;
import java.util.Base64;

/** Low-cost, sparse Goertzel analysis of PCM, never synthetic bars. */
final class SpectrumPolicy {
 static final int STEP_MS=125, BANDS=8, MAX_ROWS=(int)(MontagePolicy.MAX_MS/STEP_MS);
 static final int[] FREQUENCIES={85,170,330,660,1150,1900,2800,3500};
 record Spectrum(byte[] values,int musicMs){
  Spectrum{values=values.clone();}
  @Override public byte[] values(){return values.clone();}
  int rows(){return values.length/BANDS;}
  int band(int row,int b){return row<0||row>=rows()?0:values[row*BANDS+b]&255;}
  String encode(){return Base64.getEncoder().encodeToString(values);}
 }
 static Spectrum decode(String raw,int musicMs){
  if(raw==null||raw.length()>4*((MAX_ROWS*BANDS+2)/3)||musicMs<0||musicMs>MontagePolicy.MAX_MS)return new Spectrum(new byte[0],0);
  try{
   byte[] values=Base64.getDecoder().decode(raw);
   if(values.length%BANDS!=0||values.length>MAX_ROWS*BANDS)return new Spectrum(new byte[0],0);
   return new Spectrum(values,musicMs);
  }catch(IllegalArgumentException ex){return new Spectrum(new byte[0],0);}
 }
 static final class Capture {
  private static final int WINDOW=256;
  private static final float[] HANN=new float[WINDOW];
  static{for(int i=0;i<WINDOW;i++)HANN[i]=(float)(.5-.5*Math.cos(2*Math.PI*i/(WINDOW-1)));}
  private final byte[] amplitudes=new byte[MAX_ROWS*BANDS];
  private final double[] prev=new double[BANDS],older=new double[BANDS],coefs=new double[BANDS];
  private int row=-1,rate=0,block=1,frames=0,batch=0,complete;
  private double sum;
  void sample(long timeUs,int sourceRate,double value){
   if(timeUs<0||timeUs>=MontagePolicy.MAX_MS*1000||sourceRate<8000||sourceRate>192000||!Double.isFinite(value))return;
   int target=(int)(timeUs/(STEP_MS*1000L));
   if(target!=row||sourceRate!=rate){
    row=target;
    if(sourceRate!=rate){
     rate=sourceRate;block=Math.max(1,rate/8000);
     for(int b=0;b<BANDS;b++)coefs[b]=2*Math.cos(2*Math.PI*FREQUENCIES[b]*block/rate);
    }
    frames=0;batch=0;sum=0;Arrays.fill(prev,0);Arrays.fill(older,0);
   }
   if(frames>=WINDOW)return;
   sum+=Math.max(-1,Math.min(1,value));
   if(++batch<block)return;
   double sample=sum*HANN[frames]/block;sum=0;batch=0;
   for(int b=0;b<BANDS;b++){
    double x=sample+coefs[b]*prev[b]-older[b];older[b]=prev[b];prev[b]=x;
   }
   if(++frames==WINDOW){
    for(int b=0;b<BANDS;b++){
     double power=prev[b]*prev[b]+older[b]*older[b]-coefs[b]*prev[b]*older[b];
     double mag=Math.sqrt(Math.max(0,power))*4/WINDOW;
     double db=20*Math.log10(Math.max(.00001,mag));
     amplitudes[row*BANDS+b]=(byte)Math.round(255*Math.max(0,Math.min(1,(db+55)/52)));
    }
    complete=Math.max(complete,row+1);
   }
  }
  Spectrum finish(long durationMs){
   int loop=durationMs>=100&&durationMs<=MontagePolicy.MAX_MS&&complete*STEP_MS>=durationMs-STEP_MS?(int)durationMs:0;
   return new Spectrum(Arrays.copyOf(amplitudes,complete*BANDS),loop);
  }
 }
}
