package com.andrikmetal.eyelocal;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.cert.Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.*;
import javax.net.ssl.HttpsURLConnection;

/** Host-only, actual release files through isolated fake HTTPS. Never accesses the network. */
public class SpleeterStore152Test {
 static final String[] STEM={"drums","bass","other","vocals","piano"};
 static File fixtures;static String fault="";static int requests;
 static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static final class Conn extends HttpsURLConnection{
  final File fixture;final boolean redirect;
  Conn(URL u){super(u);redirect=u.getHost().equals("github.com");fixture=new File(fixtures,u.getPath().substring(u.getPath().lastIndexOf('/')+1));requests++;
   require(redirect||u.getHost().equals("release-assets.githubusercontent.com"),"unexpected host: "+u.getHost());}
  public void connect(){}public void disconnect(){}public boolean usingProxy(){return false;}
  public String getCipherSuite(){return "unused";}public Certificate[] getLocalCertificates(){return null;}public Certificate[] getServerCertificates(){return null;}
  public int getResponseCode(){require("GET".equals(getRequestMethod())&&!getDoOutput(),"download-only");return redirect?302:200;}
  public String getHeaderField(String k){return k.equals("Location")?(fault.equals("redirect")?"https://evil.invalid/asset":"https://release-assets.githubusercontent.com/archives/"+fixture.getName()):null;}
  public long getContentLengthLong(){return fault.equals("too-large")?fixture.length()+1:fixture.length();}
  public InputStream getInputStream()throws IOException{
   InputStream f=new FileInputStream(fixture);if(!fault.equals("bad-digest"))return f;
   return new FilterInputStream(f){boolean first=true;public int read(byte[] b,int at,int len)throws IOException{int n=super.read(b,at,len);if(n>0&&first){b[at]^=1;first=false;}return n;}};
  }
 }
 public static void main(String[] args)throws Exception{
  fixtures=new File(args[0]);Path temp=Files.createTempDirectory("spleeter152test");File home=temp.toFile();
  try{
   URL.setURLStreamHandlerFactory(proto->"https".equals(proto)?new URLStreamHandler(){
    protected URLConnection openConnection(URL u){return new Conn(u);}
   }:null);
   require(!SpleeterStore.installed(home),"new cache");
   for(String error:new String[]{"redirect","too-large","bad-digest"}){
    fault=error;
    try{SpleeterStore.ensure(home,()->false,n->{});throw new AssertionError("fault accepted: "+error);}catch(IOException ok){}
    require(!SpleeterStore.path(home,0).exists(),"published bad graph");
    require(SpleeterStore.path(home,0).getParentFile().list().length==0,"left partial");
   }
   fault="";AtomicBoolean stop=new AtomicBoolean();
   try{SpleeterStore.ensure(home,stop::get,n->stop.set(n>=524288));throw new AssertionError("not cancelled");}
   catch(CancellationException expected){}
   require(SpleeterStore.path(home,0).getParentFile().list().length==0,"partial left on cancellation");
   int before=requests;AtomicLong last=new AtomicLong();
   File[] result=SpleeterStore.ensure(home,()->false,n->{require(n>last.getAndSet(n),"non-monotonic progress");});
   require(requests-before==10&&last.get()==98_311_836L&&last.get()==SpleeterStore.TOTAL,"incomplete download");
   for(int i=0;i<5;i++){
    String expected="spleeter-5stem-"+STEM[i]+"-logits-fp16.onnx";
    require(expected.equals(result[i].getName())&&SpleeterStore.valid(result[i],i,()->false),"wrong graph/order");
   }
   before=requests;require(SpleeterStore.installed(home),"cache not seen");
   require(Arrays.equals(result,SpleeterStore.ensure(home,()->false,null,false)),"offline validation");
   require(requests==before,"cached launch used network");
   try(RandomAccessFile r=new RandomAccessFile(result[2],"rw")){r.seek(175);int b=r.read();r.seek(175);r.write(b^4);}
   require(SpleeterStore.installed(home),"size hint should be cheap");
   try{SpleeterStore.ensure(home,()->false,null,false);throw new AssertionError("tamper accepted");}catch(IOException ok){}
   require(!SpleeterStore.installed(home)&&requests==before,"hash mismatch didn't prompt renewed consent");
   result=SpleeterStore.ensure(home,()->false,null,true);
   require(requests==before+2&&SpleeterStore.valid(result[2],2,()->false),"downloaded more than corrupt graph");
   AtomicInteger checks=new AtomicInteger();
   try{SpleeterStore.ensure(home,()->checks.incrementAndGet()>9,null,false);throw new AssertionError("hash didn't cancel");}catch(CancellationException expected){}
   require(SpleeterStore.installed(home),"hash cancellation discarded valid files");
   Path unknown=result[0].toPath().resolveSibling("my-project.keep");
   Files.writeString(unknown,"preserve");
   require(SpleeterStore.remove(home)&&!SpleeterStore.installed(home),"did not remove model");
   require(Files.readString(unknown).equals("preserve")&&SpleeterStore.remove(home),"removed neighbouring data");
   System.out.println("PASS: fixed order, five SHA-verified FP16 graphs, "+SpleeterStore.TOTAL+" bytes; optional offline and explicit repair; HTTPS redirect allowlist, rejected length/digest, mid-download and mid-hash cancel, clean partials.");
  }finally{try(var files=Files.walk(temp)){for(Path p:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
 }
}
