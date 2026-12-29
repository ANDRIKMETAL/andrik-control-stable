package com.andrikmetal.eyelocal;

import android.os.Bundle;
import android.view.*;
import android.widget.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w393dp-h780dp-port")
public class Montage123LayoutTest {
 private void layout(Home home){
  View root=home.findViewById(android.R.id.content);
  int w=Home.px(home,393),h=Home.px(home,780);
  root.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
  root.layout(0,0,w,h);
 }
 private Button button(View root,String text){
  if(root instanceof Button b&&(text.contentEquals(b.getText())||b.getContentDescription()!=null&&text.contentEquals(b.getContentDescription())))return b;
  if(root instanceof ViewGroup g)for(int n=0;n<g.getChildCount();n++){
   Button found=button(g.getChildAt(n),text);if(found!=null)return found;
  }
  return null;
 }
 @Test public void opensMontageWithPinnedDockAtLargeFont(){
  RuntimeEnvironment.setFontScale(2f);
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   Home home=controller.get();home.showPanel("montage");layout(home);
   var m=home.montage;
   assertTrue(m.isShown());assertEquals(View.GONE,home.bottomActions.getVisibility());
   var dock=m.dock();assertFalse(dock.isShown());
   assertTrue(button(m,"Открыть инструменты монтажа").performClick());layout(home);assertTrue(dock.isShown());assertEquals(7,((LinearLayout)dock.getChildAt(0)).getChildCount());
   assertTrue(dock.getMeasuredHeight()>=Home.px(home,48));assertTrue(dock.getMeasuredHeight()<Home.px(home,160));
   assertTrue(home.dashboard.getBottom()<=dock.getTop());
   LinearLayout tabs=(LinearLayout)dock.getChildAt(0);
   for(int i=0;i<5;i++){
    var button=(Button)tabs.getChildAt(i);
    button.performClick();layout(home);assertTrue(button.isSelected());
    assertTrue(button.getMeasuredHeight()>=Home.px(home,48));
   }
   assertTrue(button(dock,"Субтитры").isShown());
   assertTrue(button(dock,"Субтитры").getHeight()>=Home.px(home,48));
   home.backInside();assertEquals("",home.activePanel);assertEquals(View.GONE,dock.getVisibility());
  }
 }
 @Test public void restoresTwoClipsAndKeepsDraftKeysAcrossTabs(){
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   Home home=controller.get();home.showPanel("montage");var m=home.montage;
   Bundle project=new Bundle();project.putInt("count",2);project.putInt("quality",1);
   project.putInt("selected",0);project.putInt("fpsChoice",2);project.putInt("bitrateLevel",1);
   project.putString("music","content://fixture/music");
   for(int i=0;i<2;i++){
    Bundle clip=new Bundle();clip.putString("uri","content://fixture/clip"+i);clip.putLong("duration",5000L);
    clip.putString("from","1");clip.putString("to","4");clip.putInt("width",1920);clip.putInt("height",1080);
    if(i==0){clip.putString("sceneName","Лира");clip.putString("sceneNote","Крупный план");clip.putBoolean("sceneLocked",true);}
    clip.putInt("rate",i==0?150:100);project.putBundle("clip."+i,clip);
   }
   Bundle title=new Bundle();title.putString("text","ANDRIK");title.putInt("from",1000);title.putInt("to",2000);title.putInt("position",1);
   title.putInt("motion",2);title.putInt("accentColor",3);
   project.putInt("titleCount",1);project.putBundle("title.0",title);
   m.restore(project);
   LinearLayout buttons=(LinearLayout)m.dock().getChildAt(0);
   for(int i=0;i<5;i++)buttons.getChildAt(i).performClick();
   m.move(1);assertEquals("content://fixture/clip1",m.save().getBundle("clip.0").getString("uri"));
   button(m.top(),"Отменить").performClick();
   assertEquals("content://fixture/clip0",m.save().getBundle("clip.0").getString("uri"));
   button(m.top(),"Повторить").performClick();
   assertEquals("content://fixture/clip1",m.save().getBundle("clip.0").getString("uri"));
   button(m.top(),"Отменить").performClick();
   try{
    java.lang.reflect.Field playhead=MontageProject.class.getDeclaredField("playhead");playhead.setAccessible(true);playhead.setLong(m,2500L);
   }catch(ReflectiveOperationException e){throw new AssertionError(e);}
   buttons.getChildAt(1).performClick();
   assertTrue(button(m,"Разделить у указателя").performClick());
   assertEquals(3,m.save().getInt("count"));
   assertEquals("2,5",m.save().getBundle("clip.0").getString("to"));
   button(m.top(),"Отменить").performClick();
   m.flushPending();
   Bundle saved=m.save();assertEquals(2,saved.getInt("count"));
   assertEquals("content://fixture/music",saved.getString("music"));
   assertEquals(150,saved.getBundle("clip.0").getInt("rate"));
   assertEquals("ANDRIK",saved.getBundle("title.0").getString("text"));
   assertEquals("Лира",saved.getBundle("clip.0").getString("sceneName"));
   assertEquals("Крупный план",saved.getBundle("clip.0").getString("sceneNote"));
   assertTrue(saved.getBundle("clip.0").getBoolean("sceneLocked"));
   assertEquals(2,saved.getBundle("title.0").getInt("motion"));
   assertEquals(3,saved.getBundle("title.0").getInt("accentColor"));
   assertEquals(2,saved.getInt("fpsChoice"));assertEquals(1,saved.getInt("bitrateLevel"));
  }
 }
}
