package com.andrikmetal.eyelocal;

public final class DipToBlackTimingTest {
 public static void main(String[] args) {
  long left=3_176_000, middle=940_000, right=2_720_000;
  long d1=DipToBlackTiming.fadeUs(250_000,left,middle);
  long d2=DipToBlackTiming.fadeUs(100_000,middle,right);
  if(d1!=235_000 || d2!=100_000) throw new AssertionError("Boundary cap");
  DipToBlackTiming.validate(0,left,0,d1);
  DipToBlackTiming.validate(left,middle,d1,d2);
  eq(1,DipToBlackTiming.gain(0,0,left,0,d1));
  eq(1,DipToBlackTiming.gain(left-d1,0,left,0,d1));
  eq(.5f,DipToBlackTiming.gain(left-d1/2,0,left,0,d1));
  eq(0,DipToBlackTiming.gain(left,0,left,0,d1));
  eq(0,DipToBlackTiming.gain(left,left,middle,d1,d2));
  eq(.5f,DipToBlackTiming.gain(left+d1/2,left,middle,d1,d2));
  eq(1,DipToBlackTiming.gain(left+d1,left,middle,d1,d2));
  eq(.5f,DipToBlackTiming.gain(left+middle-d2/2,left,middle,d1,d2));
  eq(0,DipToBlackTiming.gain(left+middle,left,middle,d1,d2));
  eq(0,DipToBlackTiming.gain(left+middle,left+middle,right,d2,0));
  eq(1,DipToBlackTiming.gain(left+middle+right,left+middle,right,d2,0));
  eq(1,DipToBlackTiming.gain(5,0,10,0,0));
  reject(()->DipToBlackTiming.validate(Long.MAX_VALUE,1,0,0));
  reject(()->DipToBlackTiming.validate(0,100,26,0));
  reject(()->DipToBlackTiming.fadeUs(1,0,100));
  System.out.println("DipToBlackTimingTest: 16 checks passed");
 }

 private static void eq(float expected,float actual) {
  if(Math.abs(expected-actual)>1e-6f)
   throw new AssertionError("Expected "+expected+", got "+actual);
 }

 private static void reject(Runnable op) {
  try { op.run(); } catch(IllegalArgumentException accepted) { return; }
  throw new AssertionError("Invalid input accepted");
 }
}
