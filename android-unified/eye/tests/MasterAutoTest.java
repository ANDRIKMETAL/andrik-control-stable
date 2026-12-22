package com.andrikmetal.eyelocal;

import java.io.*;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.concurrent.CancellationException;

/** Regression: a level-only copy must fail, even if its LUFS target was reached. */
final class MasterAutoTest {
 private static final int RATE=48000;
 private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 private static float[] mix(double bass,double highs){
  double[] hz={53,92,190,310,709,1423,2399,6023,9100,13577};
  double[] amp={.85*bass,bass,.76,.53,.74,.64,.5*highs,.32*highs,.24*highs,.12*highs};
  float[] x=new float[4*RATE*2];
  for(int n=0;n<x.length/2;n++){
   double attack=.6+.4*Math.exp(-32*(n%(RATE/4))/(double)RATE);
   for(int k=0;k<hz.length;k++){
    double w=2*Math.PI*hz[k]*n/RATE,level=.115*amp[k]*attack;
    x[2*n]+=level*Math.sin(w);x[2*n+1]+=level*Math.sin(w+.1*k);
   }
  }
  return x;
 }
 private static MasterAnalysis.Result analyze(float[] x,int channels){
  var analysis=new MasterAnalysis(RATE,channels);
  for(int i=0;i<x.length;i+=channels)analysis.add(x[i],channels==2?x[i+1]:0);
  return analysis.finish();
 }
 private static float[] render(float[] x,MasterDsp.Settings s){
  var y=x.clone();new MasterDsp(RATE,2,s).process(y,y.length/2);
  return y;
 }
 // Relative residual after removing the best scalar gain. Pure normalization gives zero.
 private static double difference(float[] a,float[] b){
  double aa=0,bb=0,ab=0;
  for(int i=0;i<a.length;i++){aa+=(double)a[i]*a[i];bb+=(double)b[i]*b[i];ab+=(double)a[i]*b[i];}
  return Math.sqrt(Math.max(0,1-ab*ab/aa/bb));
 }
 static void model(float[] x,MasterAnalysis.Result input)throws Exception{
  var pcm=Files.createTempFile("master-content-", ".pcm").toFile();
  try{
   try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(pcm)))){
    for(float sample:x)out.writeFloat(sample);
   }
   int[] calls={0};
   var hints=MasterContent.analyze(pcm,input,window->{
    check(window.length==15600,"model input duration");
    check(Math.abs(window[4000])>1e-6&&Math.abs(window[4000])<1,"non-silent window");
    return new MasterContent.Scores(.95f,.30f,calls[0]++==0?.99f:0,0,0);
   },()->false);
   check(hints.windows()==4&&hints.rock()>0&&hints.electronic()==0,"discard isolated tags");
   var quiet=MasterContent.analyze(pcm,input,w->new MasterContent.Scores(.15f,.7f,1,1,1),()->false);
   check(!quiet.used(),"unreliable musical context");
   var p=MasterPresets.preset(0);
   var ai=MasterPresets.auto(p,input,1,null,hints);
   var dsp=MasterPresets.auto(p,input,1,null);
   check(ai.dsp().dynamicDepthDb()>dsp.dsp().dynamicDepthDb(),"model evidence must reach the DSP");
   check(Math.abs(ai.dsp().presenceDb()-dsp.dsp().presenceDb())<=.401,"bounded model impact");
   check(ai.target()==p.target()&&ai.ceiling()==p.ceiling(),"model cannot change level policy");
   try{
    MasterContent.analyze(pcm,input,w->{throw new AssertionError("classification after cancel");},()->true);
    throw new AssertionError("ignored cancellation");
   }catch(CancellationException expected){}
  }finally{Files.deleteIfExists(pcm.toPath());}
 }
 public static void main(String[] args)throws Exception{
  var x=mix(1,1);var input=analyze(x,2);var profile=MasterPresets.preset(0);
  var neutral=MasterPresets.preset(12);
  check(Arrays.equals(x,render(x,neutral.dsp())),"manual Custom remains transparent");
  var set=new HashSet<MasterDsp.Settings>();
  for(int i=0;i<MasterPresets.NAMES.length;i++){
   var raw=MasterPresets.preset(i);var auto=MasterPresets.auto(raw,input,1,null);
   check(set.add(auto.dsp()),"duplicate auto DSP for "+MasterPresets.NAMES[i]);
   check(raw.withDsp(auto.dsp()).equals(auto),"output options must not be overridden");
   check(auto.equals(MasterPresets.decode(MasterPresets.encode(auto),null)),"new saved profile "+i);
  }
  var old=MasterPresets.decode("1|WAV24|0|320|true|true|false|-12|-1|320|1|-0.8|-0.4|0.15|-16|1.22|3500|-21|0|7200|-22|0.55|1.02|0|0|0.08",null);
  check(old!=null&&old.dsp().presenceDb()==0&&old.dsp().eqDb()==-.8,"145 profile loaded unchanged");
  check(MasterPresets.decode("2|WAV24",profile)==profile,"truncated save");
  double previous=0;
  for(int n=0;n<3;n++){
   var auto=MasterPresets.auto(profile,input,n,null);
   var y=render(x,auto.dsp());double d=difference(x,y);
   check(d>previous+.02,"gain-matched strength "+n+" residual "+d);
   previous=d;
   var b=input.bandDb();var a=analyze(y,2).bandDb();
   double clarity=(a[6]-a[3])-(b[6]-b[3]);
   if(n==2)check(clarity>2,"audible energy contrast at equal level");
   System.out.printf(Locale.ROOT,"Signature %d: gain-independent RMS residual %.3f, 2–4k vs 250–500 Hz %+.2f dB%n",n,d,clarity);
  }
  var heavy=MasterPresets.auto(MasterPresets.preset(2),input,1,null);
  var signature=MasterPresets.auto(profile,input,1,null);
  check(difference(render(x,heavy.dsp()),render(x,signature.dsp()))>.025,"same LUFS, distinct styles");
  var dark=analyze(mix(1.7,.45),2);var bright=analyze(mix(.5,2.1),2);
  var a=MasterPresets.auto(profile,dark,1,null).dsp();
  var b=MasterPresets.auto(profile,bright,1,null).dsp();
  check(a.bassDb()<b.bassDb()&&a.trebleDb()>b.trebleDb(),"adaptation in both directions");
  check(b.presenceDb()<=0&&b.trebleDb()<=0,"do not brighten harsh input");
  var r1=MasterPresets.auto(profile,input,1,dark).dsp();var r2=MasterPresets.auto(profile,input,1,bright).dsp();
  check(r1.bassDb()>r2.bassDb()&&r1.trebleDb()<r2.trebleDb(),"reference affects tonal direction");
  check(MasterPresets.auto(profile,analyze(x,1),2,null).dsp().width()==1,"mono stays mono");
  float[] flipped=x.clone();for(int i=0;i<x.length;i+=2)flipped[i+1]=-x[i];
  check(MasterPresets.auto(profile,analyze(flipped,2),2,null).dsp().width()<1,"phase guard");
  var silence=analyze(new float[2*RATE],2);
  check(profile.equals(MasterPresets.auto(profile,silence,2,null)),"silence cannot create a bogus profile");
  var clipped=x.clone();clipped[1000]=1;
  var safe=MasterPresets.auto(profile,analyze(clipped,2),2,null).dsp();
  check(safe.compRatio()==1&&safe.saturation()==0,"do not compress a clipped source further");
  model(x,input);
  System.out.println("PASS: 13 profiles, intensity, reference, mono, phase, clipping, cancellation and classifier policy.");
 }
}
