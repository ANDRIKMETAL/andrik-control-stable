package com.andrikmetal.eyelocal;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.util.Locale;

final class MasterAnalysisTest {
 private static void close(double got,double want,double eps,String what){
  if(!(Math.abs(got-want)<=eps))throw new AssertionError(what+" got "+got+", wanted "+want+" ±"+eps);
 }
 private static void yes(boolean condition,String what){if(!condition)throw new AssertionError(what);}
 private static float tone(int f,int rate,double hz,double amplitude){return (float)(amplitude*Math.sin(2*Math.PI*f*hz/rate));}
 public static void main(String[] args)throws Exception{
  if(args.length!=0){
   int rate=Integer.parseInt(args[0]),channels=Integer.parseInt(args[1]);
   MasterAnalysis a=new MasterAnalysis(rate,channels);
   DataInputStream in=new DataInputStream(new BufferedInputStream(System.in,65536));
   for(;;){
    int bits;
    try{bits=in.readInt();}catch(EOFException end){break;}
    float l=Float.intBitsToFloat(Integer.reverseBytes(bits));
    float r=channels==2?Float.intBitsToFloat(Integer.reverseBytes(in.readInt())):0;
    a.add(l,r);
   }
   MasterAnalysis.Result x=a.finish();
   System.out.printf(Locale.US,"%.6f %.6f %.6f %.6f%n",x.lufsI(),x.lufsSMax(),x.lra(),x.truePeakDbtp());
   return;
  }
  int rate=48000;
  for(int hz:new int[]{50,90,160,320,750,1500,3000,6000,10000,16000}){
   MasterAnalysis m=new MasterAnalysis(rate,2);
   for(int f=0;f<rate/2;f++){float x=tone(f,rate,hz,.25);m.add(x,-x);}
   double[] bands=m.finish().bandDb();
   int index=0,expected=java.util.Arrays.binarySearch(new int[]{50,90,160,320,750,1500,3000,6000,10000,16000},hz);
   for(int i=1;i<bands.length;i++)if(bands[i]>bands[index])index=i;
   yes(index==expected,"frequency "+hz+" in "+index);
   yes(bands[index]>-1,"anti-phase spectrum cancelled");
  }
  MasterAnalysis byTime=new MasterAnalysis(rate,2);
  for(int f=0;f<3*rate;f++){
   float x=f<rate?tone(f,rate,90,.25):f<2*rate?tone(f,rate,6000,.25):0;
   byTime.add(x,-x);
  }
  var live=byTime.finish().spectrumTimeline();
  yes(live.size()>10,"spectrum stores timestamped PCM measurements");
  close(live.dbAt(500,1),20*Math.log10(.25/Math.sqrt(2)),1,"bass power before the cut");
  close(live.dbAt(1500,7),20*Math.log10(.25/Math.sqrt(2)),1,"treble after the cut");
  yes(live.dbAt(500,7)<-65&&live.dbAt(1500,1)<-65&&live.dbAt(2500,7)==-90,
   "time-aligned bands and silence, no fabricated motion");
  MasterAnalysis sine=new MasterAnalysis(rate,2);
  for(int f=0;f<rate*4;f++){
   float x=tone(f,rate,1000,.25);sine.add(x,x);
  }
  MasterAnalysis.Result s=sine.finish();
  close(s.durationSeconds(),4,0,"duration");
  close(s.rmsDbfs(),20*Math.log10(.25/Math.sqrt(2)),.01,"RMS");
  close(s.crestDb(),20*Math.log10(Math.sqrt(2)),.01,"crest");
  close(s.phaseCorrelation(),1,.001,"in-phase");
  close(s.stereoWidth(),0,.001,"width");
  close(s.truePeakDbtp(),20*Math.log10(.25),.025,"true peak");
  close(s.lufsI(),s.lufsSMax(),.01,"constant source");
  close(s.lra(),0,.02,"constant LRA");
  close(s.clipLevels().integrated(0,4000),s.lufsI(),.001,"whole clip level matches integrated meter");
  yes(!Double.isFinite(s.clipLevels().integrated(0,399)),"less than one full loudness block");
  yes(!Double.isFinite(s.clipLevels().integrated(4000,8000)),"never reuse stale blocks past the end");
  MasterAnalysis jumps=new MasterAnalysis(rate,1);
  for(int f=0;f<rate*16;f++)jumps.add(tone(f,rate,997,f<8*rate?.05:.50),0);
  var cue=jumps.finish().clipLevels();
  close(cue.integrated(8000,16000)-cue.integrated(0,8000),20,.01,"independent A/B excerpt gating");
  int phrase=cue.firstPassage(8000,16000,jumps.finish().lufsI());
  yes(phrase>=7700&&phrase<=8000,"prefer music over a quiet intro");
  yes(cue.firstPassage(8000,4600,-12)==0,"whole short clip");
  yes(cue.firstPassage(8000,16000,-36)==0,"an already audible opening stays at zero");
  yes(sine.finish()==s,"finish idempotence");
  yes(s.waveform().length==40,"waveform hop");
  double[] copy=s.waveform();copy[0]=0;
  yes(s.waveform()[0]>.24,"immutable projections");
  MasterAnalysis outOfPhase=new MasterAnalysis(rate,2);
  for(int f=0;f<rate;f++){float x=tone(f,rate,1000,.25);outOfPhase.add(x,-x);}
  close(outOfPhase.finish().phaseCorrelation(),-1,.001,"anti-phase");
  close(outOfPhase.finish().stereoWidth(),1,.001,"anti-phase width");

  MasterAnalysis t=new MasterAnalysis(rate,1);
  for(int f=0;f<rate;f++)t.add((float)(.85*Math.sin(Math.PI*f/2+Math.PI/4)),0);
  close(t.finish().truePeakDbtp(),20*Math.log10(.85),.50,"intersample peak");
  yes(t.finish().crestDb()<.01,"sample crest not true peak");
  yes(Double.isNaN(t.finish().phaseCorrelation()),"mono correlation unavailable");

  MasterAnalysis silence=new MasterAnalysis(8000,1);
  for(int f=0;f<8000*110;f++)silence.add(0,0);
  MasterAnalysis.Result q=silence.finish();
  yes(q.lufsI()==Double.NEGATIVE_INFINITY&&Double.isNaN(q.lra()),"silence gate");
  yes(q.waveform().length<=512,"bounded envelope");
  yes(q.clippedSamples()==0,"silence no clipping");
  yes(!Double.isFinite(q.clipLevels().integrated(2500,10500)),"no invented level for silent excerpts");
  yes(q.clipLevels().firstPassage(8000,110000,q.lufsI())==0,"no suggested seek in silence");
  MasterAnalysis clips=new MasterAnalysis(rate,2);
  clips.add(1,-1);clips.add(.999f,.998f);
  yes(clips.finish().clippedSamples()==2,"full scale samples");
  yes(Double.isNaN(clips.finish().lra()),"too short LRA");
  System.out.println("MasterAnalysis streaming fixture checks passed");
 }
}
