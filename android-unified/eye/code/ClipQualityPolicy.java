package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Conservative candidates from unsigned 8-bit luma grids. Times are sampled positions, not exact boundaries. */
final class ClipQualityPolicy {
 static final int LIMIT=40;
 enum Kind { BLACK, WHITE, FREEZE, BRIGHTNESS_JUMP }
 record Finding(Kind kind,long startMs,long endMs) {}
 private static final Comparator<Finding> ORDER=Comparator.comparingLong(Finding::startMs).thenComparing(Finding::kind);
 private final long interval;
 private final ArrayList<Finding> found=new ArrayList<>();
 private byte[] prior,anchor;
 private long last=-1,blackStart=-1,whiteStart=-1,freezeStart=-1;
 private double priorMean;
 private boolean priorFlatBoundary,priorTextured,finished,truncated;
 private int blackCount,whiteCount,freezeCount,length;
 ClipQualityPolicy(long sampleIntervalMs){
  if(sampleIntervalMs<1)throw new IllegalArgumentException("interval");
  interval=sampleIntervalMs;
 }
 void gap(){
  if(finished)throw new IllegalStateException("finished");
  emitBlack();emitWhite();emitFreeze();prior=null;
 }
 void accept(long timestampMs,byte[] luma){
  if(finished)throw new IllegalStateException("finished");
  if(timestampMs<0||timestampMs<=last||luma==null||luma.length<16||(length!=0&&length!=luma.length))throw new IllegalArgumentException("sample");
  length=luma.length;
  if(last>=0&&timestampMs-last>interval*1.75)gap();
  long sum=0;int dark=0,light=0;
  for(byte b:luma){int y=b&255;sum+=y;if(y<=24)dark++;if(y>=235)light++;}
  double mean=(double)sum/length;
  double texture=0;
  for(byte b:luma)texture+=Math.abs((b&255)-mean);
  boolean black=mean<=22&&dark>=0.95*length;
  boolean white=mean>=237&&light>=0.95*length;
  boolean textured=texture/length>=5;
  if(black){if(blackCount==0)blackStart=timestampMs;blackCount++;}
  else if(blackCount!=0)emitBlack();
  if(white){if(whiteCount==0)whiteStart=timestampMs;whiteCount++;}
  else if(whiteCount!=0)emitWhite();
  if(!black&&!white&&textured&&prior!=null&&!priorFlatBoundary&&priorTextured&&close(prior,luma)){
   if(anchor!=null&&close(anchor,luma))freezeCount++;
   else{if(anchor!=null)emitFreeze();freezeStart=last;freezeCount=2;anchor=prior;}
  }else if(anchor!=null)emitFreeze();
  if(!black&&!white&&prior!=null&&!priorFlatBoundary&&Math.abs(mean-priorMean)>=56&&coherentShift(prior,luma,mean-priorMean))
   add(Kind.BRIGHTNESS_JUMP,timestampMs,timestampMs);
  prior=luma.clone();priorMean=mean;priorFlatBoundary=black||white;priorTextured=textured;last=timestampMs;
 }
 private void emitBlack(){
  if(blackCount>=2&&last-blackStart>=120)add(Kind.BLACK,blackStart,last);
  blackCount=0;blackStart=-1;
 }
 private void emitWhite(){
  if(whiteCount>=2&&last-whiteStart>=120)add(Kind.WHITE,whiteStart,last);
  whiteCount=0;whiteStart=-1;
 }
 private void emitFreeze(){
  if(freezeCount>=3&&last-freezeStart>=1000)add(Kind.FREEZE,freezeStart,last);
  freezeCount=0;freezeStart=-1;anchor=null;
 }
 private void add(Kind kind,long start,long end){
  found.add(new Finding(kind,start,end));found.sort(ORDER);
  if(found.size()>LIMIT){found.remove(found.size()-1);truncated=true;}
 }
 private static boolean close(byte[] a,byte[] b){
  long total=0;int changed=0;
  for(int i=0;i<a.length;i++){int d=Math.abs((a[i]&255)-(b[i]&255));total+=d;if(d>5)changed++;}
  return total<=1.5*a.length&&changed<=0.015*a.length;
 }
 private static boolean coherentShift(byte[] a,byte[] b,double delta){
  double sign=Math.signum(delta);int aligned=0,consistent=0;
  for(int i=0;i<a.length;i++){
   int d=(b[i]&255)-(a[i]&255);
   if(d*sign>=30)aligned++;
   if(Math.abs(d-delta)<=24)consistent++;
  }
  return aligned>=0.85*a.length&&consistent>=0.65*a.length;
 }
 boolean truncated(){return truncated;}
 List<Finding> finish(){if(!finished){gap();finished=true;}return List.copyOf(found);}
}
