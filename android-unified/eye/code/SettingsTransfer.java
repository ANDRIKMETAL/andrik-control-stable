package com.andrikmetal.eyelocal;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.IOException;
import java.util.ArrayList;

public final class SettingsTransfer extends Activity {
 private static final int EXPORT=41, IMPORT=42;
 private boolean busy;
 private SharedPreferences prefs(){return getSharedPreferences("eye8_local",MODE_PRIVATE);}
 @Override protected void onCreate(Bundle state){
  super.onCreate(state);
  if(state!=null&&state.getBoolean("picker"))return;
  new AlertDialog.Builder(this).setTitle("Копия настроек")
   .setMessage("Переносит длину Shorts и до трёх локальных сценариев. Не включает журнал, видео, пароли, доступы к папкам и разрешения.")
   .setItems(new String[]{"Сохранить копию","Восстановить из файла"},(d,i)->openPicker(i==0?EXPORT:IMPORT))
   .setOnCancelListener(d->finish()).show();
 }
 private boolean picker;
 @Override protected void onSaveInstanceState(Bundle state){
  super.onSaveInstanceState(state);state.putBoolean("picker",picker);
 }
 private void openPicker(int code){
  Intent intent=new Intent(code==EXPORT?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT)
   .addCategory(Intent.CATEGORY_OPENABLE).setType(code==EXPORT?"text/plain":"*/*").putExtra(Intent.EXTRA_LOCAL_ONLY,true);
  if(code==EXPORT)intent.putExtra(Intent.EXTRA_TITLE,"ANDRIK-EYE-settings.txt");
  try{startActivityForResult(intent,code);picker=true;}
  catch(ActivityNotFoundException ex){done("Не удалось открыть «Файлы».");}
 }
 private static boolean localDocument(Uri uri){
  if(uri==null||!"content".equals(uri.getScheme())||uri.getQuery()!=null||uri.getFragment()!=null)return false;
  String a=uri.getAuthority();
  return "com.android.externalstorage.documents".equals(a)||"com.android.providers.downloads.documents".equals(a);
 }
 private PortableSettings.Snapshot current(){
  int n=prefs().getInt("seconds",30);
  if(n<5||n>ShortsFraming.MAX_SECONDS||n%5!=0)n=30;
  var result=new ArrayList<String>(PortableSettings.SLOTS);
  for(int i=0;i<PortableSettings.SLOTS;i++){
   String saved=prefs().getString("cmd"+i,"");
   result.add(PortableSettings.exportable(saved)?saved:"");
  }
  return new PortableSettings.Snapshot(n,result);
 }
 @Override protected void onActivityResult(int code,int result,Intent data){
  super.onActivityResult(code,result,data);picker=false;
  if((code!=EXPORT&&code!=IMPORT)||busy)return;
  if(result!=RESULT_OK||data==null){finish();return;}
  Uri uri=data.getData();
  if(!localDocument(uri)){done("Выбери файл во внутренней памяти, не в облаке.");return;}
  busy=true;
  if(code==EXPORT){
   byte[] snapshot=PortableSettings.write(current());
   new Thread(()->{
    try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
     if(out==null)throw new IOException();
     out.write(snapshot);out.flush();
    }catch(Exception ex){runOnUiThread(()->done("Не удалось сохранить копию. Файл может быть пустым."));return;}
    runOnUiThread(()->done("Копия настроек сохранена в выбранное место."));
   },"andrik-settings-export").start();
  }else{
   new Thread(()->{
    PortableSettings.Snapshot snapshot;
    try(InputStream input=getContentResolver().openInputStream(uri)){snapshot=PortableSettings.read(input);}
    catch(Exception ex){runOnUiThread(()->done("Файл настроек не подходит. Ничего не изменилось."));return;}
    runOnUiThread(()->offerImport(snapshot));
   },"andrik-settings-import").start();
  }
 }
 private void offerImport(PortableSettings.Snapshot s){
  if(isFinishing()||isDestroyed())return;
  new AlertDialog.Builder(this).setTitle("Восстановить настройки?")
   .setMessage("Длина Shorts: "+s.seconds()+" с. Допустимых сценариев в копии: "+s.count()+". Заполню только свободные места, существующие сценарии не изменятся. Команды не запустятся.")
   .setPositiveButton("Восстановить",(d,i)->apply(s)).setNegativeButton("Отмена",(d,i)->finish()).setOnCancelListener(d->finish()).show();
 }
 private void apply(PortableSettings.Snapshot s){
  new Thread(()->{
   var preferences=prefs();var editor=preferences.edit().putInt("seconds",s.seconds());
   var current=new ArrayList<String>(PortableSettings.SLOTS);
   for(int i=0;i<PortableSettings.SLOTS;i++)current.add(preferences.getString("cmd"+i,""));
   var merged=PortableSettings.mergedSlots(current,s);
   for(int i=0;i<PortableSettings.SLOTS;i++)if(!current.get(i).equals(merged.get(i))){
    String text=merged.get(i);
    String key="cmd"+i;
    editor.putString(key,text).putString(key+"_type",Brain.parse(text).name());
   }
   boolean ok=editor.commit();
   runOnUiThread(()->done(ok?"Настройки восстановлены. Проверь длину и сценарии.":"Не удалось записать настройки. Проверь их перед повтором."));
  },"andrik-settings-apply").start();
 }
 private void done(String text){if(isDestroyed()||isFinishing())return;Toast.makeText(this,text,Toast.LENGTH_LONG).show();finish();}
}
