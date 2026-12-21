package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

public final class MontageTransitionsTest {
 public static void main(String[] args){
  check(MontageTransitions.labels().length==14);
  check(!MontageTransitions.plan(List.of(500L),s(1)).active());
  check(!MontageTransitions.plan(List.of(500L,1000L),List.of()).active());
  check(!MontageTransitions.plan(List.of(500L,1000L),new MontageTransitions.Settings(1,250,0)).active());
  check(new MontageTransitions.Settings(32,0,-1).style()==0);
  check(new MontageTransitions.Settings(1,20_000,300).durationMs()==1200);
  var plan=MontageTransitions.plan(List.of(1600L,400L,1000L,1250L),List.of(s(1),s(4),s(11)));
  check(plan.geometry()&&plan.curtain()&&plan.tint());
  check(plan.windows().size()==3);
  check(plan.windows().get(0).cutUs()==1_600_000&&plan.windows().get(0).halfUs()==100_000);
  check(plan.windows().get(1).cutUs()==2_000_000&&plan.windows().get(1).halfUs()==100_000);
  check(plan.windows().get(2).cutUs()==3_000_000&&plan.windows().get(2).halfUs()==250_000);
  check(plan.at(1_500_000)==MontageTransitions.Pose.IDENTITY&&plan.at(1_800_000)==MontageTransitions.Pose.IDENTITY);
  near(plan.at(1_600_000).tintAlpha(),1f);
  near(plan.at(1_550_000).tintAlpha(),.5f);
  near(plan.at(1_650_000).tintAlpha(),.5f);
  check(plan.at(1_990_000).tx()<0&&plan.at(2_000_000).tx()>0);
  near(plan.at(3_000_000).curtainPosition(),0);
  check(plan.at(2_900_000).curtainPosition()>0&&plan.at(3_100_000).curtainPosition()<0);
  check(!MontageTransitions.plan(List.of(749L,999L),s(2)).active());
  var white=MontageTransitions.plan(List.of(750L,750L),s(2));
  check(white.tint()&&!white.geometry()&&!white.curtain());
  near(white.at(750_000).tintAlpha(),.42f);
  check(!MontageTransitions.plan(List.of(110L,110L),s(1)).active());
  for(int id=1;id<MontageTransitions.labels().length;id++){
   var one=MontageTransitions.plan(List.of(1000L,1000L),s(id));
   check(one.active());
   for(long t=0;t<=2_000_000;t+=5500){
    var p=one.at(t);
    check(p.sx()>0&&p.sy()>0&&Float.isFinite(p.degrees())&&p.tintAlpha()>=0&&p.tintAlpha()<=1&&p.curtainAlpha()<=1);
    check(Math.abs(p.tx())<=2&&Math.abs(p.ty())<=2&&Math.abs(p.curtainPosition())<=2.061);
   }
   check(one.at(-200_000)==MontageTransitions.Pose.IDENTITY&&one.at(1_250_000)==MontageTransitions.Pose.IDENTITY);
  }
  var none=MontageTransitions.plan(List.of(1000L,1000L,1000L),List.of(s(0),s(13)));
  check(none.at(1_000_000)==MontageTransitions.Pose.IDENTITY&&none.at(2_000_000).degrees()!=0);
  reject(()->MontageTransitions.plan(List.of(1000L,1000L,1000L),List.of(s(1))));
  reject(()->MontageTransitions.plan(List.of(0L,1000L),s(1)));
  reject(()->MontageTransitions.plan(List.of(600001L,1000L),s(1)));
  var many=new ArrayList<Long>();for(int i=0;i<13;i++)many.add(1000L);
  reject(()->MontageTransitions.plan(many,s(1)));
  System.out.println("MontageTransitionsTest passed");
 }
 private static MontageTransitions.Settings s(int id){return new MontageTransitions.Settings(id,500,100);}
 private static void near(float a,float b){check(Math.abs(a-b)<.0001f);}
 private static void check(boolean ok){if(!ok)throw new AssertionError();}
 private static void reject(Runnable test){
  try{test.run();throw new AssertionError("Expected validation");}catch(IllegalArgumentException ok){}
 }
}
