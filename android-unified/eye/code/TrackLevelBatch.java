package com.andrikmetal.eyelocal;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import java.io.*;
import java.util.*;
import java.util.function.BooleanSupplier;

final class TrackLevelBatch {
 static final String DESTINATION=Environment.DIRECTORY_MUSIC+"/ANDRIK/-14 LUFS/";
 record Track(Uri uri,String name){}
 static List<Track> list(Context app,Uri folder,BooleanSupplier canceled)throws IOException{
  if(!"content".equals(folder.getScheme())||!DocumentsContract.isTreeUri(folder))
   throw new IOException("Открой папку через приложение «Файлы».");
  String root=DocumentsContract.getTreeDocumentId(folder);
  Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(folder,root);
  String[] projection={DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE};
  ArrayList<Track> tracks=new ArrayList<>();
  try(Cursor c=app.getContentResolver().query(children,projection,null,null,null)){
   if(c==null)throw new IOException("Не удалось прочитать папку.");
   while(c.moveToNext()){
    TrackLoudness.check(canceled);
    String type=c.getString(2),name=c.getString(1),id=c.getString(0);
    if(id==null||name==null||DocumentsContract.Document.MIME_TYPE_DIR.equals(type))continue;
    if((type!=null&&type.startsWith("audio/"))||
       name.toLowerCase(Locale.ROOT).matches(".*\\.(wav|mp3|m4a|aac|flac|ogg|opus|aif|aiff|amr)$"))
      tracks.add(new Track(DocumentsContract.buildDocumentUriUsingTree(folder,id),name));
   }
  }
  tracks.sort(Comparator.comparing(Track::name,String.CASE_INSENSITIVE_ORDER));
  return tracks;
 }
 static TrackLoudness.Result process(Context app,Track track,BooleanSupplier canceled)throws IOException{
  File raw=File.createTempFile("lufs-src-",".pcm",app.getCacheDir());
  File rendered=null;
  try{
   rendered=File.createTempFile("lufs-out-",".wav",app.getCacheDir());
   TrackLoudness.Meter meter=TrackLevelDecoder.decode(app,track.uri(),raw,canceled);
   TrackLoudness.Result result=TrackLoudness.render(raw,rendered,meter,canceled);
   publish(app.getContentResolver(),track.name(),result,rendered,canceled);
   return result;
  }finally{raw.delete();if(rendered!=null)rendered.delete();}
 }
 private static void publish(ContentResolver resolver,String name,TrackLoudness.Result result,File wav,BooleanSupplier canceled)throws IOException{
  TrackLoudness.check(canceled);
  ContentValues values=new ContentValues();
  values.put(MediaStore.Audio.Media.DISPLAY_NAME,outputName(name,result));
  values.put(MediaStore.Audio.Media.MIME_TYPE,"audio/wav");
  values.put(MediaStore.Audio.Media.RELATIVE_PATH,DESTINATION);
  values.put(MediaStore.Audio.Media.IS_PENDING,1);
  Uri uri=resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),values);
  if(uri==null)throw new IOException("Не удалось создать копию в «Музыке».");
  boolean committed=false;
  try{
   try(InputStream src=new FileInputStream(wav);OutputStream out=resolver.openOutputStream(uri,"w")){
    if(out==null)throw new IOException("Не удалось открыть выходной файл.");
    byte[] b=new byte[65536];int n;
    while((n=src.read(b))!=-1){TrackLoudness.check(canceled);out.write(b,0,n);}
   }
   TrackLoudness.check(canceled);
   values.clear();values.put(MediaStore.Audio.Media.IS_PENDING,0);
   if(resolver.update(uri,values,null,null)!=1)throw new IOException("Не удалось сохранить копию.");
   committed=true;
  }finally{if(!committed){try{resolver.delete(uri,null,null);}catch(RuntimeException ignored){}}}
 }
 private static String outputName(String name,TrackLoudness.Result result){
  int dot=name.lastIndexOf('.');
  if(dot>0)name=name.substring(0,dot);
  name=name.replaceAll("[/\\\\:*?\"<>|\\p{Cntrl}]","_").strip();
  if(name.isEmpty()||name.equals(".")||name.equals(".."))name="Трек";
  if(name.codePointCount(0,name.length())>48)name=name.substring(0,name.offsetByCodePoints(0,48));
  return name+String.format(Locale.ROOT," [%.1f LUFS].wav",result.after());
 }
 private TrackLevelBatch(){}
}
