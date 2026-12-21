package com.andrikmetal.eyelocal;
final class ReverseClipPolicyTest {
 public static void main(String[] args){
  long from=64_000,to=65_751;
  int count=ReverseClipPolicy.count(from,to);
  if(count!=53)throw new AssertionError("frame count "+count);
  long previous=to*1000;
  for(int i=0;i<count;i++){
   long t=ReverseClipPolicy.sourceUs(from,to,i);
   if(t>=previous||t<from*1000)throw new AssertionError("not descending in source window "+t);
   if(i>0&&ReverseClipPolicy.outputUs(i)<=ReverseClipPolicy.outputUs(i-1))throw new AssertionError("not ascending output");
   previous=t;
  }
  if(!ReverseClipPolicy.size(1920,1080).equals(new ReverseClipPolicy.Size(1280,720)))throw new AssertionError("landscape");
  if(!ReverseClipPolicy.size(1080,1920).equals(new ReverseClipPolicy.Size(720,1280)))throw new AssertionError("portrait");
  if(!ReverseClipPolicy.size(1080,1080).equals(new ReverseClipPolicy.Size(720,720)))throw new AssertionError("square");
  var keys=ReverseClipPolicy.shiftKeys(java.util.List.of(new ReframePolicy.Key(63_000,110,-50,0),
   new ReframePolicy.Key(64_500,125,0,50),new ReframePolicy.Key(66_000,170,50,0)),from,to);
  if(keys.size()!=3||keys.get(0).ms()!=0||keys.get(1).ms()!=500||keys.get(2).ms()!=to-from)throw new AssertionError("key offsets "+keys);
  try{ReverseClipPolicy.count(0,30_001);throw new AssertionError("max span");}
  catch(IllegalArgumentException expected){}
  System.out.println("Reverse crop: descending input, monotonic output, size and limits verified");
 }
}
