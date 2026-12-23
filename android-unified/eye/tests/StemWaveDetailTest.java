package com.andrikmetal.eyelocal;
import java.io.*;
import java.nio.file.*;
import java.util.concurrent.CancellationException;
public final class StemWaveDetailTest {
 public static void main(String[] args)throws Exception{
  File dir=Files.createTempDirectory("detail-wave").toFile();
  try{
   File f=new File(dir,"part-test.pcm");try(DataOutputStream d=new DataOutputStream(new FileOutputStream(f))){
    for(int i=0;i<StemWaveDetail.FRAMES*2+10;i++){d.writeFloat(i==50?.8f:0);d.writeFloat(i==StemWaveDetail.FRAMES+70?-.5f:i==StemWaveDetail.FRAMES*2?.25f:0);}
   }
   byte[] peak=StemWaveDetail.get(f,()->false);if(peak.length!=3||(peak[0]&255)!=204||(peak[1]&255)!=128||(peak[2]&255)!=64)throw new AssertionError();
   if(!java.util.Arrays.equals(peak,StemWaveDetail.get(f,()->false)))throw new AssertionError("cache");
   File cache=new File(dir,"part-test.pcm.wave20");if(!cache.isFile())throw new AssertionError("missing sidecar");
   try(RandomAccessFile r=new RandomAccessFile(cache,"rw")){r.setLength(1);}
   if(!java.util.Arrays.equals(peak,StemWaveDetail.get(f,()->false)))throw new AssertionError("repair");
   try{StemWaveDetail.get(f,()->true);throw new AssertionError("cancel");}catch(CancellationException expected){}
   if(!f.delete())throw new AssertionError();StemWaveDetail.prune(dir);if(cache.exists())throw new AssertionError("orphan cache");
   System.out.println("PASS: real 20ms stereo peaks, cached re-open, corruption recovery, cancel, orphan cleanup");
  }finally{for(File f:dir.listFiles())f.delete();dir.delete();}
 }
}
