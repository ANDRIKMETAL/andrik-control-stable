package com.andrikmetal.eyelocal;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.util.function.BooleanSupplier;

/** Sample the decoded mix once per region. Model hints never choose the limiter or output level. */
final class MasterContent {
 private static final int MAX_WINDOWS=24;
 private static final int RATE=AudioMarkerResampler.RATE, WINDOW=AudioMarkerResampler.WINDOW;
 record Scores(float music,float rock,float electronic,float vocals,float acoustic){}
 @FunctionalInterface interface Classifier { Scores classify(float[] samples)throws IOException; }
 record Hints(int windows,double rock,double electronic,double vocals,double acoustic){
  static final Hints NONE=new Hints(0,0,0,0,0);
  boolean used(){return rock+electronic+vocals+acoustic>0;}
 }

 private MasterContent(){}
 static Hints analyze(File pcm,MasterAnalysis.Result input,Classifier model,BooleanSupplier canceled)throws IOException{
  int rate=input.rate(),channels=input.channels();
  int block=(int)Math.ceil(WINDOW*(double)rate/RATE);
  int count=(int)Math.min(MAX_WINDOWS,input.frames()/block);
  if(count<3)return Hints.NONE;
  byte[] raw=new byte[block*channels*Float.BYTES];
  ByteBuffer data=ByteBuffer.wrap(raw); // MasterSignal caches interleaved big-endian floats.
  float[] mono=new float[block],window=new float[WINDOW];
  Evidence rock=new Evidence(),electronic=new Evidence(),vocals=new Evidence(),acoustic=new Evidence();
  int scored=0;
  try(RandomAccessFile source=new RandomAccessFile(pcm,"r")){
   var filter=new AudioMarkerResampler.LowPass(rate);
   for(int i=0;i<count;i++){
    TrackLoudness.check(canceled);
    long frame=((2L*i+1)*input.frames()/count-block)/2;
    source.seek(frame*channels*Float.BYTES);
    source.readFully(raw);data.rewind();filter.reset();
    double energy=0;
    for(int j=0;j<block;j++){
     float l=data.getFloat(),r=channels==2?data.getFloat():l;
     float sample=filter.filter(input.phaseCorrelation()<-.3?l:(l+r)*.5f);
     energy+=sample*sample;mono[j]=sample;
    }
    if(energy<block*1e-6)continue;
    for(int j=0;j<WINDOW;j++){
     double pos=j*(double)rate/RATE;
     int a=(int)pos,b=Math.min(a+1,block-1);
     window[j]=(float)(mono[a]+(mono[b]-mono[a])*(pos-a));
    }
    Scores s=model.classify(window);
    scored++;
    if(!(s.music()>=.45f))continue;
    rock.add(s.rock());electronic.add(s.electronic());vocals.add(s.vocals());acoustic.add(s.acoustic());
   }
  }
  TrackLoudness.check(canceled);
  return new Hints(scored,rock.weight(scored),electronic.weight(scored),vocals.weight(scored),acoustic.weight(scored));
 }
 // Suppress isolated guesses. These weights are bounded tone nudges, not probabilities.
 private static final class Evidence {
  int hits;
  double sum;
  void add(float value){
   if(Float.isFinite(value)&&value>=.10f){sum+=Math.min(.4,value);hits++;}
  }
  double weight(int windows){
   if(windows<3||hits<Math.max(2,(windows+9)/10))return 0;
   return Math.min(1,sum/(windows*.12));
  }
 }
}
