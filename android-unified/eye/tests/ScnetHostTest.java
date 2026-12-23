package com.andrikmetal.eyelocal;
import java.io.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.security.*;
import java.nio.file.*;
/** Integration test with the real pinned SCNet graph, endian-correct stereo float PCM fixture. */
public final class ScnetHostTest{
 public static void main(String[] args)throws Exception{
  if(args.length!=3)throw new IllegalArgumentException("MODEL PCM OUTPUT_DIR");
  File model=new File(args[0]),in=new File(args[1]),dir=new File(args[2]);if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("out dir");
  long frames=in.length()/8;File[] dst=new File[4];for(int i=0;i<4;i++)dst[i]=File.createTempFile(ScnetSeparator.SOURCES[i],".pcm",dir);
  byte[] hash=MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(in.toPath()));
  if(!ScnetSeparator.validModel(model,()->false))throw new AssertionError("model SHA");
  long t=System.nanoTime();AtomicInteger blocks=new AtomicInteger();
  ScnetSeparator.separate(model,in,frames,dst,()->false,()->{},(done,total)->{blocks.set(done);System.out.println(done+"/"+total);});
  double max=0;boolean nonzero=false;
  try(DataInputStream ref=new DataInputStream(new BufferedInputStream(new FileInputStream(in)))){
   DataInputStream[] data=new DataInputStream[4];try{
    for(int s=0;s<4;s++){if(dst[s].length()!=in.length())throw new AssertionError("length");data[s]=new DataInputStream(new BufferedInputStream(new FileInputStream(dst[s])));}
    for(long i=0;i<frames*2;i++){double sum=0;float r=ref.readFloat();for(DataInputStream f:data){float v=f.readFloat();if(!Float.isFinite(v))throw new AssertionError("nonfinite");sum+=v;nonzero|=v!=0;}max=Math.max(max,Math.abs(sum-r));}
   }finally{for(DataInputStream f:data)if(f!=null)f.close();}
  }
  if(!nonzero||max>2e-6)throw new AssertionError("reconstruction "+max);
  System.out.printf("PASS actual model: %d frames, %d chunks, %.3g max error, %.2fs%n",frames,blocks.get(),max,(System.nanoTime()-t)/1e9);
  for(File f:dst)f.delete();
  AtomicBoolean stop=new AtomicBoolean();AtomicInteger guards=new AtomicInteger();Thread[] timer={null};for(int i=0;i<4;i++)dst[i]=File.createTempFile("cancel",".pcm",dir);
  boolean canceled=false;
  try{ScnetSeparator.separate(model,in,frames,dst,stop::get,()->{if(guards.incrementAndGet()==2){timer[0]=new Thread(()->{try{Thread.sleep(1200);}catch(InterruptedException ignored){}stop.set(true);});timer[0].start();}},(d,n)->{});}
  catch(CancellationException expected){canceled=true;}finally{if(timer[0]!=null)timer[0].join();}
  if(!canceled)throw new AssertionError("cancel not observed");
  for(File f:dst)if(f.exists())throw new AssertionError("incomplete derivative retained");
  if(!java.util.Arrays.equals(hash,MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(in.toPath()))))throw new AssertionError("source changed");
  System.out.println("PASS asynchronous cancellation, no partial output, unchanged original");
  for(String row:Files.readAllLines(Path.of("/proc/self/status")))if(row.startsWith("VmHWM"))System.out.println(row);
 }
}
