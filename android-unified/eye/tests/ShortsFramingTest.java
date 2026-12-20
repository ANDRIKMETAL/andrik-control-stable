package com.andrikmetal.eyelocal;

import java.util.List;

public final class ShortsFramingTest {
 static final double LAND=16.0/9;
 static void check(boolean yes){if(!yes)throw new AssertionError();}
 static boolean near(double a,double b){return Math.abs(a-b)<.00001;}
 static void shows(ShortsFraming.View v,double l,double r){check(v.center()-v.width()/2<=l+1e-8&&v.center()+v.width()/2>=r-1e-8);}
 public static void main(String[] args){
  long[] times=ShortsFraming.times(60_000);
  check(ShortsFraming.times(751).length==2);
  check(times.length==81&&times[0]==0&&times[times.length-1]==59_999);
  var left=ShortsFraming.window(LAND,.05,.22);
  shows(left,.05,.22);check(left.center()<.25&&near(left.width(),81.0/256));
  var matrix=ShortsFraming.transform(LAND,left);
  check(near(matrix.sy(),1)&&matrix.tx()>0);
  var right=ShortsFraming.window(LAND,.80,.99);
  shows(right,.8,.99);check(right.center()>.75&&ShortsFraming.transform(LAND,right).tx()<0);
  var group=ShortsFraming.window(LAND,.08,.91);
  shows(group,.08,.91);check(ShortsFraming.transform(LAND,group).sy()<.4);
  var views=ShortsFraming.windows(LAND,List.of(new ShortsFraming.Sample(0,.1,.2),new ShortsFraming.Sample(750,.76,.88),ShortsFraming.Sample.unknown(1500)));
  shows(views.get(0),.1,.88);check(near(views.get(1).width(),1)&&near(views.get(2).width(),1));
  var moving=ShortsFraming.at(new long[]{0,750},List.of(left,right),375);
  check(near(moving.center(),(left.center()+right.center())/2));
  check(near(ShortsFraming.transform(LAND,new ShortsFraming.View(.5,1)).sy(),81.0/256));
  check(near(ShortsFraming.transform(9.0/21,new ShortsFraming.View(.5,1)).sy(),1));
  var scene=SceneSelection.choose(90_000,60_000,List.of());
  check(scene.from()==0&&scene.to()==60_000);
  var opts=ShortCandidates.choose(170_000,60,List.of());
  check(!opts.isEmpty()&&opts.stream().allMatch(o->o.to()-o.from()==60_000));
  System.out.println("Shorts 60s / portrait framing: OK");
 }
}
