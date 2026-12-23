package com.andrikmetal.eyelocal;
import java.io.*;import java.util.*;import java.nio.file.*;
/** PCM regression fixture. Only the chosen lane/time can change. Preview, full render and seek
 * must agree on every sample, including non-block-aligned region and pasted clip boundaries. */
public class StemEdits150Test{
 static int n=24023;static float v(int i,int ch){return (float)((ch==0?.185:.080)*Math.sin(i*.0121)+.190);}
 static float d(int i,int ch){return (float)((ch==0?.053:.071)*Math.cos(i*.021)+.1);}
 static File write(File dir,int lane)throws Exception{File f=new File(dir,"part-"+lane+".pcm");try(DataOutputStream o=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(f)))){
  for(int i=0;i<n;i++)for(int ch=0;ch<2;ch++)o.writeFloat(lane==0?v(i,ch):d(i,ch));}return f;}
 static void eq(double a,double b){if(Math.abs(a-b)>2e-6)throw new AssertionError(a+" != "+b);}
 static float[] render(File[] f,long start,StemEdits.Plan p,boolean audition)throws Exception{
  try(var r=new StemMix.Reader(f,start,p)){float[] out=new float[(int)(r.end-start)*2],b=new float[2048];var l=new StemMix.Levels(new float[6],new boolean[6],-1);
   int pos=0,n;while((n=r.read(b,l,audition))>0){System.arraycopy(b,0,out,pos,n*2);pos+=n*2;}return out;}}
 public static void main(String[] args)throws Exception{
  File dir=Files.createTempDirectory("audio-timeline-test").toFile();File[] sources=new File[6];
  try{sources[0]=write(dir,0);sources[2]=write(dir,2);
   var p=StemEdits.Plan.EMPTY.region(new StemEdits.Region(0,2007,10421,StemEdits.Kind.MUTE));
   int at=n-1141,clipStart=734,length=3067;
   var c=new StemEdits.Clip(sources[2],clipStart,length,new byte[256]);p=p.paste(new StemEdits.Placed(2,at,c));
   float[] mix=render(sources,0,p,false);if(mix.length!=(at+length)*2)throw new AssertionError("length");
   if(!Arrays.equals(mix,render(sources,0,p,true)))throw new AssertionError("preview mismatch");
   for(int i=0;i<at+length;i++)for(int ch=0;ch<2;ch++){
    double vg=1;if(i>=2007&&i<10421)vg=Math.max(0,1.0-Math.min(i-2007,10420-i)/132.);
    double extra=0;if(i>=at&&i<at+length){int j=i-at;extra=d(clipStart+j,ch)*Math.min(1,Math.min(j,length-1-j)/132.);}
    eq(mix[2*i+ch],(i<n?v(i,ch)*vg+d(i,ch):0)+extra);}
   for(int start:new int[]{0,2006,2100,10240,at+60,n,at+length-1}){
    float[] seek=render(sources,start,p,false);if(!Arrays.equals(seek,Arrays.copyOfRange(mix,2*start,mix.length)))throw new AssertionError("seek "+start);}
   var fades=StemEdits.Plan.EMPTY.region(new StemEdits.Region(2,0,5000,StemEdits.Kind.FADE_IN)).region(new StemEdits.Region(2,n-5000,n,StemEdits.Kind.FADE_OUT));
   float[] faded=render(sources,0,fades,false);for(int i=0;i<n;i++){double g=i<5000?i/4999.:i>=n-5000?(n-1-i)/4999.:1;for(int ch=0;ch<2;ch++)eq(faded[i*2+ch],v(i,ch)+g*d(i,ch));}
   if(!p.region(new StemEdits.Region(0,2007,10421,StemEdits.Kind.MUTE)).regions().isEmpty())throw new AssertionError("unmute");
   try{new StemEdits.Placed(4,StemMix.MAX-5,c);throw new AssertionError("size");}catch(IllegalArgumentException expected){}
   System.out.println("PASS: stereo time-local mute, untouched accompaniment, composited paste, extension, boundary gain, per-sample preview/export/seek parity, fades, toggle, bounds.");
  }finally{for(File f:sources)if(f!=null)f.delete();dir.delete();}
 }
}
