package com.andrikmetal.eyelocal;
import java.io.*;
import java.util.*;
/** Run on actual SCNet four PCM stems (drums,bass,other,vocals). This program never writes them. */
public final class StemRealEdit150 {
 static final int R=StemMix.RATE;
 static final long A=12L*R,B=14L*R;
 static final StemMix.Levels LEVELS=new StemMix.Levels(new float[6],new boolean[6],-1);
 static float[] excerpt(File[] files,StemEdits.Plan plan,int lane,long from,long to)throws Exception{
  float[] result=new float[(int)(to-from)*2],block=new float[StemMix.BLOCK*2];int used=0;
  try(StemMix.Reader reader=new StemMix.Reader(files,from,plan)){
   while(used<result.length){
    int n=lane<0?reader.read(block,LEVELS,false):reader.readLane(block,lane,to);if(n==0)break;
    int count=Math.min(n*2,result.length-used);System.arraycopy(block,0,result,used,count);used+=count;
   }
  }
  if(used!=result.length)throw new AssertionError("short read");return result;
 }
 static void write(File f,float[] a,float[] b)throws IOException{
  try(DataOutputStream d=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(f)))){
   for(float[] arr:new float[][]{a,b})for(float v:arr)d.writeFloat(v);}
 }
 public static void main(String[] args)throws Exception{
  File dir=new File(args[0]);File[] files=new File[6];files[0]=new File(dir,"3.pcm");files[2]=new File(dir,"0.pcm");files[3]=new File(dir,"1.pcm");files[5]=new File(dir,"2.pcm");
  var empty=StemEdits.Plan.EMPTY;var muted=empty.region(new StemEdits.Region(0,A,B,StemEdits.Kind.MUTE));
  long from=10L*R,to=16L*R;
  float[] base=excerpt(files,empty,-1,from,to),edit=excerpt(files,muted,-1,from,to);
  float[] vocal=excerpt(files,empty,0,from,to),vocalEd=excerpt(files,muted,0,from,to);
  float[] drums=excerpt(files,empty,2,from,to),drumsEd=excerpt(files,muted,2,from,to);
  if(!Arrays.equals(drums,drumsEd))throw new AssertionError("drums changed");
  double energy=0,after=0;int samples=0;for(int i=0;i<base.length;i++){
   long t=from+i/2;boolean outside=t<A||t>=B;if(outside&&Float.floatToIntBits(base[i])!=Float.floatToIntBits(edit[i]))throw new AssertionError("changed outside selection "+t);
   if(t>=A+441&&t<B-441){energy+=vocal[i]*vocal[i];after+=vocalEd[i]*vocalEd[i];samples++;}
  }
  if(energy<=0||after!=0)throw new AssertionError("mute failed");
  write(new File(args[1]),base,edit);
  System.out.printf("PASS actual SCNet stems: %d interior vocal samples=%g after mute; original vocal RMS %.6f; drums bit-identical; mixed output bit-identical outside [12,14) seconds%n",samples,after,Math.sqrt(energy/samples));
 }
}
