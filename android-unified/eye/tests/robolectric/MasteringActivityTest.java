package com.andrikmetal.eyelocal;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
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
public final class MasteringActivityTest {
 @Test public void opensFromSoundAndUsesSeparateDocumentAndTreePickers(){
  RuntimeEnvironment.setFontScale(1.7f);
  try(var home=Robolectric.buildActivity(Home.class).setup()){
   home.get().showPanel("sound");
   Button entry=button(home.get().getWindow().getDecorView(),"ANDRIK Mastering Studio");
   assertNotNull(entry);entry.performClick();
   assertEquals(MasteringActivity.class.getName(),shadowOf(home.get()).getNextStartedActivity().getComponent().getClassName());
  }
  try(var page=Robolectric.buildActivity(MasteringActivity.class).setup()){
   View root=page.get().getWindow().getDecorView();
   button(root,"Выбрать трек").performClick();
   var song=shadowOf(page.get()).getNextStartedActivityForResult();
   assertEquals(Intent.ACTION_OPEN_DOCUMENT,song.intent.getAction());
   assertEquals("audio/*",song.intent.getType());
   button(root,"Выбрать папку с треками").performClick();
   assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE,shadowOf(page.get()).getNextStartedActivityForResult().intent.getAction());
   assertNotNull(button(root,"Экспортировать всю папку"));
  }
 }
 @Test public void savesEditableProfileAndRestoresPersistedSlot(){
  Context app=RuntimeEnvironment.getApplication();
  var prefs=app.getSharedPreferences("andrik_mastering",Context.MODE_PRIVATE);
  prefs.edit().clear().putInt("slot",5).apply();
  try(var page=Robolectric.buildActivity(MasteringActivity.class).setup()){
   Button save=button(page.get().getWindow().getDecorView(),"Сохранить настройки профиля");
   assertNotNull(save);save.performClick();
   assertEquals(5,prefs.getInt("slot",-1));
   assertEquals(MasterPresets.preset(5),MasterPresets.decode(prefs.getString("profile.5",null),null));
  }finally{prefs.edit().clear().apply();}
 }
 private static Button button(View v,String label){
  if(v instanceof Button b&&label.contentEquals(b.getText()))return b;
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){
   Button b=button(g.getChildAt(i),label);if(b!=null)return b;
  }
  return null;
 }
}
