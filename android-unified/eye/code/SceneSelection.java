package com.andrikmetal.eyelocal;

import java.util.List;

/** Sparse visual transition heuristic; no recognition of people, music, or narrative. */
final class SceneSelection {
 static final int GRID=8;
 static final int SAMPLES=GRID*GRID;
 static final long TARGET_MS=30_000L;
 static final long LOOK_MS=20_000L;
 static final long STEP_MS=1_000L;
 static final int MIN_MS=350;
 record Frame(long ms,int[] pixels){}
 record Choice(long from,long to,boolean transition,int usable){}
 private SceneSelection(){}

 static long[] samplingTimes(long totalMs){
  return samplingTimes(totalMs,TARGET_MS);
 }
 static long[] samplingTimes(long totalMs,long targetMs){
  if(totalMs<targetMs+STEP_MS)return new long[0];
  long limit=Math.min(LOOK_MS,totalMs-targetMs)+STEP_MS;
  int slots=(int)(limit/STEP_MS)+1;
  long[] times=new long[slots];
  for(int i=0;i<times.length;i++)times[i]=i*STEP_MS;
  return times;
 }
 static Choice choose(long totalMs,List<Frame> frames){
  return choose(totalMs,TARGET_MS,frames);
 }
 static Choice choose(long totalMs,long targetMs,List<Frame> frames){
  long filterEnd=Math.min(LOOK_MS,Math.max(0,totalMs-targetMs));
  int found=0;
  for(Frame f:frames)if(informative(f))found++;
  int best=Integer.MIN_VALUE;
  long start=0;
  for(int n=1;n+1<frames.size();n++){
   Frame a=frames.get(n-1),b=frames.get(n),c=frames.get(n+1);
   if(!informative(a)||!informative(b)||!informative(c)||b.ms<=0||
     b.ms>filterEnd||b.ms-a.ms!=STEP_MS||c.ms-b.ms!=STEP_MS)continue;
   int edge=distance(a,b),after=distance(b,c),returns=distance(a,c);
   // A flash/change that immediately returns to the preceding scene is not a boundary.
   if(edge<40||after>Math.min(25,edge/2)||returns*2<edge)continue;
   int score=4*edge-2*after-(int)(b.ms/STEP_MS);
   if(score>best){best=score;start=b.ms;}
  }
  long end=start+Math.min(targetMs,Math.max(0,totalMs-start));
  return new Choice(start,end,best!=Integer.MIN_VALUE,found);
 }
 static boolean informative(Frame f){
  if(f==null||f.pixels==null||f.pixels.length!=SAMPLES)return false;
  int sum=0,mid=0;
  for(int p:f.pixels){int y=FilmChecks.luminance(p);sum+=y;if(y>=22&&y<=235)mid++;}
  return mid>=SAMPLES/5&&sum>=25*SAMPLES&&sum<=230*SAMPLES;
 }
 static int distance(Frame a,Frame b){
  int delta=0;
  for(int i=0;i<SAMPLES;i++){
   int x=a.pixels[i],y=b.pixels[i];
   delta+=Math.abs((x>>>16&255)-(y>>>16&255))+
     Math.abs((x>>>8&255)-(y>>>8&255))+Math.abs((x&255)-(y&255));
  }
  return delta/(3*SAMPLES);
 }
}
