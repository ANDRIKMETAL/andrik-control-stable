package com.andrikmetal.eyelocal;

public final class MontagePolicyTest {
 public static void main(String[] args) {
  check(MontagePolicy.milliseconds("12,375")==12375,"Russian decimal");
  check(MontagePolicy.milliseconds("12.375")==12375,"English decimal");
  check(MontagePolicy.seconds(60237).equals("60,237"),"seconds round trip");
  reject(()->MontagePolicy.milliseconds("9e2"));
  reject(()->MontagePolicy.milliseconds("1.2345"));
  reject(()->MontagePolicy.milliseconds("-1"));
  var vertical=MontagePolicy.plan(295520,1918,1080,"1,250","16,250",1,0,false,1080,false);
  check(vertical.start()==1250&&vertical.end()-vertical.start()==15000,"exact in and out");
  check(vertical.width()==1080&&vertical.height()==1920&&!vertical.mute()&&!vertical.crop(),"vertical with sound");
  var horizontal=MontagePolicy.plan(295520,1918,1080,"0","295,52",2,3,true,720,true);
  check(horizontal.width()==1280&&horizontal.height()==720&&horizontal.turn()==3&&horizontal.mute()&&horizontal.crop(),"horizontal rotated muted");
  var rotated=MontagePolicy.plan(750,640,480,"0","0,75",0,1,false,1080,false);
  check(rotated.width()==480&&rotated.height()==640,"source fit swaps axes and avoids upscaling");
  var fourK=MontagePolicy.plan(750,3840,2160,"0","0,75",0,0,false,720,true);
  check(fourK.width()==1280&&fourK.height()==720&&!fourK.crop(),"source fit respects resolution cap");
  var square=MontagePolicy.plan(750,1081,1081,"0","0,75",0,0,false,1080,false);
  check(square.width()==1080&&square.height()==1080,"encoder gets even dimensions");
  reject(()->MontagePolicy.plan(2000,640,480,"1","1",0,0,false,1080,false));
  reject(()->MontagePolicy.plan(2000,640,480,"1","0",0,0,false,1080,false));
  reject(()->MontagePolicy.plan(2000,640,480,"1","1,349",0,0,false,1080,false));
  reject(()->MontagePolicy.plan(2000,640,480,"0","2,001",0,0,false,1080,false));
  reject(()->MontagePolicy.plan(601000,640,480,"0","601",0,0,false,1080,false));
  check(MontagePolicy.plan(601000,640,480,"0","600",0,0,false,1080,false).end()==600000,"exact 10 minute cap");
  System.out.println("MontagePolicyTest: 18 checks passed");
 }
 static void reject(Runnable op){try{op.run();}catch(IllegalArgumentException correct){return;}throw new AssertionError("Invalid input accepted");}
 static void check(boolean value,String what){if(!value)throw new AssertionError(what);}
}
