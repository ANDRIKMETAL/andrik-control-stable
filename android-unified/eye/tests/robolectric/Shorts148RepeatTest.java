package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowMediaMetadataRetriever;
import org.robolectric.shadows.util.DataSource;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w393dp-h780dp-port")
public class Shorts148RepeatTest {
 private static void source(Home h,Uri u,boolean audio){
  var ds=DataSource.toDataSource(h,u);
  ShadowMediaMetadataRetriever.addMetadata(ds,MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH,"1920");
  ShadowMediaMetadataRetriever.addMetadata(ds,MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT,"1080");
  ShadowMediaMetadataRetriever.addMetadata(ds,MediaMetadataRetriever.METADATA_KEY_DURATION,"121790");
  if(audio)ShadowMediaMetadataRetriever.addMetadata(ds,MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO,"yes");
 }
 private static <T extends View> List<T> views(View v,Class<T> cls){
  ArrayList<T> out=new ArrayList<>();if(cls.isInstance(v))out.add(cls.cast(v));
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++)out.addAll(views(g.getChildAt(i),cls));
  return out;
 }
 private static <T extends TextView> T label(View v,Class<T> cls,String text){
  return views(v,cls).stream().filter(x->x.getText().toString().startsWith(text)).findFirst().orElseThrow();
 }
 private static void until(BooleanSupplier yes)throws Exception{
  long end=System.nanoTime()+6_000_000_000L;
  do{shadowOf(Looper.getMainLooper()).idle();if(yes.getAsBoolean())return;Thread.sleep(12);}while(System.nanoTime()<end);
  fail("did not finish reading the original source");
 }
 @Test public void actualResultCardRepeatsFromOriginalWithItsOptionsWithoutExportingOrReopeningPicker() throws Exception{
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   var h=page.get();h.showPanel("shorts");
   shadowOf(h.getSystemService(BatteryManager.class)).setIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY,85);
   Uri original=Uri.parse("content://fixture/original"),first=Uri.parse("content://media/external/video/media/201"),
       second=Uri.parse("content://media/external/video/media/202"),montage=Uri.parse("content://media/external/video/media/203");
   source(h,original,true);
   var replay=label(h.resultPlayer,Button.class,"Повторить");assertEquals(View.GONE,replay.getVisibility());
   // Android's encoder is not simulated. Use the same verified-publication callbacks as a real Short.
   h.showVideoResult(first,36000);
   var recipe=new Film.ShortRecipe(original,64150,100125,3,true,2,true,true);
   h.film.rememberShort(first,recipe);
   assertEquals(View.VISIBLE,replay.getVisibility());assertTrue(replay.performClick());
   until(()->!h.film.busy);
   var editor=ShadowAlertDialog.getLatestAlertDialog();assertNotNull(editor);assertTrue(editor.isShowing());
   View form=editor.getWindow().getDecorView();
   var times=views(form,EditText.class);
   assertEquals("64,15",times.get(0).getText().toString());assertEquals("100,125",times.get(1).getText().toString());
   var spinners=views(form,Spinner.class);
   assertEquals("Правая часть",spinners.get(0).getSelectedItem());assertEquals("Слегка контрастнее",spinners.get(1).getSelectedItem());
   assertTrue(label(form,CheckBox.class,"Весь кадр").isChecked());assertTrue(label(form,CheckBox.class,"Автоудар").isChecked());
   assertTrue(label(form,CheckBox.class,"Размыть").isChecked());
   assertTrue(label(form,Button.class,"Проверить отрезок").performClick());
   var window=ShadowAlertDialog.getLatestAlertDialog();
   var preview=views(window.getWindow().getDecorView(),VideoView.class);
   assertEquals(original.toString(),shadowOf(preview.get(0)).getVideoURIString());window.dismiss();
   times.get(0).setText("80");assertTrue(editor.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled());
   editor.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
   assertEquals(first,h.last);assertNull(h.film.file);assertNull(shadowOf(h).getNextStartedActivityForResult());
   // If a non-export is temporarily played, it never gets the previous clip's settings.
   h.resultPlayer.showResult(original,0);assertEquals(View.GONE,replay.getVisibility());
   h.play();assertEquals(View.VISIBLE,replay.getVisibility());
   h.showVideoResult(second,20000);assertEquals(View.GONE,replay.getVisibility());
   h.film.rememberShort(first,recipe);assertEquals(View.GONE,replay.getVisibility()); // obsolete callback
   h.film.rememberShort(second,new Film.ShortRecipe(original,80000,100000,0,false,0,false,false));
   assertTrue(h.film.canRepeatShort(second));assertFalse(h.film.canRepeatShort(first));
   h.showVideoResult(montage,10000);assertEquals(View.GONE,replay.getVisibility());
  }
 }
 @Test public void repeatRetainsPanoramaSpeedAndAmplitude() throws Exception{
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   var h=page.get();h.showPanel("shorts");
   Uri original=Uri.parse("content://fixture/pan-source"),out=Uri.parse("content://media/external/video/media/160");
   source(h,original,true);
   h.showVideoResult(out,36000);
   h.film.rememberShort(out,new Film.ShortRecipe(original,64000,100000,4,false,0,false,false,10,35));
   label(h.resultPlayer,Button.class,"Повторить").performClick();
   until(()->!h.film.busy);
   View form=ShadowAlertDialog.getLatestAlertDialog().getWindow().getDecorView();
   assertEquals("Панорама ↔",views(form,Spinner.class).get(0).getSelectedItem());
   assertEquals(9,views(form,SeekBar.class).get(0).getProgress());
   assertEquals(35,views(form,SeekBar.class).get(1).getProgress());
   assertTrue(label(form,TextView.class,"Амплитуда панорамы").getText().toString().contains("35%"));
   assertTrue(label(form,TextView.class,"Скорость панорамы").getText().toString().contains("2,5×"));
   ShadowAlertDialog.getLatestAlertDialog().dismiss();
  }
 }
 @Test public void muteInputDisablesPunchAndRevokedSourceNeverTriesRenderedCopy() throws Exception{
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   var h=page.get();h.showPanel("shorts");
   var mute=Uri.parse("content://fixture/silent");source(h,mute,false);
   h.film.editOptions(mute,new Film.Meta(h,mute),20,true);
   var editor=ShadowAlertDialog.getLatestAlertDialog();var form=editor.getWindow().getDecorView();
   var trigger=label(form,CheckBox.class,"Автоудар");
   assertFalse(trigger.isEnabled());assertFalse(trigger.isChecked());editor.dismiss();
   var out=Uri.parse("content://media/external/video/media/204");
   source(h,out,true);h.showVideoResult(out,20000);
   h.film.rememberShort(out,new Film.ShortRecipe(Uri.parse("content://fixture/missing"),0,20000,0,false,0,false,true));
   label(h.resultPlayer,Button.class,"Повторить").performClick();
   until(()->!h.film.busy);
   assertEquals(editor,ShadowAlertDialog.getLatestAlertDialog());assertFalse(editor.isShowing());
   assertEquals(out,h.last);assertNull(h.film.file);
  }
 }
}
