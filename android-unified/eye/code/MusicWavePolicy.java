package com.andrikmetal.eyelocal;

import java.util.Arrays;

final class MusicWavePolicy {
 static final int BUCKET_MS=40;
 record Audition(long from,long to){}
 static final class Envelope {
  private final float[] peaks;
  private final long first,end;
  Envelope(float[] peaks,long first,long end){this.peaks=peaks;this.first=first;this.end=end;}
  long first(){return first;}
  long end(){return end;}
  float peak(long from,long to){
   long a=Math.max(first,from),b=Math.min(to,end);
   if(a>=b||peaks.length==0)return 0;
   int start=(int)(a/BUCKET_MS),last=(int)((b-1)/BUCKET_MS);
   float max=0;for(int i=start;i<=last&&i<peaks.length;i++)max=Math.max(max,peaks[i]);
   return max;
  }
 }
 static final class Capture {
  private final float[] peaks=new float[(int)(MontagePolicy.MAX_MS/BUCKET_MS)];
  void accept(long timestampUs,double peak){
   if(timestampUs<0||timestampUs>=MontagePolicy.MAX_MS*1000||!Double.isFinite(peak)||peak<0)return;
   int i=(int)(timestampUs/(BUCKET_MS*1000));
   peaks[i]=Math.max(peaks[i],(float)Math.min(1,peak));
  }
  Envelope finish(long first,long end){
   long b=Math.min(MontagePolicy.MAX_MS,Math.max(0,end));
   long a=Math.min(b,Math.max(0,first));
   return new Envelope(Arrays.copyOf(peaks,(int)((b+BUCKET_MS-1)/BUCKET_MS)),a,b);
  }
 }
 static long sourceAt(long projectMs,long delay,long duration){
  if(projectMs<delay||delay<0||duration<=0)return -1;
  long offset=projectMs-delay;return offset>=duration?-1:offset;
 }
 static Audition around(long at,long length){
  if(at<0||at>=length)return null;
  long from=Math.max(0,at-1000),to=Math.min(length,at+3000);
  return to>from?new Audition(from,to):null;
 }
}
