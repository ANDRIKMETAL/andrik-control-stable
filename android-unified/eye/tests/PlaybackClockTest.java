package com.andrikmetal.eyelocal;

public final class PlaybackClockTest {
 private static void require(boolean expected){if(!expected)throw new AssertionError();}
 public static void main(String[] args) {
  require(PlaybackClock.timeline(0,15000).equals("00:00 / 00:15"));
  require(PlaybackClock.timeline(9145,15000).equals("00:09 / 00:15"));
  require(PlaybackClock.timeline(15099,15000).equals("00:15 / 00:15"));
  require(PlaybackClock.timeline(-123,15000).equals("00:00 / 00:15"));
  require(PlaybackClock.timeline(75500,295520).equals("01:15 / 04:55"));
  require(PlaybackClock.duration(295520).equals("295.52 с"));
  require(PlaybackClock.duration(15000).equals("15.00 с"));
  require(PlaybackClock.bounded(-5,15000)==0);
  require(PlaybackClock.bounded(16000,15000)==15000);
  require(PlaybackClock.bounded(53000,0)==0);
  require(PlaybackClock.bounded(Long.MAX_VALUE,Long.MAX_VALUE)==Integer.MAX_VALUE);
  require(PlaybackClock.stamp(3599999).equals("59:59"));
  System.out.println("PASS: 12 checks for player position, duration and seek bounds");
 }
}
