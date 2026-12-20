package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

/** A conservative single-pulse estimator from transient times, not a downbeat detector. */
final class BeatGrid {
 static final int SCAN_MS=90_000, STEP_MS=20, SNAP_MS=150;
 private static final int FAST_MS=300,SLOW_MS=1090, MATCH_MS=42;
 record Grid(int period,int phase,int from,int to,int nudge){
  Grid {
   if(period<FAST_MS||period>SLOW_MS||phase<0||phase>=period||from<0||to-from<4000||to>SCAN_MS||Math.abs((long)nudge)>SLOW_MS)
    throw new IllegalArgumentException("Неверные параметры сетки.");
  }
  int bpm(){return (int)Math.round(60_000.0/period);}
  Grid shift(int delta){return new Grid(period,phase,from,to,Math.floorMod(nudge+delta+period/2,period)-period/2);}
  String encode(){return period+","+phase+","+from+","+to+","+nudge;}
 }
 static Grid decode(String raw){
  if(raw==null||raw.length()>36)return null;
  try{
   String[] p=raw.split(",",-1);
   if(p.length!=5)return null;
   return new Grid(Integer.parseInt(p[0]),Integer.parseInt(p[1]),Integer.parseInt(p[2]),Integer.parseInt(p[3]),Integer.parseInt(p[4]));
  }catch(IllegalArgumentException ex){return null;}
 }
 private record Fit(int period,int phase,int start,int last,double score){}
 static Grid estimate(List<Long> input,long scannedMs){
  int coverage=(int)Math.min(SCAN_MS,Math.max(0,scannedMs));
  int[] peaks=input.stream().filter(t->t!=null&&t>=0&&t<coverage).distinct().sorted().limit(600).mapToInt(Long::intValue).toArray();
  if(coverage<5000||peaks.length<9||peaks[peaks.length-1]-peaks[0]<4000)return null;
  ArrayList<Fit> fits=new ArrayList<>();
  for(int p=FAST_MS;p<=SLOW_MS;p+=2){
   Fit bestPhase=null;
   for(int a=0;a<Math.min(peaks.length,12);a++){
    Fit x=fit(peaks,p,peaks[a]%p);
    if(x!=null&&(bestPhase==null||x.score>bestPhase.score))bestPhase=x;
   }
   if(bestPhase!=null)fits.add(bestPhase);
  }
  Fit best=null;for(Fit x:fits)if(best==null||x.score>best.score)best=x;
  if(best==null||best.score<.68)return null;
  int p=best.period;
  for(Fit alt:fits)
   if(Math.abs(alt.period-p)>Math.max(12,p*.045)&&alt.score>best.score-.085)return null;
  return new Grid(best.period,best.phase,best.start,Math.min(coverage,best.last+MATCH_MS+1),0);
 }
 private static Fit fit(int[] peaks,int period,int phase){
  int hit=0,left=0,right=0,start=-1,last=-1,previous=Integer.MIN_VALUE,sumError=0;
  int mid=(peaks[0]+peaks[peaks.length-1])/2,leftInputs=0;
  for(int t:peaks){
   if(t<mid)leftInputs++;
   int slot=Math.floorDiv(t-phase+period/2,period),error=Math.abs(t-phase-slot*period);
   if(error>MATCH_MS||slot==previous)continue;
   previous=slot;hit++;sumError+=error;
   if(t<mid)left++;else right++;
   if(start<0)start=t;
   last=t;
  }
  int expected=1+(peaks[peaks.length-1]-peaks[0]+period/2)/period;
  if(hit<8||last-start<4000||left<3||right<3||hit<.67*peaks.length||hit<.65*expected||
   left<.62*leftInputs||right<.62*(peaks.length-leftInputs))return null;
  double score=.53*hit/peaks.length+.42*Math.min(1,hit/(double)expected)+.05*(1-sumError/(hit*(double)MATCH_MS));
  return new Fit(period,phase,start,last,score);
 }
 static List<Long> points(Grid grid,long delay,long total){
  if(grid==null||delay<0||total<=delay)return List.of();
  ArrayList<Long> points=new ArrayList<>();
  long start=grid.from,end=Math.min(grid.to,total-delay);
  long phase=Math.floorMod(grid.phase+grid.nudge,grid.period);
  for(long t=start+Math.floorMod(phase-start,grid.period);t<end;t+=grid.period)points.add(delay+t);
  return List.copyOf(points);
 }
 static long nearest(List<Long> points,long at,long maxDelta){
  long best=-1,delta=maxDelta+1;
  for(long p:points){long distance=Math.abs(p-at);if(distance<delta){best=p;delta=distance;}}
  return best;
 }
}
