package com.andrikmetal.eyelocal;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.RadioButton;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w393dp-h760dp-port")
public final class TrackLevelActivityTest {
 @Test public void soundEntrySelectsTargetsAndOpensFolderPicker(){
  var prefs=RuntimeEnvironment.getApplication().getSharedPreferences("andrik_track_loudness",Context.MODE_PRIVATE);
  prefs.edit().putInt("goal",-99).apply();
  try(var home=Robolectric.buildActivity(Home.class).setup()){
   home.get().showPanel("sound");
   View root=home.get().getWindow().getDecorView();
   find(root,Button.class,"Дополнительные инструменты звука").performClick();
   find(root,Button.class,"Выровнять папку · LUFS").performClick();
   assertEquals(TrackLevelActivity.class.getName(),shadowOf(home.get()).getNextStartedActivity().getComponent().getClassName());
  }
  try{
   try(var page=Robolectric.buildActivity(TrackLevelActivity.class).setup()){
    View root=page.get().getWindow().getDecorView();
    var fourteen=find(root,RadioButton.class,"−14 LUFS");
    var fifteen=find(root,RadioButton.class,"−15 LUFS");
    var sixteen=find(root,RadioButton.class,"−16 LUFS");
    assertTrue(fourteen.isChecked());
    fifteen.performClick();
    assertTrue(fifteen.isChecked());
    assertFalse(fourteen.isChecked());
    assertNotNull(find(root,TextView.class,"Результат: Music/ANDRIK Studio/-15 LUFS/"));
    sixteen.performClick();
    assertTrue(sixteen.isChecked());
    assertFalse(fifteen.isChecked());
    assertNotNull(find(root,TextView.class,"Результат: Music/ANDRIK Studio/-16 LUFS/"));
    find(root,Button.class,"Выбрать папку с треками").performClick();
    var picked=shadowOf(page.get()).getNextStartedActivityForResult();
    assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE,picked.intent.getAction());
    assertTrue((picked.intent.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION)!=0);
   }
   try(var page=Robolectric.buildActivity(TrackLevelActivity.class).setup()){
    assertTrue(find(page.get().getWindow().getDecorView(),RadioButton.class,"−16 LUFS").isChecked());
   }
  }finally{prefs.edit().clear().apply();}
 }
 private static <T extends TextView> T find(View v,Class<T> cls,String label){
  if(cls.isInstance(v)&&label.contentEquals(cls.cast(v).getText()))return cls.cast(v);
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){
   T found=find(g.getChildAt(i),cls,label);if(found!=null)return found;
  }
  return null;
 }
}
