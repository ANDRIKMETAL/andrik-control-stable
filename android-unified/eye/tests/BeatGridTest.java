package com.andrikmetal.eyelocal;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

final class BeatGridTest {
 static void check(boolean pass){if(!pass)throw new AssertionError();}
 public static void main(String[] args){
  ArrayList<Long> pulse=new ArrayList<>();
  for(long x=240;x<20_000;x+=500)pulse.add(x);
  BeatGrid.Grid grid=BeatGrid.estimate(pulse,20_000);
  check(grid!=null&&grid.bpm()==120);
  check(grid.equals(BeatGrid.decode(grid.encode())));
  check(BeatGrid.decode("0,0,0,4000,0")==null);
  var shifted=BeatGrid.points(grid,1400,6000);
  check(shifted.get(0)==1640&&shifted.get(shifted.size()-1)<6000);
  check(BeatGrid.nearest(shifted,2100,150)==2140);
  check(BeatGrid.nearest(shifted,1840,150)==-1);
  check(BeatGrid.points(grid.shift(20),1400,6000).get(0)==1660);
  check(ClipRatePolicy.sourceOffset(740,150)==1110);
  check(BeatGrid.estimate(List.of(),20_000)==null);
  check(BeatGrid.estimate(pulse,3500)==null);
  ArrayList<Long> random=new ArrayList<>();
  Random rng=new Random(181);
  for(long at=200;at<20_000;at+=170+rng.nextInt(610))random.add(at);
  check(BeatGrid.estimate(random,20_000)==null);
  ArrayList<Long> change=new ArrayList<>();
  for(long x=240;x<10_000;x+=500)change.add(x);
  for(long x=10_240;x<20_000;x+=760)change.add(x);
  check(BeatGrid.estimate(change,20_000)==null);
  AccentPolicy pcm=new AccentPolicy();
  for(int t=0;t<20_000;t+=20){boolean hit=t>=240&&(t-240)%500==0;pcm.accept(t*1000L,hit?.28*.28:.01*.01,1);}
  BeatGrid.Grid observed=BeatGrid.estimate(pcm.rhythm(20_000),20_000);
  check(observed!=null&&observed.bpm()==120);
  System.out.println("BEAT GRID PASS");
 }
}
