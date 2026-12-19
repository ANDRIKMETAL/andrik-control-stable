package com.andrikmetal.eyelocal;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.CancellationSignal;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.provider.MediaStore;
import java.io.*;
import java.util.UUID;
import java.util.function.LongConsumer;

/** Saves a new local media copy; incomplete MediaStore entries are never published. */
final class VpsMediaDownload {
 record Result(Uri uri,String name){}
 private static final Uri DOWNLOADS=MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
 private static final String[] COPY_COLUMNS={MediaStore.MediaColumns.OWNER_PACKAGE_NAME,
  MediaStore.MediaColumns.RELATIVE_PATH,MediaStore.MediaColumns.DISPLAY_NAME,
  MediaStore.MediaColumns.MIME_TYPE,MediaStore.MediaColumns.SIZE,MediaStore.MediaColumns.IS_PENDING,
  MediaStore.MediaColumns.IS_TRASHED};
 private VpsMediaDownload(){}
 /** Accept only an individual published download owned by this app in its VPS output folder. */
 static Result lookup(Context c,Uri uri){
  if(uri==null)return null;
  try{
   long id=android.content.ContentUris.parseId(uri);
   if(id<=0||!android.content.ContentUris.withAppendedId(DOWNLOADS,id).equals(uri))return null;
   try(android.database.Cursor row=c.getContentResolver().query(uri,COPY_COLUMNS,null,null,null)){
    if(row!=null&&row.moveToFirst()&&VpsReadPolicy.publishedCopy(row.getString(0),c.getPackageName(),
      row.getString(1),row.getString(2),row.getString(3),row.getLong(4),row.getInt(5)!=0,row.getInt(6)!=0)){
     return new Result(uri,row.getString(2));
    }
   }
  }catch(RuntimeException inaccessible){}
  return null;
 }
 static boolean matchesVideo(Context c,Uri uri,String name){
  Result found=lookup(c,uri);return found!=null&&found.name().equals(name)&&VpsReadPolicy.video(name);
 }
 static Result save(Context c,PhoneSftp transport,PhoneSftp.RemoteFile file,CancellationSignal cancel,LongConsumer progress)throws Exception{
  String mime=VpsReadPolicy.mime(file.name());
  if(mime==null||file.size()<1||file.size()>VpsReadPolicy.MAX_BYTES)throw new IOException("Недоступный формат или размер.");
  cancel.throwIfCanceled();
  long free=new StatFs(Environment.getExternalStorageDirectory().getAbsolutePath()).getAvailableBytes();
  if(free<file.size()+32L*1024*1024)throw new IOException("Не хватает места на телефоне.");
  String name=file.name();
  int dot=name.lastIndexOf('.');
  int chars=Math.min(48,name.codePointCount(0,dot));
  String savedName=name.substring(0,name.offsetByCodePoints(0,chars))+"-VPS-"+UUID.randomUUID().toString().substring(0,8)+name.substring(dot);
  ContentValues values=new ContentValues();
  values.put(MediaStore.MediaColumns.DISPLAY_NAME,savedName);
  values.put(MediaStore.MediaColumns.MIME_TYPE,mime);
  values.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/ANDRIK");
  values.put(MediaStore.MediaColumns.IS_PENDING,1);
  ContentResolver cr=c.getContentResolver();
  Uri result=cr.insert(DOWNLOADS,values);
  if(result==null)throw new IOException("Не удалось создать файл в загрузках.");
  boolean committed=false;
  try{
   long received;
   try(OutputStream target=cr.openOutputStream(result,"w")){
    if(target==null)throw new IOException("Не удалось открыть файл в загрузках.");
    OutputStream limited=new FilterOutputStream(target){
     private final long start=SystemClock.elapsedRealtime();
     private long count;
     @Override public void write(byte[] buffer,int offset,int size)throws IOException{
      count+=size;
      long expected=Math.max(0,count-256*1024)*1000/VpsReadPolicy.RATE;
      long delay;
      while((delay=expected-(SystemClock.elapsedRealtime()-start))>0){
       VpsReadPolicy.check(cancel::isCanceled);
       try{Thread.sleep(Math.min(delay,75));}
       catch(InterruptedException e){Thread.currentThread().interrupt();throw new InterruptedIOException("Загрузка отменена.");}
      }
      VpsReadPolicy.check(cancel::isCanceled);
      out.write(buffer,offset,size);
     }
    };
    received=transport.downloadInput(file,limited,cancel::isCanceled,progress);
    target.flush();
   }
   if(received!=file.size())throw new EOFException("Размер загруженной копии не совпал.");
   cancel.throwIfCanceled();
   ContentValues complete=new ContentValues();complete.put(MediaStore.MediaColumns.IS_PENDING,0);
   if(cr.update(result,complete,null,null)!=1)throw new IOException("Не удалось опубликовать копию.");
   committed=true;
   return new Result(result,savedName);
  }finally{
   if(!committed){try{cr.delete(result,null,null);}catch(RuntimeException ignored){}}
  }
 }
}
