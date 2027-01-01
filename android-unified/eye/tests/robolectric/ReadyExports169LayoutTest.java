package com.andrikmetal.eyelocal;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static com.andrikmetal.eyelocal.ReadyExports145Test.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w392dp-h850dp-port-320dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ReadyExports169LayoutTest {
 private static void check(Home h,View root,int w,int height,String env)throws Exception{
  GalleryHome144Test.layout(root,w,height);
  View name=button(h.readyExports,"ANDRIK_MONTAGE_2_b.mp4");
  View thumb=described(h.readyExports,"Превью ANDRIK_MONTAGE_2_b.mp4");
  View trash=described(h.readyExports,"Удалить ANDRIK_MONTAGE_2_b.mp4");
  assertNotNull(name);assertNotNull(thumb);assertNotNull(trash);
  ViewGroup card=(ViewGroup)thumb.getParent();
  assertSame(card,trash.getParent());assertEquals(3,card.getChildCount());
  assertTrue(thumb.getRight()<=card.getChildAt(1).getLeft());
  assertTrue(card.getChildAt(1).getRight()<=trash.getLeft());
  assertTrue(trash.getRight()<=card.getWidth());
  assertTrue(card.getHeight()>=Home.px(h,48));
  assertTrue("name stays legible",name.getWidth()>=Home.px(h,80));
  String file=System.getenv(env);
  if(file!=null&&!file.isBlank()){
   Bitmap image=Bitmap.createBitmap(w,height,Bitmap.Config.ARGB_8888);root.draw(new Canvas(image));
   File f=new File(file);f.getParentFile().mkdirs();try(OutputStream out=new FileOutputStream(f)){assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,out));}image.recycle();
  }
 }
 @Test public void actualReadyFilesCardsFitPortraitAndLandscape()throws Exception{
  fixture();
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   Home h=page.get();h.showPanel("exports");
   until(()->button(h.readyExports,"ANDRIK_MONTAGE_2_b.mp4")!=null);
   View root=h.getWindow().getDecorView();check(h,root,784,1700,"ANDRIK_EXPORTS_PORTRAIT_SCREENSHOT");
   HomeLandscape151Test.orient(h,true);
   check(h,root,1700,784,"ANDRIK_EXPORTS_LANDSCAPE_SCREENSHOT");
  }
 }
}
