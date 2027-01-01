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
 static final String V="Movies/ANDRIK/", A="Music/ANDRIK/";
 static class Media extends ContentProvider{
  final ArrayList<Object[]> videos=new ArrayList<>(),sounds=new ArrayList<>();String own;int deletes;Uri lastDeleted;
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
  @Override public int delete(Uri u,String s,String[] a){
   assertNull(s);assertNull(a);long id=ContentUris.parseId(u);deletes++;lastDeleted=u;
   List<Object[]> source=u.getPath().contains("/video/")?videos:sounds;
   return source.removeIf(r->((Number)r[0]).longValue()==id)?1:0;
  }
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
  assertEquals(List.of("ANDRIK_MONTAGE_2_b.mp4","Track · MASTER.mp3","ANDRIK_1_a.mp4","ANDRIK_AUDIO_5_c.m4a","Track · -15 LUFS.wav"),ReadyExports.read(app,100,token).stream().map(ReadyExports.Item::name).toList());
  assertNull(ReadyExports.byId(app,Uri.parse("content://other.app/exports/1"),token));assertNull(ReadyExports.byId(app,ReadyExports.VIDEO,token));
  for(int id:new int[]{6,7,8,9,10,12})assertNull(ReadyExports.byId(app,ContentUris.withAppendedId(ReadyExports.VIDEO,id),token));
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
  AlertDialog d=ShadowAlertDialog.getLatestAlertDialog();assertNotNull(d);assertTrue(d.isShowing());assertNull(d.getListView());
  Button action=button(d.getWindow().getDecorView(),new String[]{"Открыть","Поделиться","На VPS"}[index]);assertNotNull(action);assertTrue(action.performClick());
 }
 @Test public void actualHomeOpenShareAfterRestartAndOfflineVpsAreReadOnly()throws Exception{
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
   action(h,2);until(()->"vps".equals(h.activePanel));assertNull(shadowOf(h).getNextStartedActivity());
  }
 }
 static View described(View v,String hint){
  if(hint.contentEquals(v.getContentDescription()==null?"":v.getContentDescription()))return v;
  if(v instanceof ViewGroup g)for(int j=0;j<g.getChildCount();j++){var found=described(g.getChildAt(j),hint);if(found!=null)return found;}
  return null;
 }
 @Test public void compactRowsHavePreviewAndDeleteWithExplicitConfirmation()throws Exception{
  var m=fixture();var expected=ContentUris.withAppendedId(ReadyExports.VIDEO,2);
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   var h=page.get();h.showPanel("exports");
   String file="ANDRIK_MONTAGE_2_b.mp4";
   until(()->described(h.readyExports,"Превью "+file)!=null);
   View thumb=described(h.readyExports,"Превью "+file);assertTrue(thumb instanceof android.widget.ImageView);
   assertNotNull(((android.widget.ImageView)thumb).getDrawable());assertEquals(Home.px(h,64),thumb.getLayoutParams().width);
   View trash=described(h.readyExports,"Удалить "+file);assertNotNull(trash);assertEquals(Home.px(h,48),trash.getLayoutParams().width);
   thumb.performClick();var actions=ShadowAlertDialog.getLatestAlertDialog();
   assertNotNull(button(actions.getWindow().getDecorView(),"Открыть"));assertNotNull(button(actions.getWindow().getDecorView(),"Поделиться"));assertNotNull(button(actions.getWindow().getDecorView(),"На VPS"));
   button(actions.getWindow().getDecorView(),"Отмена").performClick();assertEquals(0,m.deletes);
   trash.performClick();var ask=ShadowAlertDialog.getLatestAlertDialog();assertEquals(0,m.deletes);ask.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();assertEquals(0,m.deletes);
   trash.performClick();ask=ShadowAlertDialog.getLatestAlertDialog();ask.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
   until(()->described(h.readyExports,"Удалить "+file)==null&&button(h.readyExports,"ANDRIK_1_a.mp4")!=null);
   assertEquals(1,m.deletes);assertEquals(expected,m.lastDeleted);assertEquals(1,m.videos.size());assertEquals(3,m.sounds.size());
  }
 }
 @Test public void deletionRejectsChangedOrUnownedRecordsAndNeverDeletesOutsideExports(){
  Context app=RuntimeEnvironment.getApplication();var m=fixture();var t=new CancellationSignal();
  Uri u=ContentUris.withAppendedId(ReadyExports.VIDEO,1);var original=ReadyExports.byId(app,u,t);assertNotNull(original);
  m.videos.get(0)[4]=90;assertEquals(0,ReadyExports.deleteExact(app,original,t));
  m.videos.get(0)[4]=4;m.videos.get(0)[6]="other.app";assertEquals(0,ReadyExports.deleteExact(app,original,t));
  m.videos.get(0)[6]=m.own;m.videos.get(0)[3]="DCIM/";assertEquals(0,ReadyExports.deleteExact(app,original,t));
  assertEquals(0,m.deletes);
  m.videos.get(0)[3]=V;assertEquals(1,ReadyExports.deleteExact(app,original,t));assertEquals(u,m.lastDeleted);
  assertEquals(0,ReadyExports.deleteExact(app,original,t));assertEquals(1,m.deletes);
 }

}
