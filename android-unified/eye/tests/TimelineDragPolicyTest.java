package com.andrikmetal.eyelocal;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.util.List;

public final class TimelineDragPolicyTest{
 public static void main(String[] args)throws Exception{
  var r=new TimelineDragPolicy.Range(1000,2200);
  check(TimelineDragPolicy.trim(3600,r,true,2250).equals(new TimelineDragPolicy.Range(1850,2200)));
  check(TimelineDragPolicy.trim(3600,r,false,-500).equals(new TimelineDragPolicy.Range(1000,1350)));
  check(TimelineDragPolicy.trim(3600,r,false,4500).to()==3600);
  check(TimelineDragPolicy.trim(800000,new TimelineDragPolicy.Range(30000,720000),true,0).from()==120000);
  check(TimelineDragPolicy.insertion(4,0,2,true)==2&&TimelineDragPolicy.insertion(4,3,0,false)==0);
  check(TimelineDragPolicy.insertion(4,1,1,true)==1&&TimelineDragPolicy.insertion(4,1,2,false)==1);
  check(TimelineDragPolicy.offset(3000,3500)==2650&&TimelineDragPolicy.offset(3000,-50)==0);
  check(TimelineDragPolicy.delta(8000,-50,200)==-2000);
  check(TimelineDragPolicy.musicPieces(10000,3000,3000000).equals(List.of(3000000L,3000000L,1000000L)));
  check(TimelineDragPolicy.musicPieces(4000,800,10000000).equals(List.of(3200000L)));
  try{TimelineDragPolicy.musicPieces(600000,1000,350000);throw new AssertionError();}
  catch(IllegalArgumentException expected){}
  File output=PreviewSilence.create(new File(System.getProperty("java.io.tmpdir")),1500,48000,2);
  try{
   byte[] wav=Files.readAllBytes(output.toPath());
   check(wav.length==288044);
   ByteBuffer header=ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN);
   check(header.getInt(24)==48000&&header.getShort(22)==2&&header.getInt(40)==288000);
   for(int i=44;i<wav.length;i++)check(wav[i]==0);
  }finally{output.delete();}
  System.out.println("TIMELINE DRAG POLICY PASS");
 }
 private static void check(boolean ok){if(!ok)throw new AssertionError();}
}
