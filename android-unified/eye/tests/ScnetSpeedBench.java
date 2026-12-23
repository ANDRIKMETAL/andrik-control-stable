package com.andrikmetal.eyelocal;
import java.io.*;
public class ScnetSpeedBench {
 public static void main(String[] args)throws Exception{
  File in=new File(args[1]),dir=new File(args[2]);dir.mkdirs();
  File[] out=new File[4];for(int i=0;i<4;i++)out[i]=new File(dir,i+".pcm");
  boolean fast=args.length<4||Boolean.parseBoolean(args[3]);long begin=System.nanoTime();long[] prev={begin};
  ScnetSeparator.separate(new File(args[0]),in,in.length()/8,out,()->false,()->{},(d,n)->{
   long now=System.nanoTime();System.out.printf("%d/%d %.3fs%n",d,n,(now-prev[0])/1e9);prev[0]=now;},fast);
  System.out.printf("total %.3f s%n",(System.nanoTime()-begin)/1e9);
 }
}
