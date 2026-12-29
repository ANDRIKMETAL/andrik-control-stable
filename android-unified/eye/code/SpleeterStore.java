package com.andrikmetal.eyelocal;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

/**
 * Five pinned ONNX graphs. The app reads in a stable output order regardless of listing order.
 * No recording, project data, or tracking identifier is sent. Never infer from an unverified file.
 */
final class SpleeterStore {
 private SpleeterStore(){}
 static final long TOTAL=98_311_836L;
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
   Path p=root.resolve(i==STEMS.length?".spleeter-import.part":name(i));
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

 /** Verify all local weights before invoking ONNX. Never fetch, repair, or delete automatically. */
 static File[] ensure(File filesDir,BooleanSupplier cancel,ScnetModelStore.Progress progress)throws IOException {
  return ensure(filesDir,cancel,progress,false);
 }
 static synchronized File[] ensure(File filesDir,BooleanSupplier cancel,ScnetModelStore.Progress progress,boolean ignored)throws IOException {
  File[] files=new File[STEMS.length];long complete=0;
  for(int i=0;i<STEMS.length;i++){
   File dst=files[i]=path(filesDir,i);
   if(!valid(dst,i,cancel))
    throw new IOException("Модель Spleeter неполная или повреждена. Импортируй все пять ONNX-файлов в меню «Модели разделения».");
   complete+=SIZES[i];if(progress!=null)progress.bytes(complete);
  }
  check(cancel);return files;
 }
 // Import one exact pinned graph at a time; user can select any order or retry individual graphs.
 static synchronized void importModel(File filesDir,InputStream input,BooleanSupplier cancel,ScnetModelStore.Progress progress)throws IOException{
  File modelDir=dir(filesDir);
  if(!modelDir.isDirectory()&&!modelDir.mkdirs())throw new IOException("Не удалось открыть папку модели Spleeter.");
  long max=0;for(long size:SIZES)max=Math.max(max,size);
  if(modelDir.getUsableSpace()<max+4L*1024*1024)throw new IOException("Недостаточно места для модели Spleeter.");
  File tmp=new File(modelDir,".spleeter-import.part");
  Files.deleteIfExists(tmp.toPath());Files.createFile(tmp.toPath());
  try{
   long count=0,last=0;byte[] b=new byte[65536];
   try(OutputStream out=new BufferedOutputStream(new FileOutputStream(tmp))){
    for(int n;(n=input.read(b))!=-1;){check(cancel);if((count+=n)>max)throw new IOException("Неверный размер ONNX-файла.");
     out.write(b,0,n);if(progress!=null&&count-last>=524288){progress.bytes(count);last=count;}}
   }
   for(int i=0;i<STEMS.length;i++)if(count==SIZES[i]&&valid(tmp,i,cancel)){
    check(cancel);Files.move(tmp.toPath(),path(filesDir,i).toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    return;
   }
   throw new IOException("ONNX-файл не совпадает с проверенным набором Spleeter.");
  }finally{tmp.delete();}
 }
}
