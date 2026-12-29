package com.andrikmetal.eyelocal;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.view.View;
import android.widget.Button;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
@RunWith(RobolectricTestRunner.class)
@Config(sdk={30,31,32},qualifiers="w360dp-h800dp-port")
public class Android11Compat166Test {
 @Test public void actualPickerAndLegacyBackWork()throws Exception{
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   Home h=page.get();h.showPanel("shorts");
   Button select=GalleryHome144Test.find(h.panels.get("shorts"),"Выбрать видео");
   assertNotNull(select);assertTrue(select.performClick());
   var d=ShadowAlertDialog.getLatestAlertDialog();assertNotNull(d);
   var gallery=GalleryHome144Test.find(d.getWindow().getDecorView(),"Галерея");assertTrue(gallery.performClick());
   var request=shadowOf(h).getNextStartedActivityForResult();assertNotNull(request);
   assertEquals(Intent.ACTION_OPEN_DOCUMENT,request.intent.getAction());
   assertEquals("video/*",request.intent.getType());
   h.onActivityResult(request.requestCode,android.app.Activity.RESULT_CANCELED,null);
   h.onBackPressed();assertEquals("",h.activePanel);assertFalse(h.isFinishing());
   h.showPanel("montage");
   String original=MontageDraft.encode(h.montage.save());
   var picker=GalleryHome144Test.choose(h,"Добавить видео");
   assertTrue(GalleryHome144Test.option(picker,"Галерея").performClick());
   request=shadowOf(h).getNextStartedActivityForResult();assertNotNull(request);
   assertEquals(Intent.ACTION_OPEN_DOCUMENT,request.intent.getAction());
   assertTrue(request.intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE,false));
   h.onActivityResult(request.requestCode,android.app.Activity.RESULT_CANCELED,null);
   assertEquals(original,MontageDraft.encode(h.montage.save()));
   h.onBackPressed();assertEquals("",h.activePanel);assertFalse(h.isFinishing());
  }
 }
 @Test public void maskPreviewMirrorsCircleRectangleInvertAndFeather(){
  for(int shape:new int[]{ClipMask.CIRCLE,ClipMask.RECT}){
   var s=new ClipMask.Settings(shape,50,50,60,10,false);
   var i=new ClipMask.Settings(shape,50,50,60,10,true);
   assertEquals(0,ClipMaskPreview166.blackAlpha(s,.5f,.5f,1600,900));
   assertEquals(255,ClipMaskPreview166.blackAlpha(s,0,0,1600,900));
   int soft=ClipMaskPreview166.blackAlpha(s,.5f+(.25f*900/1600),.5f,1600,900);
   assertTrue(soft>0&&soft<255);
   assertEquals(255,soft+ClipMaskPreview166.blackAlpha(i,.5f+(.25f*900/1600),.5f,1600,900),1);
  }
  assertEquals(0,ClipMaskPreview166.blackAlpha(ClipMask.Settings.NONE,0,0,1600,900));
 }
}
