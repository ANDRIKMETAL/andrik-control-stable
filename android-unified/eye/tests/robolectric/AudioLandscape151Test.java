package com.andrikmetal.eyelocal;

import android.app.Activity;
import android.content.*;
import android.content.res.Configuration;
import android.database.*;
import android.graphics.*;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static com.andrikmetal.eyelocal.StudioConsoleTest.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w393dp-h850dp-port-xhdpi")
public final class AudioLandscape151Test {
 static void turn(Activity a,boolean land){
  String qual=land?"w850dp-h393dp-land-xhdpi":"w393dp-h850dp-port-xhdpi";
  RuntimeEnvironment.setQualifiers(qual);
  Configuration cfg=new Configuration(a.getResources().getConfiguration());cfg.orientation=land?Configuration.ORIENTATION_LANDSCAPE:Configuration.ORIENTATION_PORTRAIT;
  a.onConfigurationChanged(cfg);View root=a.getWindow().getDecorView();
  for(int k=0;k<2;k++)layout(root,land?1700:786,land?786:1700);
 }
 static void leftOf(View left,View right){
  assertNotNull(left);assertNotNull(right);int[] a=new int[2],b=new int[2];
  left.getLocationOnScreen(a);right.getLocationOnScreen(b);assertTrue(left.isShown());assertTrue(right.isShown());
  assertTrue(left.getWidth()>0&&right.getWidth()>0);assertTrue(a[0]+left.getWidth()<=b[0]+1);
 }
 static void png(View root,String env)throws Exception{
  String path=System.getenv(env);if(path!=null&&!path.isBlank())try(OutputStream out=new FileOutputStream(path)){
   Bitmap bm=snapshot(root);try{assertTrue(bm.compress(Bitmap.CompressFormat.PNG,100,out));}finally{bm.recycle();}
  }
 }
 static void waitForGate(CountDownLatch gate){
  try{if(!gate.await(25,TimeUnit.SECONDS))throw new IllegalStateException("Test timed out");}
  catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}
 }
 static File tone(Context app)throws IOException{
  File file=new File(app.getCacheDir(),"Проверка студии.wav");int n=44100;
  try(var out=new DataOutputStream(new FileOutputStream(file))){
   out.writeBytes("RIFF");out.writeInt(Integer.reverseBytes(36+2*n));out.writeBytes("WAVEfmt ");out.writeInt(Integer.reverseBytes(16));
   out.writeShort(Short.reverseBytes((short)1));out.writeShort(Short.reverseBytes((short)1));out.writeInt(Integer.reverseBytes(n));out.writeInt(Integer.reverseBytes(2*n));
   out.writeShort(Short.reverseBytes((short)2));out.writeShort(Short.reverseBytes((short)16));out.writeBytes("data");out.writeInt(Integer.reverseBytes(n*2));
   for(int i=0;i<n;i++)out.writeShort(Short.reverseBytes((short)(4096*Math.sin(2*Math.PI*440*i/n))));
  }return file;
 }
 @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) public void masterJobSurvivesThenManualControlsAndTransportStayAttached()throws Exception{
  Context app=RuntimeEnvironment.getApplication();File song=tone(app);
  CountDownLatch gate=new CountDownLatch(1),enter=new CountDownLatch(1);
  new FilesProvider(app,"andrik.land151.song",song,false){
   @Override public Cursor query(Uri u,String[] p,String w,String[] a,String o){enter.countDown();waitForGate(gate);return super.query(u,p,w,a,o);}
  };
  try(var ctl=Robolectric.buildActivity(MasteringActivity.class).setup()){
   var a=ctl.get();View root=a.getWindow().getDecorView();
   MasterCompare compare=find(root,MasterCompare.class,null);AtomicInteger detached=new AtomicInteger();
   compare.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
    public void onViewAttachedToWindow(View ignored){}public void onViewDetachedFromWindow(View ignored){detached.incrementAndGet();}
   });
   click(root,"Выбрать трек");int code=shadowOf(a).getNextStartedActivityForResult().requestCode;
   a.onActivityResult(code,Activity.RESULT_OK,new Intent().setData(Uri.parse("content://andrik.land151.song/input")));
   try{assertTrue(enter.await(8,TimeUnit.SECONDS));turn(a,true);
    assertTrue(find(root,Button.class,"Отменить обработку").isShown());
    assertFalse(find(root,Button.class,"Выбрать трек").isEnabled());
   }finally{gate.countDown();}
   ready(()->find(root,TextView.class,"Анализ готов: "+song.getName())!=null);
   click(root,"Профи");turn(a,false);
   click(root,"+  Параметрический EQ · точно");
   EditText hz=find(root,EditText.class,"Частота, Гц");hz.setText("875");
   turn(a,true);Button pro=find(root,Button.class,"Профи");
   assertTrue(pro.isSelected());assertSame(hz,find(root,EditText.class,"Частота, Гц"));assertEquals("875",hz.getText().toString());
   leftOf(find(root,ScrollView.class,"Панель мастеринга слева"),find(root,StudioEqPanel.class,null));
   assertTrue(find(root,Button.class,"Экспорт MP3, WAV или FLAC").isShown());
   assertEquals(0,detached.get());assertSame(compare,find(root,MasterCompare.class,null));
   png(root,"ANDRIK_MASTER_LANDSCAPE_SCREENSHOT");turn(a,false);assertEquals("875",hz.getText().toString());assertTrue(pro.isSelected());
  }finally{gate.countDown();song.delete();}
 }
 @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) public void normalizationJobSettingsAndCompletionSurviveTurn()throws Exception{
  Context app=RuntimeEnvironment.getApplication();String authority="andrik.land151.album";CountDownLatch gate=new CountDownLatch(1),enter=new CountDownLatch(1);
  AtomicInteger runs=new AtomicInteger();
  new FilesProvider(app,authority,new File(app.getCacheDir(),"unused"),false){
   @Override public Cursor query(Uri u,String[] fields,String w,String[] a,String o){runs.incrementAndGet();enter.countDown();waitForGate(gate);return new MatrixCursor(fields);}
  };
  try(var ctl=Robolectric.buildActivity(TrackLevelActivity.class).setup()){
   var a=ctl.get();View root=a.getWindow().getDecorView();
   var goal=find(root,RadioButton.class,"−15 LUFS");goal.performClick();
   var wav=find(root,RadioButton.class,"WAV · 24 бит");wav.performClick();turn(a,true);
   leftOf(goal,find(root,Button.class,"Выбрать папку с треками"));assertTrue(goal.isChecked()&&wav.isChecked());
   png(root,"ANDRIK_TRACK_LEVEL_LANDSCAPE_SCREENSHOT");click(root,"Выбрать папку с треками");
   a.onActivityResult(shadowOf(a).getNextStartedActivityForResult().requestCode,Activity.RESULT_OK,new Intent().setData(DocumentsContract.buildTreeDocumentUri(authority,"album")));
   try{assertTrue(enter.await(8,TimeUnit.SECONDS));turn(a,false);turn(a,true);assertFalse(goal.isEnabled());assertTrue(wav.isChecked());
    assertTrue(find(root,Button.class,"Остановить обработку").isShown());}finally{gate.countDown();}
   ready(goal::isEnabled);assertEquals(1,runs.get());assertTrue(goal.isChecked());assertTrue(wav.isChecked());
   assertFalse(find(root,Button.class,"Остановить обработку").isShown());
  }finally{gate.countDown();}
 }
 @Test public void inMemoryPreviewUsesSameBitmapOnBothSidesOfTurn(){
  Bitmap captured=Bitmap.createBitmap(64,48,Bitmap.Config.ARGB_8888);Eye.picture=captured;
  try(var ctl=Robolectric.buildActivity(Preview.class).setup()){
   Preview a=ctl.get();View root=a.getWindow().getDecorView();assertNull(Eye.picture);turn(a,true);
   leftOf(find(root,Button.class,"Сохранить в Pictures/ANDRIK"),find(root,ImageView.class,"Снимок в памяти"));
   assertFalse(a.isFinishing());turn(a,false);assertSame(captured,a.image);
   assertTrue((a.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0);
  }finally{Eye.picture=null;captured.recycle();}
 }
}
