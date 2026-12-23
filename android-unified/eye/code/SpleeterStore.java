package com.andrikmetal.eyelocal;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;
import javax.net.ssl.HttpsURLConnection;

/**
 * Five pinned ONNX graphs. The app reads in a stable output order regardless of listing order.
 * No recording, project data, or tracking identifier is sent. Never infer from an unverified file.
 */
final class SpleeterStore {
 private SpleeterStore(){}
 static final long TOTAL=98_311_836L;
 private static final String RELEASE="https://github.com/matthewbae/spleeter-onnx-models/releases/download/spleeter-5stems-onnx-v1/";
 private static final String[] STEMS={"drums","bass","other","vocals","piano"};
 private static final long[] SIZES={19662464L,19662446L,19662448L,19662097L,19662381L};
 private static final String[] SHA={
  "6f9343d65b5d56ba27d4dc0d5df026304c4437802b90d60e615063e56c7d87fe",
  "a06adb692990dd3bb9aabf1cf3068b93036d1f6ae1aba68dc59a2d2230fdc650",
  "9638fb7dbc8a3bdcf28d68dd1a4c0bf57d5af339d434f9ccd53d6f0c0744b039",
  "26b640cfd7f782dbc4a6de0e1f85590ce86529d7c1bff78e4c0fc4551d4d97bd",
  "0c11f8124dc5dfe60229dd8c42c003d195aeae7830c8c7b598a84b29770e2d38"
 };
 private static File dir(File filesDir){return new File(new File(filesDir,"andrik-models"),"spleeter-5stems-onnx-v1");}
 private static String name(int stem){return "spleeter-5stem-"+STEMS[stem]+"-logits-fp16.onnx";}
 static File path(File filesDir,int stem){return new File(dir(filesDir),name(stem));}
 /** UI-only, constant-time hint; ensure() checks every SHA before returning any graph. */
 static boolean installed(File filesDir){
  for(int i=0;i<STEMS.length;i++){File f=path(filesDir,i);if(!regular(f)||f.length()!=SIZES[i])return false;}
  return true;
 }
 /** After user confirmation only. Never recurse and never follow a directory symlink. */
 static synchronized boolean remove(File filesDir){
  Path root=dir(filesDir).toPath();
  if(Files.isSymbolicLink(root)||Files.isSymbolicLink(root.getParent()))return false;
  if(!Files.exists(root,LinkOption.NOFOLLOW_LINKS))return true;
  boolean ok=true;
  for(int i=0;i<=STEMS.length;i++){
   Path p=root.resolve(i==STEMS.length?".spleeter-download.part":name(i));
   try{
    if(!Files.exists(p,LinkOption.NOFOLLOW_LINKS))continue;
    if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)){ok=false;continue;}
    Files.delete(p);
   }catch(IOException|SecurityException e){ok=false;}
  }
  try{Files.deleteIfExists(root);}catch(DirectoryNotEmptyException ignored){/* no ownership of unknown neighbours */}
  catch(IOException|SecurityException e){ok=false;}
  return ok;
 }
 private static boolean regular(File f){return Files.isRegularFile(f.toPath(),LinkOption.NOFOLLOW_LINKS);}
 private static void check(BooleanSupplier cancel){if(cancel.getAsBoolean()||Thread.currentThread().isInterrupted())throw new CancellationException();}
 static boolean valid(File f,int stem,BooleanSupplier cancel)throws IOException{
  check(cancel);
  if(stem<0||stem>=STEMS.length||!regular(f)||f.length()!=SIZES[stem])return false;
  MessageDigest digest;
  try{digest=MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
  byte[] buf=new byte[65536];long count=0;
  try(InputStream in=new BufferedInputStream(new FileInputStream(f))){
   for(int n;(n=in.read(buf))!=-1;){check(cancel);if((count+=n)>SIZES[stem])return false;digest.update(buf,0,n);}
  }
  check(cancel);if(count!=SIZES[stem])return false;
  byte[] raw=digest.digest();
  for(int i=0;i<raw.length;i++){
   String hex=SHA[stem];int b=(Character.digit(hex.charAt(i*2),16)<<4)|Character.digit(hex.charAt(i*2+1),16);
   if((raw[i]&255)!=b)return false;
  }
  return true;
 }
 /** Use only after the user consents to downloading if necessary. */
 static File[] ensure(File filesDir,BooleanSupplier cancel,ScnetModelStore.Progress progress)throws IOException{
  return ensure(filesDir,cancel,progress,true);
 }
 /**
  * Without current download consent, verify local copies only. A damaged blob is removed
  * from this private cache so the next attempt can offer a download instead of retrying it.
  */
 static synchronized File[] ensure(File filesDir,BooleanSupplier cancel,ScnetModelStore.Progress progress,boolean allowNetwork)throws IOException{
  check(cancel);File modelDir=dir(filesDir);
  if(!modelDir.isDirectory()&&!modelDir.mkdirs()&&!modelDir.isDirectory())throw new IOException("Не удалось открыть папку модели Spleeter.");
  // One writer per process; clear only our own fixed staging name after a prior process kill.
  Path stage=new File(modelDir,".spleeter-download.part").toPath();Files.deleteIfExists(stage);
  File[] files=new File[STEMS.length];long complete=0;
  for(int i=0;i<STEMS.length;i++){
   File dst=files[i]=path(filesDir,i);
   boolean cached=valid(dst,i,cancel);
   if(!cached){
    if(!allowNetwork){
     if(Files.exists(dst.toPath(),LinkOption.NOFOLLOW_LINKS))Files.delete(dst.toPath());
     throw new IOException("Модель Spleeter неполная или повреждена. Запусти ещё раз и подтверди загрузку.");
    }
    if(modelDir.getUsableSpace()<SIZES[i]+64L*1024*1024)throw new IOException("Недостаточно места для модели Spleeter.");
    try{
     Files.createFile(stage);
     transfer(i,stage.toFile(),complete,cancel,progress);
     if(!valid(stage.toFile(),i,cancel))throw new IOException("Файл модели Spleeter не прошёл проверку SHA-256.");
     check(cancel);
     Files.move(stage,dst.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    }finally{Files.deleteIfExists(stage);}
   }
   complete+=SIZES[i];if(progress!=null)progress.bytes(complete);
  }
  check(cancel);return files;
 }
 private static void transfer(int i,File tmp,long complete,BooleanSupplier cancel,ScnetModelStore.Progress progress)throws IOException{
  URL url=new URL(RELEASE+name(i));final long limit=System.nanoTime()+600_000_000_000L;
  for(int hop=0;hop<=4;hop++){
   check(cancel);validateUrl(url,hop==0);
   HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
   try{
    c.setInstanceFollowRedirects(false);c.setConnectTimeout(20_000);c.setReadTimeout(15_000);
    c.setUseCaches(false);c.setRequestMethod("GET");c.setDoOutput(false);c.setRequestProperty("Accept-Encoding","identity");
    int status=c.getResponseCode();
    if(status==301||status==302||status==303||status==307||status==308){
     String location=c.getHeaderField("Location");if(location==null||hop==4)throw new IOException("Ошибка перенаправления при загрузке Spleeter.");
     url=new URL(url,location);continue;
    }
    if(status!=200)throw new IOException("Модель Spleeter недоступна, код "+status+".");
    long length=c.getContentLengthLong();
    if(length>=0&&length!=SIZES[i])throw new IOException("Неверный размер модели Spleeter.");
    long count=0,notified=0;byte[] b=new byte[65536];
    try(InputStream in=new BufferedInputStream(c.getInputStream());FileOutputStream os=new FileOutputStream(tmp);OutputStream out=new BufferedOutputStream(os,65536)){
     for(int n;(n=in.read(b))!=-1;){
      check(cancel);if(System.nanoTime()-limit>=0)throw new IOException("Слишком долгая загрузка. Проверь подключение.");
      if((count+=n)>SIZES[i])throw new IOException("Получен лишний объём данных модели.");
      out.write(b,0,n);
      if(progress!=null&&count-notified>=524288&&count<SIZES[i]){progress.bytes(complete+count);notified=count;}
     }
     if(count!=SIZES[i])throw new IOException("Файл модели скачан не полностью.");
     out.flush();os.getFD().sync();
    }
    return;
   }finally{c.disconnect();}
  }
  throw new IOException("Слишком много перенаправлений.");
 }
 static void validateUrl(URL u,boolean first)throws IOException{
  String h=u.getHost();
  boolean allowed=first?"github.com".equalsIgnoreCase(h):"release-assets.githubusercontent.com".equalsIgnoreCase(h)||
   "objects.githubusercontent.com".equalsIgnoreCase(h)||"github-releases.githubusercontent.com".equalsIgnoreCase(h);
  if(!allowed||!"https".equalsIgnoreCase(u.getProtocol())||(u.getPort()!=-1&&u.getPort()!=443)||
     u.getUserInfo()!=null||u.getRef()!=null)throw new IOException("Неподдерживаемый источник модели Spleeter.");
 }
}
