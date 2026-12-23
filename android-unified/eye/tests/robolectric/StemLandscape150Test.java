package com.andrikmetal.eyelocal;
import android.content.res.Configuration;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.concurrent.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static com.andrikmetal.eyelocal.StemTimeline150Test.*;
import static com.andrikmetal.eyelocal.StemMixer147Test.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34,qualifiers="w393dp-h850dp-port-xhdpi")
public final class StemLandscape150Test {
 @Before public void init(){new StemTimeline150Test().reset();}
 static void orient(StemMixerActivity a,boolean land){
  String qualifier=land?"w850dp-h393dp-land-xhdpi":"w393dp-h850dp-port-xhdpi";
  RuntimeEnvironment.setQualifiers(qualifier);Configuration cfg=new Configuration(a.getResources().getConfiguration());cfg.orientation=land?Configuration.ORIENTATION_LANDSCAPE:Configuration.ORIENTATION_PORTRAIT;
  a.onConfigurationChanged(cfg);View root=a.getWindow().getDecorView();int w=land?1700:786,h=land?786:1700;
  for(int k=0;k<2;k++){root.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));root.layout(0,0,w,h);}
 }
 @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) public void rotateKeepsRangeAndHistoryAndDrawsSixTracksAndRightTools()throws Exception{
  StemSession session=new StemSession(app());for(int i:new int[]{0,1,2,3})feed(session,i,8);
  try(var page=Robolectric.buildActivity(StemMixerActivity.class).setup()){
   var a=page.get();View root=a.getWindow().getDecorView();layout(root);exact(root,"2","4");hit(root,"Заглушить: Вокал").performClick();
   hit(root,"Волна и перемотка: Ударные").performClick();orient(a,true);assertEquals(1,session.edits().regions().size());assertNotNull(hit(root,"Соло: Ударные"));
   View rail=hit(root,"Панель монтажа справа"),wave=hit(root,"Волна и перемотка: Остальное"),ruler=hit(root,"Шкала времени");int[] r=new int[2],w=new int[2];rail.getLocationOnScreen(r);wave.getLocationOnScreen(w);
   assertTrue("Rail right of timeline",r[0]>=w[0]+wave.getWidth());assertTrue("Last lane visible",w[1]>=0&&w[1]+wave.getHeight()<=root.getHeight());assertEquals(wave.getWidth(),ruler.getWidth());
   assertTrue(hit(root,"Отменить правку").isEnabled());assertTrue(hit(root,"Заглушить: Вокал").isSelected());
   String path=System.getenv("ANDRIK_MIXER_LANDSCAPE_SCREENSHOT");if(path!=null&&!path.isBlank()){Bitmap bm=Bitmap.createBitmap(1700,786,Bitmap.Config.ARGB_8888);
    root.draw(new Canvas(bm));try(OutputStream out=new FileOutputStream(path)){assertTrue(bm.compress(Bitmap.CompressFormat.PNG,100,out));}bm.recycle();}
   orient(a,false);assertNull(find(root,"Панель монтажа справа"));assertNotNull(hit(root,"Соло: Ударные"));hit(root,"Заглушить: Вокал").performClick();assertTrue(session.edits().regions().isEmpty());assertFalse(session.load()[0].mute());
  }
 }
 @Test public void inFlightJobIsNotRestartedOrCancelledWhenRotated()throws Exception{
  try(var page=Robolectric.buildActivity(StemMixerActivity.class).setup()){
   var a=page.get();View root=a.getWindow().getDecorView();hit(root,"Открыть монтажный стол").performClick();var gate=new CountDownLatch(1);var entered=new CountDownLatch(1);
   try{var m=StemMixerActivity.class.getDeclaredMethod("run",String.class,StemMixerActivity.Task.class,boolean.class);m.setAccessible(true);
    m.invoke(a,"Обрабатываю…",(StemMixerActivity.Task)flag->{entered.countDown();if(!gate.await(10,TimeUnit.SECONDS))throw new IOException("Timeout");assertFalse(flag.get());return "Задача завершилась после поворота.";},false);
    assertTrue(entered.await(5,TimeUnit.SECONDS));orient(a,true);
    assertTrue(hit(root,"Обрабатываю…").isShown());assertTrue(hit(root,"Отмена").isShown());assertFalse(hit(root,"Шкала времени").isEnabled());
   }finally{gate.countDown();}
   idleUntil(()->find(root,"Задача завершилась после поворота.")!=null);
  }
 }
}
