package com.andrikmetal.eyelocal;

import android.graphics.drawable.Drawable;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.TextView;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w393dp-h760dp-port")
public final class MasterCompareRenderTest {
 @Test public void clockTicksAndResyncDoNotRewritePlaybackStatus()throws Exception{
  try(var page=Robolectric.buildActivity(MasteringActivity.class).setup()){
   MasterCompare view=(MasterCompare)field(MasteringActivity.class,"compare").get(page.get());
   var status=(TextView)field(MasterCompare.class,"status").get(view);
   var clock=(TextView)field(MasterCompare.class,"clock").get(view);
   var a=(Button)field(MasterCompare.class,"a").get(view);
   AtomicInteger rewrites=new AtomicInteger();
   status.addTextChangedListener(new TextWatcher(){
    public void beforeTextChanged(CharSequence s,int start,int count,int after){}
    public void onTextChanged(CharSequence s,int start,int before,int count){rewrites.incrementAndGet();}
    public void afterTextChanged(Editable s){}
   });
   Class<?> state=Class.forName(MasterCompare.class.getName()+"$State");
   Constructor<?> ctor=state.getDeclaredConstructor(int.class,boolean.class,boolean.class,boolean.class,
       int.class,int.class,int.class,String.class,boolean.class);
   ctor.setAccessible(true);
   Method publish=MasterCompare.class.getDeclaredMethod("publish",state);publish.setAccessible(true);
   int generation=field(MasterCompare.class,"generation").getInt(view);
   render(view,publish,ctor,generation,true,false,0,0,null);
   assertEquals("Звучит A · оригинал",status.getText().toString());
   Drawable aBackground=a.getBackground();
   for(int i=1;i<=30;i++)render(view,publish,ctor,generation,true,i%2==0,0,i*100,null);
   assertEquals("Звучит A · оригинал",status.getText().toString());
   assertEquals("0:03 / 4:59",clock.getText().toString());
   assertEquals(1,rewrites.get());
   assertSame(aBackground,a.getBackground());

   render(view,publish,ctor,generation,true,false,1,3100,null);
   assertEquals("Звучит B · мастер",status.getText().toString());
   assertEquals(2,rewrites.get());
   render(view,publish,ctor,generation,false,false,1,3200,null);
   assertEquals("Выбрана версия B · мастер",status.getText().toString());
   assertEquals(3,rewrites.get());
   render(view,publish,ctor,generation,false,false,1,3200,"Плеер не смог открыть мастер.");
   assertEquals("Плеер не смог открыть мастер.",status.getText().toString());
  }
 }
 private static Field field(Class<?> owner,String name)throws Exception{
  Field f=owner.getDeclaredField(name);f.setAccessible(true);return f;
 }
 private static void render(MasterCompare view,Method publish,Constructor<?> ctor,int generation,
          boolean playing,boolean seeking,int side,int ms,String message)throws Exception{
  publish.invoke(view,ctor.newInstance(generation,true,playing,seeking,side,ms,299000,message,false));
  shadowOf(Looper.getMainLooper()).idle();
 }
}
