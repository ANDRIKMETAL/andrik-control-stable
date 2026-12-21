package com.andrikmetal.eyelocal;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Looper;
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
@Config(sdk=34,qualifiers="w393dp-h780dp-port")
public final class ShortsRange145Test {
 @Test public void actualGalleryEntryUsesEndTimeAndCanPreviewExactSourceBoundaries() throws Exception{
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();
   shadowOf(home.getSystemService(BatteryManager.class)).setIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY,85);
   home.showPanel("shorts");
   var add=button(home.panels.get("shorts"),"Выбрать видео");assertNotNull(add);assertTrue(add.performClick());
   var picker=ShadowAlertDialog.getLatestAlertDialog();assertNotNull(picker);
   assertTrue(button(picker.getWindow().getDecorView(),"Галерея").performClick());
   var launch=shadowOf(home).getNextStartedActivityForResult();assertNotNull(launch);
   Uri source=Uri.parse("content://media/picker/0/video/645");
   var data=DataSource.toDataSource(home,source);
   ShadowMediaMetadataRetriever.addMetadata(data,MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH,"1920");
   ShadowMediaMetadataRetriever.addMetadata(data,MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT,"1080");
   ShadowMediaMetadataRetriever.addMetadata(data,MediaMetadataRetriever.METADATA_KEY_DURATION,"121790");
   ShadowMediaMetadataRetriever.addMetadata(data,MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO,"yes");
   home.onActivityResult(launch.requestCode,Activity.RESULT_OK,new Intent().setData(source).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
   long wait=System.nanoTime()+5_000_000_000L;
   while(ShadowAlertDialog.getLatestAlertDialog()==picker&&System.nanoTime()<wait){Thread.sleep(10);shadowOf(Looper.getMainLooper()).idle();}
   var editor=ShadowAlertDialog.getLatestAlertDialog();assertNotSame(picker,editor);assertTrue(editor.isShowing());
   var panel=editor.getWindow().getDecorView();var fields=take(panel,EditText.class);
   var start=fields.get(0);var end=fields.get(1);
   assertEquals("Начало (секунды или мин:сек)",start.getContentDescription());assertEquals("Конец (секунды или мин:сек)",end.getContentDescription());
   assertEquals("0",start.getText().toString());assertEquals(Integer.toString(home.seconds()),end.getText().toString());
   var export=editor.getButton(AlertDialog.BUTTON_POSITIVE);var preview=button(panel,"Проверить отрезок");assertNotNull(preview);

   start.setText("64");end.setText("100");
   assertTrue(text(panel,"Длительность: 36 с"));assertTrue(export.isEnabled());assertTrue(preview.isEnabled());
   start.setText("1:04");end.setText("1:40");
   assertTrue(text(panel,"Длительность: 36 с"));assertTrue(export.isEnabled());assertTrue(preview.isEnabled());
   assertTrue(preview.performClick());shadowOf(Looper.getMainLooper()).idle();
   var playback=ShadowAlertDialog.getLatestAlertDialog();assertNotSame(editor,playback);assertTrue(playback.isShowing());
   var previewPanel=playback.getWindow().getDecorView();
   assertTrue(text(previewPanel,"Проверка отрезка · исходник"));
   assertTrue(text(previewPanel,"01:04.000 – 01:40.000"));
   assertEquals(source.toString(),shadowOf(take(previewPanel,VideoView.class).get(0)).getVideoURIString());
   assertFalse("source playback must not start export",home.film.busy);
   playback.dismiss();assertTrue(editor.isShowing());
   assertEquals("1:04",start.getText().toString());assertEquals("1:40",end.getText().toString());

   start.setText("50");end.setText("120");
   assertFalse(export.isEnabled());assertFalse(preview.isEnabled());assertTrue(text(panel,"Максимальная длительность: 60 с."));
   start.setText("64");end.setText("130");
   assertFalse(export.isEnabled());assertTrue(text(panel,"до 121,79 с"));
   end.setText("63");
   assertFalse(export.isEnabled());assertTrue(text(panel,"Конец должен быть позже начала."));
   end.setText("100");assertTrue(export.isEnabled());editor.dismiss();
  }
 }
 @Test public void computesExactDecimalTimingsAndPreservesDurationPresets(){
  var range=ShortsRange.parse(121790,"64,150","100.125");
  assertEquals(64150,range.start());assertEquals(100125,range.end());assertEquals(35975,range.length());
  assertEquals(range,ShortsRange.parse(121790,"1:04.150","1:40,125"));
  assertEquals(60000,ShortsRange.parse(121790,"61,79","121,79").length());
  assertThrows(IllegalArgumentException.class,()->ShortsRange.parse(121790,"0:64","1:40"));
  assertThrows(IllegalArgumentException.class,()->ShortsRange.parse(121790,"1:04.1234","1:40"));
  assertThrows(IllegalArgumentException.class,()->ShortsRange.parse(121790,"61,789","121,79"));
  assertEquals(350,ShortsRange.parse(121790,"121,44","121,79").length());
  assertThrows(IllegalArgumentException.class,()->ShortsRange.parse(121790,"121,441","121,79"));
  assertEquals(15000,ShortsRange.initialEnd(121790,15));
  assertEquals(60000,ShortsRange.initialEnd(121790,60));
  assertEquals(12790,ShortsRange.initialEnd(12790,30));
 }
 private static Button button(View root,String label){return take(root,Button.class).stream().filter(v->label.contentEquals(v.getText())).findFirst().orElse(null);}
 private static boolean text(View root,String part){return take(root,TextView.class).stream().anyMatch(v->v.getText().toString().contains(part));}
 private static <T extends View> List<T> take(View v,Class<T> cls){
  var out=new ArrayList<T>();if(cls.isInstance(v))out.add(cls.cast(v));
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++)out.addAll(take(g.getChildAt(i),cls));
  return out;
 }
}
