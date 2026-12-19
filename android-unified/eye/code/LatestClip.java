package com.andrikmetal.eyelocal;

import android.content.ContentResolver;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.CancellationSignal;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import java.io.IOException;

final class LatestClip {
 private static final int MAX_ROWS=4096;
 private static final String[] FIELDS={Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,Document.COLUMN_MIME_TYPE,Document.COLUMN_LAST_MODIFIED,Document.COLUMN_SIZE};
 record Entry(Uri uri,String name,long modified){}
 private LatestClip(){}

 static Intent picker(){
  return new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
    .putExtra(Intent.EXTRA_LOCAL_ONLY,true);
 }

 static boolean localFolder(Uri tree){
  if(tree==null||!"content".equals(tree.getScheme())||!"com.android.externalstorage.documents".equals(tree.getAuthority())||
    tree.getQuery()!=null||tree.getFragment()!=null||!DocumentsContract.isTreeUri(tree))return false;
  try{
   String id=DocumentsContract.getTreeDocumentId(tree);
   return id.indexOf(':')>0&&id.indexOf(':')<id.length()-1;
  }catch(IllegalArgumentException ex){return false;}
 }

 static Entry find(ContentResolver cr,Uri tree,CancellationSignal cancel)throws IOException{
  if(!localFolder(tree))throw new SecurityException();
  Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));
  String bestId=null,bestName=null;long bestDate=0;boolean unknown=false;int count=0;
  try(Cursor c=cr.query(children,FIELDS,null,null,null,cancel)){
   if(c==null)throw new IOException("Не удалось прочитать папку.");
   while(c.moveToNext()){
    cancel.throwIfCanceled();
    if(++count>MAX_ROWS)throw new IOException("В папке слишком много файлов. Выбери небольшую папку с исходниками.");
    String id=c.getString(0),name=c.getString(1),type=c.getString(2);
    if(id==null||!LatestClipPolicy.video(type,name)||(!c.isNull(4)&&c.getLong(4)==0))continue;
    long modified=c.isNull(3)?0:c.getLong(3);
    if(modified<=0){unknown=true;continue;}
    if(bestId==null||LatestClipPolicy.newer(modified,id,bestDate,bestId)){
     bestId=id;bestName=name;bestDate=modified;
    }
   }
  }
  if(bestId==null||unknown)
   throw new IOException(unknown?"Не у всех клипов есть дата изменения. Выбери исходник вручную.":"В выбранной папке нет готовых видеофайлов.");
  return new Entry(DocumentsContract.buildDocumentUriUsingTree(tree,bestId),bestName,bestDate);
 }
}
