package com.andrikmetal.eyelocal;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;
import static com.andrikmetal.eyelocal.StemMixer147Test.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34,qualifiers="w393dp-h850dp-xhdpi")
public final class StemTimeline150Test {
 static final int RATE=StemMix.RATE;
 @Before public void reset(){app().getSharedPreferences("stemMixerView152",0).edit().clear().commit();app().getSharedPreferences("studioStemMixer147",0).edit().clear().commit();app().getSharedPreferences("studioStemLibrary150",0).edit().clear().commit();}
 static void feed(StemSession s,int i,int secs)throws Exception{File wav=source(app(),i,RATE,secs);s.loadLane(i,Uri.fromFile(wav),()->false,t->{});wav.delete();}
 static View hit(View root,String text){View v=find(root,text);assertNotNull(text,v);return v;}
 static void exact(View root,String a,String b){
  hit(root,"Точный диапазон").performClick();AlertDialog d=ShadowAlertDialog.getLatestAlertDialog();View v=d.getWindow().getDecorView();
  ((EditText)hit(v,"Начало диапазона")).setText(a);((EditText)hit(v,"Конец диапазона")).setText(b);d.getButton(-1).performClick();assertFalse(d.isShowing());
 }
 static void layout(View r){r.measure(View.MeasureSpec.makeMeasureSpec(786,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1700,View.MeasureSpec.EXACTLY));r.layout(0,0,786,1700);}
 static void tap(View v,float x){long t=SystemClock.uptimeMillis();MotionEvent a=MotionEvent.obtain(t,t,MotionEvent.ACTION_DOWN,x,8,0),b=MotionEvent.obtain(t,t+60,MotionEvent.ACTION_UP,x,8,0);v.dispatchTouchEvent(a);v.dispatchTouchEvent(b);a.recycle();b.recycle();}
 @Test public void twoSecondsOnlyMuteSelectedVoiceRestoreAndFadeDrums()throws Exception{
  StemSession s=new StemSession(app());feed(s,0,6);feed(s,2,6);
  try(var page=Robolectric.buildActivity(StemMixerActivity.class).setup()){
   View root=page.get().getWindow().getDecorView();layout(root);exact(root,"0:01.250","3.250");
   hit(root,"Заглушить: Вокал").performClick();assertFalse(s.load()[0].mute());assertFalse(s.load()[2].mute());
   var p=s.edits();assertEquals(1,p.regions().size());var r=p.regions().get(0);assertEquals(0,r.lane());assertEquals(55125,r.from());assertEquals(143325,r.to());assertEquals(StemEdits.Kind.MUTE,r.kind());
   hit(root,"Заглушить: Вокал").performClick();assertTrue(s.edits().empty());hit(root,"Отменить правку").performClick();assertEquals(1,s.edits().regions().size());hit(root,"Повторить правку").performClick();assertTrue(s.edits().empty());
   hit(root,"Волна и перемотка: Ударные").performClick();hit(root,"Затухание в диапазоне").performClick();assertEquals(StemEdits.Kind.FADE_OUT,s.edits().regions().get(0).kind());assertEquals(2,s.edits().regions().get(0).lane());
   hit(root,"Снять выделение").performClick();hit(root,"Заглушить: Вокал").performClick();assertTrue(s.load()[0].mute());assertFalse(s.load()[2].mute());
  }assertEquals(1,new StemSession(app()).edits().regions().size());
 }
 @Test public void copyDrumsAtPlayheadIntoEmptyLaneAndUndo()throws Exception{
  StemSession s=new StemSession(app());feed(s,2,6);
  try(var page=Robolectric.buildActivity(StemMixerActivity.class).setup()){
   View root=page.get().getWindow().getDecorView();layout(root);exact(root,"1","3");hit(root,"Копировать диапазон").performClick();
   idleUntil(()->hit(root,"Вставить у курсора").isEnabled());hit(root,"Снять выделение").performClick();layout(root);
   View empty=hit(root,"Волна и перемотка: Клавиши");tap(empty,empty.getWidth()*.75f);
   hit(root,"Вставить у курсора").performClick();var cp=s.edits().clips().get(0);assertEquals(4,cp.lane());assertEquals(2L*RATE,cp.clip().length());
   assertEquals(4.5*RATE,cp.at(),2);assertNotNull(find(root,"Соло: Клавиши"));assertEquals((long)(6.5*RATE),s.editedDuration(s.load()));
   hit(root,"Отменить правку").performClick();assertTrue(s.edits().clips().isEmpty());hit(root,"Повторить правку").performClick();assertEquals(1,s.edits().clips().size());
  }
 }
 @Test public void toolbarZoomSharesClockAcrossAllLanesAndManualABMarks()throws Exception{
  StemSession s=new StemSession(app());feed(s,0,8);
  try(var page=Robolectric.buildActivity(StemMixerActivity.class).setup()){
   View root=page.get().getWindow().getDecorView();layout(root);View ruler=hit(root,"Шкала времени");tap(ruler,ruler.getWidth()*.5f);
   hit(root,"Увеличить шкалу").performClick();tap(ruler,ruler.getWidth()*.25f);hit(root,"Поставить начало A").performClick();
   View v=hit(root,"Волна и перемотка: Вокал");tap(v,v.getWidth()*.75f);hit(root,"Поставить конец B").performClick();
   hit(root,"Заглушить: Вокал").performClick();var r=s.edits().regions().get(0);assertEquals(3L*RATE,r.from(),2);assertEquals(5L*RATE,r.to(),2);
  }
 }
}
