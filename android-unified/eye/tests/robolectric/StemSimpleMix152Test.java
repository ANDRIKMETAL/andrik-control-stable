package com.andrikmetal.eyelocal;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import static com.andrikmetal.eyelocal.StemTimeline150Test.*;
import static com.andrikmetal.eyelocal.StemMixer147Test.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34,qualifiers="w393dp-h850dp-port-xhdpi")
public final class StemSimpleMix152Test {
 @Before public void init(){new StemTimeline150Test().reset();}
 static String cached(StemSession s,File input,int count,String title)throws Exception{
  String key;try(InputStream in=new FileInputStream(input)){key=StemLibrary.spleeterFingerprint(in,count,()->false);}
  File[] files=new File[count];byte[][] peaks=new byte[count][];
  for(int j=0;j<count;j++){files[j]=new File(s.home,"part-"+UUID.randomUUID()+".pcm");
   try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(files[j])))){for(int f=0;f<StemMix.RATE;f++){
    float a=(float)((.18+.13*Math.cos(f/(double)StemMix.RATE*(j+1)*16))*Math.sin(2*Math.PI*f*(130+13*j)/StemMix.RATE));out.writeFloat(a);out.writeFloat(a);}}
   peaks[j]=StemMix.peaks(files[j],()->false);}
  s.rememberSeparated(key,title,files,peaks);return key;
 }
 static void shot(View root)throws Exception{String path=System.getenv("ANDRIK_SIMPLE_MIXER_SCREENSHOT");if(path==null||path.isBlank())return;
  layout(root);Bitmap b=Bitmap.createBitmap(786,1700,Bitmap.Config.ARGB_8888);root.draw(new Canvas(b));try(var out=new FileOutputStream(path)){assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,out));}b.recycle();}
 @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) public void chooseFiveThenAdjustSaveResetAndSwitchViewsWithoutResplitting()throws Exception{
  var s=new StemSession(app());File original=source(app(),2,44100,1);String title="Контрольный микс.wav";cached(s,original,5,title);String authority="studio.simple.fixture";
  register(new FilesProvider(app().getCacheDir(),original),authority);var media=new FilesProvider(app().getCacheDir(),null);register(media,"media");
  try(var page=Robolectric.buildActivity(StemMixerActivity.class).setup()){
   var a=page.get();View r=a.getWindow().getDecorView();hit(r,"Разделить MP3 / WAV  ·  ИИ").performClick();AlertDialog d=ShadowAlertDialog.getLatestAlertDialog();
   hit(d.getWindow().getDecorView(),"Быстрый · 5 партий   /   Spleeter").performClick();assertNull(shadowOf(a).getNextStartedActivityForResult());d.getButton(-1).performClick();org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
   var request=shadowOf(a).getNextStartedActivityForResult();assertNotNull("Choice confirmation must launch audio SAF",request);assertEquals("audio/*",request.intent.getType());a.onActivityResult(request.requestCode,Activity.RESULT_OK,new Intent().setData(Uri.parse("content://"+authority+"/song")));
   idleUntil(()->find(r,"Открыто из памяти телефона · без ИИ.")!=null);assertEquals(5,s.activeSpleeterStems());
   hit(r,"Название трека: "+title);hit(r,"Сохранить WAV: Фортепиано");assertNull(find(r,"Добавить файл: Гитара"));hit(r,"Перемотка песни");
   SeekBar gain=(SeekBar)hit(r,"Громкость: Вокал");assertEquals(240,gain.getProgress());gain.setKeyProgressIncrement(1);gain.onKeyDown(KeyEvent.KEYCODE_DPAD_RIGHT,new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT));assertEquals(.1,s.load()[0].db(),.001);
   hit(r,"Соло: Ударные").performClick();assertTrue(hit(r,"Соло: Ударные").isSelected());hit(r,"Соло: Ударные").performClick();shot(r);
   hit(r,"Заглушить: Бас").performClick();assertTrue(s.load()[3].mute());hit(r,"Открыть монтажный стол").performClick();hit(r,"Волна и перемотка: Вокал");assertTrue(hit(r,"Заглушить: Бас").isSelected());
   hit(r,"Открыть простой микшер").performClick();assertEquals(241,((SeekBar)hit(r,"Громкость: Вокал")).getProgress());
   hit(r,"Сохранить WAV: Фортепиано").performClick();ShadowAlertDialog.getLatestAlertDialog().getButton(-1).performClick();idleUntil(()->find(r,"Партия сохранена: Music/ANDRIK Studio/MASTERING/STEMS")!=null);assertTrue(media.published);
   try(InputStream in=new FileInputStream(media.saved)){var info=MasterWav.read(in,(rate,ch,l,rr)->{},()->false);assertEquals(44100,info.frames());assertEquals(32,info.bits());}
   StemLandscape150Test.orient(a,true);hit(r,"Сбросить уровни микшера").performClick();ShadowAlertDialog.getLatestAlertDialog().getButton(-1).performClick();org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();assertEquals(0,s.load()[0].db(),.001);assertFalse(s.load()[3].mute());assertNotNull(hit(r,"Перемотка песни"));
  }
 }
 @Test public void twoLaneRenderingNamesBackingAndOmitsDrumsAndPiano()throws Exception{
  StemSession s=new StemSession(app());File input=source(app(),0,44100,1);String key=cached(s,input,2,"Проверка двух партий");assertTrue(s.openSaved(key));
  try(var page=Robolectric.buildActivity(StemMixerActivity.class).setup()){
   var a=page.get();var r=a.getWindow().getDecorView();hit(r,"Открыть простой микшер").performClick();
   hit(r,"Громкость: Инструментал");hit(r,"Громкость: Вокал");assertNull(find(r,"Громкость: Ударные"));assertNull(find(r,"Волна и перемотка: Фортепиано"));
   hit(r,"Открыть монтажный стол").performClick();hit(r,"Волна и перемотка: Инструментал");assertNull(find(r,"Волна и перемотка: Ударные"));
  }
 }
}
