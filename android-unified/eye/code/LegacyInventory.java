package com.andrikmetal.eyelocal;

import android.content.ContentResolver;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.CancellationSignal;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;

import java.io.IOException;

/** Enumerates direct-child metadata in one owner-selected shared folder through Android SAF. */
final class LegacyInventory {
 private static final String[] PROJECTION={
  Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,Document.COLUMN_MIME_TYPE,
  Document.COLUMN_SIZE,Document.COLUMN_LAST_MODIFIED
 };
 private LegacyInventory(){}

 static Intent picker(){
  // No write or persistable flag, no provider-specific direct-path fallback.
  return new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
      .putExtra(Intent.EXTRA_LOCAL_ONLY,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
 }

 static LegacyInventoryPolicy.Target target(Uri tree){
  if(tree==null)return null;
  LegacyInventoryPolicy.Target allowed=LegacyInventoryPolicy.targetTreeUri(tree.toString());
  if(allowed==null||!DocumentsContract.isTreeUri(tree))return null;
  try{
   String id=DocumentsContract.getTreeDocumentId(tree);
   return allowed.documentId().equals(id)
      &&DocumentsContract.buildTreeDocumentUri(LegacyInventoryPolicy.STORAGE_AUTHORITY,id).equals(tree)
      ?allowed:null;
  }catch(IllegalArgumentException badTree){return null;}
 }

 static LegacyInventoryPolicy.Summary scan(ContentResolver resolver,Uri tree,CancellationSignal cancel)
     throws IOException {
  LegacyInventoryPolicy.Target selected=target(tree);
  if(selected==null)throw new IOException("Выбери одну из семи поддерживаемых папок во внутренней памяти.");
  if(cancel!=null)cancel.throwIfCanceled();
  Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,selected.documentId());
  LegacyInventoryPolicy.Accumulator acc=new LegacyInventoryPolicy.Accumulator(selected);
  // A single metadata query. No media streams, file mutation, traversal, or MediaStore fallback.
  try(Cursor c=resolver.query(children,PROJECTION,null,null,null,cancel)){
   if(c==null)throw new IOException("Android не вернул содержимое выбранной папки.");
   int id=c.getColumnIndex(Document.COLUMN_DOCUMENT_ID);
   if(id<0)throw new IOException("Android не вернул идентификаторы файлов выбранной папки.");
   int name=c.getColumnIndex(Document.COLUMN_DISPLAY_NAME);
   int mime=c.getColumnIndex(Document.COLUMN_MIME_TYPE);
   int size=c.getColumnIndex(Document.COLUMN_SIZE);
   int modified=c.getColumnIndex(Document.COLUMN_LAST_MODIFIED);
   while(c.moveToNext()){
    if(cancel!=null)cancel.throwIfCanceled();
    if(!acc.hasRoom())break;
    acc.add(string(c,id),string(c,name),string(c,mime),integer(c,size),integer(c,modified));
   }
  }catch(SecurityException missingReadGrant){
   throw new IOException("Нет доступа к этой папке. Выбери её ещё раз в Android.",missingReadGrant);
  }
  if(cancel!=null)cancel.throwIfCanceled();
  return acc.finish();
 }

 private static String string(Cursor c,int i){return i>=0&&c.getType(i)==Cursor.FIELD_TYPE_STRING?c.getString(i):null;}
 private static long integer(Cursor c,int i){return i>=0&&c.getType(i)==Cursor.FIELD_TYPE_INTEGER?c.getLong(i):-1;}
}
