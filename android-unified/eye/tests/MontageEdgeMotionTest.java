package com.andrikmetal.eyelocal;

import java.util.List;

final class MontageEdgeMotionTest {
 public static void main(String[] args){
  check(MontageEdgeMotion.labels().length==11);
  check(MontageEdgeMotion.safeStyle(77)==0&&MontageEdgeMotion.safeMs(-1)==120&&MontageEdgeMotion.safeMs(99999)==1800);
  var off=MontageEdgeMotion.Settings.NONE;
  check(!off.active());
  var none=MontageEdgeMotion.plan(List.of(5000L),List.of(off));
  check(!none.active()&&identity(none,0)&&identity(none,5000000L));
  var in=new MontageEdgeMotion.Settings(MontageEdgeMotion.BLACK,800,MontageEdgeMotion.LEFT,500);
  var out=new MontageEdgeMotion.Settings(MontageEdgeMotion.UP,300,MontageEdgeMotion.BLUR,700);
  var plan=MontageEdgeMotion.plan(List.of(2000L,3000L),List.of(in,out));
  check(plan.windows().size()==4);
  check(plan.at(0).fade()==1f&&plan.at(400000).fade()>.4f&&identity(plan,800000));
  check(identity(plan,1_499_999)&&identity(plan,1_500_000));
  check(plan.at(1_750_000).shiftX()<-.45f);
  check(plan.at(2_000_000).shiftY()<-1f&&!identity(plan,2_299_999));
  check(identity(plan,2_300_000)&&identity(plan,3_900_000)&&identity(plan,4_300_000));
  check(plan.at(4_850_000).radiusPx()>4f);
  check(identity(plan,5_000_000)&&identity(plan,-1));
  var shortClip=MontageEdgeMotion.plan(List.of(350L),List.of(new MontageEdgeMotion.Settings(1,1000,2,500)));
  var first=shortClip.windows().get(0);var last=shortClip.windows().get(1);
  check(first.fromUs()==0&&first.toUs()==233333L&&last.fromUs()==first.toUs()&&last.toUs()==350000L);
  check(identity(shortClip,last.fromUs())&&shortClip.at(349999).tint()!=0);
  for(int mode=1;mode<=MontageEdgeMotion.MAX_STYLE;mode++){
   var both=MontageEdgeMotion.plan(List.of(700L),List.of(new MontageEdgeMotion.Settings(mode,450,mode,450)));
   check(!identity(both,0)&&identity(both,350000)&&!identity(both,699999));
   var a=both.at(100000);var b=both.at(600000);
   check(a.scale()>0&&b.scale()>0&&a.fade()>=0&&a.fade()<=1&&b.fade()>=0&&b.fade()<=1);
  }
  reject(()->MontageEdgeMotion.plan(List.of(1000L),List.of()));
  reject(()->MontageEdgeMotion.plan(List.of(0L),List.of(off)));
  reject(()->MontageEdgeMotion.plan(List.of(599999L,2L),List.of(off,off)));
  System.out.println("MontageEdgeMotionTest passed");
 }
 private static boolean identity(MontageEdgeMotion.Plan p,long t){return p.at(t)==MontageEdgeMotion.Pose.IDENTITY;}
 private static void reject(Runnable r){try{r.run();throw new AssertionError("Expected validation failure");}
  catch(IllegalArgumentException expected){}}
 private static void check(boolean ok){if(!ok)throw new AssertionError();}
}
