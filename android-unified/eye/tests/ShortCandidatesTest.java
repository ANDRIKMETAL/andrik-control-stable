package com.andrikmetal.eyelocal;
import java.util.List;

final class ShortCandidatesTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  check(ShortCandidates.choose(14_999,15,List.of()).isEmpty());
  check(ShortCandidates.choose(120_000,25,List.of()).isEmpty());
  check(ShortCandidates.choose(60_000,60,List.of()).equals(List.of(new ShortCandidates.Option(0,60_000,false))));
  var cuts=List.of(new SceneCutPolicy.Cut(9_000,10_000,99),new SceneCutPolicy.Cut(10_000,11_000,91),
   new SceneCutPolicy.Cut(75_000,76_000,104),new SceneCutPolicy.Cut(89_000,90_000,150));
  var result=ShortCandidates.choose(90_000,30,cuts);
  check(result.stream().anyMatch(x->x.scene()&&x.from()==10_000));
  check(result.stream().noneMatch(x->x.from()==11_000||x.from()==90_000));
  for(int n:ShortCandidates.durations()){
   var available=ShortCandidates.choose(200_000,n,List.of());
   check(available.size()==3);
   long previous=0;
   for(var x:available){check(!x.scene()&&x.from()>=previous&&x.to()<=200_000&&x.to()-x.from()==n*1000L);previous=x.to();}
  }
  var close=ShortCandidates.choose(44_000,30,List.of());
  check(close.size()==1);
  System.out.println("SHORT CANDIDATES PASS");
 }
}
