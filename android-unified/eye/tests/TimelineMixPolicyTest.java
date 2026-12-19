package com.andrikmetal.eyelocal;

public final class TimelineMixPolicyTest{
 public static void main(String[] args){
  var legacy=TimelineMixPolicy.plan(true,false,100,100,73);
  check(!legacy.keepClips()&&legacy.clip(100)==0&&legacy.musicGain()==73);
  var noMusic=TimelineMixPolicy.plan(false,true,100,67,100);
  check(noMusic.keepClips()&&noMusic.clip(100)==67&&noMusic.musicGain()==0);
  var equal=TimelineMixPolicy.plan(true,true,100,100,100);
  check(equal.clip(100)==48&&equal.musicGain()==48);
  var clean=TimelineMixPolicy.plan(true,true,80,40,45);
  check(clean.musicGain()==45&&clean.clip(80)==32);
  check(TimelineMixPolicy.plan(true,true,0,100,100).musicGain()==100);
  for(int peak=0;peak<=100;peak++)for(int clip=0;clip<=100;clip++)for(int music=0;music<=100;music++){
   var plan=TimelineMixPolicy.plan(true,true,peak,clip,music);
   check(plan.clip(peak)+plan.musicGain()<=100);
   if(plan.clip(peak)>0&&plan.musicGain()>0)check(plan.clip(peak)+plan.musicGain()<=98);
   check(plan.clip(0)==0&&plan.clip(peak)<=clip&&plan.musicGain()<=music);
  }
  System.out.println("TIMELINE MIX POLICY PASS");
 }
 private static void check(boolean ok){if(!ok)throw new AssertionError();}
}
