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
@Config(sdk={30,31,32,34},qualifiers="w393dp-h760dp-port")
public final class MasteringActivityTest {
 @Test public void autoIsReadyOnFirstVisitAndCanPickTrackDirectly(){
  var prefs=RuntimeEnvironment.getApplication().getSharedPreferences("andrik_mastering",Context.MODE_PRIVATE);
  prefs.edit().clear().apply();
  try(var page=Robolectric.buildActivity(MasteringActivity.class).setup()){
   var screen=page.get();var root=screen.getWindow().getDecorView();
   button(root,"Авто").performClick();
   assertEquals("ANDRIK Signature",find(root,android.widget.Spinner.class,"Профиль").getSelectedItem());
   assertEquals("Сбалансированный",find(root,android.widget.Spinner.class,"Интенсивность").getSelectedItem());
   button(root,"Сделать мастер").performClick();
   var request=shadowOf(screen).getNextStartedActivityForResult();
   assertEquals(Intent.ACTION_OPEN_DOCUMENT,request.intent.getAction());
   assertEquals("audio/*",request.intent.getType());
  }finally{prefs.edit().clear().apply();}
 }
 @Test public void existingProfileAndBypassMaskSurvivePresenceUpgrade(){
  var prefs=RuntimeEnvironment.getApplication().getSharedPreferences("andrik_mastering",Context.MODE_PRIVATE);
  prefs.edit().clear().putInt("slot",0).putInt("tools.0",1<<8)
   .putString("profile.0","1|WAV24|0|320|true|true|false|-12|-1|320|1|-0.8|-0.4|0.15|-16|1.22|3500|-21|0|7200|-22|0.55|1.02|0|0|0.08").apply();
  try(var page=Robolectric.buildActivity(MasteringActivity.class).setup()){
   var root=page.get().getWindow().getDecorView();
   button(root,"Профи").performClick();
   assertFalse(find(root,android.widget.CheckBox.class,"Вокал и гитары · 2,4 кГц").isChecked());
   assertTrue(find(root,android.widget.CheckBox.class,"Мягкая сатурация").isChecked());
   assertFalse(find(root,android.widget.CheckBox.class,"Параметрический эквалайзер").isChecked());
   find(root,android.widget.CheckBox.class,"Вокал и гитары · 2,4 кГц").setChecked(true);
   find(root,android.widget.EditText.class,"Присутствие, дБ").setText("1,7");
   button(root,"+  Сохранение профиля").performClick();button(root,"Сохранить настройки профиля").performClick();
   var saved=MasterPresets.decode(prefs.getString("profile.0",null),null);
   assertEquals(1.7,saved.dsp().presenceDb(),.0001);
   assertEquals((1<<9)|(1<<8),prefs.getInt("tools.0",-1));
  }finally{prefs.edit().clear().apply();}
 }
 @Test public void opensFromSoundAndUsesSeparateDocumentAndTreePickers(){
  RuntimeEnvironment.setFontScale(1.7f);
  try(var home=Robolectric.buildActivity(Home.class).setup()){
   home.get().showPanel("sound");
   Button entry=button(home.get().getWindow().getDecorView(),"Улучшить одну песню");
   assertNotNull(entry);entry.performClick();
   assertEquals(MasteringActivity.class.getName(),shadowOf(home.get()).getNextStartedActivity().getComponent().getClassName());
  }
  try(var page=Robolectric.buildActivity(MasteringActivity.class).setup()){
   View root=page.get().getWindow().getDecorView();
   button(root,"Выбрать трек").performClick();
   var song=shadowOf(page.get()).getNextStartedActivityForResult();
   assertEquals(Intent.ACTION_OPEN_DOCUMENT,song.intent.getAction());
   assertEquals("audio/*",song.intent.getType());
   button(root,"+  Другие инструменты").performClick();button(root,"Выбрать папку с треками").performClick();
   assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE,shadowOf(page.get()).getNextStartedActivityForResult().intent.getAction());
   Button auto=button(root,"Авто");auto.performClick();assertTrue(auto.isSelected());
   assertTrue(button(root,"Сделать мастер").isShown());
   assertFalse(button(root,"Прослушать текущую обработку").isShown());
   button(root,"Профи").performClick();
   assertTrue(button(root,"Прослушать текущую обработку").isShown());
   button(root,"Экспорт MP3, WAV или FLAC").performClick();
   button(root,"+  Экспорт папки и журнал").performClick();assertTrue(button(root,"Экспортировать всю папку").isShown());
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
 @Test public void proEqGraphDragUpdatesFieldsAndPersistsBypassedSettings(){
  Context app=RuntimeEnvironment.getApplication();
  var prefs=app.getSharedPreferences("andrik_mastering",Context.MODE_PRIVATE);
  prefs.edit().clear().apply();
  try(var page=Robolectric.buildActivity(MasteringActivity.class).setup()){
   var screen=page.get();var root=screen.getWindow().getDecorView();
   button(root,"Профи").performClick();
   button(root,"+  Параметрический EQ · точно").performClick();
   var graph=find(root,MasterEqGraph.class,null);
   assertNotNull(graph);assertTrue(graph.isShown());
   var toggle=find(root,android.widget.CheckBox.class,"Параметрический эквалайзер");
   var frequency=find(root,android.widget.EditText.class,"Частота, Гц");
   var gain=find(root,android.widget.EditText.class,"Усиление, дБ");
   assertNotNull(toggle);assertNotNull(frequency);assertNotNull(gain);
   toggle.setChecked(true);
   frequency.setText("1000");gain.setText("0");
   int width=Home.px(screen,330),height=Home.px(screen,140);
   graph.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
    View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
   graph.layout(0,0,width,height);
   graph.draw(new android.graphics.Canvas(android.graphics.Bitmap.createBitmap(width,height,android.graphics.Bitmap.Config.ARGB_8888)));
   float left=Home.px(screen,34),right=width-Home.px(screen,18);
   float center=left+(right-left)*(float)(Math.log(1000d/20)/Math.log(1000));
   float mid=(Home.px(screen,13)+height-Home.px(screen,24))*.5f;
   assertTrue(touch(graph,android.view.MotionEvent.ACTION_DOWN,center,mid));
   assertTrue(touch(graph,android.view.MotionEvent.ACTION_MOVE,center+Home.px(screen,35),mid-Home.px(screen,22)));
   assertTrue(touch(graph,android.view.MotionEvent.ACTION_UP,center+Home.px(screen,35),mid-Home.px(screen,22)));
   double movedHz=Double.parseDouble(frequency.getText().toString()),movedDb=Double.parseDouble(gain.getText().toString());
   assertTrue("Dragged right raises center frequency",movedHz>1300);
   assertTrue("Dragged upward boosts that band",movedDb>3);
   toggle.setChecked(false);
   assertFalse(touch(graph,android.view.MotionEvent.ACTION_DOWN,center,mid));
   button(root,"+  Сохранение профиля").performClick();button(root,"Сохранить настройки профиля").performClick();
   int slot=prefs.getInt("slot",-1);
   assertTrue(slot>=0);
   var saved=MasterPresets.decode(prefs.getString("profile."+slot,null),null);
   assertNotNull(saved);assertEquals(movedHz,saved.dsp().eqHz(),.01);assertEquals(movedDb,saved.dsp().eqDb(),.01);
   assertEquals(0,prefs.getInt("tools."+slot,-1)&1);
  }finally{prefs.edit().clear().apply();}
 }
 private static boolean touch(View view,int action,float x,float y){
  var e=android.view.MotionEvent.obtain(0,0,action,x,y,0);
  try{return view.onTouchEvent(e);}finally{e.recycle();}
 }
 private static <T extends View> T find(View v,Class<T> cls,String description){
  if(cls.isInstance(v)){
   CharSequence label=v instanceof android.widget.CheckBox c?c.getText():v.getContentDescription();
   if(description==null||description.contentEquals(label==null?"":label))return cls.cast(v);
  }
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){
   T found=find(g.getChildAt(i),cls,description);if(found!=null)return found;
  }
  return null;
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
   assertTrue(hasText(root,"Настройка по измерениям без ИИ"));
   assertTrue(hasText(root,"2,4 кГц"));
   var presence=find(root,android.widget.EditText.class,"Присутствие, дБ");
   String first=presence.getText().toString();
   button(root,"Авто").performClick();button(root,"Сделать мастер").performClick();
   waitFor(()->hasText(root,"Обработанная версия готова к сравнению."),root);
   assertEquals("Repeated auto must not process the last result",first,presence.getText().toString());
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
