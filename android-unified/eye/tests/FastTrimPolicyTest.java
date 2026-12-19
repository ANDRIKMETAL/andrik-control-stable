package com.andrikmetal.eyelocal;
final class FastTrimPolicyTest {
 static void check(boolean yes){if(!yes)throw new AssertionError();}
 static void reject(Runnable r){
  try{r.run();throw new AssertionError("Unexpected success");}catch(IllegalArgumentException expected){}
 }
 public static void main(String[] args){
  check(FastTrimPolicy.plain(true,true,100,0,0,false,100,100,false,false));
  check(!FastTrimPolicy.plain(true,true,100,0,0,false,100,100,true,false));
  check(!FastTrimPolicy.plain(true,true,100,0,0,true,100,100,false,false));
  check(!FastTrimPolicy.plain(true,false,100,0,0,false,100,100,false,false));
  check(!FastTrimPolicy.plain(true,true,150,0,0,false,100,100,false,false));
  check(!FastTrimPolicy.plain(true,true,100,0,0,false,100,100,false,true));
  check(FastTrimPolicy.bounds(1000,3000,5000,5_000_000,1_000_300,3_000_100).lengthUs()==1_999_800);
  check(FastTrimPolicy.bounds(1000,5000,5000,4_985_000,1_000_000,-1).toEof());
  reject(()->FastTrimPolicy.bounds(1000,5000,5000,4_500_000,1_000_000,-1));
  reject(()->FastTrimPolicy.bounds(0,5000,5000,5_000_000,0,-1));
  reject(()->FastTrimPolicy.bounds(1000,3000,5000,5_000_000,999_499,3_000_000));
  reject(()->FastTrimPolicy.bounds(1000,3000,5000,5_000_000,1_000_000,3_500_000));
  check(FastTrimPolicy.output(2_000_000,2_007_000,2_000_000,0,true,true,1_980_000,13_000));
  check(FastTrimPolicy.output(2_000_000,2_000_000,2_000_000,0,true,false,-1,-1));
  check(!FastTrimPolicy.output(2_000_000,2_000_000,2_000_000,0,false,true,1_980_000,13_000));
  check(!FastTrimPolicy.output(2_000_000,2_000_000,2_000_000,0,true,true,1_950_000,61_000));
  check(!FastTrimPolicy.output(2_000_000,2_060_000,2_000_000,0,true,true,1_980_000,13_000));
  System.out.println("FAST TRIM POLICY PASS");
 }
}
