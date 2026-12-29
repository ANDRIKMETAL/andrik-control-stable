package com.andrikmetal.eyelocal;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.UUID;
import java.util.function.BooleanSupplier;

final class QuickMp4Import {
 static final long MAX_BYTES=256L*1024*1024;
 private static final long RESERVE=128L*1024*1024;
 record Copy(File file,Uri uri,Film.Meta meta){}
 static boolean isShare(Intent intent){
  if(intent==null)return false;
  String type=intent.getType();
  return Intent.ACTION_SEND.equals(intent.getAction())&&type!=null&&type.startsWith("video/");
 }
 static Uri selectedShare(Intent intent){
  if(!isShare(intent)||(intent.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION)==0)return null;
  try{
   var data=intent.getClipData();
   if(data!=null&&data.getItemCount()!=1)return null;
   Object item=android.os.Build.VERSION.SDK_INT>=33?intent.getParcelableExtra(Intent.EXTRA_STREAM,Uri.class):intent.getParcelableExtra(Intent.EXTRA_STREAM);
   if(item!=null&&!(item instanceof Uri))return null;
   Uri extra=(Uri)item;
   Uri clip=data==null?null:data.getItemAt(0).getUri();
   if(extra!=null&&clip!=null&&!extra.equals(clip))return null;
   return source(extra!=null?extra:clip);
  }catch(RuntimeException bad){return null;}
 }
 static Uri source(Uri uri){
  return uri!=null&&ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())&&uri.getAuthority()!=null
   ?uri:null;
 }
 static Copy stage(Context c,Uri input,BooleanSupplier canceled,long remainingMs)throws Exception{
  if(source(input)==null)throw new IOException("Открой MP4 через «Файлы» или меню «Поделиться».");
  File dir=StudioPhotoProvider.importRoot(c);
  if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Не удалось открыть папку импорта.");
  long available=dir.getUsableSpace()-RESERVE;
  long limit=Math.min(MAX_BYTES,available);
  if(limit<=0)throw new IOException("Для импорта не хватает свободного места.");
  File temp=File.createTempFile("mp4-", ".partial",dir),result=null;
  boolean published=false;
  try{
   long copied=0;
   try(var in=c.getContentResolver().openInputStream(input);var out=new FileOutputStream(temp)){
    if(in==null)throw new IOException("Не удалось прочитать файл.");
    byte[] buffer=new byte[128*1024];
    for(int count;!canceled.getAsBoolean()&&(count=in.read(buffer))!=-1;){
     if(count==0)continue;
     if(copied+count>limit)throw new IOException(limit<MAX_BYTES?"Для импорта не хватает места.":"Быстрый импорт принимает MP4 до 256 МБ.");
     out.write(buffer,0,count);copied+=count;
    }
    out.getFD().sync();
   }
   if(canceled.getAsBoolean())throw new IOException("Импорт отменён.");
   if(copied==0)throw new IOException("Файл пуст.");
   try(var retriever=new MediaMetadataRetriever()){
    retriever.setDataSource(temp.getAbsolutePath());
    String mime=retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE);
    if(!("video/mp4".equals(mime)||"application/mp4".equals(mime))||
       !"yes".equals(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)))
     throw new IOException("Выбери готовый MP4 с видеодорожкой.");
   }catch(RuntimeException invalid){throw new IOException("Android не смог прочитать этот MP4.",invalid);}
   String name=UUID.randomUUID().toString().replace("-","")+".mp4";
   result=new File(dir,name);
   if(!temp.renameTo(result))throw new IOException("Не удалось сохранить копию клипа.");
   Uri uri=StudioPhotoProvider.importUri(c,name);
   Film.Meta meta;
   try{meta=new Film.Meta(c,uri);}
   catch(Exception invalid){throw new IOException("Android не смог прочитать видео после копирования.",invalid);}
   if(meta.ms<350||meta.w>4096||meta.h>4096)throw new IOException("Нужен клип от 0,35 с и до 4096 пикселей по стороне.");
   if(meta.ms>remainingMs)throw new IOException("С этим клипом проект превысит 10 минут. Укороти клип или выбери другой проект.");
   if(canceled.getAsBoolean())throw new IOException("Импорт отменён.");
   published=true;return new Copy(result,uri,meta);
  }finally{
   temp.delete();
   if(!published&&result!=null)result.delete();
  }
 }
}
