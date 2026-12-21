package com.andrikmetal.eyelocal;
import java.util.List;

final class ReframePolicyTest {
 static void check(boolean q){if(!q)throw new AssertionError();}
 static void close(float a,float b){check(Math.abs(a-b)<0.0001);}
 static void reject(Runnable r){
  try{r.run();throw new AssertionError("Unexpected success");}catch(IllegalArgumentException expected){}
 }
 public static void main(String[] args){
  var first=new ReframePolicy.Key(1000,100,0,0);
  var last=new ReframePolicy.Key(3000,300,100,-100);
  var keys=ReframePolicy.edit(ReframePolicy.edit(List.of(),null,last),null,first);
  check(keys.equals(List.of(first,last)));
  check(ReframePolicy.decode(ReframePolicy.encode(keys),4400).equals(keys));
  check(ReframePolicy.decode(null,4400).isEmpty());
  check(ReframePolicy.decode("1,100,99,-100;1,100,0,0;24,999,1,1;44001,150,0,0",4400).size()==1);
  reject(()->ReframePolicy.edit(keys,null,last));
  reject(()->new ReframePolicy.Key(100,150,Integer.MIN_VALUE,0));
  close(ReframePolicy.at(keys,1500).scale(),1.3125f); // eased, not linear
  close(ReframePolicy.at(keys,2000).scale(),2);
  close(ReframePolicy.at(keys,3000).tx(),-2);
  close(ReframePolicy.at(keys,3000).ty(),-2);
  for(int t=0;t<=3999;t++){
   var p=ReframePolicy.at(keys,t);
   check(Math.abs(p.tx())<=p.scale()-1&&Math.abs(p.ty())<=p.scale()-1);
  }
  var a=new ReframePolicy.Span(1000,3000,50,keys);
  var b=new ReframePolicy.Span(1800,3300,150,keys);
  var c=new ReframePolicy.Span(0,2000,200,List.of());
  var seq=List.of(a,b,c);
  check(a.lengthUs()==4_000_000&&b.lengthUs()==1_000_000&&c.lengthUs()==1_000_000);
  close(ReframePolicy.frame(seq,2_000_000).scale(),2); // 0.5x -> source 2000 ms
  close(ReframePolicy.frame(seq,4_000_000).scale(),ReframePolicy.at(keys,1800).scale()); // second clip after cut
  close(ReframePolicy.frame(seq,4_400_000).scale(),ReframePolicy.at(keys,2400).scale()); // 1.5x trim
  close(ReframePolicy.frame(seq,5_000_000).scale(),1);
  var cut=List.of(new ReframePolicy.Span(1000,2000,50,keys),new ReframePolicy.Span(2000,3000,50,keys));
  close(ReframePolicy.frame(cut,2_000_000).scale(),ReframePolicy.frame(List.of(a),2_000_000).scale());
  check(ReframePolicy.sourceAt(1800,3300,150,400)==2400);
  reject(()->ReframePolicy.sourceAt(1800,3300,150,1001));
  var anchored=ReframePolicy.pinch(ReframePolicy.IDENTITY,2,.5f,-.5f,.5f,-.5f);
  check(anchored.equals(new ReframePolicy.Key(0,200,50,-50)));
  var small=ReframePolicy.pinch(ReframePolicy.IDENTITY,0,0,0,0,0);check(small.zoom()==50);
  var big=ReframePolicy.pinch(ReframePolicy.IDENTITY,99,0,0,0,0);check(big.zoom()==300);
  close(ReframePolicy.pose(50,100,-100).tx(),-.5f);close(ReframePolicy.pose(50,100,-100).ty(),-.5f);
  check(ReframePolicy.decode(ReframePolicy.encode(List.of(small)),1000).equals(List.of(small)));
  reject(()->new ReframePolicy.Key(0,49,0,0));
  System.out.println("REFRAME POLICY PASS");
 }
}
