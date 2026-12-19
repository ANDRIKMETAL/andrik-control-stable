package com.andrikmetal.eyelocal;

import java.io.*;
import java.util.ArrayList;
import java.util.Arrays;

public final class VpsReadPolicyTest {
 public static void main(String[] args)throws Exception{
  check(VpsReadPolicy.nameAllowed("Новый клип (1).MP4"));
  check("video/mp4".equals(VpsReadPolicy.mime("Новый клип (1).MP4")));
  check("audio/flac".equals(VpsReadPolicy.mime("Master.flac")));
  check(VpsReadPolicy.mime("setup.apk")==null&&VpsReadPolicy.mime("img.jpg.exe")==null);
  for(String s:new String[]{"../secret","clip*.mp4","hidden?.png","a\\z.mp4","/INPUT/clip.mp4",".part","x [1].mov"," x.mp4","x\n.mp4","x\u202e.jpg","я".repeat(130)})
   check(!VpsReadPolicy.nameAllowed(s));
  String owner="com.andrikmetal.eyelocal.v8.preview",path="Download/ANDRIK/",name="Клип-VPS-0123abcd.MP4";
  check(VpsReadPolicy.video(name)&&VpsReadPolicy.publishedCopy(owner,owner,path,name,"video/mp4",10,false,false));
  check(!VpsReadPolicy.video("Audio-VPS-0123abcd.m4a"));
  check(!VpsReadPolicy.publishedCopy("another.app",owner,path,name,"video/mp4",10,false,false));
  check(!VpsReadPolicy.publishedCopy(owner,owner,"Download/ANDRIK-other/",name,"video/mp4",10,false,false));
  check(!VpsReadPolicy.publishedCopy(owner,owner,path,"Клип.MP4","video/mp4",10,false,false));
  check(!VpsReadPolicy.publishedCopy(owner,owner,path,name,"audio/mp4",10,false,false));
  check(!VpsReadPolicy.publishedCopy(owner,owner,path,name,"video/mp4",0,false,false));
  check(!VpsReadPolicy.publishedCopy(owner,owner,path,name,"video/mp4",10,true,false));
  check(!VpsReadPolicy.publishedCopy(owner,owner,path,name,"video/mp4",10,false,true));
  byte[] bytes=new byte[71_234];Arrays.fill(bytes,(byte)38);
  var progress=new ArrayList<Long>();
  var out=new ByteArrayOutputStream();
  check(VpsReadPolicy.copy(new ByteArrayInputStream(bytes),out,bytes.length,()->false,progress::add)==bytes.length);
  check(Arrays.equals(bytes,out.toByteArray())&&progress.size()==2&&progress.get(1)==bytes.length);
  rejects(()->VpsReadPolicy.copy(new ByteArrayInputStream(bytes),new ByteArrayOutputStream(),bytes.length+1,()->false,null));
  rejects(()->VpsReadPolicy.copy(new ByteArrayInputStream(bytes),new ByteArrayOutputStream(),bytes.length-1,()->false,null));
  rejects(()->VpsReadPolicy.copy(new ByteArrayInputStream(bytes),new ByteArrayOutputStream(),VpsReadPolicy.MAX_BYTES+1,()->false,null));
  var canceled=new ByteArrayOutputStream();
  rejects(()->VpsReadPolicy.copy(new ByteArrayInputStream(bytes),canceled,bytes.length,()->canceled.size()!=0,null));
  check(canceled.size()==64*1024);
  System.out.println("VPS READ POLICY PASS");
 }
 private static void check(boolean ok){if(!ok)throw new AssertionError();}
 interface Action {void run()throws IOException;}
 private static void rejects(Action run){try{run.run();throw new AssertionError();}catch(IOException expected){}}
}
