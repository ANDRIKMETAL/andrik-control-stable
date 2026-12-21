package com.andrikmetal.eyelocal;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w393dp-h760dp-port")
public final class MasteringActivityTest {
 @Test public void opensFromSoundAndUsesSeparateDocumentAndTreePickers(){
  RuntimeEnvironment.setFontScale(1.7f);
  try(var home=Robolectric.buildActivity(Home.class).setup()){
   home.get().showPanel("sound");
   Button entry=button(home.get().getWindow().getDecorView(),"ANDRIK Mastering Studio");
   assertNotNull(entry);entry.performClick();
   assertEquals(MasteringActivity.class.getName(),shadowOf(home.get()).getNextStartedActivity().getComponent().getClassName());
  }
  try(var page=Robolectric.buildActivity(MasteringActivity.class).setup()){
   View root=page.get().getWindow().getDecorView();
   button(root,"Выбрать трек").performClick();
   var song=shadowOf(page.get()).getNextStartedActivityForResult();
   assertEquals(Intent.ACTION_OPEN_DOCUMENT,song.intent.getAction());
   assertEquals("audio/*",song.intent.getType());
   button(root,"Выбрать папку с треками").performClick();
   assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE,shadowOf(page.get()).getNextStartedActivityForResult().intent.getAction());
   Button auto=button(root,"Авто");auto.performClick();assertTrue(auto.isSelected());
   assertTrue(button(root,"Сделать мастер").isShown());
   assertFalse(button(root,"Прослушать текущую обработку").isShown());
   button(root,"Профи").performClick();
   assertTrue(button(root,"Прослушать текущую обработку").isShown());
   button(root,"Экспорт MP3, WAV или FLAC").performClick();
   assertTrue(button(root,"Экспортировать всю папку").isShown());
  }
 }
 @Test public void savesEditableProfileAndRestoresPersistedSlot(){
  Context app=RuntimeEnvironment.getApplication();
  var prefs=app.getSharedPreferences("andrik_mastering",Context.MODE_PRIVATE);
  prefs.edit().clear().putInt("slot",5).apply();
  try(var page=Robolectric.buildActivity(MasteringActivity.class).setup()){
   var root=page.get().getWindow().getDecorView();
   button(root,"Профи").performClick();
   button(root,"+  Сохранение профиля").performClick();
   Button save=button(root,"Сохранить настройки профиля");
   assertNotNull(save);save.performClick();
   assertEquals(5,prefs.getInt("slot",-1));
   assertEquals(MasterPresets.preset(5),MasterPresets.decode(prefs.getString("profile.5",null),null));
  }finally{prefs.edit().clear().apply();}
 }
 @Test public void autoFromFilesCreatesMeasuredMasterAndReturnsToPlayer()throws Exception{
  Context app=RuntimeEnvironment.getApplication();
  var wav=new java.io.File(app.getCacheDir(),"auto-entry.wav");
  int rate=44100,n=rate;
  try(var out=new java.io.DataOutputStream(new java.io.FileOutputStream(wav))){
   out.writeBytes("RIFF");out.writeInt(Integer.reverseBytes(36+2*n));out.writeBytes("WAVEfmt ");
   out.writeInt(Integer.reverseBytes(16));out.writeShort(Short.reverseBytes((short)1));out.writeShort(Short.reverseBytes((short)1));
   out.writeInt(Integer.reverseBytes(rate));out.writeInt(Integer.reverseBytes(rate*2));
   out.writeShort(Short.reverseBytes((short)2));out.writeShort(Short.reverseBytes((short)16));
   out.writeBytes("data");out.writeInt(Integer.reverseBytes(2*n));
   for(int f=0;f<n;f++)out.writeShort(Short.reverseBytes((short)(5000*Math.sin(2*Math.PI*1000*f/rate))));
  }
  byte[] original=java.nio.file.Files.readAllBytes(wav.toPath());
  var provider=new android.content.ContentProvider(){
   @Override public boolean onCreate(){return true;}
   @Override public android.database.Cursor query(android.net.Uri u,String[] p,String w,String[] a,String o){
    var c=new android.database.MatrixCursor(new String[]{android.provider.OpenableColumns.DISPLAY_NAME});
    c.addRow(new Object[]{wav.getName()});return c;
   }
   @Override public android.os.ParcelFileDescriptor openFile(android.net.Uri u,String m)throws java.io.FileNotFoundException{
    return android.os.ParcelFileDescriptor.open(wav,android.os.ParcelFileDescriptor.MODE_READ_ONLY);
   }
   @Override public String getType(android.net.Uri u){return "audio/wav";}
   @Override public android.net.Uri insert(android.net.Uri u,android.content.ContentValues v){return null;}
   @Override public int delete(android.net.Uri u,String s,String[] a){return 0;}
   @Override public int update(android.net.Uri u,android.content.ContentValues v,String s,String[] a){return 0;}
  };
  var info=new android.content.pm.ProviderInfo();info.authority="andrik.test.master";info.exported=true;provider.attachInfo(app,info);
  org.robolectric.shadows.ShadowContentResolver.registerProviderInternal("andrik.test.master",provider);
  try(var page=Robolectric.buildActivity(MasteringActivity.class).setup()){
   var screen=page.get();View root=screen.getWindow().getDecorView();
   button(root,"Выбрать трек").performClick();
   int request=shadowOf(screen).getNextStartedActivityForResult().requestCode;
   screen.onActivityResult(request,android.app.Activity.RESULT_OK,new Intent().setData(android.net.Uri.parse("content://andrik.test.master/audio")));
   waitFor(()->hasText(root,"Анализ готов:"),root);
   button(root,"Авто").performClick();button(root,"Сделать мастер").performClick();
   waitFor(()->hasText(root,"Обработанная версия готова к сравнению."),root);
   assertTrue(button(root,"Плеер").isSelected());
   assertTrue(hasText(root,"True Peak:"));
   assertArrayEquals(original,java.nio.file.Files.readAllBytes(wav.toPath()));
  }finally{wav.delete();}
 }
 private static void waitFor(java.util.function.BooleanSupplier ready,View root)throws Exception{
  long end=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(12);
  while(System.nanoTime()<end){
   shadowOf(android.os.Looper.getMainLooper()).idle();
   if(ready.getAsBoolean())return;
   Thread.sleep(25);
  }
  var all=new java.util.ArrayList<String>();texts(root,all);
  fail("Expected mastering UI result. Current text: "+all);
 }
 private static void texts(View v,java.util.List<String> values){
  if(v instanceof android.widget.TextView t&&v.isShown())values.add(t.getText().toString());
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++)texts(g.getChildAt(i),values);
 }
 private static boolean hasText(View v,String expected){
  var all=new java.util.ArrayList<String>();texts(v,all);
  return all.stream().anyMatch(x->x.contains(expected));
 }
 private static Button button(View v,String label){
  if(v instanceof Button b&&label.contentEquals(b.getText()))return b;
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){
   Button b=button(g.getChildAt(i),label);if(b!=null)return b;
  }
  return null;
 }
}
