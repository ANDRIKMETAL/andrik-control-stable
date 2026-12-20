package com.andrikmetal.eyelocal;

final class CreativeAtmosphereSpecTest {
 public static void main(String[] args){
  check(CreativeAtmosphereSpec.modes().length==9,"modes");
  var invalid=new CreativeAtmosphereSpec.Config(99,-3,-5);
  check(!invalid.enabled()&&invalid.color()==0&&invalid.strength()==1,"invalid values use defaults");
  check(CreativeAtmosphereSpec.pose(invalid,1500).alpha()==0,"off");
  for(int mode=1;mode<=5;mode++){
   var config=new CreativeAtmosphereSpec.Config(mode,2,2);
   var frame=CreativeAtmosphereSpec.pose(config,0);
   check(!frame.equals(CreativeAtmosphereSpec.pose(config,2400000)),"actual movement");
   for(long time=0;time<=10_000_000;time+=16000){
    var p=CreativeAtmosphereSpec.pose(config,time);
    check(p.equals(CreativeAtmosphereSpec.pose(config,time)),"timestamp deterministic");
    check(p.alpha()>0&&p.alpha()<.90f&&p.zoom()>=.9f&&p.zoom()<=1.12f,"safe bounds");
   }
  }
  var elapsed=new CreativeAtmosphereSpec.Config(CreativeAtmosphereSpec.ELAPSED,0,1);
  var countdown=new CreativeAtmosphereSpec.Config(CreativeAtmosphereSpec.COUNTDOWN,0,1);
  check(CreativeAtmosphereSpec.timerSeconds(elapsed,1999000,9999)==1,"elapsed floor");
  check(CreativeAtmosphereSpec.timerSeconds(countdown,0,3200)==4,"countdown initial ceil");
  check(CreativeAtmosphereSpec.timerSeconds(countdown,3199999,3200)==1,"last partial second");
  check(CreativeAtmosphereSpec.timerSeconds(countdown,3200000,3200)==0&&CreativeAtmosphereSpec.timerSeconds(countdown,9999000,3200)==0,"terminal zero");
  check(new String(CreativeAtmosphereSpec.digits(61)).equals("01:01"),"readable timer format");
  var vhs=new CreativeAtmosphereSpec.Config(CreativeAtmosphereSpec.VHS,2,2);
  check(CreativeAtmosphereSpec.trackingY(3_750_000)<CreativeAtmosphereSpec.trackingY(0),"tracking crosses frame");
  check(CreativeAtmosphereSpec.trackingAlpha(vhs,0)==0&&CreativeAtmosphereSpec.trackingAlpha(vhs,3_750_000)>.5,"safe seam wrap");
  System.out.println("CreativeAtmosphereSpecTest passed");
 }
 private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
}
