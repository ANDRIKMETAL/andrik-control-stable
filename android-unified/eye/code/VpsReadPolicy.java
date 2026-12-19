package com.andrikmetal.eyelocal;

import java.io.*;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;

final class VpsReadPolicy {
 static final long MAX_BYTES=1024L*1024*1024, RATE=4L*1024*1024;
 private static final java.util.regex.Pattern COPY=java.util.regex.Pattern.compile(".+-VPS-[0-9a-f]{8}\\.[A-Za-z0-9]+");
 private VpsReadPolicy(){}
 static boolean savedName(String name){
  return name!=null&&mime(name)!=null&&COPY.matcher(name).matches();
 }
 static boolean video(String name){
  String type=mime(name);return type!=null&&type.startsWith("video/");
 }
 static boolean publishedCopy(String owner,String app,String path,String name,String type,long size,boolean pending,boolean trashed){
  return app!=null&&app.equals(owner)&&"Download/ANDRIK/".equals(path)&&savedName(name)
   &&mime(name).equals(type)&&size>0&&size<=MAX_BYTES&&!pending&&!trashed;
 }
 static boolean nameAllowed(String name){
  if(name==null||name.isEmpty()||name.charAt(0)=='.'||!name.equals(name.strip())||name.length()>255)return false;
  if(name.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>255)return false;
  return name.codePoints().allMatch(c->Character.isLetterOrDigit(c)||c==' '||c=='.'||c=='_'||c=='-'||c=='('||c==')');
 }
 static String mime(String name){
  if(!nameAllowed(name))return null;
  int p=name.lastIndexOf('.');
  if(p<=0)return null;
  return switch(name.substring(p+1).toLowerCase(Locale.ROOT)){
   case "mp4","m4v"->"video/mp4";
   case "mov"->"video/quicktime";
   case "mkv"->"video/x-matroska";
   case "webm"->"video/webm";
   case "mp3"->"audio/mpeg";
   case "m4a"->"audio/mp4";
   case "wav"->"audio/wav";
   case "flac"->"audio/flac";
   case "ogg"->"audio/ogg";
   case "jpg","jpeg"->"image/jpeg";
   case "png"->"image/png";
   case "webp"->"image/webp";
   default->null;
  };
 }
 static boolean stopped(BooleanSupplier canceled){return Thread.currentThread().isInterrupted()||canceled!=null&&canceled.getAsBoolean();}
 static void check(BooleanSupplier canceled)throws InterruptedIOException{
  if(stopped(canceled))throw new InterruptedIOException("Операция отменена.");
 }
 static long copy(InputStream input,OutputStream output,long size,BooleanSupplier canceled,LongConsumer progress)throws IOException{
  if(size<0||size>MAX_BYTES)throw new IOException("Файл слишком большой.");
  byte[] buffer=new byte[64*1024];long total=0;
  for(;;){
   check(canceled);int n=input.read(buffer);check(canceled);
   if(n<0)break;
   if(n==0||n>size-total)throw new IOException("Размер файла изменился.");
   output.write(buffer,0,n);total+=n;
   if(progress!=null)progress.accept(total);
  }
  if(total!=size)throw new EOFException("Загрузились не все данные.");
  return total;
 }
}
