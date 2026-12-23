package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.SeekBar;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w393dp-h780dp-port")
public class MontageVideoPunch154Test {
 private static final String A="content://fixture/a", B="content://fixture/b";
 private static MontagePunch.Analysis source(String uri,long... at){
  var hits=new java.util.ArrayList<MontagePunch.SourceHit>();
  for(long ms:at)hits.add(new MontagePunch.SourceHit(ms,200));
  return new MontagePunch.Analysis(uri,0,10000,List.of(new MontagePunch.Range(1000,7000)),hits,MontagePunch.DEFAULT);
 }
 @Test public void mapsEmbeddedAudioThroughTrimSpeedAndReorder(){
  var scan=new MontageVideoPunch.Analysis(List.of(source(A,1500,3000,6000),source(B,2000,4500)),new MontagePunch.Settings(30,0,350));
  var edits=List.of(new MontageVideoPunch.Piece(A,10000,1000,4000,0,100),
   new MontageVideoPunch.Piece(B,10000,1000,5000,2700,200),
   new MontageVideoPunch.Piece(A,10000,5000,7000,4700,50));
  assertTrue(MontageVideoPunch.covers(scan,edits));
  assertEquals(List.of(500L,2000L,3200L,4450L,6700L),MontageVideoPunch.place(scan,edits).hits());
  assertFalse(MontageVideoPunch.covers(scan,List.of(new MontageVideoPunch.Piece(A,10000,0,4000,0,100))));
  assertFalse(MontageVideoPunch.covers(scan,List.of(new MontageVideoPunch.Piece("content://fixture/new",10000,1000,4000,0,100))));
  var repeat=List.of(new MontageVideoPunch.Piece(A,10000,1000,4000,0,100),new MontageVideoPunch.Piece(A,10000,1000,4000,3000,100));
  assertEquals(List.of(500L,2000L,3500L,5000L),MontageVideoPunch.place(scan,repeat).hits());
 }
 @Test public void serializationUsesRealDraftFormat()throws Exception{
  var a=new MontageVideoPunch.Analysis(List.of(source(A,1500),source(B,2000)),new MontagePunch.Settings(29,1,700));
  Bundle b=new Bundle();b.putBundle("videoPunch154",MontageVideoPunch.save(a));
  assertEquals(a,MontageVideoPunch.restore(MontageDraft.decode(MontageDraft.encode(b)).getBundle("videoPunch154")));
 }
 @Test public void videoWithoutExternalMusicShowsChoiceAndReusesAnalysisWithoutAlteringMix()throws Exception{
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");
   var m=home.montage;
   var d=draft(true);
   var a=new MontageVideoPunch.Analysis(List.of(source(A,1500,3000)),MontagePunch.DEFAULT);
   d.putBundle("videoPunch154",MontageVideoPunch.save(a));
   m.restore(d);
   var grants=MontageProject.class.getDeclaredField("sessionReadable");grants.setAccessible(true);
   ((java.util.Set<String>)grants.get(m)).add(A);
   assertTrue(findButton(m.dock(),"Автоудар").performClick());
   AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
   Spinner source=find(dialog.getWindow().getDecorView(),Spinner.class,"Источник звука");
   assertNotNull(source);assertEquals("Звук из видео",source.getSelectedItem());
   assertEquals("Выбрать отдельный аудиофайл…",source.getAdapter().getItem(1));
   assertEquals("Применить",dialog.getButton(-1).getText());
   SeekBar strength=find(dialog.getWindow().getDecorView(),SeekBar.class,"Сила приближения");strength.setProgress(25);
   dialog.getButton(-1).performClick();
   Bundle result=m.save();assertNull(result.getString("music"));
   assertFalse(result.getBoolean("mixOriginal"));assertFalse(result.getBundle("clip.0").getBoolean("mute"));
   assertEquals(30,MontageVideoPunch.restore(result.getBundle("videoPunch154")).settings().strength());
   assertTrue(findButton(m.dock(),"Автоудар").performClick());
   dialog=ShadowAlertDialog.getLatestAlertDialog();dialog.getButton(-3).performClick();
   Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
   assertNull(m.save().getBundle("videoPunch154"));
   assertTrue(m.top().undo.performClick());assertNotNull(m.save().getBundle("videoPunch154"));
   assertTrue(findButton(m.dock(),"Автоудар").performClick());
   dialog=ShadowAlertDialog.getLatestAlertDialog();source=find(dialog.getWindow().getDecorView(),Spinner.class,"Источник звука");source.setSelection(1);
   dialog.getButton(-1).performClick();
   var picker=Shadows.shadowOf(home).getNextStartedActivityForResult();assertNotNull(picker);
   assertEquals(Intent.ACTION_OPEN_DOCUMENT,picker.intent.getAction());assertEquals("audio/*",picker.intent.getType());
   assertNull(m.save().getString("music")); // import has not happened
  }
 }
 @Test public void silentVideoCanChooseAudioFileAndExistingMusic(){
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");var m=home.montage;
   Bundle d=draft(false);d.putString("music","content://fixture/music");d.putString("musicSourceMs","10000");m.restore(d);
   findButton(m.dock(),"Автоудар").performClick();
   var dialog=ShadowAlertDialog.getLatestAlertDialog();var source=find(dialog.getWindow().getDecorView(),Spinner.class,"Источник звука");
   assertEquals(3,source.getAdapter().getCount());assertEquals("Звук из видео · нет аудио",source.getAdapter().getItem(0));
   assertTrue(source.getAdapter().getItem(1).toString().contains("отдельная дорожка"));
   assertEquals(1,source.getSelectedItemPosition());
   dialog.dismiss();
  }
 }
 private static Bundle draft(boolean audio){
  Bundle d=new Bundle();d.putInt("count",1);d.putInt("selected",0);Bundle c=new Bundle();
  c.putString("uri",A);c.putLong("duration",10000);c.putString("from","1");c.putString("to","4");
  c.putInt("width",1920);c.putInt("height",1080);c.putBoolean("audio",audio);d.putBundle("clip.0",c);return d;
 }
 private static Button findButton(View v,String text){
  if(v instanceof Button b&&text.contentEquals(b.getText()))return b;
  if(v instanceof ViewGroup g)for(int n=0;n<g.getChildCount();n++){var b=findButton(g.getChildAt(n),text);if(b!=null)return b;}return null;
 }
 private static <T extends View>T find(View v,Class<T> cls,String description){
  if(cls.isInstance(v)&&description.equals(v.getContentDescription()))return cls.cast(v);
  if(v instanceof ViewGroup g)for(int n=0;n<g.getChildCount();n++){var b=find(g.getChildAt(n),cls,description);if(b!=null)return b;}return null;
 }
}
