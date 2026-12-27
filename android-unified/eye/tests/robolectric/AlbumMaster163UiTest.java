package com.andrikmetal.eyelocal;

import android.content.*;
import android.content.pm.ProviderInfo;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.widget.TextView;
import android.widget.EditText;
import org.robolectric.shadows.ShadowContentResolver;
import java.io.*;
import java.nio.file.Files;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.Spinner;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="w393dp-h760dp-port")
public final class AlbumMaster163UiTest {
 @Test public void opensDedicatedModeWithSeparateAlbumDefaultsAndPicker(){
  var prefs=RuntimeEnvironment.getApplication().getSharedPreferences("andrik_mastering",Context.MODE_PRIVATE);
  prefs.edit().clear().putInt("slot",5).apply();
  try(var page=Robolectric.buildActivity(MasteringActivity.class).setup()){
   var screen=page.get();var root=screen.getWindow().getDecorView();
   assertTrue(button(root,"ANDRIK ALBUM MASTER").isShown());
   button(root,"ANDRIK ALBUM MASTER").performClick();
   assertTrue(button(root,"Обработать весь альбом").isShown());
   assertEquals("−14 LUFS",spinner(root,"Цель альбома").getSelectedItem());
   assertEquals("−1,5 dBTP",spinner(root,"Потолок True Peak альбома").getSelectedItem());
   assertEquals("WAV 24 бит · мастер",spinner(root,"Формат альбома").getSelectedItem());
   assertTrue((Boolean)check(root,"Сохранить естественную разницу громкости песен").isChecked());
   button(root,"Обработать весь альбом").performClick();
   var request=shadowOf(screen).getNextStartedActivityForResult();
   assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE,request.intent.getAction());
   assertEquals(105,request.requestCode);
   screen.onBackPressed();
   button(root,"Авто").performClick();
   assertEquals(MasterPresets.NAMES[5],spinner(root,"Профиль").getSelectedItem());
  }finally{prefs.edit().clear().apply();}
 }
 @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) public void folderSelectionAndOneButtonAlbumMasterPublishAndReport()throws Exception{
  var app=RuntimeEnvironment.getApplication();
  var prefs=app.getSharedPreferences("andrik_mastering",Context.MODE_PRIVATE);
  prefs.edit().clear().apply();
  File dir=new File(app.getCacheDir(),"album-ui");assertTrue(dir.isDirectory()||dir.mkdirs());
  File a=AlbumMaster163CoreTest.wav(new File(dir,"01 quiet.wav"),.24,.86);
  File b=AlbumMaster163CoreTest.wav(new File(dir,"02 loud.wav"),.65,.23);
  File cover=new File(dir,"cover.png"),individual=new File(dir,"individual.png");
  var red=android.graphics.Bitmap.createBitmap(48,48,android.graphics.Bitmap.Config.ARGB_8888);
  var blue=android.graphics.Bitmap.createBitmap(48,48,android.graphics.Bitmap.Config.ARGB_8888);
  red.eraseColor(0xffff0000);blue.eraseColor(0xff0000ff);
  try(var out=new FileOutputStream(cover)){assertTrue(red.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out));}
  try(var out=new FileOutputStream(individual)){assertTrue(blue.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out));}
  red.recycle();blue.recycle();
  byte[] oa=Files.readAllBytes(a.toPath()),ob=Files.readAllBytes(b.toPath());
  var media=new AlbumMaster163CoreTest.Media(app,dir);
  ContentProvider provider=new ContentProvider(){
   public boolean onCreate(){return true;}
   public Cursor query(Uri u,String[] p,String w,String[] args,String order){
    if("cover".equals(u.getLastPathSegment())||"individual".equals(u.getLastPathSegment())){
     MatrixCursor c=new MatrixCursor(new String[]{android.provider.OpenableColumns.DISPLAY_NAME});
     c.addRow(new String[]{u.getLastPathSegment()+".png"});return c;
    }
    MatrixCursor rows=new MatrixCursor(new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE});
    rows.addRow(new String[]{"a",a.getName(),"audio/wav"});
    rows.addRow(new String[]{"b",b.getName(),"audio/wav"});return rows;
   }
   public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
    File f=switch(u.getLastPathSegment()){case "a"->a;case "cover"->cover;case "individual"->individual;default->b;};
    return ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);
   }
   public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
   public int update(Uri u,ContentValues v,String w,String[] args){throw new UnsupportedOperationException();}
   public int delete(Uri u,String w,String[] args){throw new UnsupportedOperationException();}
   public String getType(Uri u){return "audio/wav";}
  };
  ProviderInfo info=new ProviderInfo();info.authority="album163";provider.attachInfo(app,info);
  ShadowContentResolver.registerProviderInternal("album163",provider);
  try(var page=Robolectric.buildActivity(MasteringActivity.class).setup()){
   var screen=page.get();var root=screen.getWindow().getDecorView();
   button(root,"ANDRIK ALBUM MASTER").performClick();
   button(root,"Выбрать папку альбома").performClick();
   assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE,shadowOf(screen).getNextStartedActivityForResult().intent.getAction());
   screen.onActivityResult(105,android.app.Activity.RESULT_OK,new Intent().setData(Uri.parse("content://album163/tree/root")));
   until(root,"Выбрано: 2 треков");
   assertTrue(button(root,"Обработать весь альбом").isEnabled());
   button(root,"+  Теги и обложки альбома").performClick();
   field(root,"Исполнитель").setText("ANDRIK");
   field(root,"Название альбома").setText("Тест");
   field(root,"Год выпуска").setText("2027");
   field(root,"Жанр").setText("Melodic Metal");
   check(root,"Пронумеровать песни по порядку списка").setChecked(true);
   button(root,"Выбрать обложку альбома").performClick();
   assertEquals(Intent.ACTION_OPEN_DOCUMENT,shadowOf(screen).getNextStartedActivityForResult().intent.getAction());
   screen.onActivityResult(106,android.app.Activity.RESULT_OK,new Intent().setData(Uri.parse("content://album163/cover")));
   until(root,"Общая обложка: cover.png");
   spinner(root,"Отдельная песня").setSelection(1);
   shadowOf(Looper.getMainLooper()).idle();
   button(root,"Индивидуальная обложка песни").performClick();
   screen.onActivityResult(107,android.app.Activity.RESULT_OK,new Intent().setData(Uri.parse("content://album163/individual")));
   until(root,"Обложка: individual.png");
   button(root,"Обработать весь альбом").performClick();
   until(root,"Сохранено 2 из 2");
   assertEquals(2,media.published);
   var savedFiles=new java.util.ArrayList<>(media.files.entrySet());
   savedFiles.sort(java.util.Comparator.comparing(e->e.getKey().toString()));
   for(int i=0;i<2;i++){
    try(var input=new FileInputStream(savedFiles.get(i).getValue())){
     var tags=AlbumTags163.parse(input);
     assertEquals("ANDRIK",tags.first("ARTIST"));assertEquals("Тест",tags.first("ALBUM"));
     assertEquals("2027",tags.first("DATE"));assertEquals("Melodic Metal",tags.first("GENRE"));
     assertEquals((i+1)+"/2",tags.first("TRACKNUMBER"));
     assertArrayEquals(Files.readAllBytes((i==0?cover:individual).toPath()),tags.pics.get(0).bytes());
    }
   }
   String report=prefs.getString("album163.report","");
   assertTrue(report.contains("01 quiet.wav"));assertTrue(report.contains("02 loud.wav"));
   assertTrue(report.contains("dBTP:"));assertTrue(report.contains("LRA:"));assertTrue(report.contains("цель"));
   assertArrayEquals(oa,Files.readAllBytes(a.toPath()));assertArrayEquals(ob,Files.readAllBytes(b.toPath()));
  }finally{prefs.edit().clear().apply();}
 }
 private static void until(View view,String text)throws InterruptedException{
  long until=System.nanoTime()+45_000_000_000L;
  do{
   shadowOf(Looper.getMainLooper()).idle();
   if(contains(view,text))return;
   Thread.sleep(25);
  }while(System.nanoTime()<until);
  fail("UI did not reach: "+text);
 }
 private static boolean contains(View v,String text){
  if(v instanceof TextView t&&t.getText().toString().contains(text))return true;
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++)if(contains(g.getChildAt(i),text))return true;
  return false;
 }
 private static Button button(View v,String name){
  if(v instanceof Button b&&name.contentEquals(b.getText()))return b;
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){Button r=button(g.getChildAt(i),name);if(r!=null)return r;}
  return null;
 }
 private static Spinner spinner(View v,String name){
  if(v instanceof Spinner s&&name.contentEquals(s.getContentDescription()))return s;
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){Spinner r=spinner(g.getChildAt(i),name);if(r!=null)return r;}
  return null;
 }
 private static EditText field(View v,String name){
  if(v instanceof EditText e&&name.contentEquals(e.getContentDescription()))return e;
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){EditText r=field(g.getChildAt(i),name);if(r!=null)return r;}
  return null;
 }
 private static CheckBox check(View v,String name){
  if(v instanceof CheckBox s&&name.contentEquals(s.getText()))return s;
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){CheckBox r=check(g.getChildAt(i),name);if(r!=null)return r;}
  return null;
 }
}
