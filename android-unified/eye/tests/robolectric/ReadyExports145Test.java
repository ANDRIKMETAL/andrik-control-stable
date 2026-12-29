package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.content.ContentProvider;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ProviderInfo;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowContentResolver;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class ReadyExports145Test {
 static final String V="Movies/ANDRIK Studio/", A="Music/ANDRIK Studio/";
 static class Media extends ContentProvider{
  final ArrayList<Object[]> videos=new ArrayList<>(),sounds=new ArrayList<>();String own;
  @Override public boolean onCreate(){return true;}
  @Override public Cursor query(Uri u,String[] p,String w,String[] a,String o){return cursor(u,p);}
  @Override public Cursor query(Uri u,String[] p,Bundle args,CancellationSignal signal){return cursor(u,p);}
  Cursor cursor(Uri u,String[] p){
   MatrixCursor m=new MatrixCursor(p);List<Object[]> source=u.getPath().contains("/video/")?videos:sounds;
   long id=-1;try{id=ContentUris.parseId(u);}catch(NumberFormatException ignored){}
   for(Object[] r:source)if(id<0||((Number)r[0]).longValue()==id){
    Object[] data=new Object[p.length];for(int i=0;i<p.length;i++){int n=Arrays.asList(ReadyExports.COL).indexOf(p[i]);if(n>=0)data[i]=r[n];}
    m.addRow(data);
   }return m;
  }
  void add(long id,String n,String mime,String dir,int date,String owner,int size,int pending,int trash){
   (mime.startsWith("video")?videos:sounds).add(new Object[]{id,n,mime,dir,size,date,owner,pending,trash});
  }
  @Override public String getType(Uri u){return u.getPath().contains("/video/")?"video/mp4":"audio/mpeg";}
  @Override public int delete(Uri u,String s,String[] a){throw new AssertionError();}
  @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new AssertionError();}
  @Override public Uri insert(Uri u,ContentValues v){throw new AssertionError();}
 }
 static Media fixture(){
  Context app=RuntimeEnvironment.getApplication();var m=new Media();var i=new ProviderInfo();i.authority="media";i.exported=true;m.attachInfo(app,i);
  ShadowContentResolver.registerProviderInternal("media",m);m.own=app.getPackageName();
  m.add(1,"ANDRIK_1_a.mp4","video/mp4",V,10,m.own,4,0,0);
  m.add(2,"ANDRIK_MONTAGE_2_b.mp4","video/mp4",V,30,m.own,9,0,0);
  m.add(3,"Track · MASTER.mp3","audio/mpeg",A+"MASTERING/",20,m.own,500,0,0);
  m.add(4,"Track · -15 LUFS.wav","audio/wav",A+"-15 LUFS/",5,m.own,399,0,0);
  m.add(5,"ANDRIK_AUDIO_5_c.m4a","audio/mp4",A,6,m.own,500,0,0);
  return m;
 }
 @Test public void restrictsOwnerPublicationDirectoryFormatAndExactContentUris(){
  Context app=RuntimeEnvironment.getApplication();var m=fixture();var token=new CancellationSignal();
  m.add(6,"ANDRIK_ чужой.mp4","video/mp4",V,100,"other.app",4,0,0);
  m.add(7,"ANDRIK_ идёт.mp4","video/mp4",V,100,m.own,4,1,0);
  m.add(8,"ANDRIK_ корзина.mp4","video/mp4",V,100,m.own,4,0,1);
  m.add(9,"ANDRIK_ пуст.mp4","video/mp4",V,100,m.own,0,0,0);
  m.add(10,"ANDRIK_SELFTEST_1.mp4","video/mp4",V,100,m.own,4,0,0);
  m.add(11,"приватный.mp3","audio/mpeg","Download/ANDRIK/",100,m.own,4,0,0);
  m.add(12,"ANDRIK_1.mp4","video/mp4","DCIM/",100,m.own,4,0,0);
  m.add(13,"файл.mp3","audio/mpeg",A+"-15 LUFS/",100,null,4,0,0);
  m.add(14,"файл.txt","audio/mpeg",A+"MASTERING/",100,m.own,4,0,0);
  m.add(15,"ANDRIK_legacy.mp4","video/mp4","Movies/ANDRIK/",100,m.own,4,0,0);
  m.add(16,"legacy.mp3","audio/mpeg","Music/ANDRIK/MASTERING/",100,m.own,4,0,0);
  assertEquals(List.of("ANDRIK_MONTAGE_2_b.mp4","Track · MASTER.mp3","ANDRIK_1_a.mp4","ANDRIK_AUDIO_5_c.m4a","Track · -15 LUFS.wav"),ReadyExports.read(app,100,token).stream().map(ReadyExports.Item::name).collect(java.util.stream.Collectors.toList()));
  assertNull(ReadyExports.byId(app,Uri.parse("content://other.app/exports/1"),token));assertNull(ReadyExports.byId(app,ReadyExports.VIDEO,token));
  for(int id:new int[]{6,7,8,9,10,12,15})assertNull(ReadyExports.byId(app,ContentUris.withAppendedId(ReadyExports.VIDEO,id),token));
  assertNull(ReadyExports.byId(app,ContentUris.withAppendedId(ReadyExports.AUDIO,16),token));
 }
 @Test public void showsAlbumAndStemFilesOnlyUnderExactOwnedStudioFolders(){
  Context app=RuntimeEnvironment.getApplication();var m=fixture();var token=new CancellationSignal();
  String album=A+"MASTERING/ALBUM/AM-20261229-150009-1a2b3c4d/";
  String stems=A+"MASTERING/STEMS/";
  m.add(17,"01.flac","audio/flac",album,50,m.own,500,0,0);
  m.add(18,"vocals.wav","audio/wav",stems,40,m.own,500,0,0);
  m.add(19,"unrelated.flac","audio/flac",album+"private/",100,m.own,500,0,0);
  m.add(20,"foreign.flac","audio/flac",album,100,"other.private.app",500,0,0);
  m.add(21,"old.wav","audio/wav","Music/ANDRIK/MASTERING/STEMS/",100,m.own,500,0,0);
  m.add(22,"pending.wav","audio/wav",stems,100,m.own,500,1,0);
  m.add(23,"wrong.mp3","audio/mpeg",stems,100,m.own,500,0,0);
  m.add(24,"other.flac","audio/flac",A+"MASTERING/ALBUM/other/",100,m.own,500,0,0);
  List<ReadyExports.Item> items=ReadyExports.read(app,100,token);
  assertEquals(7,items.size());assertEquals("01.flac",items.get(0).name());assertEquals("Мастеринг альбома",items.get(0).kind());
  assertEquals("vocals.wav",items.get(1).name());assertEquals("Микшер · партия",items.get(1).kind());
  for(int id:new int[]{17,18})assertNotNull(ReadyExports.byId(app,ContentUris.withAppendedId(ReadyExports.AUDIO,id),token));
  for(int id:new int[]{19,20,21,22,23,24})assertNull(ReadyExports.byId(app,ContentUris.withAppendedId(ReadyExports.AUDIO,id),token));
 }
 static Button button(View v,String firstLine){
  if(v instanceof Button b&&b.getText().toString().split("\n")[0].equals(firstLine))return b;
  if(v instanceof ViewGroup g)for(int j=0;j<g.getChildCount();j++){var b=button(g.getChildAt(j),firstLine);if(b!=null)return b;}
  return null;
 }
 static void until(BooleanSupplier yes)throws Exception{
  long end=System.nanoTime()+6_000_000_000L;while(System.nanoTime()<end){shadowOf(Looper.getMainLooper()).idle();if(yes.getAsBoolean())return;Thread.sleep(12);}fail("Ready files action did not finish");
 }
 static void action(Home h,int index)throws Exception{
  until(()->button(h.readyExports,"Track · MASTER.mp3")!=null);button(h.readyExports,"Track · MASTER.mp3").performClick();
  AlertDialog d=ShadowAlertDialog.getLatestAlertDialog();assertNotNull(d);assertTrue(d.isShowing());var l=d.getListView();
  l.performItemClick(l.getAdapter().getView(index,null,l),index,index);
 }
 @Test public void actualHomeOpenShareAfterRestartIsReadOnlyAndHasNoRemoteAction()throws Exception{
  fixture();Uri src=ContentUris.withAppendedId(ReadyExports.AUDIO,3);
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   var h=page.get();assertTrue(button(h.hub,"Готовые файлы").performClick());assertEquals("exports",h.activePanel);
   action(h,0);until(()->shadowOf(h).peekNextStartedActivity()!=null);var view=shadowOf(h).getNextStartedActivity();
   assertEquals(Intent.ACTION_VIEW,view.getAction());assertEquals(src,view.getData());assertEquals("audio/mpeg",view.getType());assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION,view.getFlags());
  }
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   var h=page.get();assertTrue(button(h.hub,"Готовые файлы").performClick());
   action(h,1);until(()->shadowOf(h).peekNextStartedActivity()!=null);var chooser=shadowOf(h).getNextStartedActivity();assertEquals(Intent.ACTION_CHOOSER,chooser.getAction());
   var share=chooser.getParcelableExtra(Intent.EXTRA_INTENT,Intent.class);assertNotNull(share);assertEquals(Intent.ACTION_SEND,share.getAction());assertEquals(src,share.getParcelableExtra(Intent.EXTRA_STREAM,Uri.class));assertEquals(src,share.getClipData().getItemAt(0).getUri());assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION,share.getFlags());
   until(()->button(h.readyExports,"Track · MASTER.mp3")!=null);button(h.readyExports,"Track · MASTER.mp3").performClick();
   AlertDialog onlyLocal=ShadowAlertDialog.getLatestAlertDialog();
   var choices=onlyLocal.getListView().getAdapter();
   assertEquals(2,choices.getCount());
   assertEquals("Открыть",choices.getItem(0).toString());assertEquals("Поделиться",choices.getItem(1).toString());onlyLocal.dismiss();
   assertNull(shadowOf(h).getNextStartedActivity());
  }
 }
}
