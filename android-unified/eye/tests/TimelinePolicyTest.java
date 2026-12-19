package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

public final class TimelinePolicyTest {
 public static void main(String[] args) {
  TimelinePolicy.Input a=new TimelinePolicy.Input(10000,500,4500,1920,1080,1,1,true);
  TimelinePolicy.Input b=new TimelinePolicy.Input(6000,1000,3000,1080,1920,0,2,false);
  var nativePlan=TimelinePolicy.plan(List.of(a,b),0,720,false,0);
  check(nativePlan.durationMs()==6000&&nativePlan.height()==1280&&nativePlan.width()==720,"shared canvas and duration");
  check(nativePlan.expectedAudio()&&nativePlan.fillAudioGaps(),"silence for a clip without sound");
  var reversed=TimelinePolicy.plan(List.of(b,a),2,1080,false,0);
  check(reversed.width()==1920&&reversed.height()==1080&&reversed.fillAudioGaps(),"landscape, silent first clip");
  check(!TimelinePolicy.plan(List.of(b),1,720,false,0).expectedAudio(),"all-muted stays silent");
  var shortMusic=TimelinePolicy.plan(List.of(a,b),2,1080,true,5_000_000);
  check(shortMusic.loopMusic()&&shortMusic.musicEndMs()==0&&shortMusic.expectedAudio()&&!shortMusic.fillAudioGaps(),"short soundtrack loops");
  var longMusic=TimelinePolicy.plan(List.of(a,b),2,1080,true,10_000_000);
  check(!longMusic.loopMusic()&&longMusic.musicEndMs()==6000&&longMusic.expectedAudio(),"long soundtrack is trimmed");
  check(TimelinePolicy.plan(List.of(a,b),2,1080,true,6_000_000).musicEndMs()==6000,"exact music");
  check(TimelinePolicy.fadeUs(900_000,400_000)==100_000,"short fade scales with shortest cut");
  check(TimelinePolicy.fadeUs(5_000_000,4_000_000)==180_000,"fade cap");
  check(TimelinePolicy.audioReadback(true,true,1,"audio/mp4a-latm",true,6_030_000,6000),"actual AAC readback");
  check(!TimelinePolicy.audioReadback(true,true,1,"audio/mp4a-latm",true,5_449_000,6000),"invalid music length");
  check(!TimelinePolicy.audioReadback(true,false,2,"audio/mp4a-latm",true,6_000_000,6000),"reject duplicate audio");
  check(!TimelinePolicy.audioReadback(true,false,1,"audio/mp4a-latm",false,6_000_000,6000),"reject empty audio");
  check(TimelinePolicy.audioReadback(false,false,0,"",false,0,6000),"verified silent export");
  reject(()->TimelinePolicy.plan(List.of(),2,1080,false,0));
  reject(()->TimelinePolicy.plan(List.of(a,b),2,1080,true,349_000));
  reject(()->TimelinePolicy.plan(List.of(a,b),2,600,false,0));
  reject(()->TimelinePolicy.plan(List.of(new TimelinePolicy.Input(6000,2000,2349,640,480,0,0,true)),0,720,false,0));
  reject(()->TimelinePolicy.plan(List.of(new TimelinePolicy.Input(6000,3000,7000,640,480,0,0,true)),0,720,false,0));
  reject(()->TimelinePolicy.plan(List.of(new TimelinePolicy.Input(6000,1000,3000,4100,480,0,0,true)),0,720,false,0));
  ArrayList<TimelinePolicy.Input> tooMany=new ArrayList<>();
  for(int i=0;i<13;i++)tooMany.add(a);
  reject(()->TimelinePolicy.plan(tooMany,0,720,false,0));
  var longClip=new TimelinePolicy.Input(310_000,0,310_000,1280,720,0,0,true);
  reject(()->TimelinePolicy.plan(List.of(longClip,longClip),0,720,false,0));
  System.out.println("TimelinePolicyTest: 22 checks passed");
 }
 static void reject(Runnable op){try{op.run();}catch(IllegalArgumentException correct){return;}throw new AssertionError("Invalid input accepted");}
 static void check(boolean value,String what){if(!value)throw new AssertionError(what);}
}
