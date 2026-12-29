package com.andrikmetal.eyelocal;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.*;

/** Host-only: authentic pinned weight files supplied locally, no network. */
public class SpleeterStore152Test {
 static final String[] STEM={"drums","bass","other","vocals","piano"};
 static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static File fixture(File directory,int index){return new File(directory,"spleeter-5stem-"+STEM[index]+"-logits-fp16.onnx");}
 public static void main(String[] args)throws Exception{
  File fixtures=new File(args[0]);Path temp=Files.createTempDirectory("spleeter-offline-test");File home=temp.toFile();
  try{
   require(!SpleeterStore.installed(home),"new cache");
   try{SpleeterStore.ensure(home,()->false,n->{});throw new AssertionError("missing accepted");}catch(IOException ok){}
   try(InputStream f=new FilterInputStream(new FileInputStream(fixture(fixtures,0))){
    boolean first=true;public int read(byte[] b,int at,int len)throws IOException{int n=super.read(b,at,len);if(n>0&&first){b[at]^=1;first=false;}return n;}
   }){
    try{SpleeterStore.importModel(home,f,()->false,null);throw new AssertionError("fault accepted");}catch(IOException ok){}
   }
   require(!SpleeterStore.path(home,0).exists(),"published bad graph");
   require(SpleeterStore.path(home,0).getParentFile().list().length==0,"left partial");
   AtomicBoolean stop=new AtomicBoolean();
   try(InputStream f=new FileInputStream(fixture(fixtures,0))){
    try{SpleeterStore.importModel(home,f,stop::get,n->stop.set(n>=524288));throw new AssertionError("not cancelled");}
    catch(CancellationException expected){}
   }
   require(SpleeterStore.path(home,0).getParentFile().list().length==0,"partial left on cancellation");
   for(int i=4;i>=0;i--)try(InputStream f=new FileInputStream(fixture(fixtures,i))){SpleeterStore.importModel(home,f,()->false,n->{});}
   AtomicLong last=new AtomicLong();
   File[] result=SpleeterStore.ensure(home,()->false,n->{require(n>last.getAndSet(n),"non-monotonic progress");});
   require(last.get()==98_311_836L&&last.get()==SpleeterStore.TOTAL,"incomplete import");
   for(int i=0;i<5;i++){
    String expected=fixture(fixtures,i).getName();
    require(expected.equals(result[i].getName())&&SpleeterStore.valid(result[i],i,()->false),"wrong graph/order");
   }
   require(SpleeterStore.installed(home),"cache not seen");
   require(Arrays.equals(result,SpleeterStore.ensure(home,()->false,null,false)),"offline validation");
   try(RandomAccessFile r=new RandomAccessFile(result[2],"rw")){r.seek(175);int b=r.read();r.seek(175);r.write(b^4);}
   try{SpleeterStore.ensure(home,()->false,null,true);throw new AssertionError("tamper accepted");}catch(IOException ok){}
   require(!SpleeterStore.valid(result[2],2,()->false),"hash mismatch accepted");
   try(InputStream f=new FileInputStream(fixture(fixtures,2))){SpleeterStore.importModel(home,f,()->false,null);}
   require(SpleeterStore.valid(result[2],2,()->false),"repair did not import");
   AtomicInteger checks=new AtomicInteger();
   try{SpleeterStore.ensure(home,()->checks.incrementAndGet()>9,null,false);throw new AssertionError("hash didn't cancel");}catch(CancellationException expected){}
   require(SpleeterStore.installed(home),"hash cancellation discarded valid files");
   Path unknown=result[0].toPath().getParent().resolve("unknown");Files.writeString(unknown,"preserve");
   require(SpleeterStore.remove(home)&&!SpleeterStore.installed(home),"did not remove models");
   require(Files.readString(unknown).equals("preserve")&&SpleeterStore.remove(home),"removed neighbouring data");
   System.out.println("PASS: local import in arbitrary order, five SHA-verified FP16 graphs, "+SpleeterStore.TOTAL+" bytes; rejected digest, mid-import and mid-hash cancel, clean partials.");
  }finally{try(var files=Files.walk(temp)){for(Path p:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
 }
}
