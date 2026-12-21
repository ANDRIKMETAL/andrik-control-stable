package com.andrikmetal.eyelocal;
final class ReverseClipPolicyTest {
 public static void main(String[] args){
  long from=64_000,to=65_751;
  interval(from,to,53);
  interval(0,30_001,901);
  interval(64_000,100_000,1080);
  interval(0,120_000,3600);
  interval(0,600_000,18000);
  interval(900_000,2_100_000,36000); // Planner itself has no project/duration cap.
  if(!ReverseClipPolicy.size(1920,1080).equals(new ReverseClipPolicy.Size(1280,720)))throw new AssertionError("landscape");
  if(!ReverseClipPolicy.size(1080,1920).equals(new ReverseClipPolicy.Size(720,1280)))throw new AssertionError("portrait");
  if(!ReverseClipPolicy.size(1080,1080).equals(new ReverseClipPolicy.Size(720,720)))throw new AssertionError("square");
  var keys=ReverseClipPolicy.shiftKeys(java.util.List.of(new ReframePolicy.Key(63_000,110,-50,0),
   new ReframePolicy.Key(64_500,125,0,50),new ReframePolicy.Key(66_000,170,50,0)),from,to);
  if(keys.size()!=3||keys.get(0).ms()!=0||keys.get(1).ms()!=500||keys.get(2).ms()!=to-from)throw new AssertionError("key offsets "+keys);
  var zoomedOut=java.util.List.of(new ReframePolicy.Key(1000,70,25,-20),new ReframePolicy.Key(2000,70,25,-20));
  var preserved=ReverseClipPolicy.shiftKeys(zoomedOut,1200,1800);
  if(preserved.size()!=2||preserved.get(0).zoom()!=70||preserved.get(0).x()!=25||preserved.get(0).y()!=-20
   ||preserved.get(1).x()!=25||preserved.get(1).y()!=-20)
   throw new AssertionError("reverse must preserve reduced framing and focus");
  var hd=ReverseClipPolicy.size(1920,1080);
  long free=ReverseClipPolicy.requiredFreeBytes(hd,0,600_000);
  if(free<=512L*1024*1024||free<=ReverseClipPolicy.requiredFreeBytes(hd,64_000,100_000))
   throw new AssertionError("free-space estimate grows with the requested clip");
  try{ReverseClipPolicy.count(0,349);throw new AssertionError("min span");}
  catch(IllegalArgumentException expected){}
  System.out.println("Reverse crop: 36s, 120s, 600s and 1200s plans, frame order and storage verified");
 }
 private static void interval(long from,long to,int count){
  if(ReverseClipPolicy.count(from,to)!=count)throw new AssertionError("frame count for "+(to-from));
  long previous=to*1000;
  for(int i=0;i<count;i++){
   long t=ReverseClipPolicy.sourceUs(from,to,i);
   if(t>=previous||t<from*1000)throw new AssertionError("not descending in source window "+t);
   if(i>0&&ReverseClipPolicy.outputUs(i)<=ReverseClipPolicy.outputUs(i-1))throw new AssertionError("not ascending output");
   previous=t;
  }
  if(ReverseClipPolicy.outputUs(count-1)>=(to-from)*1000||previous-from*1000>17_000)
   throw new AssertionError("last sample out of range");
 }
}
