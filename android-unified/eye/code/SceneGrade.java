package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Device-independent bounded matching. A scene is one clip on the project's timeline. */
final class SceneGrade {
 static final int TAG=1<<20;
 record Sample(double median,double spread,double red,double blue,boolean neutral) {}
 record Grade(int red,int green,int blue,int contrast) {}
 private SceneGrade(){}

 static final class Meter {
  final long[] luma=new long[256];
  long n,neutral;
  double red,blue;
  void add(int pixel){
   int r=pixel>>16&255,g=pixel>>8&255,b=pixel&255;
   int y=(54*r+183*g+19*b+128)>>8;
   // Do not let black letterbox bars or blown highlights determine the look.
   if(y<12||y>247)return;
   luma[y]++;n++;
   int hi=Math.max(r,Math.max(g,b)),lo=Math.min(r,Math.min(g,b));
   if(y>=35&&y<=222&&hi-lo<=Math.min(50,y*.32)){
    neutral++;red+=(r-g)/(double)y;blue+=(b-g)/(double)y;
   }
  }
  Sample finish(){
   return n<96?null:new Sample(percentile(.50),percentile(.85)-percentile(.15),
    neutral==0?0:red/neutral,neutral==0?0:blue/neutral,neutral>=Math.max(32,n/12));
  }
  int percentile(double q){
   long target=Math.max(1,(long)Math.ceil(n*q)),sum=0;
   for(int i=0;i<256;i++){sum+=luma[i];if(sum>=target)return i;}
   return 0;
  }
 }

 static int[] match(List<Sample> samples,boolean[] locked,int percent) {
  if(samples.size()!=locked.length)throw new IllegalArgumentException("Invalid scene list");
  int[] out=new int[samples.size()];Arrays.fill(out,-1);
  List<Sample> all=new ArrayList<>(),anchors=new ArrayList<>();
  for(int i=0;i<samples.size();i++)if(samples.get(i)!=null){
   all.add(samples.get(i));if(locked[i])anchors.add(samples.get(i));
  }
  if(all.size()<2)return out;
  List<Sample> ref=anchors.isEmpty()?all:anchors;
  double exposure=median(ref.stream().mapToDouble(Sample::median).toArray());
  double spread=median(ref.stream().mapToDouble(Sample::spread).toArray());
  double anchorR=median(ref.stream().filter(Sample::neutral).mapToDouble(Sample::red).toArray());
  double anchorB=median(ref.stream().filter(Sample::neutral).mapToDouble(Sample::blue).toArray());
  double strength=Math.min(100,Math.max(0,percent))/100.0;
  for(int i=0;i<out.length;i++){
   Sample s=samples.get(i);
   if(s==null||locked[i])continue;
   // Conservative: leave deliberate darkness, saturated stage lighting and extreme contrast recognizable.
   double lighting=(s.median<42||s.median>214)?.45:1;
   double gain=clamp((exposure/s.median-1)*.6,-.10,.10)*strength*lighting;
   double r=s.neutral&&Double.isFinite(anchorR)?clamp((anchorR-s.red)*.45,-.055,.055)*strength:0;
   double b=s.neutral&&Double.isFinite(anchorB)?clamp((anchorB-s.blue)*.45,-.055,.055)*strength:0;
   double c=spread>=28&&s.spread>=28?clamp((spread/s.spread-1)*.35,-.10,.10)*strength*lighting:0;
   out[i]=pack(step(gain+r),step(gain),step(gain+b),step(c));
  }
  return out;
 }
 private static double median(double[] values){
  if(values.length==0)return Double.NaN;
  Arrays.sort(values);int i=values.length/2;return values.length%2==0?(values[i-1]+values[i])/2:values[i];
 }
 private static int step(double fraction){return (int)Math.round(clamp(fraction,-.12,.12)*100);}
 private static double clamp(double x,double low,double high){return Math.max(low,Math.min(high,x));}
 static int pack(int r,int g,int b,int c){
  if(r==0&&g==0&&b==0&&c==0)return 0;
  return TAG|(r+12)|((g+12)<<5)|((b+12)<<10)|((c+12)<<15);
 }
 static boolean automatic(int code){
  if((code&~(TAG-1))!=TAG)return false;
  for(int i=0;i<20;i+=5)if((code>>>i&31)>24)return false;
  return true;
 }
 static boolean valid(int code){return code>=0&&code<=2||automatic(code);}
 static Grade decode(int code){
  if(!automatic(code))throw new IllegalArgumentException("Invalid scene grade");
  return new Grade((code&31)-12,(code>>5&31)-12,(code>>10&31)-12,(code>>15&31)-12);
 }
}
