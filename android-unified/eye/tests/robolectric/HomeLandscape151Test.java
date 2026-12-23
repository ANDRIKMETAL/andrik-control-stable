package com.andrikmetal.eyelocal;

import android.content.res.Configuration;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static com.andrikmetal.eyelocal.GalleryHome144Test.find;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34,qualifiers="w393dp-h850dp-port-xhdpi")
public class HomeLandscape151Test {
 static void orient(Home home,boolean wide){
  RuntimeEnvironment.setQualifiers(wide?"w850dp-h393dp-land-xhdpi":"w393dp-h850dp-port-xhdpi");
  Configuration c=new Configuration(home.getResources().getConfiguration());c.orientation=wide?Configuration.ORIENTATION_LANDSCAPE:Configuration.ORIENTATION_PORTRAIT;
  home.onConfigurationChanged(c);layout(home,wide);
 }
 static void layout(Home h,boolean wide){View root=h.getWindow().getDecorView();int w=wide?1700:786,height=wide?786:1700;
  for(int i=0;i<2;i++){root.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));root.layout(0,0,w,height);}
 }
 @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) public void homeGridAndPanelRotationPreserveExistingControls()throws Exception{
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   Home h=page.get();layout(h,false);Button shorts=find(h.hub,"Shorts"),montage=find(h.hub,"Монтажный стол");
   int gen=h.generation;var movie=h.montage;var master=h.master;
   orient(h,true);assertTrue(h.wideMode());assertSame(shorts,find(h.hub,"Shorts"));assertSame(montage,find(h.hub,"Монтажный стол"));
   int[] a=new int[2],b=new int[2];shorts.getLocationOnScreen(a);montage.getLocationOnScreen(b);assertTrue(b[0]>a[0]);
   String capture=System.getenv("ANDRIK_HOME_LANDSCAPE_SCREENSHOT");if(capture!=null&&!capture.isBlank()){
    Bitmap bm=Bitmap.createBitmap(1700,786,Bitmap.Config.ARGB_8888);h.getWindow().getDecorView().draw(new Canvas(bm));try(OutputStream out=new FileOutputStream(capture)){assertTrue(bm.compress(Bitmap.CompressFormat.PNG,100,out));}bm.recycle();
   }
   h.showPanel("assistant");h.command.setText("Сохрани этот текст");var edit=h.command;orient(h,false);
   assertSame(edit,h.command);assertEquals("Сохрани этот текст",h.command.getText().toString());assertEquals("assistant",h.activePanel);
   assertEquals(gen,h.generation);assertSame(movie,h.montage);assertSame(master,h.master);
   h.showPanel("sound");Button first=find(h.panels.get("sound"),"ANDRIK Mastering Studio"),second=find(h.panels.get("sound"),"Выровнять папку · LUFS");
   orient(h,true);assertSame(first,find(h.panels.get("sound"),"ANDRIK Mastering Studio"));assertSame(first.getParent(),second.getParent());
   assertEquals("sound",h.activePanel);orient(h,false);assertSame(h.panels.get("sound"),first.getParent());assertSame(first,find(h.panels.get("sound"),"ANDRIK Mastering Studio"));
  }
 }
 @Test public void activeMontageRotatesWithoutDetachingPreviewOrRestartingExport(){
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   Home h=page.get();h.showPanel("montage");layout(h,false);var host=(LinearLayout)h.montage.top().getParent();var preview=h.montage.top();var dock=h.montage.dock();
   assertSame(host,h.dashboard.getParent());assertEquals(LinearLayout.VERTICAL,host.getOrientation());
   h.film.busy=true;int gen=h.generation;orient(h,true);
   assertSame(host,preview.getParent());assertSame(host,h.dashboard.getParent());assertEquals(LinearLayout.HORIZONTAL,host.getOrientation());
   assertSame(dock,h.montage.dock());assertTrue(h.film.busy);assertEquals(gen,h.generation);assertEquals("montage",h.activePanel);
   orient(h,false);assertSame(host,preview.getParent());assertSame(host,h.dashboard.getParent());assertEquals(LinearLayout.VERTICAL,host.getOrientation());
   assertTrue(h.film.busy);h.film.busy=false;h.showPanel("");assertEquals("",h.activePanel);
  }
 }
}
