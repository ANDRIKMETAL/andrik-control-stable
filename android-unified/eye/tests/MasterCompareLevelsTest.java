package com.andrikmetal.eyelocal;

public final class MasterCompareLevelsTest {
 private static void near(double want,double got,String why){
  if(!Double.isFinite(got)||Math.abs(want-got)>1e-6)throw new AssertionError(why+": expected "+want+" got "+got);
 }
 private static void yes(boolean value,String why){
  if(!value)throw new AssertionError(why);
 }
 public static void main(String[] args){
  yes(MasterCompare.Levels.comparable(-17,-11),"measured comparisons allowed");
  yes(!MasterCompare.Levels.comparable(Double.NEGATIVE_INFINITY,-11),"silent input cannot be loudness matched");
  near(1,MasterCompare.Levels.multiplier(true,-17,-11,0),"quieter A unaltered");
  near(Math.pow(10,-6d/20),MasterCompare.Levels.multiplier(true,-17,-11,1),"louder B attenuated by six dB");
  near(Math.pow(10,-6d/20),MasterCompare.Levels.multiplier(true,-11,-17,0),"louder A attenuated by six dB");
  near(1,MasterCompare.Levels.multiplier(true,-11,-17,1),"quieter B unaltered");
  near(1,MasterCompare.Levels.multiplier(false,-11,-17,0),"A/B matching off");
  near(1,MasterCompare.Levels.multiplier(true,Double.NaN,-17,0),"missing data cannot change level");
  near(1,MasterCompare.Levels.multiplier(true,-14,-14,0),"equal measured levels");
  for(int a=-60;a<=0;a++)for(int b=-60;b<=0;b++){
   double aGain=MasterCompare.Levels.multiplier(true,a,b,0),bGain=MasterCompare.Levels.multiplier(true,a,b,1);
   yes(aGain<=1&&bGain<=1,"matching never boosts either source");
   yes(Math.abs((a+20*Math.log10(aGain))-(b+20*Math.log10(bGain)))<1e-5,"target common perceived level");
  }
  yes(MasterCompare.Levels.drift(1000,1111,110),"drift threshold triggered");
  yes(!MasterCompare.Levels.drift(1000,1110,110),"at threshold no correction");
  yes(MasterCompare.Levels.drift(Integer.MAX_VALUE,Integer.MIN_VALUE,110),"signed arithmetic cannot overflow");
  yes(MasterCompare.Levels.clamp(-4,7000)==0&&MasterCompare.Levels.clamp(8900,7000)==7000,"seek bounded by common duration");
  System.out.println("MasterCompare levels, drift and seek policies: PASS.");
 }
}
