package com.andrikmetal.eyelocal;

public final class ExportClockTest {
 public static void main(String[] args){
  check(ExportClock.estimate(4000,50)==-1,"no early estimate");
  check(ExportClock.estimate(30000,9)==-1,"no estimate before 10%");
  check(ExportClock.estimate(20000,25)==60000,"progress proportional");
  check(ExportClock.estimate(20000,100)==-1,"complete not ETA");
  check("1:00".equals(ExportClock.time(60000)),"minute format");
  check("1:02:03".equals(ExportClock.time(3723000)),"hour format");
  System.out.println("EXPORT CLOCK PASS 6");
 }
 private static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
}
