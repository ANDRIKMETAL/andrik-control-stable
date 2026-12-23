package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** 20 ms windows from the decoded soundtrack. Features and positions are relative to the selected clip. */
final class ShortsPunch {
 static final int RATE=16000, BIN=320, STEP=20;
 record Hit(long ms,float boost){}
 private record Candidate(long ms,double score){}
 private ShortsPunch(){}

 static final class Detector {
  final long from,length;
  private final double[][] energy;
  private final int[] seen;
  private long nextSample=-1;
  private double prev,low;
  Detector(long start,long duration){this(start,duration,60_000);}
  Detector(long start,long duration,long maxDuration){
   if(start<0||duration<=0||duration>maxDuration||maxDuration>600_000)throw new IllegalArgumentException("Invalid Shorts range");
   from=start;length=duration;int n=(int)((duration+STEP-1)/STEP);
   energy=new double[3][n];seen=new int[n];
  }
  /** Supports reusable overlapping 16 kHz PCM windows; gaps and preroll are never counted as music. */
  void add(long sourceMs,float[] block){
   long sample=(sourceMs-from)*16, end=Math.min(block.length,length*16-sample);
   int begin=(int)Math.min(block.length,Math.max(0,Math.max(-sample,nextSample-sample)));
   if(begin>=end)return;
   if(sample+begin>nextSample+1){prev=0;low=0;}
   for(int i=begin;i<end;i++){
    double x=block[i];if(!Double.isFinite(x))x=0;
    low+=.054*(x-low);double h=x-prev;prev=x;
    int bin=(int)((sample+i)/BIN);
    energy[0][bin]+=x*x;energy[1][bin]+=low*low;energy[2][bin]+=h*h;seen[bin]++;
   }
   nextSample=sample+end;
  }
  List<Hit> finish(){return finish(false);}
  List<Hit> finish(boolean montage){
   int n=seen.length;if(n<7)return List.of();
   double[][] rms=new double[3][n];double[] scratch=new double[24];
   for(int i=0;i<n;i++)if(seen[i]>0)for(int b=0;b<3;b++)rms[b][i]=Math.sqrt(energy[b][i]/seen[i]);
   double[] scores=new double[n];
   for(int i=4;i<n;i++){
    if(seen[i]<BIN/2||rms[0][i]<.025)continue;
    int first=Math.max(0,i-18), k=0;
    for(int j=first;j<i;j++)if(seen[j]>=BIN/2)k++;
    if(k<4)continue;
    double[] novelty=new double[3];
    for(int b=0;b<3;b++){
     int p=0;for(int j=first;j<i;j++)if(seen[j]>=BIN/2)scratch[p++]=rms[b][j];
     Arrays.sort(scratch,0,k);
     // A local median and a very short history distinguish onsets from a held loud note.
     double ref=scratch[k/2],floor=b==0?.014:b==1?.009:.005;
     double last=(rms[b][i-1]+rms[b][i-2])*.5;
     double now=rms[b][i];
     double lift=20*Math.log10((now+floor)/(ref+floor));
     double rise=20*Math.log10((now+floor)/(last+floor));
     novelty[b]=Math.max(0,Math.min(lift,rise*1.35));
    }
    double weight=novelty[0]*.58+novelty[1]*.27+novelty[2]*.15;
    double strongest=Math.max(novelty[1],novelty[2]);
    double score=Math.max(weight, .56*strongest+.38*novelty[0]);
    if(score>=3.3) scores[i]=score;
   }
   List<Candidate> c=new ArrayList<>();
   for(int i=1;i<n;i++)if(scores[i]>0&&scores[i]>=scores[i-1]&&(i+1==n||scores[i]>scores[i+1]))
    c.add(new Candidate(i*(long)STEP,scores[i]));
   c.sort(Comparator.comparingDouble(Candidate::score).reversed().thenComparingLong(Candidate::ms));
   if(c.isEmpty())return List.of();
   double top=c.get(0).score;
   int cap=montage?5000:(int)Math.max(1,(length+2200)/2500);
   long gap=montage?120:1450;
   var occupied=new java.util.TreeSet<Long>();
   List<Hit> hits=new ArrayList<>();
   for(Candidate x:c){
    if(x.score<(montage?3.3:Math.min(8,Math.max(3.3,top*.48)))||hits.size()>=cap)break;
    Long low=occupied.floor(x.ms),high=occupied.ceiling(x.ms);
    boolean close=(low!=null&&x.ms-low<gap)||(high!=null&&high-x.ms<gap);
    if(!close){occupied.add(x.ms);hits.add(new Hit(x.ms,(float)(.13+.14*Math.min(1,(x.score-3)/10))));}
   }
   hits.sort(Comparator.comparingLong(Hit::ms));return List.copyOf(hits);
  }
 }
 static float zoom(List<Hit> ordered,double ms){
  float gain=0;
  for(Hit hit:ordered){
   double t=ms-hit.ms;if(t<0)break;if(t>=420)continue;
   double env=t<34?t/34:t<72?1:Math.pow(1-(t-72)/348,2);
   gain=Math.max(gain,(float)(env*hit.boost));
  }
  return 1f+gain;
 }
}
