package com.andrikmetal.eyelocal;

import java.io.File;
import java.util.*;

/** Immutable edit list, on the same integer stereo-frame clock as the decoder.
 * Clip payload is a reference to a private, immutable PCM source, never the source URI. */
final class StemEdits {
 enum Kind {MUTE, FADE_IN, FADE_OUT}
 static final int CAP=256, EDGE=132;
 static void lane(int lane){if(lane<0||lane>=StemMix.LANES)throw new IllegalArgumentException("Выбери дорожку.");}
 static void range(long a,long b){if(a<0||a>=b||b>StemMix.MAX)throw new IllegalArgumentException("Выдели отрезок в пределах 15 минут.");}
 record Region(int lane,long from,long to,Kind kind){
  Region{StemEdits.lane(lane);range(from,to);Objects.requireNonNull(kind);}
  double factor(long t){
   if(t<from||t>=to)return 1;
   long n=to-from, i=t-from;
   if(kind==Kind.FADE_IN)return n==1?0:i/(double)(n-1);
   if(kind==Kind.FADE_OUT)return n==1?0:(n-1-i)/(double)(n-1);
   long edge=Math.min(EDGE,(n-1)/2);
   if(edge<=0)return 0;
   return Math.max(0,1.0-Math.min(i,n-1-i)/(double)edge);
  }
 }
 record Clip(File file,long start,long length,byte[] peaks){
  Clip{Objects.requireNonNull(file);if(start<0||length<=0||start>StemMix.MAX-length||peaks==null||peaks.length!=StemMix.BINS)
    throw new IllegalArgumentException("Повреждён фрагмент.");peaks=peaks.clone();}
  public byte[] peaks(){return peaks.clone();}
  boolean available(){long bytes=file.length();return file.isFile()&&bytes%8==0&&bytes/8>=start+length;}
 }
 record Placed(int lane,long at,Clip clip){
  Placed{StemEdits.lane(lane);Objects.requireNonNull(clip);if(at<0||at>StemMix.MAX-clip.length())throw new IllegalArgumentException("Фрагмент выходит за пределы 15 минут.");}
 }
 record Plan(List<Region> regions,List<Placed> clips){
  static final Plan EMPTY=new Plan(List.of(),List.of());
  Plan{regions=List.copyOf(regions);clips=List.copyOf(clips);if(regions.size()+clips.size()>CAP)throw new IllegalArgumentException("До 256 правок в одном миксе.");}
  boolean empty(){return regions.isEmpty()&&clips.isEmpty();}
  boolean affects(int lane){for(Region r:regions)if(r.lane==lane)return true;for(Placed c:clips)if(c.lane==lane)return true;return false;}
  Plan region(Region r){var next=new ArrayList<>(regions);if(next.contains(r)){if(r.kind!=Kind.MUTE)return this;next.remove(r);}else next.add(r);return new Plan(next,clips);}
  Plan paste(Placed p){var next=new ArrayList<>(clips);next.add(p);return new Plan(regions,next);}
  Plan withoutLane(int lane){return new Plan(regions.stream().filter(r->r.lane!=lane).collect(java.util.stream.Collectors.toUnmodifiableList()),clips.stream().filter(p->p.lane!=lane).collect(java.util.stream.Collectors.toUnmodifiableList()));}
  long laneEnd(int lane,long base){for(Placed p:clips)if(p.lane==lane)base=Math.max(base,p.at+p.clip.length);return base;}
  long end(long base){for(Placed p:clips)base=Math.max(base,p.at+p.clip.length);return base;}
  Set<File> refs(){Set<File> files=new HashSet<>();for(Placed p:clips)files.add(p.clip.file);return files;}
 }
}
