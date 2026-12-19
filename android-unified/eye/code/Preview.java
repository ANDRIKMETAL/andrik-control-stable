package com.andrikmetal.eyelocal;
import android.graphics.*;
import android.app.AlertDialog;
import android.content.*;
import android.provider.MediaStore;
import android.os.Bundle;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.*;
public class Preview extends Home {
 Bitmap image;
 public void onCreate(Bundle b){
  super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  image=Eye.picture;Eye.picture=null;if(image==null){finish();return;}
  base();line("Кадр · сеанс завершён",20,Color.WHITE);
  line("Кадр пока только в памяти. Распознавание текста выполняется на телефоне. Фото, сохранённое в галерею, может синхронизироваться с облаком.",14,0xffbed7eb);
  add("Прочитать текст на телефоне",0xff14344c,()->ocr(null,image));
  add("Сохранить в Pictures/ANDRIK",0xff006758,()->new AlertDialog.Builder(this)
   .setTitle("Сохранить снимок в галерею?")
   .setMessage("Проверь, что на снимке нет личных данных. Галерея может синхронизироваться с облаком.")
   .setNegativeButton("Отмена",null).setPositiveButton("Сохранить",(d,i)->save()).show());
  add("Закрыть без сохранения",0xff273b54,this::finish);
  ImageView v=new ImageView(this);v.setAdjustViewBounds(true);v.setImageBitmap(image);list.addView(v);
 }
 void save(){
  ContentResolver cr=getContentResolver();Uri u=null;
  try{
   ContentValues c=new ContentValues();c.put("display_name","EYE_"+System.currentTimeMillis()+".png");c.put("mime_type","image/png");c.put("relative_path","Pictures/ANDRIK");c.put("is_pending",1);
   u=cr.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),c);if(u==null)throw new IOException();
   try(OutputStream o=cr.openOutputStream(u)){if(!image.compress(Bitmap.CompressFormat.PNG,100,o))throw new IOException();}
   c.clear();c.put("is_pending",0);if(cr.update(u,c,null,null)!=1)throw new IOException();
   Toast.makeText(this,"Сохранено в Pictures/ANDRIK",Toast.LENGTH_LONG).show();finish();
  }catch(Exception e){if(u!=null)cr.delete(u,null,null);Toast.makeText(this,"Ошибка сохранения",Toast.LENGTH_LONG).show();}
 }
 protected void onDestroy(){image=null;super.onDestroy();}
}
