package com.andrikmetal.eyelocal;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowAlertDialog;
import java.io.File;
import java.io.FileOutputStream;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import static com.andrikmetal.eyelocal.GalleryHome144Test.find;

/** User's first-run path on a modest portrait screen, plus access to every advanced path. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk={30,31,32,34},qualifiers="w360dp-h800dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class GuidedStudio165Test {
 private static Button visibleButton(View v,String label){
  if(!v.isShown())return null;
  if(v instanceof Button b && label.equals(b.getText().toString().split("\\n")[0]))return b;
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){var b=visibleButton(g.getChildAt(i),label);if(b!=null)return b;}
  return null;
 }
 private static Button tap(View root,String text){
  var b=visibleButton(root,text);assertNotNull(text,b);assertTrue(text,b.isShown());assertTrue(b.isEnabled());assertTrue(b.performClick());return b;
 }
 private static void snap(View root,String name)throws Exception{
  int w=720,h=1600;
  for(int n=0;n<2;n++){root.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));root.layout(0,0,w,h);}
  File out=new File("build/screenshots/studio165-"+name+".png");out.getParentFile().mkdirs();
  Bitmap bm=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);root.draw(new Canvas(bm));
  try(FileOutputStream log=new FileOutputStream(out)){assertTrue(bm.compress(Bitmap.CompressFormat.PNG,100,log));}finally{bm.recycle();}
 }
 @Test public void actualPrimaryPathsWithAdvancedControlsHiddenAndPickersReachable()throws Exception{
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   Home h=page.get();View root=h.getWindow().getDecorView();
   snap(root,"home");
   assertFalse(h.bottomActions.isShown());
   for(String n:new String[]{"Создать клип","Сделать Shorts","Улучшить звук"})assertTrue(find(h.hub,n).isShown());
   tap(h.hub,"Создать клип");snap(root,"montage-start");
   assertFalse(h.montage.dock().isShown());
   tap(h.montage,"Добавить видео");var picker=ShadowAlertDialog.getLatestAlertDialog();assertNotNull(picker);assertTrue(picker.isShowing());picker.dismiss();
   tap(h.montage,"Открыть инструменты монтажа");assertTrue(h.montage.dock().isShown());
   h.showPanel("");tap(h.hub,"Сделать Shorts");snap(root,"shorts");
   var shorts=h.panels.get("shorts");assertFalse(find(shorts,"Выбрать клип для сравнения").isShown());
   tap(shorts,"Выбрать видео");picker=ShadowAlertDialog.getLatestAlertDialog();assertTrue(picker.isShowing());picker.dismiss();
   tap(shorts,"Автоматический подбор фрагментов");assertTrue(find(shorts,"Выбрать клип для сравнения").isShown());
   h.showPanel("");tap(h.hub,"Улучшить звук");snap(root,"sound");
   var sound=h.panels.get("sound");assertTrue(find(sound,"Улучшить одну песню").isShown());
   assertFalse(find(sound,"Выровнять папку · LUFS").isShown());
   tap(sound,"Дополнительные инструменты звука");assertTrue(find(sound,"Выровнять папку · LUFS").isShown());
   tap(sound,"Обработать весь альбом");Intent album=shadowOf(h).getNextStartedActivity();
   assertTrue(album.getBooleanExtra(MasteringActivity.ENTRY_ALBUM,false));
   try(var albumPage=Robolectric.buildActivity(MasteringActivity.class,album).setup()){
    var r=albumPage.get().getWindow().getDecorView();snap(r,"album");
    assertTrue(find(r,"Выбрать папку альбома").isShown());assertTrue(find(r,"Обработать весь альбом").isShown());
    assertTrue(find(r,"+  Дополнительные настройки громкости").isShown());
   }
  }
  try(var page=Robolectric.buildActivity(MasteringActivity.class).setup()){
   var r=page.get().getWindow().getDecorView();snap(r,"master-start");
   assertTrue(find(r,"Выбрать трек").isShown());assertFalse(find(r,"Улучшить автоматически").isShown());assertFalse(find(r,"Профи").isShown());
   tap(r,"Выбрать трек");assertEquals("audio/*",shadowOf(page.get()).getNextStartedActivityForResult().intent.getType());
  }
 }
}
