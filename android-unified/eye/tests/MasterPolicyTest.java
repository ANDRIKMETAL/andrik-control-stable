package com.andrikmetal.eyelocal;
final class MasterPolicyTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 static void bad(Runnable r){try{r.run();}catch(IllegalArgumentException ok){return;}throw new AssertionError();}
 public static void main(String[] args){
  check(MasterPolicy.range(10000,"0,100","3.4").equals(new MasterPolicy.Window(100,3400)));
  check(MasterPolicy.parse("-0.125")==-125);
  bad(()->MasterPolicy.range(1000,"0.01","0.3"));
  bad(()->MasterPolicy.range(1000,"0","1.001"));
  var late=MasterPolicy.sync(10000,300);
  check(late.video().equals(new MasterPolicy.Window(0,9700)));
  check(late.audio().equals(new MasterPolicy.Window(300,10000)));
  var early=MasterPolicy.sync(10000,-300);
  check(early.video().equals(late.audio())&&early.audio().equals(late.video()));
  bad(()->MasterPolicy.sync(1000,800));bad(()->MasterPolicy.sync(9000,2001));
  new MasterPolicy.Region(0,.1f,.2f,.3f);
  bad(()->new MasterPolicy.Region(.99f,0,1,.2f));bad(()->new MasterPolicy.Region(Float.NaN,0,1,1));
  check(MasterPolicy.hqBitrate(1920,1080,6_000_000)==18_000_000);
  check(MasterPolicy.hqBitrate(3840,2160,100_000_000)==50_000_000);
  System.out.println("MASTER POLICY PASS");
 }
}
