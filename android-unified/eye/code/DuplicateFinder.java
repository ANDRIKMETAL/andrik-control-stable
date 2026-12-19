package com.andrikmetal.eyelocal;

import android.content.ContentResolver;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;

import java.io.IOException;

/** Read-only SAF adapter. This class never mutates files, stores grants, or exports results. */
final class DuplicateFinder {
 private static final String[] PROJECTION={
  Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,Document.COLUMN_MIME_TYPE,Document.COLUMN_SIZE
 };
 private DuplicateFinder(){}

 static Intent picker(){return LegacyInventory.picker();}

 static DuplicateFinderPolicy.Summary scan(ContentResolver resolver,Uri tree,CancellationSignal cancel)
     throws IOException {
  LegacyInventoryPolicy.Target selected=LegacyInventory.target(tree);
  if(selected==null)throw new IOException("Выбери одну из семи поддерживаемых папок во внутренней памяти.");
  Runnable check=()->{if(cancel!=null)cancel.throwIfCanceled();};
  check.run();
  DuplicateFinderPolicy policy=new DuplicateFinderPolicy(selected,DuplicateFinderPolicy.DEFAULT);
  Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,selected.documentId());
  try(Cursor c=resolver.query(children,PROJECTION,null,null,null,cancel)){
   if(c==null)throw new IOException("Android не вернул содержимое выбранной папки.");
   int id=c.getColumnIndex(Document.COLUMN_DOCUMENT_ID);
   if(id<0)throw new IOException("Android не вернул идентификаторы файлов выбранной папки.");
   int name=c.getColumnIndex(Document.COLUMN_DISPLAY_NAME);
   int mime=c.getColumnIndex(Document.COLUMN_MIME_TYPE);
   int size=c.getColumnIndex(Document.COLUMN_SIZE);
   while(c.moveToNext()){
    check.run();
    if(!policy.hasRoom())break;
    policy.add(string(c,id),string(c,name),string(c,mime),integer(c,size));
   }
  }catch(SecurityException noRead){
   // Do not surface the provider exception, which may contain a private URI.
   throw new IOException("Нет доступа к этой папке. Выбери её ещё раз в Android.");
  }
  return policy.scan(id->{
   check.run();
   if(!LegacyInventoryPolicy.directChild(selected,id))throw new IOException("Файл вне выбранной папки.");
   Uri doc=DocumentsContract.buildDocumentUriUsingTree(tree,id);
   try{
    ParcelFileDescriptor pfd=resolver.openFileDescriptor(doc,"r",cancel);
    if(pfd==null)throw new IOException("Не удалось прочитать файл.");
    return new ParcelFileDescriptor.AutoCloseInputStream(pfd);
   }catch(SecurityException noRead){throw new IOException("Не удалось прочитать файл.");}
  },check);
 }

 private static String string(Cursor c,int i){return i>=0&&c.getType(i)==Cursor.FIELD_TYPE_STRING?c.getString(i):null;}
 private static long integer(Cursor c,int i){return i>=0&&c.getType(i)==Cursor.FIELD_TYPE_INTEGER?c.getLong(i):-1;}
}
