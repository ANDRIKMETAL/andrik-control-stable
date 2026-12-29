package com.andrikmetal.eyelocal;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.CancellationSignal;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

/** Read-only direct children of the selected local Android folder. */
final class LocalMediaScan {
 static final int MAX_ROWS=4096, MAX_ENTRIES=500;
 private static final String[] FIELDS={Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,
  Document.COLUMN_MIME_TYPE,Document.COLUMN_SIZE,Document.COLUMN_LAST_MODIFIED};
 record Entry(Uri uri,String name,long size,long modified){}
 record Result(List<Entry> entries,boolean truncated){}
 private LocalMediaScan(){}
 static boolean localFolder(Uri tree){
  if(!LatestClip.localFolder(tree)||tree.getPathSegments().size()!=2)return false;
  try{
   String id=DocumentsContract.getTreeDocumentId(tree);
   int split=id.indexOf(':');return split>0&&MediaLibraryOrder.validPath(id.substring(split+1));
  }catch(IllegalArgumentException ex){return false;}
 }
 static boolean isChild(Uri tree,Uri doc){
  if(!localFolder(tree)||doc==null||!"content".equals(doc.getScheme())||!tree.getAuthority().equals(doc.getAuthority())||
    doc.getQuery()!=null||doc.getFragment()!=null||doc.getPathSegments().size()!=4||!DocumentsContract.isTreeUri(doc))return false;
  try{
   String folder=DocumentsContract.getTreeDocumentId(tree);
   return folder.equals(DocumentsContract.getTreeDocumentId(doc))&&MediaLibraryOrder.direct(folder,DocumentsContract.getDocumentId(doc));
  }catch(IllegalArgumentException ex){return false;}
 }
 static Result scan(Context context,Uri tree,CancellationSignal cancel)throws IOException{
  if(!localFolder(tree))throw new SecurityException("Выбери папку в локальной памяти телефона.");
  ContentResolver resolver=context.getContentResolver();
  cancel.throwIfCanceled();
  String folder=DocumentsContract.getTreeDocumentId(tree);
  Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,folder);
  ArrayList<Entry> entries=new ArrayList<>();HashSet<String> seen=new HashSet<>();
  int rows=0;boolean truncated=false;
  try(Cursor c=resolver.query(children,FIELDS,null,null,null,cancel)){
   if(c==null)throw new IOException("Не удалось прочитать папку.");
   int idIndex=c.getColumnIndexOrThrow(FIELDS[0]),nameIndex=c.getColumnIndexOrThrow(FIELDS[1]),
    typeIndex=c.getColumnIndexOrThrow(FIELDS[2]),sizeIndex=c.getColumnIndex(FIELDS[3]),dateIndex=c.getColumnIndex(FIELDS[4]);
   for(;;){
    cancel.throwIfCanceled();
    if(!c.moveToNext())break;
    if(++rows>MAX_ROWS){truncated=true;break;}
    String id=c.getString(idIndex),rawName=c.getString(nameIndex),type=c.getString(typeIndex);
    if(!MediaLibraryOrder.direct(folder,id)||!video(type,rawName))continue;
    long size=number(c,sizeIndex),modified=number(c,dateIndex);
    if(size==0)continue;
    String name=displayName(rawName);
    if(name.isEmpty()||!seen.add(id))continue;
    if(entries.size()>=MAX_ENTRIES){truncated=true;break;}
    Uri uri=DocumentsContract.buildDocumentUriUsingTree(tree,id);
    entries.add(new Entry(uri,name,size,modified>0?modified:-1));
   }
  }catch(IllegalArgumentException ex){throw new IOException("Не удалось прочитать список видео.",ex);}
  cancel.throwIfCanceled();
  return new Result(List.copyOf(entries),truncated);
 }
 private static long number(Cursor c,int column){
  if(column<0||c.getType(column)!=Cursor.FIELD_TYPE_INTEGER)return -1;
  return Math.max(-1,c.getLong(column));
 }
 private static boolean video(String type,String name){
  if(type==null||name==null||Compat166.blank(name))return false;
  String mime=type.toLowerCase(Locale.ROOT);
  String n=name.toLowerCase(Locale.ROOT);
  return mime.startsWith("video/")&&mime.length()>6||("application/octet-stream".equals(mime)&&
   (n.endsWith(".mp4")||n.endsWith(".mov")||n.endsWith(".m4v")||n.endsWith(".webm")||n.endsWith(".mkv")));
 }
 private static String displayName(String raw){
  StringBuilder out=new StringBuilder();
  for(int pos=0,kept=0;pos<raw.length()&&kept<180;){
   int ch=raw.codePointAt(pos);pos+=Character.charCount(ch);
   if(Character.isISOControl(ch)||ch==0x2028||ch==0x2029||ch>=0x202a&&ch<=0x202e||ch>=0x2066&&ch<=0x2069)continue;
   out.appendCodePoint(ch);kept++;
  }
  return Compat166.strip(out.toString());
 }
}
