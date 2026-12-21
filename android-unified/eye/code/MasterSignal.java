package com.andrikmetal.eyelocal;

import java.io.*;
import java.util.function.BooleanSupplier;

/** Streaming mastering passes shared by the Android backend and real-track tests. */
final class MasterSignal {
 @FunctionalInterface interface Stage {void at(String stage,double fraction);}
 private MasterSignal(){}
 static void dsp(DataInputStream s,DataOutputStream d,long frames,int channels,MasterDsp dsp,TrackLoudness.Meter stats,BooleanSupplier cancel,Stage p)throws IOException{
  float[] samples=new float[4096*channels];
  {
   long done=0;
   while(done<frames){
    TrackLoudness.check(cancel);
    int n=(int)Math.min(4096,frames-done);
    for(int i=0;i<n*channels;i++)samples[i]=s.readFloat();
    dsp.process(samples,n);
    for(int i=0;i<n*channels;i+=channels){
     float l=samples[i],r=channels==2?samples[i+1]:0;
     if(!Float.isFinite(l)||!Float.isFinite(r))throw new IOException("Некорректный результат DSP.");
     stats.add(l,r);
     d.writeFloat(l);if(channels==2)d.writeFloat(r);
    }
    done+=n;if((done&32767)==0||done==frames)p.at("Ручная цепочка DSP",done/(double)frames);
   }
  }
  stats.finish();
 }
 static void level(DataInputStream s,DataOutputStream d,TrackLoudness.Meter m,double db,double ceiling,boolean limit,BooleanSupplier canceled,Stage p)throws IOException{
  double base=Math.pow(10,db/20);
  double[] boundaries=null;
  if(limit&&m.peakDb()+db>ceiling){
   int n=m.blocks.size();boundaries=new double[n+1];double[] caps=new double[n];
   double peak=Math.pow(10,(ceiling-.55)/20),rel=1-Math.exp(-m.peakHop/(.085*m.rate));
   for(int i=0;i<n;i++)caps[i]=Math.min(base,peak/Math.max(1e-12,m.blocks.get(i)));
   boundaries[0]=caps[0];
   for(int i=1;i<=n;i++){
    double cap=i<n?Math.min(caps[i-1],caps[i]):caps[i-1],prev=boundaries[i-1];
    boundaries[i]=cap<prev?cap:prev+(cap-prev)*rel;
   }
  }
  {
   for(long f=0;f<m.frames;f++){
    if((f&32767)==0){TrackLoudness.check(canceled);p.at(limit?"Громкость и ограничитель":"Усиление без лимитера",f/(double)m.frames);}
    double gain=base;
    if(boundaries!=null){
     int i=(int)(f/m.peakHop);
     gain=boundaries[i]+(boundaries[i+1]-boundaries[i])*(f%m.peakHop)/(double)m.peakHop;
    }
    for(int c=0;c<m.channels;c++)d.writeFloat((float)(s.readFloat()*gain));
   }
  }
  p.at("Громкость и пики",1);
 }
 static double needed(TrackLoudness.Meter m,double target)throws IOException{
  double from=m.integrated(0);
  if(!Double.isFinite(from))throw new IOException("Нет измеримой громкости после обработки.");
  double db=bound(target-from,-30,30);
  for(int i=0;i<4;i++){double m2=m.integrated(db);if(!Double.isFinite(m2))break;db=bound(db+target-m2,-30,30);}
  return db;
 }
 private static double bound(double x,double low,double high){return Math.max(low,Math.min(high,x));}
}
