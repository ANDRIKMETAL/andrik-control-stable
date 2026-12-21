package com.andrikmetal.eyelocal;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w360dp-h800dp-port")
public final class Montage143WorkspaceLayoutTest {
 @Test public void widePreviewAndCenteredTransportLeaveAnUnobstructedRuler() throws Exception {
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");
   var m=home.montage;
   var d=new Bundle();d.putInt("count",1);d.putInt("selected",0);
   var base=StudioPhotoProvider.importRoot(home);assertTrue(base.isDirectory()||base.mkdirs());
   var fixture=new java.io.File(base,"12345678901234567890123456789012.mp4");
   java.nio.file.Files.write(fixture.toPath(),new byte[]{1,2,3});
   var row=new Bundle();String uri=StudioPhotoProvider.importUri(home,fixture.getName()).toString();
   row.putString("uri",uri);row.putLong("duration",5000);row.putString("from","0");row.putString("to","5");
   row.putInt("width",1920);row.putInt("height",1080);d.putBundle("clip.0",row);m.restore(d);
   View root=home.findViewById(android.R.id.content);
   int w=Home.px(home,360),h=Home.px(home,800);
   root.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
   root.layout(0,0,w,h);
   var header=m.top();
   assertTrue(header.projectFrame.isShown());
   assertTrue(header.projectFrame.getWidth()>=w-Home.px(home,14));
   assertEquals(16f/9,header.projectFrame.getWidth()/(float)header.projectFrame.getHeight(),.035f);
   var player=header.project;var transport=(ViewGroup)player.getParent();
   assertEquals(transport.getWidth()/2f,(player.getLeft()+player.getRight())/2f,1.0f);
   var tools=(View)header.redo.getParent();
   assertTrue(player.getRight()<=tools.getLeft());
   assertTrue(header.projectClock.getWidth()>Home.px(home,135));
   assertTrue(header.getBottom()<=home.dashboard.getTop());
   assertTrue(home.dashboard.getBottom()<=m.dock().getTop());
  }
 }
}
