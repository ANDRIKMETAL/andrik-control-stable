package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

public final class AudioCutTrackTest {
 public static void main(String[] args){
  var before=AudioCutTrack.single(7000);
  var split=AudioCutTrack.split(before,0,1800);
  equal(before,List.of(s(0,7000)));
  equal(split,List.of(s(0,1800),s(1800,7000)));
  var trimmed=AudioCutTrack.trim(split,1,1600,6400,7000);
  equal(trimmed,List.of(s(0,1800),s(1600,6400)));
  var reordered=AudioCutTrack.move(trimmed,1,0);
  equal(reordered,List.of(s(1600,6400),s(0,1800)));
  equal(AudioCutTrack.move(reordered,0,1),trimmed);
  equal(AudioCutTrack.delete(reordered,0),List.of(s(0,1800)));
  equal(AudioCutTrack.fit(reordered,4900,50),List.of(s(1600,6400),s(0,50))); // Render-only short last slice.
  equal(AudioCutTrack.fit(reordered,7500,500),reordered); // No music fill/loop.
  equal(AudioCutTrack.fit(before,600_000,0),before);
  equal(AudioCutTrack.duration(reordered),6600);
  equal(AudioCutTrack.sourceAt(reordered,49,50),-1);
  equal(AudioCutTrack.sourceAt(reordered,50,50),1600);
  equal(AudioCutTrack.sourceAt(reordered,4849,50),6399);
  equal(AudioCutTrack.sourceAt(reordered,4850,50),0);
  equal(AudioCutTrack.sourceAt(reordered,6650,50),-1);
  equal(AudioCutTrack.join(split,0),before);
  equal(AudioCutTrack.encode(reordered),"1600,6400;0,1800");
  equal(AudioCutTrack.decode(AudioCutTrack.encode(reordered)),reordered);
  equal(AudioCutTrack.decode(null),List.of());
  equal(AudioCutTrack.decode(""),List.of());
  var huge=AudioCutTrack.single(Long.MAX_VALUE/1000);
  equal(AudioCutTrack.decode(AudioCutTrack.encode(huge)),huge);
  reject(()->AudioCutTrack.split(before,0,99));
  reject(()->AudioCutTrack.split(before,0,6901));
  reject(()->AudioCutTrack.delete(before,0));
  reject(()->AudioCutTrack.join(reordered,0));
  reject(()->AudioCutTrack.trim(before,0,300,7001,7000));
  reject(()->AudioCutTrack.validate(reordered,6399));
  reject(()->AudioCutTrack.decode("0,100;"));
  reject(()->AudioCutTrack.decode("+0,100"));
  reject(()->AudioCutTrack.decode("1,100"));
  reject(()->AudioCutTrack.decode("0,9223372036854776"));
  reject(()->AudioCutTrack.fit(before,600_001,0));
  reject(()->AudioCutTrack.fit(before,100,100));
  reject(()->AudioCutTrack.move(split,0,2));
  var many=new ArrayList<AudioCutTrack.Span>();
  for(int i=0;i<AudioCutTrack.MAX_PIECES;i++)many.add(s(i*250,i*250+250));
  equal(AudioCutTrack.decode(AudioCutTrack.encode(many)),many);
  reject(()->AudioCutTrack.split(many,0,125));
  many.add(s(6000,6250));
  reject(()->AudioCutTrack.encode(many));
  System.out.println("AudioCutTrackTest passed");
 }
 private static AudioCutTrack.Span s(long from,long to){return new AudioCutTrack.Span(from,to);}
 private static void equal(Object a,Object b){if(!a.equals(b))throw new AssertionError(a+" != "+b);}
 private static void equal(long a,long b){if(a!=b)throw new AssertionError(a+" != "+b);}
 private static void reject(Runnable r){
  try{r.run();throw new AssertionError("Expected validation");}catch(IllegalArgumentException ok){}
 }
}
