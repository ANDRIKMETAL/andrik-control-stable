package com.andrikmetal.eyelocal;

import java.io.*;
import java.util.concurrent.CancellationException;

public final class TrackLoudnessTest {
 private static void verify(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 private static TrackLoudness.Meter fixture(File raw,int rate,int channels,double volume,boolean transients)throws IOException{
  TrackLoudness.Meter meter=new TrackLoudness.Meter(rate,channels);
  try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(raw)))){
   for(int f=0;f<rate*4;f++){
    double t=f/(double)rate;
    float x=(float)(volume*Math.sin(2*Math.PI*997*t));
    if(transients&&f%(rate/2)<20)x=(float)(.92*Math.sin(2*Math.PI*10300*t));
    meter.add(x,-x);out.writeFloat(x);if(channels==2)out.writeFloat(-x);
   }
  }
  meter.finish();return meter;
 }
 public static void main(String[] args)throws Exception{
  File target=new File(args[0]);verify(target.isDirectory(),"fixture directory");
  File raw=new File(target,"fixture.pcm");
  var defaultGoal=TrackLoudness.Goal.DEFAULT;
  verify(defaultGoal.lufs==-14&&TrackLoudness.Goal.stored(-99)==defaultGoal,"default and invalid preference");
  verify(TrackLoudness.Goal.values().length==3,"goal count");
  for(var goal:TrackLoudness.Goal.values()){
   verify(TrackLoudness.Goal.stored(goal.lufs)==goal,"preference "+goal);
   verify(goal.directory().equals(goal.lufs+" LUFS"),"destination "+goal);
  }
  for(int rate:new int[]{44100,48000,96000}){
   for(int ch=1;ch<=2;ch++){
    for(double gain:new double[]{.10,.70}){
     TrackLoudness.Meter in=fixture(raw,rate,ch,gain,false);
     double expected=20*Math.log10(gain)+(ch==1?-3.01:0);
     verify(Math.abs(in.integrated(0)-expected)<.09,"997Hz reference");
     for(var goal:TrackLoudness.Goal.values()){
      File wav=new File(target,"tone-"+rate+"-"+ch+"-"+gain+"_"+(-goal.lufs)+"LUFS.wav");
      TrackLoudness.Result r=TrackLoudness.render(raw,wav,in,goal,()->false);
      verify(r.reached(goal)&&r.peak()<=-1&&!r.limited(),"linear gain failed "+r+" for "+goal);
      for(var different:TrackLoudness.Goal.values())if(different!=goal)verify(!r.reached(different),"wrong target reported as achieved");
      verify(wav.length()==44+in.frames*ch*3,"WAV frame count");
     }
    }
   }
  }
  var inputWithPeaks=fixture(raw,44100,2,.10,true);
  for(var goal:TrackLoudness.Goal.values()){
   File limit=new File(target,"transients_"+(-goal.lufs)+"LUFS.wav");
   TrackLoudness.Result limited=TrackLoudness.render(raw,limit,inputWithPeaks,goal,()->false);
   verify(limited.limited()&&limited.reached(goal)&&limited.peak()<=-1,"transients "+limited+" for "+goal);
  }
  File limit=new File(target,"invalid.incomplete");
  TrackLoudness.Meter silent=fixture(raw,48000,2,0,false);
  verify(!Double.isFinite(silent.integrated(0)),"silence gated");
  try {TrackLoudness.render(raw,limit,silent,defaultGoal,()->false);throw new AssertionError("silence exported");} catch(IOException expected){}
  TrackLoudness.Meter canceled=fixture(raw,44100,1,.10,false);
  try {TrackLoudness.render(raw,limit,canceled,defaultGoal,()->true);throw new AssertionError("cancel ignored");} catch(CancellationException expected){}
  System.out.println("Track loudness fixtures passed (all targets, limiter, silence, cancel).");
 }
}
