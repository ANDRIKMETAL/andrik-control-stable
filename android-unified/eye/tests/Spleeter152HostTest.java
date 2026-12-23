package com.andrikmetal.eyelocal;
import java.io.*;import java.nio.*;import java.nio.file.*;import java.util.concurrent.*;import java.util.concurrent.atomic.*;
public class Spleeter152HostTest{
 public static void main(String[] args)throws Exception{
  String[] names={"drums","bass","other","vocals","piano"};File[] model=new File[5];for(int i=0;i<5;i++)model[i]=new File(args[0],"spleeter-5stem-"+names[i]+"-logits-fp16.onnx");
  File in=new File(args[1]),dir=new File(args[2]);dir.mkdirs();int count=Integer.parseInt(args[3]);File[] out=new File[count];
  for(int i=0;i<count;i++)out[i]=new File(dir,(count==2?(i==0?"vocals":"accompaniment"):names[i])+".pcm");
  long start=System.nanoTime();AtomicInteger done=new AtomicInteger();SpleeterSeparator.separate(model,in,in.length()/8,out,()->false,()->{},(n,t)->{if(n<=done.getAndSet(n))throw new AssertionError("progress");});
  double sec=(System.nanoTime()-start)*1e-9;long frames=in.length()/8;double err=0;double[] sq=new double[count];int[] progress={0};
  var ds=new DataInputStream[count];for(int i=0;i<count;i++){if(out[i].length()!=in.length())throw new AssertionError("duration");ds[i]=new DataInputStream(new BufferedInputStream(new FileInputStream(out[i]),65536));}
  try(var ref=new DataInputStream(new BufferedInputStream(new FileInputStream(in),65536))){for(long i=0;i<frames*2;i++){
   double sum=0;for(int s=0;s<count;s++){float y=ds[s].readFloat();if(!Float.isFinite(y))throw new AssertionError("nan");sum+=y;sq[s]+=y*y;}err=Math.max(err,Math.abs(sum-ref.readFloat()));}}
  for(var f:ds)f.close();if(err>=1e-6)throw new AssertionError("residual "+err);
  System.out.printf(java.util.Locale.ROOT,"PASS Spleeter-%d stereo 44100; %d frames, %d blocks; wall %.3f s; %.2fx realtime; reconstruction %.3g; RMS",count,frames,SpleeterSeparator.blocks(frames),sec,frames/44100./sec,err);
  for(double energy:sq)System.out.printf(java.util.Locale.ROOT," %.7f",Math.sqrt(energy/(2*frames)));System.out.println();
  if(args.length>4){File[] canceled=new File[count];for(int i=0;i<count;i++)canceled[i]=new File(dir,"cancel-"+i+".pcm");
   AtomicBoolean stop=new AtomicBoolean();try{SpleeterSeparator.separate(model,in,frames,canceled,stop::get,()->{},(n,t)->stop.set(true));throw new AssertionError("not cancelled");}
   catch(CancellationException expect){for(File f:canceled)if(f.exists())throw new AssertionError("partial output");System.out.println("PASS mid-inference cancel: no partial outputs");}}
 }
}
