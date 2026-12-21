package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import java.io.File;
import java.nio.file.Files;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w393dp-h780dp-port")
public final class Montage141ReverseTest {
 @Test public void reverseConfirmationDoesNotTouchTheSourceOrDraftOnCancel()throws Exception{
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");
   File root=StudioPhotoProvider.importRoot(home);assertTrue(root.isDirectory()||root.mkdirs());
   File original=new File(root,"12345678901234567890123456789012.mp4");byte[] fixture={1,2,3};
   Files.write(original.toPath(),fixture);
   String uri=StudioPhotoProvider.importUri(home,original.getName()).toString();
   var draft=new Bundle();draft.putInt("count",1);draft.putInt("selected",0);
   var clip=new Bundle();clip.putString("uri",uri);clip.putLong("duration",5000L);
   clip.putBoolean("audio",true);clip.putString("from","1");clip.putString("to","4");
   clip.putInt("width",1920);clip.putInt("height",1080);draft.putBundle("clip.0",clip);
   home.montage.restore(draft);
   var dock=home.montage.dock();
   assertTrue(button(dock,"Клип").performClick());
   var reverse=button(dock,"Реверс");assertNotNull(reverse);assertTrue(reverse.isEnabled());assertTrue(reverse.performClick());
   AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
   assertNotNull(dialog); assertTrue(dialog.isShowing());
   assertEquals("Развернуть",dialog.getButton(DialogInterface.BUTTON_POSITIVE).getText().toString());
   assertTrue(dialog.getButton(DialogInterface.BUTTON_NEGATIVE).performClick());
   assertArrayEquals(fixture,Files.readAllBytes(original.toPath()));
   var saved=home.montage.save().getBundle("clip.0");
   assertEquals(uri,saved.getString("uri"));assertEquals("1",saved.getString("from"));
   assertEquals("4",saved.getString("to"));assertTrue(saved.getBoolean("audio"));
   assertFalse(StudioPhotoProvider.reverseRoot(home).exists());
  }
 }
 @Test public void reverseAcceptsExistingMontageClipsLongerThanThirtySeconds()throws Exception{
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");
   File root=StudioPhotoProvider.importRoot(home);assertTrue(root.isDirectory()||root.mkdirs());
   File original=new File(root,"deafbeefdeadbeefdeadbeefdeadbeef.mp4");
   Files.write(original.toPath(),new byte[]{1,2,3});
   String uri=StudioPhotoProvider.importUri(home,original.getName()).toString();
   for(String[] span:new String[][]{{"64","100","36"},{"0","120","120"},{"0","600","600"}}){
    var draft=new Bundle();draft.putInt("count",1);draft.putInt("selected",0);
    var clip=new Bundle();clip.putString("uri",uri);clip.putLong("duration",610_000L);
    clip.putString("from",span[0]);clip.putString("to",span[1]);
    clip.putInt("width",1920);clip.putInt("height",1080);draft.putBundle("clip.0",clip);
    home.montage.restore(draft);
    var dock=home.montage.dock();
    assertTrue(button(dock,"Клип").performClick());
    var reverse=button(dock,"Реверс");assertNotNull(reverse);assertTrue(reverse.isEnabled());assertTrue(reverse.performClick());
    AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
    assertNotNull(dialog);assertTrue(dialog.isShowing());
    assertEquals("Развернуть",dialog.getButton(DialogInterface.BUTTON_POSITIVE).getText().toString());
    assertTrue(org.robolectric.Shadows.shadowOf(dialog).getMessage().toString().contains(span[2]+" с"));
    assertTrue(dialog.getButton(DialogInterface.BUTTON_NEGATIVE).performClick());
    assertEquals(span[1],home.montage.save().getBundle("clip.0").getString("to"));
   }
  }
 }
 private static android.widget.Button button(android.view.View view,String text){
  if(view instanceof android.widget.Button b&&text.contentEquals(b.getText()))return b;
  if(view instanceof android.view.ViewGroup g)for(int i=0;i<g.getChildCount();i++){
   var found=button(g.getChildAt(i),text);if(found!=null)return found;
  }
  return null;
 }
}
