package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

public final class AccentPolicyTest{
 public static void main(String[] args){
  check(build(0,List.of(),4_000).isEmpty(),"silence");
  check(build(.28,List.of(),4_000).isEmpty(),"steady note is not a beat grid");
  check(build(.035,List.of(320L,900L,1740L,2220L),3000).equals(List.of(320L,900L,1740L,2220L)),"transients on bed");
  check(build(.01,List.of(400L,500L,1000L),2000).equals(List.of(400L,1000L)),"reject nearby duplicate");
  ArrayList<Long> many=new ArrayList<>();
  for(long x=400;x<30000;x+=280)many.add(x);
  check(build(0,many,30000).size()==AccentPolicy.CAP,"bounded result");
  check(AccentPolicy.locate(List.of(2200L,1100L,1500L),2200).equals(new AccentPolicy.Position(1,0)),"clip boundary");
  check(AccentPolicy.locate(List.of(2200L,1100L,1500L),3301).equals(new AccentPolicy.Position(2,1)),"after trims and joins");
  check(AccentPolicy.locate(List.of(1000L),1000)==null&&AccentPolicy.locate(List.of(1000L),-1)==null,"out of range");
  check(AccentPolicy.decode(AccentPolicy.encode(List.of(490L,20L,20L,900L))).equals(List.of(20L,490L,900L)),"draft round trip");
  check(AccentPolicy.decode("30,,,,5").isEmpty()&&AccentPolicy.decode("X".repeat(513)).isEmpty(),"invalid draft");
  System.out.println("ACCENT POLICY PASS");
 }
 static List<Long> build(double background,List<Long> hits,long duration){
  AccentPolicy policy=new AccentPolicy();
  for(long ms=0;ms<duration;ms+=2){
   double rms=hits.contains(ms-ms%20)?.7:background;
   policy.accept(ms*1000,rms*rms*2,2);
  }
  return policy.finish(duration);
 }
 static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
}
