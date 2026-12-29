package com.andrikmetal.eyelocal;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.VideoView;
import java.util.ArrayList;
import java.util.List;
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
@Config(sdk=35,qualifiers="w393dp-h780dp-port")
public final class ShortsLowCharge162Test {
 @Test public void actualGalleryAt13PercentOpensEditorAndPreviewsButNeverExports() throws Exception {
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var h=controller.get();charge(h,13);h.showPanel("shorts");
   assertTrue(h.powerLimit().contains("13 %"));
   assertEquals("",h.previewPowerLimit());
   var picker=choose(h,"Выбрать видео");
   assertTrue(button(picker.getWindow().getDecorView(),"Галерея").performClick());
   var launch=shadowOf(h).getNextStartedActivityForResult();assertNotNull(launch);
   assertEquals(MediaStore.ACTION_PICK_IMAGES,launch.intent.getAction());
   Uri uri=fixture(h,"gallery");
   result(h,launch.requestCode,uri);
   var editor=awaitDialog(picker);
   assertTrue(has(editor,"Экспорт отложен"));assertTrue(has(editor,"13 %"));
   var fields=take(editor.getWindow().getDecorView(),EditText.class);
   fields.get(0).setText("64");fields.get(1).setText("100");
   assertTrue(has(editor,"Длительность: 36 с"));
   editor.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
   assertTrue(editor.isShowing());assertFalse(h.film.busy);
   assertEquals("64",fields.get(0).getText().toString());
   assertEquals("100",fields.get(1).getText().toString());
   assertTrue(button(editor.getWindow().getDecorView(),"Проверить отрезок").performClick());
   var preview=awaitDialog(editor);assertTrue(has(preview,"Проверка отрезка · исходник"));
   assertEquals(uri.toString(),shadowOf(take(preview.getWindow().getDecorView(),VideoView.class).get(0)).getVideoURIString());
   preview.dismiss();assertTrue(editor.isShowing());
   charge(h,15);assertEquals("",h.powerLimit());
   assertFalse("charging never auto starts an export",h.film.busy);editor.dismiss();
  }
 }
 @Test public void filesPickerStillOpensIfBatteryDropsBeforeReturn() throws Exception {
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var h=controller.get();charge(h,85);h.showPanel("shorts");
   var picker=choose(h,"Выбрать видео");
   assertTrue(button(picker.getWindow().getDecorView(),"Файлы").performClick());
   var launch=shadowOf(h).getNextStartedActivityForResult();assertNotNull(launch);
   assertEquals(Intent.ACTION_OPEN_DOCUMENT,launch.intent.getAction());
   charge(h,13);result(h,launch.requestCode,fixture(h,"files"));
   var editor=awaitDialog(picker);
   assertTrue(has(editor,"13 %"));editor.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
   assertTrue(editor.isShowing());assertFalse(h.film.busy);editor.dismiss();
  }
 }
 @Test public void scenePickerAt13PercentOffersManualWithoutRunningScan() throws Exception {
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var h=controller.get();charge(h,13);h.showPanel("shorts");
   assertTrue(button(h.panels.get("shorts"),"Дополнительные возможности Shorts").performClick());
   var picker=choose(h,"Собрать по сценам · 9:16");
   assertTrue(button(picker.getWindow().getDecorView(),"Файлы").performClick());
   var launch=shadowOf(h).getNextStartedActivityForResult();assertNotNull(launch);
   result(h,launch.requestCode,fixture(h,"scenes"));
   var paused=awaitDialog(picker);assertTrue(has(paused,"Подбор по сценам отложен"));assertFalse(h.film.busy);
   paused.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
   var editor=awaitDialog(paused);assertTrue(has(editor,"13 %"));assertFalse(h.film.busy);editor.dismiss();
  }
 }
 @Test public void thermalProtectionRemainsForPreviewAndExport() throws Exception {
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var h=controller.get();charge(h,85);h.showPanel("shorts");
   shadowOf(h.getSystemService(PowerManager.class)).setCurrentThermalStatus(PowerManager.THERMAL_STATUS_SEVERE);
   var picker=choose(h,"Выбрать видео");
   assertTrue(button(picker.getWindow().getDecorView(),"Галерея").performClick());
   var launch=shadowOf(h).getNextStartedActivityForResult();assertNotNull(launch);
   result(h,launch.requestCode,fixture(h,"heat"));
   var editor=awaitDialog(picker);
   assertTrue(h.previewPowerLimit().contains("перегрет"));
   assertTrue(button(editor.getWindow().getDecorView(),"Проверить отрезок").performClick());
   assertSame(editor,ShadowAlertDialog.getLatestAlertDialog());
   editor.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
   assertTrue(editor.isShowing());assertFalse(h.film.busy);editor.dismiss();
  }
 }
 private static void charge(Home h,int n){shadowOf(h.getSystemService(BatteryManager.class)).setIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY,n);}
 private static AlertDialog choose(Home h,String label){
  var b=button(h.panels.get("shorts"),label);assertNotNull(b);assertTrue(b.performClick());
  var d=ShadowAlertDialog.getLatestAlertDialog();assertNotNull(d);assertTrue(d.isShowing());assertTrue(has(d,"Откуда добавить видео?"));return d;
 }
 private static Uri fixture(Home h,String name){
  Uri u=Uri.parse("content://fixture/shorts-"+name);var ds=DataSource.toDataSource(h,u);
  ShadowMediaMetadataRetriever.addMetadata(ds,MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH,"1920");
  ShadowMediaMetadataRetriever.addMetadata(ds,MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT,"1080");
  ShadowMediaMetadataRetriever.addMetadata(ds,MediaMetadataRetriever.METADATA_KEY_DURATION,"121790");
  ShadowMediaMetadataRetriever.addMetadata(ds,MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO,"yes");return u;
 }
 private static void result(Home h,int code,Uri u){h.onActivityResult(code,Activity.RESULT_OK,new Intent().setData(u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}
 private static AlertDialog awaitDialog(AlertDialog old)throws Exception{
  long deadline=System.nanoTime()+5_000_000_000L;
  while(ShadowAlertDialog.getLatestAlertDialog()==old&&System.nanoTime()<deadline){Thread.sleep(10);shadowOf(Looper.getMainLooper()).idle();}
  var d=ShadowAlertDialog.getLatestAlertDialog();assertNotSame(old,d);assertTrue(d.isShowing());return d;
 }
 private static Button button(View root,String label){return take(root,Button.class).stream().filter(v->label.contentEquals(v.getText())).findFirst().orElse(null);}
 private static boolean has(AlertDialog d,String part){return take(d.getWindow().getDecorView(),TextView.class).stream().anyMatch(v->v.getText().toString().contains(part));}
 private static <T extends View> List<T> take(View v,Class<T> cls){
  var out=new ArrayList<T>();if(cls.isInstance(v))out.add(cls.cast(v));
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++)out.addAll(take(g.getChildAt(i),cls));
  return out;
 }
}
