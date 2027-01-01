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
  panorama();
  speed();
  amplitude();
  var scene=SceneSelection.choose(90_000,60_000,List.of());
  check(scene.from()==0&&scene.to()==60_000);
  var opts=ShortCandidates.choose(170_000,60,List.of());
  check(!opts.isEmpty()&&opts.stream().allMatch(o->o.to()-o.from()==60_000));
  System.out.println("Shorts 60s / portrait framing / panoramic sweep: OK");
 }
 static void amplitude(){
  check(ShortsFraming.panAmplitude(-1)==0&&ShortsFraming.panAmplitude(101)==100);
  double width=81.0/256;
  for(int speed=1;speed<=12;speed++)for(int percent:new int[]{0,1,25,30,50,75,100}){
   double edge=6000/ShortsFraming.panMultiplier(speed), half=(1-width)*percent/200;
   check(near(ShortsFraming.panorama(LAND,60_000,0,speed,percent).center(),.5-half));
   check(near(ShortsFraming.panorama(LAND,60_000,edge,speed,percent).center(),.5+half));
   for(int t=0;t<=60_000;t+=137){
    var full=ShortsFraming.panorama(LAND,60_000,t,speed);
    var v=ShortsFraming.panorama(LAND,60_000,t,speed,percent);
    check(near(v.center(),.5+(full.center()-.5)*percent/100)&&near(v.width(),width));
    check(v.center()-v.width()/2>=-1e-8&&v.center()+v.width()/2<=1+1e-8);
    var m=ShortsFraming.transform(LAND,v);
    check(near(m.sy(),1)&&Math.abs(m.tx())<=m.sx()-1+1e-6);
    check(near(ShortsFraming.panorama(9.0/21,60_000,t,speed,percent).center(),.5));
   }
  }
 }
 static void speed(){
  double width=81.0/256;
  check(ShortsFraming.panSpeed(-999)==1&&ShortsFraming.panSpeed(999)==12);
  for(int ticks=1;ticks<=12;ticks++){
   double multiplier=ShortsFraming.panMultiplier(ticks);
   double right=6000/multiplier,left=12000/multiplier;
   check(near(ShortsFraming.panorama(LAND,60_000,0,ticks).center(),width/2));
   check(near(ShortsFraming.panorama(LAND,60_000,right,ticks).center(),1-width/2));
   check(near(ShortsFraming.panorama(LAND,60_000,left,ticks).center(),width/2));
   for(int t=0;t<=60_000;t+=113){
    var v=ShortsFraming.panorama(LAND,60_000,t,ticks);
    check(v.center()-v.width()/2>=-1e-8&&v.center()+v.width()/2<=1+1e-8);
   }
   check(near(ShortsFraming.panorama(ShortsFraming.ASPECT,36_000,3000,ticks).center(),.5));
  }
  for(int t=0;t<36_000;t+=97)
   check(near(ShortsFraming.panorama(LAND,36_000,t,4).center(),ShortsFraming.panorama(LAND,36_000,t).center()));
  check(near(ShortsFraming.panorama(LAND,36_000,6000,2).center(),.5));
  check(near(ShortsFraming.panorama(LAND,36_000,3000,8).center(),1-width/2));
 }
 static void panorama(){
  double width=81.0/256;
  check(ShortsFraming.canPan(1920,1080)&&!ShortsFraming.canPan(1080,1920));
  for(long t:new long[]{-1,0,12000,24000,36000,36500}){
   var pan=ShortsFraming.panorama(LAND,36_000,t);
   check(near(pan.center(),width/2)&&near(pan.width(),width));
  }
  for(long t:new long[]{6000,18000,30000}){
   var pan=ShortsFraming.panorama(LAND,36_000,t);
   check(near(pan.center(),1-width/2)&&near(pan.width(),width));
  }
  for(long t:new long[]{3000,9000,15000,21000,27000,33000})
   check(near(ShortsFraming.panorama(LAND,36_000,t).center(),.5));
  for(int t=0;t<=36000;t+=13){
   var view=ShortsFraming.panorama(LAND,36_000,t);
   var m=ShortsFraming.transform(LAND,view);
   var delta=ShortsFraming.panorama(LAND,36_000,t+1).center()-view.center();
   check(view.center()-view.width()/2>=-1e-8&&view.center()+view.width()/2<=1+1e-8);
   check(near(m.sy(),1)&&Math.abs(m.tx())<=m.sx()-1+1e-6&&Math.abs(delta)<.0002);
  }
  check(near(ShortsFraming.panorama(LAND,36_000,6001).center(),1-width/2));
  check(near(ShortsFraming.panorama(LAND,1000,500).center(),1-width/2));
  var vertical=ShortsFraming.panorama(9.0/21,36_000,3000);
  var contain=ShortsFraming.transform(9.0/21,vertical);
  check(near(vertical.center(),.5)&&near(vertical.width(),1)&&near(contain.sy(),1)&&near(contain.tx(),0));
 }
}
