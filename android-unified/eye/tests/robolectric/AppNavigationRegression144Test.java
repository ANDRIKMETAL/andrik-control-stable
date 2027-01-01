package com.andrikmetal.eyelocal;

import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={34,35})
public final class AppNavigationRegression144Test {
 @Test public void visibleHomeRoutesOpenAndGoBackWithoutLaunchingRemoteWork(){
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   Home home=controller.get();
   String[][] routes={
    {"Создать клип","montage"},{"Сделать Shorts","shorts"},{"Улучшить звук","sound"},
    {"Готовые файлы","exports"},{"Другие инструменты","tools"},{"Настройки","settings"}
   };
   for(String[] route:routes){
    Button entry=route[1].equals("settings")?home.navigation:button(home.hub,route[0]);
    assertNotNull(route[0],entry);assertTrue(route[0],entry.performClick());
    assertEquals(route[1],home.activePanel);assertEquals(View.VISIBLE,home.panels.get(route[1]).getVisibility());
    assertEquals(View.GONE,home.hub.getVisibility());assertNull(shadowOf(home).getNextStartedActivity());
    home.backInside();assertEquals("",home.activePanel);assertEquals(View.VISIBLE,home.hub.getVisibility());
   }
   assertTrue(button(home.hub,"Другие инструменты").performClick());
   for(String[] route:new String[][]{
    {"VPS · SFTP","vps"},{"Video Master","video-master"},{"ИИ-помощник","assistant"},
    {"Управление экраном","screen"},{"Медиатека","media-library"},{"Файлы","files"},
    {"История заданий","history"},{"Состояние телефона","phone"}
   }){
    Button entry=button(home.panels.get("tools"),route[0]);
    assertNotNull(route[0],entry);assertTrue(entry.performClick());
    assertEquals(route[1],home.activePanel);assertEquals(View.VISIBLE,home.panels.get(route[1]).getVisibility());
    assertEquals(View.GONE,home.panels.get("tools").getVisibility());assertNull(shadowOf(home).getNextStartedActivity());
    home.backInside();assertEquals("tools",home.activePanel);
   }
   assertTrue(button(home.panels.get("tools"),"Настройки").performClick());assertEquals("settings",home.activePanel);
   assertTrue(button(home.panels.get("settings"),"VPS · параметры и SSH-ключ").performClick());assertEquals("vps",home.activePanel);
   home.backInside();assertEquals("settings",home.activePanel);
   home.backInside();assertEquals("tools",home.activePanel);
   home.backInside();assertEquals("",home.activePanel);
  }
 }

 @Test public void studioAndNormalizerAreStillReachableFromSound(){
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   Home home=controller.get();
   var sound=button(home.hub,"Улучшить звук");
   assertNotNull(sound);assertTrue(sound.performClick());
   assertEquals("sound",home.activePanel);
   assertLaunch(home,"ANDRIK Mastering Studio",MasteringActivity.class);
   assertLaunch(home,"Выровнять папку · LUFS",TrackLevelActivity.class);
  }
 }

 private static void assertLaunch(Home home,String label,Class<?> target){
  Button item=button(home.panels.get("sound"),label);
  assertNotNull(label,item);assertTrue(item.performClick());
  Intent intent=shadowOf(home).getNextStartedActivity();
  assertNotNull(intent);assertNotNull(intent.getComponent());
  assertEquals(target.getName(),intent.getComponent().getClassName());
 }
 private static Button button(View view,String label){
  if(view instanceof Button b){
   String text=b.getText().toString();
   if(text.equals(label)||text.startsWith(label+"\n"))return b;
  }
  if(view instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){
   Button found=button(g.getChildAt(i),label);if(found!=null)return found;
  }
  return null;
 }
}
