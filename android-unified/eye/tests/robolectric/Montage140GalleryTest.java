package com.andrikmetal.eyelocal;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w393dp-h780dp-port")
public final class Montage140GalleryTest {
 @Test public void clipEffectCardsStageUntilApplyAndCancelKeepsDraft() throws Exception {
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");
   var m=home.montage;
   var draft=new Bundle();draft.putInt("count",1);draft.putInt("selected",0);
   var base=StudioPhotoProvider.importRoot(home);assertTrue(base.isDirectory()||base.mkdirs());
   var fixture=new java.io.File(base,"12345678901234567890123456789012.mp4");
   java.nio.file.Files.write(fixture.toPath(),new byte[]{1,2,3});
   var clip=new Bundle();clip.putString("uri",StudioPhotoProvider.importUri(home,fixture.getName()).toString());
   clip.putLong("duration",5000L);clip.putString("from","0");clip.putString("to","4");
   clip.putInt("width",1920);clip.putInt("height",1080);draft.putBundle("clip.0",clip);
   m.restore(draft);
   for(boolean commit:new boolean[]{false,true}){
    var tabs=m.dock();
    var entry=find(tabs,"Эффекты");
    if(entry==null){assertTrue(find(tabs,"Клип").performClick());entry=find(tabs,"Эффекты");}
    assertNotNull(entry);assertTrue(entry.isEnabled());assertTrue(entry.performClick());
    var dialog=ShadowAlertDialog.getLatestAlertDialog();
    var root=dialog.getWindow().getDecorView();
    Button noir=find(root,"Чёрно-белый нуар");assertNotNull(noir);assertNotNull(noir.getCompoundDrawables()[1]);
    assertTrue(noir.performClick());assertTrue(noir.isSelected());
    assertEquals(0,m.save().getBundle("clip.0").getInt("videoFx"));
    assertTrue(find(root,commit?"Применить":"Отмена").performClick());
    assertEquals(commit?MontageVideoFxPolicy.NOIR:0,m.save().getBundle("clip.0").getInt("videoFx"));
   }
  }
 }
 private static Button find(View v,String label){
  if(v instanceof Button b&&label.contentEquals(b.getText()))return b;
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){var found=find(g.getChildAt(i),label);if(found!=null)return found;}
  return null;
 }
}
