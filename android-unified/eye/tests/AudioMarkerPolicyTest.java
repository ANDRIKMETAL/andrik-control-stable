package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

public final class AudioMarkerPolicyTest {
 public static void main(String[] args)throws Exception{
  long start=19_275_000L;
  var simultaneous=new AudioMarkerPolicy.Detector(start,start+12_000);
  for(int i=0;i<16;i++)simultaneous.accept(start+i*500,.8f,.55f,.52f,.04f);
  var marks=simultaneous.finish();check(marks.size()==3);
  for(var m:marks)check(m.sourceMs()==start+250&&m.confidence()>=50&&m.confidence()<=100);
  check(marks.get(0).type()==AudioMarkerPolicy.Type.DRUMS);
  check(marks.get(1).type()==AudioMarkerPolicy.Type.GUITAR);
  check(marks.get(2).type()==AudioMarkerPolicy.Type.VOCALS);
  var gaps=new AudioMarkerPolicy.Detector(1000,10_000);
  gaps.accept(1000,.0f,.65f,.4f,.9f);
  gaps.accept(1500,.0f,.65f,.4f,.9f);
  gaps.accept(2000,0,0,Float.NaN,0);
  gaps.accept(2500,0,0,0,0);
  gaps.accept(3000,0,.7f,0,0);
  gaps.accept(3500,0,.7f,0,0);
  check(gaps.finish().size()==2&&gaps.finish().get(1).sourceMs()==3250);
  var transientEvidence=new AudioMarkerPolicy.Detector(500,5000);
  transientEvidence.accept(500,.1f,0,0,0,1);
  transientEvidence.accept(1000,.1f,0,0,0,1);
  check(transientEvidence.finish().isEmpty()); // A snappy sound alone is not instrument recognition.
  transientEvidence.accept(1500,.30f,0,0,0,1);
  transientEvidence.accept(2000,.30f,0,0,0,1);
  check(transientEvidence.finish().size()==1&&transientEvidence.finish().get(0).confidence()==30);
  var isolated=new AudioMarkerPolicy.Detector(0,6000);
  isolated.accept(0,0,1,0,0);isolated.accept(1800,0,1,0,0);
  check(isolated.finish().isEmpty()); // Missing confirmation windows cannot be bridged.
  var many=new AudioMarkerPolicy.Detector(0,600_000);
  for(int i=0;i<400;i++){
   float z=i%4<2?.92f:0;
   many.accept(i*500,z,z,z,0,0,z);
  }
  check(many.finish().size()==AudioMarkerPolicy.MAX_MARKS);
  for(var type:AudioMarkerPolicy.Type.values())
   check(many.finish().stream().filter(m->m.type()==type).count()==AudioMarkerPolicy.MAX_PER_TYPE);
  growl();
  resample();
  System.out.println("AudioMarkerPolicyTest passed");
 }
 private static void growl(){
  var rough=new AudioMarkerGrowl.Texture(.91f,.38f,.57f,.30f,.24f,.46f);
  var weakHuman=new AudioMarkerGrowl.Labels(.15f,.01f,.03f);
  var ambiguous=new AudioMarkerGrowl.Labels(.004f,.59f,.59f);
  check(AudioMarkerGrowl.evidence(rough,weakHuman,.01f,.02f)>=.35f);
  check(AudioMarkerGrowl.evidence(rough,ambiguous,.01f,.02f)>=.35f);
  var canine=new AudioMarkerGrowl.Texture(.94f,.96f,.03f,.59f,.45f,.40f);
  check(AudioMarkerGrowl.evidence(canine,new AudioMarkerGrowl.Labels(.002f,.67f,.67f),0,0)==0);
  check(AudioMarkerGrowl.evidence(rough,weakHuman,.01f,.81f)==0);
  check(AudioMarkerGrowl.evidence(rough,weakHuman,.83f,.01f)==0);
  check(AudioMarkerGrowl.evidence(rough,new AudioMarkerGrowl.Labels(0,0,0),0,0)==0);
  var d=new AudioMarkerPolicy.Detector(7500,12000);
  d.accept(7500,.70f,.72f,.0f,.0f,0,.60f);
  d.accept(8000,.69f,.70f,.0f,.0f,0,.45f);
  check(d.finish().size()==3);
  check(d.finish().get(2).type()==AudioMarkerPolicy.Type.GROWL&&d.finish().get(2).sourceMs()==7750);
  float[] clean=new float[AudioMarkerResampler.WINDOW];
  for(int i=0;i<clean.length;i++)clean[i]=(float)(.28*Math.sin(i*2*Math.PI*180/16000));
  var worker=new AudioMarkerGrowl();
  check(worker.assess(clean).periodicity()>.8f);
  check(worker.score(clean,new AudioMarkerGrowl.Labels(.51f,.33f,.2f),0,0)==0);
 }
 private static void resample()throws Exception{
  long fromMs=52_330,fromNs=fromMs*1_000_000L;
  ArrayList<Long> clocks=new ArrayList<>();
  var pcm=new AudioMarkerResampler(fromMs,fromMs+2050,(at,window)->{
   clocks.add(at);check(window.length==15_600);
   check(Math.abs(window[0])<.001f&&Math.abs(window[40]-1)<.001f);
   return true;
  });
  // 100 Hz sine from real 48 kHz samples. 2.05 s leaves no meaningful extra 0.975s window.
  for(int i=0;i<=98_400;i++)
   pcm.add((float)Math.sin(2*Math.PI*100*i/48_000d),fromNs+i*1_000_000_000L/48_000);
  pcm.finish();
  check(clocks.equals(List.of(fromMs,fromMs+500,fromMs+1000)));
  check(pcm.windows()==3&&pcm.analyzedToMs()==fromMs+1975);
  var padded=new AudioMarkerResampler(0,800,(at,window)->{
   check(at==0&&window[12799]==.25f&&window[12800]==0f);return true;
  });
  for(int i=0;i<12800;i++)padded.add(.25f,i*62_500L);
  padded.finish();check(padded.windows()==1&&padded.analyzedToMs()==800);
  var onlyOne=new AudioMarkerResampler(0,1200,(at,window)->false);
  for(int i=0;i<19_200;i++)onlyOne.add(.25f,i*62_500L);
  check(onlyOne.windows()==1&&onlyOne.stopped());
  List<Long> disjoint=new ArrayList<>();
  var afterGap=new AudioMarkerResampler(0,2600,(at,window)->{
   disjoint.add(at);check(window[0]==.4f);return true;
  });
  for(int i=0;i<8000;i++)afterGap.add(.1f,i*62_500L);
  for(int i=16_000;i<41_600;i++)afterGap.add(.4f,i*62_500L);
  afterGap.finish();
  check(disjoint.equals(List.of(1000L,1500L)));
  var low=new AudioMarkerResampler.LowPass(48_000);
  var high=new AudioMarkerResampler.LowPass(48_000);
  double lowEnergy=0,highEnergy=0;
  for(int i=0;i<4800;i++){
   float a=low.filter((float)Math.sin(2*Math.PI*700*i/48000d));
   float b=high.filter((float)Math.sin(2*Math.PI*14000*i/48000d));
   if(i>100){lowEnergy+=a*a;highEnergy+=b*b;}
  }
  check(highEnergy<.10*lowEnergy);
 }
 private static void check(boolean yes){if(!yes)throw new AssertionError();}
}
