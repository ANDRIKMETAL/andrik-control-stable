package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.provider.MediaStore;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Android owns the Files drawer. Keep Gallery reachable in the app on every supported device. */
final class ClipSourcePicker {
 private ClipSourcePicker(){}
 static Intent gallery(int slots){
  if(android.os.Build.VERSION.SDK_INT<33)return files(slots);
  Intent i=new Intent(MediaStore.ACTION_PICK_IMAGES).setType("video/*")
   .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
  if(slots>1){
   int cap=Math.min(slots,MediaStore.getPickImagesMaxLimit());
   if(cap>1)i.putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX,cap);
  }
  return i;
 }
 static Intent files(int slots){
  return new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
   .setType("video/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,slots>1)
   .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
 }
 static void show(Home home,int galleryCode,int filesCode,int slots,Runnable cancel){
  if(slots<1)return;
  var box=new LinearLayout(home);box.setOrientation(LinearLayout.VERTICAL);
  int gap=Home.px(home,10);box.setPadding(gap*2,gap,gap*2,0);
  var row=new LinearLayout(home);row.setGravity(Gravity.CENTER);box.addView(row,new LinearLayout.LayoutParams(-1,-2));
  var note=new TextView(home);note.setPadding(0,gap,0,0);
  note.setText((slots>1?"Выбери до "+slots+" видео.":"Выбери одно видео.")+(android.os.Build.VERSION.SDK_INT<33?" На этой версии Android галерея открывается через системный выбор файлов.":""));box.addView(note);
  var dialog=new AlertDialog.Builder(home).setTitle("Откуда добавить видео?").setView(box)
    .setNegativeButton("Отмена",(d,n)->cancel.run()).create();
  dialog.setOnCancelListener(d->cancel.run());
  for(boolean fromGallery:new boolean[]{true,false}){
   String label=fromGallery?"Галерея":"Файлы";
   Button button=Home.button(home,label,fromGallery?Home.MAIN_ACTION:Home.CARD,()->{
    try{
     boolean nativeGallery=fromGallery&&android.os.Build.VERSION.SDK_INT>=33;
     home.startActivityForResult(nativeGallery?gallery(slots):files(slots),nativeGallery?galleryCode:filesCode);
     dialog.dismiss();
    }catch(ActivityNotFoundException|SecurityException ex){
     note.setText(fromGallery?"Галерея недоступна на этом устройстве. Нажми «Файлы».":"Файлы недоступны на этом устройстве. Нажми «Галерея».");
     note.announceForAccessibility(note.getText());
    }
   });
   var lp=new LinearLayout.LayoutParams(0,-2,1);if(!fromGallery)lp.setMarginStart(gap);
   row.addView(button,lp);
  }
  dialog.show();
 }
}
