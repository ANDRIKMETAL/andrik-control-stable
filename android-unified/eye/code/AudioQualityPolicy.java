package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 100 ms RMS/peak checks on decoded interleaved audio, not a reconstruction of source waveform. */
final class AudioQualityPolicy {
 enum Kind { SILENCE, CLIPPING }
 record Finding(Kind kind, long startMs, long endMs) {}
 private static final long WINDOW_US=100_000, SILENCE_US=900_000, CLIPPING_US=200_000;
 private static final int CAP=30;
 private final List<Finding> provisional=new ArrayList<>();
 private long window=-1, firstUs, endUs, lastEndUs=-1, silentStart=-1, silentEnd, clippedStart=-1, clippedEnd;
 private long samples, nearFull;
 private double sumSquares, peak;
 private boolean finished;
 private List<Finding> result;
 void accept(long positionUs,int frameDurationUs,double squares,double framePeak,int channels,int nearFullCount){
  if(finished)throw new IllegalStateException();
  if(positionUs<0||frameDurationUs<1||channels<1||!Double.isFinite(squares)||!Double.isFinite(framePeak))return;
  if(lastEndUs>=0&&positionUs>lastEndUs+40_000){
   flushWindow();flushRuns();window=-1;
  }
  long current=positionUs/WINDOW_US;
  if(current<window)return;
  if(current!=window){
   flushWindow();
   if(window>=0&&current!=window+1)flushRuns();
   window=current;
  }
  if(samples==0)firstUs=positionUs;
  samples+=channels;nearFull+=nearFullCount;sumSquares+=squares;
  peak=Math.max(peak,framePeak);endUs=positionUs+frameDurationUs;lastEndUs=endUs;
 }
 private void flushWindow(){
  if(samples==0)return;
  boolean covered=endUs-firstUs>=75_000;
  boolean silent=covered&&sumSquares/samples<=1e-6&&peak<=0.0032;
  boolean clipped=covered&&nearFull>=12&&nearFull*100>=samples;
  if(silent){
   if(silentStart<0)silentStart=firstUs;
   silentEnd=endUs;
  }else flushSilence();
  if(clipped){
   if(clippedStart<0)clippedStart=firstUs;
   clippedEnd=endUs;
  }else flushClipping();
  samples=0;nearFull=0;sumSquares=0;peak=0;
 }
 private void append(Kind kind,long from,long to){
  // Bound memory independently of clip properties. Silent and clipping runs never overlap.
  if(provisional.size()<CAP)provisional.add(new Finding(kind,from/1000,(to+999)/1000));
 }
 private void flushSilence(){
  if(silentStart>=0&&silentEnd-silentStart>=SILENCE_US)append(Kind.SILENCE,silentStart,silentEnd);
  silentStart=-1;
 }
 private void flushClipping(){
  if(clippedStart>=0&&clippedEnd-clippedStart>=CLIPPING_US-1000)append(Kind.CLIPPING,clippedStart,clippedEnd);
  clippedStart=-1;
 }
 private void flushRuns(){flushSilence();flushClipping();}
 List<Finding> finish(){
  if(!finished){
   flushWindow();flushRuns();
   provisional.sort(Comparator.comparingLong(Finding::startMs));
   result=List.copyOf(provisional);finished=true;
  }
  return result;
 }
}
