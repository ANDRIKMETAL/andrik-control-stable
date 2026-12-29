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
 private static final String[] cards={"Создать клип","Сделать Shorts","Улучшить звук","Готовые файлы","Другие инструменты"};
 @Test public void guidedHomeCardsBothAxesAndNoCroppedCaptionsAtLargeText() throws Exception{
  RuntimeEnvironment.setFontScale(1.35f);
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   Home h=page.get();View decor=h.getWindow().getDecorView();int w=2048,height=923;
   GalleryHome144Test.layout(decor,w,height);assertTrue(h.wideMode());assertEquals("settings label must not break mid-word",1,h.navigation.getLineCount());
   Button first=find(h.hub,cards[0]);assertNotNull(first);var main=(ViewGroup)first.getParent();
   assertEquals(4,main.getChildCount());
   int[] prevY={-1,-1};int width=first.getWidth();assertTrue(width>Home.px(h,120));
   Button tools=find(h.hub,cards[4]);assertNotNull(tools);assertNotSame(main,tools.getParent());assertEquals(2,((ViewGroup)tools.getParent()).getChildCount());
   for(int i=0;i<cards.length;i++){
    var btn=find(h.hub,cards[i]);assertNotNull(cards[i],btn);
    if(i<3){assertSame(main,btn.getParent());assertEquals(width,btn.getWidth());}
    else assertSame(tools.getParent(),btn.getParent());
    int column=i<3?0:1;assertTrue(btn.getHeight()>=Home.px(h,52));assertTrue(btn.getTop()>prevY[column]);prevY[column]=btn.getTop();
    Layout text=btn.getLayout();assertNotNull(text);
    assertTrue(cards[i]+": clipped lines",text.getHeight()<=btn.getHeight()-btn.getCompoundPaddingTop()-btn.getCompoundPaddingBottom());
    int last=text.getLineCount()-1;assertEquals(cards[i]+": hidden text",btn.length(),text.getLineEnd(last));assertEquals(0,text.getEllipsisCount(last));
    assertTrue(btn.isEnabled());assertTrue(btn.isClickable());
   }
   assertNull(find(h.hub,"Состояние телефона"));assertNull(find(h.hub,"История заданий"));
   String capture=System.getenv("ANDRIK_HOME_GRID_SCREENSHOT");File out=new File(capture==null||capture.isBlank()?"build/screenshots/ANDRIK-165-home-landscape-large-font.png":capture);out.getParentFile().mkdirs();
   Bitmap bm=Bitmap.createBitmap(w,height,Bitmap.Config.ARGB_8888);decor.draw(new Canvas(bm));
   try(OutputStream stream=new FileOutputStream(out)){assertTrue(bm.compress(Bitmap.CompressFormat.PNG,100,stream));}bm.recycle();
   HomeLandscape151Test.orient(h,false);assertSame(h.hub,first.getParent());assertSame(first,find(h.hub,cards[0]));
   HomeLandscape151Test.orient(h,true);assertSame(first,find(h.hub,cards[0]));assertTrue(first.performClick());assertEquals("montage",h.activePanel);
  }finally{RuntimeEnvironment.setFontScale(1f);}
 }
}
