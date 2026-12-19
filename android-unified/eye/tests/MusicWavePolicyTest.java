package com.andrikmetal.eyelocal;

public final class MusicWavePolicyTest {
 public static void main(String[] args){
  var c=new MusicWavePolicy.Capture();
  c.accept(42_000,.5);c.accept(76_000,.65);c.accept(99_000,.3);c.accept(120_000,9);c.accept(-1,1);c.accept(600000000,1);
  var e=c.finish(40,160);
  check(e.peak(-30,20)==0&&e.peak(40,80)==.65f&&e.peak(80,120)==.3f&&e.peak(120,160)==1f);
  check(e.peak(160,220)==0&&e.first()==40&&e.end()==160);
  check(MusicWavePolicy.sourceAt(4500,2800,6000)==1700);
  check(MusicWavePolicy.sourceAt(1000,2000,6000)==-1&&MusicWavePolicy.sourceAt(8000,2000,6000)==-1);
  check(MusicWavePolicy.around(2000,8000).equals(new MusicWavePolicy.Audition(1000,5000)));
  check(MusicWavePolicy.around(650,1200).equals(new MusicWavePolicy.Audition(0,1200)));
  check(MusicWavePolicy.around(1200,1200)==null);
  System.out.println("MUSIC WAVE POLICY PASS");
 }
 private static void check(boolean ok){if(!ok)throw new AssertionError();}
}
