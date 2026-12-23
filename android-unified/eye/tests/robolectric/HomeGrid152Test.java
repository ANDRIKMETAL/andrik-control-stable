package com.andrikmetal.eyelocal;

import android.graphics.*;
import android.text.Layout;
import android.view.*;
import android.widget.*;
import java.io.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static com.andrikmetal.eyelocal.GalleryHome144Test.find;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w888dp-h400dp-land-369dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HomeGrid152Test {
 private static final String[] cards={"Монтажный стол","Готовые файлы","Video Master","ИИ-помощник","Управление экраном","Медиатека","Файлы","История заданий"};
 @Test public void actualHomeCardsIdenticalBothAxesAndNoCroppedCaptionsAtLargeText() throws Exception{
  RuntimeEnvironment.setFontScale(1.35f);
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   Home h=page.get();View decor=h.getWindow().getDecorView();int w=2048,height=923;
   GalleryHome144Test.layout(decor,w,height);assertTrue(h.wideMode());assertEquals("settings label must not break mid-word",1,h.navigation.getLineCount());
   var first=find(h.hub,cards[0]);assertNotNull(first);
   var grid=(ViewGroup)first.getParent();assertEquals(cards.length,grid.getChildCount());
   int[] prevY={-1,-1};int width=first.getWidth(),cellH=first.getHeight();
   assertTrue(width>Home.px(h,120));assertTrue(cellH>=Home.px(h,52));
   int maxLines=0;
   for(int i=0;i<cards.length;i++){
    var btn=find(h.hub,cards[i]);assertNotNull(cards[i],btn);assertSame(grid,btn.getParent());
    assertEquals(cards[i],width,btn.getWidth());assertEquals(cards[i],cellH,btn.getHeight());
    assertEquals(cards[i],grid.getChildAt(i%2).getLeft(),btn.getLeft());
    if(i%2==1)assertEquals(cards[i],grid.getChildAt(i-1).getTop(),btn.getTop());
    if(i>=2)assertTrue(cards[i],btn.getTop()>prevY[i%2]);
    prevY[i%2]=btn.getBottom();
    Layout text=btn.getLayout();assertNotNull(text);maxLines=Math.max(maxLines,text.getLineCount());
    assertTrue(cards[i]+": clipped lines",text.getHeight()<=btn.getHeight()-btn.getCompoundPaddingTop()-btn.getCompoundPaddingBottom());
    int last=text.getLineCount()-1;assertEquals(cards[i]+": hidden text",btn.length(),text.getLineEnd(last));assertEquals(0,text.getEllipsisCount(last));
    assertTrue(btn.isEnabled());assertTrue(btn.isClickable());
   }
   assertTrue("fixture must exercise wrapped caption",maxLines>=3);
   int gap=grid.getChildAt(1).getLeft()-first.getRight();assertTrue(gap>=Home.px(h,8));
   String capture=System.getenv("ANDRIK_HOME_GRID_SCREENSHOT");File out=new File(capture==null||capture.isBlank()?"build/screenshots/ANDRIK-152-home-landscape-large-font.png":capture);out.getParentFile().mkdirs();
   Bitmap bm=Bitmap.createBitmap(w,height,Bitmap.Config.ARGB_8888);decor.draw(new Canvas(bm));
   try(OutputStream stream=new FileOutputStream(out)){assertTrue(bm.compress(Bitmap.CompressFormat.PNG,100,stream));}bm.recycle();
   // Rotate out and back: portrait LPs/listeners should remain intact.
   HomeLandscape151Test.orient(h,false);assertSame(h.hub,first.getParent());assertSame(first,find(h.hub,cards[0]));
   HomeLandscape151Test.orient(h,true);assertSame(first,find(h.hub,cards[0]));assertTrue(first.performClick());assertEquals("montage",h.activePanel);
  }finally{RuntimeEnvironment.setFontScale(1f);}
 }
}
