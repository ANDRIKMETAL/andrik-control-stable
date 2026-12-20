package com.andrikmetal.eyelocal;

import java.util.Arrays;

final class MotionTitlePolicyTest {
 public static void main(String[] args){
  check(TitleMotion.MAX_STYLE==TitleMotion.styles().length-1,"preset bounds");
  for(int id=0;id<=TitleMotion.MAX_STYLE;id++){
   TitleTrackPolicy.Cue cue=TitleTrackPolicy.checked("ANDRIK",500,8500,1,10000,id,1,2,1,3);
   check(cue.motion()==id,"motion persistence validation");
   for(long time=500000;time<8500000;time+=16000){
    var p=TitleMotion.pose(cue,time);
    check(p.equals(TitleMotion.pose(cue,time)),"timestamp determinism");
    check(p.alpha()>=0&&p.alpha()<=1&&p.scale()>.5f&&p.scale()<1.25f,"render bounds");
   }
  }
  check(TitleTrackPolicy.checked("demo",0,500,0,500,99,1,1,0,0).motion()==TitleMotion.NONE,"unknown preset default");
  check(Arrays.equals(MotionTextReveal.boundaries("شعر 🎶 музыка",true),new int[]{0,3,6,13}),"multilingual word boundaries");
  String clusters="A\u0301🎶אב";
  int[] shown=MotionTextReveal.boundaries(clusters,false);
  check(shown[0]==0&&shown[1]==2&&shown[2]==4&&shown[shown.length-1]==clusters.length(),"combining text and surrogate pairs");
  check(MotionTextReveal.boundaries("ж".repeat(140),false).length<=19,"bounded reveal steps");
  var cue=TitleTrackPolicy.checked("Кадр",500,1840,0,2000,TitleMotion.TYPEWRITER,1,1,0,0);
  check(TitleMotion.revealStep(cue,500000,8)==0,"reveal starts empty");
  check(TitleMotion.revealStep(cue,1700000,8)==8,"reveal completes before end");
  var sweep=TitleTrackPolicy.checked("Кадр",500,2500,0,2500,TitleMotion.SWEEP,1,1,1,0);
  check(TitleMotion.sweepX(sweep,500000)>TitleMotion.sweepX(sweep,1400000),"reversed sweep");
  check(TitleMotion.sweepAlpha(sweep,500000)==0&&TitleMotion.sweepAlpha(sweep,1400000)>.4&&TitleMotion.sweepAlpha(sweep,2499999)<.001,"bounded sweep envelope");
  System.out.println("MotionTitlePolicyTest passed");
 }
 private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
}
