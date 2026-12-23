package com.andrikmetal.eyelocal;
import android.app.AlertDialog;
import android.view.View;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;
import static com.andrikmetal.eyelocal.StemTimeline150Test.*;
import static com.andrikmetal.eyelocal.StemMixer147Test.*;
@RunWith(RobolectricTestRunner.class) @Config(sdk=34,qualifiers="w393dp-h850dp-port-xhdpi")
public class StemFastMode152Test {
 @Before public void init(){new StemTimeline150Test().reset();}
 @Test public void fastSavedMixHasFourRowsAndManualImportRemainsAccessible() throws Exception {
  StemSession s=new StemSession(app());String key=StemEditPersistence150Test.key(8);var files=StemEditPersistence150Test.sources(s,0);
  s.rememberSeparated(key,"Fast",files,new byte[4][256]);assertTrue(s.openSaved(key));
  try(var page=Robolectric.buildActivity(StemMixerActivity.class).setup()){
   var a=page.get();View r=a.getWindow().getDecorView();layout(r);assertNotNull(find(r,"ANDRIK  /  ТОЧНЫЙ · 4"));
   for(String n:new String[]{"Вокал","Ударные","Бас","Остальное"})assertNotNull(find(r,"Волна и перемотка: "+n));
   assertNull(find(r,"Волна и перемотка: Гитара"));assertNull(find(r,"Волна и перемотка: Клавиши"));
   StemLandscape150Test.orient(a,true);assertNull(find(r,"Волна и перемотка: Гитара"));
   hit(r,"Информация о разделении и модели").performClick();ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick();org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
   assertNotNull(find(r,"Добавить файл: Гитара"));assertNotNull(find(r,"Добавить файл: Клавиши"));
   hit(r,"Информация о разделении и модели").performClick();ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick();org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
   assertNull(find(r,"Волна и перемотка: Гитара"));assertNull(find(r,"Волна и перемотка: Клавиши"));
   assertEquals(files[2],s.load()[5].file());assertEquals(files[3],s.load()[0].file());
  }
  s.importAt(1,0,android.net.Uri.fromFile(StemMixer147Test.source(app(),0,44100,1)),()->false,x->{});
  try(var page=Robolectric.buildActivity(StemMixerActivity.class).setup()){
   View r=page.get().getWindow().getDecorView();assertNotNull(find(r,"Волна и перемотка: Гитара"));assertNotNull(find(r,"Волна и перемотка: Клавиши"));
  }
 }
}
