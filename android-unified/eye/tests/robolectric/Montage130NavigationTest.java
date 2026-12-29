package com.andrikmetal.eyelocal;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w393dp-h780dp-port")
public final class Montage130NavigationTest {
 @Test public void showsUsefulEmptyActionsAndPutsExportOnScreenAtLargeFont(){
  RuntimeEnvironment.setFontScale(2f);
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");
   View root=home.findViewById(android.R.id.content);
   layout(home,root);
   Button add=visibleButton(home.montage,"Добавить видео");
   assertNotNull(add);
   assertNull(visibleButton(home.montage,"Импорт MP4 · Диск и файлы"));
   assertTrue(visibleButton(home.montage,"Другие способы импорта").performClick());
   assertNotNull(visibleButton(home.montage,"Импорт MP4 · Диск и файлы"));
   assertFalse(lane(home.montage).isShown());
   assertFalse(home.montage.dock().isShown());
   assertTrue(visibleButton(home.montage,"Открыть инструменты монтажа").performClick());layout(home,root);
   var dock=home.montage.dock();var row=(LinearLayout)dock.getChildAt(0);
   var export=(Button)row.getChildAt(4);
   assertEquals("Экспорт",export.getText().toString());
   assertTrue(export.isShown());assertTrue(export.getWidth()>0);
   assertTrue(export.getRight()<=row.getWidth());assertTrue(export.getBottom()<=row.getHeight());
   assertTrue(export.performClick());
   assertNotNull(visibleButton(home.montage,"Сохранить MP4"));
   Bundle project=new Bundle();project.putInt("count",1);project.putInt("selected",0);
   Bundle clip=new Bundle();clip.putString("uri","content://fixture/a");clip.putLong("duration",5000L);
   clip.putInt("width",1920);clip.putInt("height",1080);clip.putString("from","0");clip.putString("to","4");
   project.putBundle("clip.0",clip);home.montage.restore(project);
   layout(home,root);
   assertTrue(lane(home.montage).isShown());
   assertNull(visibleButton(home.montage,"Открыть дорожки монтажа"));
   assertTrue(visibleButton(lane(home.montage),"Инструменты дорожек и масштаб").performClick());
   assertNotNull(visibleButton(lane(home.montage),"Обрезать"));
  }finally{RuntimeEnvironment.setFontScale(1f);}
 }
 private static void layout(Home home,View view){
  int w=Home.px(home,393),h=Home.px(home,780);
  view.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
  view.layout(0,0,w,h);
 }
 private static AudioCutLane lane(View view){
  if(view instanceof AudioCutLane l)return l;
  if(view instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){
   AudioCutLane found=lane(group.getChildAt(i));if(found!=null)return found;
  }
  return null;
 }
 private static Button visibleButton(View view,String label){
  if(view instanceof Button button&&button.isShown()&&label.contentEquals(button.getText()))return button;
  if(view instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){
   Button found=visibleButton(group.getChildAt(i),label);if(found!=null)return found;
  }
  return null;
 }
}
