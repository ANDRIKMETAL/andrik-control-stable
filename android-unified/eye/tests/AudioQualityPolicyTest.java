package com.andrikmetal.eyelocal;
import java.util.List;
public final class AudioQualityPolicyTest {
 public static void main(String[] args){
  var silence=new AudioQualityPolicy();
  feed(silence,0,1200,0);feed(silence,1200,2500,.01);
  expect(silence.finish(),AudioQualityPolicy.Kind.SILENCE,0,1200);
  if(silence.finish()!=silence.finish())throw new AssertionError("not idempotent");
  var stereo=new AudioQualityPolicy();
  for(int t=0;t<1400;t++)stereo.accept(t*1000L,1000,0.01,.1,2,0);
  if(!stereo.finish().isEmpty())throw new AssertionError("loud channel marked silent");
  var gap=new AudioQualityPolicy();
  feed(gap,0,500,0);feed(gap,750,1300,0);
  if(!gap.finish().isEmpty())throw new AssertionError("gap merged");
  var clipping=new AudioQualityPolicy();
  feed(clipping,0,600,.5);
  for(int t=600;t<900;t++){
   int hot=t%20==0?1:0;
   // For a real one-ms sample group at least one hot sample; supply individual 10-kHz frames.
   for(int k=0;k<10;k++){
    double val=hot>0?1:.5;
    clipping.accept(t*1000L+k*100,100,val*val,val,1,hot);
   }
  }
  feed(clipping,900,1000,.5);
  expect(clipping.finish(),AudioQualityPolicy.Kind.CLIPPING,600,900);
  var transientClip=new AudioQualityPolicy();
  feed(transientClip,0,100,1);feed(transientClip,100,400,.5);
  if(!transientClip.finish().isEmpty())throw new AssertionError("transient clipping");
  System.out.println("AudioQualityPolicyTest: passed");
 }
 static void feed(AudioQualityPolicy policy,int start,int end,double value){
  for(int t=start;t<end;t++)policy.accept(t*1000L,1000,value*value,value,1,value>=.999?1:0);
 }
 static void expect(List<AudioQualityPolicy.Finding> result,AudioQualityPolicy.Kind kind,int from,int to){
  if(!result.equals(List.of(new AudioQualityPolicy.Finding(kind,from,to))))throw new AssertionError(result.toString());
 }
}
