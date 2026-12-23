package com.andrikmetal.eyelocal;

import java.nio.*;
import java.nio.file.*;
import java.util.*;

/** Host probe for a developer-supplied real clip. Simulates face misses ONLY; no visibility claims
 * about Android FaceDetector, vendor MediaCodec, or real-time speed. Expects FFmpeg RGB + mono PCM. */
public final class ShortsFixture148 {
 static byte[] rgb; static long durationMs;
 static ShortsComposition.Image read(long ms){
  int size=ShortsComposition.COLS*ShortsComposition.ROWS,idx=(int)Math.min(rgb.length/(size*3)-1,Math.round(ms*.02));
  int[] pix=new int[size];for(int i=0;i<size;i++){int p=(idx*size+i)*3;pix[i]=(rgb[p]&255)<<16|(rgb[p+1]&255)<<8|rgb[p+2]&255;}
  return new ShortsComposition.Image(ms,pix,1,0);
 }
 public static void main(String[] args)throws Exception{
  rgb=Files.readAllBytes(Path.of(args[0]));byte[] pcm=Files.readAllBytes(Path.of(args[1]));
  double aspect=Double.parseDouble(args[2]);long start=Long.parseLong(args[3]);
  durationMs=Math.min(60_000,Math.min(pcm.length/64,Math.round(rgb.length/(72d*40*3)*50)));
  if(durationMs<350)throw new IllegalArgumentException("Clip too short");
  long[] times=ShortsFraming.times(durationMs);var map=new TreeMap<Long,ShortsComposition.Image>();
  for(long time:times)map.put(time,read(time));
  for(int pass=0;pass<2;pass++){var images=new ArrayList<>(map.values());int added=0;
   for(int i=1;i<images.size()&&added<24;i++){var a=images.get(i-1);var b=images.get(i);
    if(b.ms()-a.ms()>=245&&ShortsComposition.cut(a,b)){long t=(a.ms()+b.ms())/2;map.put(t,read(t));added++;}}}
  var plan=ShortsComposition.plan(new ArrayList<>(map.values()),aspect);
  FloatBuffer fb=ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer();float[] audio=new float[fb.remaining()];fb.get(audio);
  var detector=new ShortsPunch.Detector(start,durationMs);
  // Same overlapping 975 ms windows / 500 ms hops as AudioMarkerPcm; final
  // substantially complete windows get zero-padding by AudioMarkerResampler.
  int offset=0;while(offset+15600<=audio.length){
   detector.add(start+offset/16,Arrays.copyOfRange(audio,offset,offset+15600));offset+=8000;
  }
  if(audio.length-offset>=12000)detector.add(start+offset/16,Arrays.copyOfRange(audio,offset,offset+15600));
  var hits=detector.finish();
  int[] counts=new int[3];
  for(var v:plan.views())counts[v.width()>.99?2:v.width()>ShortsFraming.ASPECT/aspect+.001?1:0]++;
  System.err.println("Analyzed "+durationMs+" ms; full-height / square / whole-plan keys = "+Arrays.toString(counts));
  System.err.println("Source-synchronous punches ("+hits.size()+"): "+hits);
  System.out.println("time_ms,center,width,scale_x,scale_y,translate_x,punch");
  for(int t=0;t<durationMs;t+=40){var v=plan.at(t);var m=ShortsFraming.transform(aspect,v);
   System.out.printf(Locale.US,"%d,%.5f,%.5f,%.5f,%.5f,%.5f,%.5f%n",t,v.center(),v.width(),m.sx(),m.sy(),m.tx(),ShortsPunch.zoom(hits,t));}
 }
}
