package com.andrikmetal.eyelocal;

public final class AudioOutputChecksTest {
 private static final String AAC="audio/mp4a-latm";
 private static int count;
 private static void check(boolean value){if(!value)throw new AssertionError("case "+(count+1));count++;}
 public static void main(String[] args){
  check(AudioOutputChecks.eligibleInput(1,true,1_000_000L));
  check(!AudioOutputChecks.eligibleInput(2,true,1_000_000L));
  check(!AudioOutputChecks.eligibleInput(0,true,1_000_000L));
  check(!AudioOutputChecks.eligibleInput(1,false,1_000_000L));
  check(!AudioOutputChecks.eligibleInput(1,true,349_999L));
  check(!AudioOutputChecks.eligibleInput(1,true,600_000_001L));
  check(AudioOutputChecks.matches(1_000_000L,1_018_000L,1,1,AAC,true));
  check(AudioOutputChecks.matches(1_000_000L,1_500_000L,1,1,AAC,true));
  check(!AudioOutputChecks.matches(1_000_000L,1_500_001L,1,1,AAC,true));
  check(!AudioOutputChecks.matches(2_000_000L,499_000L,1,1,AAC,true));
  check(!AudioOutputChecks.matches(1_000_000L,1_000_000L,2,1,AAC,true));
  check(!AudioOutputChecks.matches(1_000_000L,1_000_000L,1,1,"audio/mpeg",true));
  check(!AudioOutputChecks.matches(1_000_000L,1_000_000L,1,1,AAC,false));
  check(!AudioOutputChecks.matches(1_000_000L,0L,1,1,AAC,true));
  System.out.println("AUDIO OUTPUT POLICY PASS "+count);
 }
}
