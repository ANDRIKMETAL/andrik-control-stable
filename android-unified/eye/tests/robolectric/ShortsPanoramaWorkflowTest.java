package com.andrikmetal.eyelocal;

import android.graphics.Matrix;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowMediaMetadataRetriever;
import org.robolectric.shadows.util.DataSource;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w393dp-h780dp-port")
public final class ShortsPanoramaWorkflowTest {
 @Test public void actualShortsDialogKeepsAutoDefaultAndFullFrameChoice() throws Exception {
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();
   var root=show(home,1920,1080);
   var select=take(root,Spinner.class).get(0);
   assertEquals("Авто · по композиции",select.getSelectedItem());
   assertEquals("Панорама ↔",select.getItemAtPosition(4));
   var speed=take(root,SeekBar.class).get(0);
   var amplitude=take(root,SeekBar.class).get(1);
   assertEquals(100,amplitude.getProgress());
   assertEquals(View.GONE,((View)speed.getParent()).getVisibility());
   assertEquals(3,speed.getProgress());
   var full=take(root,CheckBox.class).get(0);
   full.setChecked(true);
   var range=take(root,EditText.class);
   range.get(0).setText("64");range.get(1).setText("100");
   select.setSelection(4);layout(root);
   assertEquals(View.GONE,full.getVisibility());
   assertTrue(has(root,"плавно скользит"));
   assertEquals(View.VISIBLE,((View)speed.getParent()).getVisibility());
   speed.setProgress(7);amplitude.setProgress(30);layout(root);
   assertTrue(has(root,"Амплитуда панорамы · 30%"));
   assertTrue(has(root,"Скорость панорамы · 2×"));
   select.setSelection(1);layout(root);
   assertEquals(View.GONE,((View)speed.getParent()).getVisibility());
   select.setSelection(4);layout(root);
   assertEquals(7,speed.getProgress());
   assertEquals(30,amplitude.getProgress());
   select.setSelection(0);layout(root);
   assertEquals(View.VISIBLE,full.getVisibility());
   assertTrue(full.isChecked());
   assertEquals("64",range.get(0).getText().toString());
   assertEquals("100",range.get(1).getText().toString());
   ShadowAlertDialog.getLatestAlertDialog().dismiss();
   root=show(home,1080,1920);
   take(root,Spinner.class).get(0).setSelection(4);layout(root);
   assertTrue(has(root,"нет запаса по ширине"));
   assertEquals(View.GONE,((View)take(root,SeekBar.class).get(0).getParent()).getVisibility());
   ShadowAlertDialog.getLatestAlertDialog().dismiss();
  }
 }
 @Test public void effectStartsAtLeftEvenWithNonzeroTimestamp(){
  var effect=new ShortsPanFrame(36_000);
  var output=effect.configure(1920,1080);
  assertEquals(1080,output.getWidth());assertEquals(1920,output.getHeight());
  assertTrue(translation(effect.getMatrix(64_000_000))>0);
  assertEquals(0f,translation(effect.getMatrix(67_000_000)),.001f);
  assertTrue(translation(effect.getMatrix(70_000_000))<0);
  assertTrue(translation(effect.getMatrix(76_000_000))>0);
  effect.configure(1080,1920);
  assertEquals(0f,translation(effect.getMatrix(64_000_000)),.001f);
  assertEquals(0f,translation(effect.getMatrix(70_000_000)),.001f);
 }
 @Test public void multiplierChangesOnlyHorizontalPositionAtSameTimestamp(){
  var slow=new ShortsPanFrame(36_000,2);
  var fast=new ShortsPanFrame(36_000,8);
  slow.configure(1920,1080);fast.configure(1920,1080);
  assertEquals(translation(slow.getMatrix(64_000_000)),translation(fast.getMatrix(64_000_000)),.001f);
  assertTrue(translation(slow.getMatrix(67_000_000))>0);
  assertTrue(translation(fast.getMatrix(67_000_000))<0);
  assertEquals(0f,translation(slow.getMatrix(70_000_000)),.001f);
  assertTrue(translation(fast.getMatrix(70_000_000))>0);
 }
 @Test public void amplitudeScalesTranslationButNotZoomOrPeriod(){
  var full=new ShortsPanFrame(36_000,4,100);
  var narrow=new ShortsPanFrame(36_000,4,30);
  var center=new ShortsPanFrame(36_000,4,0);
  full.configure(1920,1080);narrow.configure(1920,1080);center.configure(1920,1080);
  for(long t=64_000_000;t<=100_000_000;t+=250_000){
   Matrix a=full.getMatrix(t),b=narrow.getMatrix(t),c=center.getMatrix(t);
   assertEquals(translation(a)*.3f,translation(b),.001f);
   assertEquals(0f,translation(c),.001f);
   float[] av=new float[9],bv=new float[9],cv=new float[9];
   a.getValues(av);b.getValues(bv);c.getValues(cv);
   assertEquals(av[Matrix.MSCALE_X],bv[Matrix.MSCALE_X],.001f);
   assertEquals(av[Matrix.MSCALE_Y],cv[Matrix.MSCALE_Y],.001f);
  }
  narrow.configure(1080,1920);
  assertEquals(0f,translation(narrow.getMatrix(64_000_000)),.001f);
 }
 private static float translation(Matrix matrix){
  float[] values=new float[9];matrix.getValues(values);return values[Matrix.MTRANS_X];
 }
 private static View show(Home home,int width,int height) throws Exception {
  Uri uri=Uri.parse("content://fixture/shorts-"+width);
  var ds=DataSource.toDataSource(home,uri);
  ShadowMediaMetadataRetriever.addMetadata(ds,MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH,""+width);
  ShadowMediaMetadataRetriever.addMetadata(ds,MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT,""+height);
  ShadowMediaMetadataRetriever.addMetadata(ds,MediaMetadataRetriever.METADATA_KEY_DURATION,"121790");
  ShadowMediaMetadataRetriever.addMetadata(ds,MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO,"yes");
  home.film.editOptions(uri,new Film.Meta(home,uri),30,true);
  View root=ShadowAlertDialog.getLatestAlertDialog().getWindow().getDecorView();
  layout(root);
  return root;
 }
 private static void layout(View root){
  int w=View.MeasureSpec.makeMeasureSpec(393,View.MeasureSpec.EXACTLY);
  int h=View.MeasureSpec.makeMeasureSpec(780,View.MeasureSpec.EXACTLY);
  root.measure(w,h);root.layout(0,0,393,780);shadowOf(Looper.getMainLooper()).idle();
 }
 private static boolean has(View root,String text){
  return take(root,TextView.class).stream().anyMatch(v->v.getText().toString().contains(text));
 }
 private static <T extends View> List<T> take(View v,Class<T> cls){
  var out=new ArrayList<T>();
  if(cls.isInstance(v))out.add(cls.cast(v));
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++)out.addAll(take(g.getChildAt(i),cls));
  return out;
 }
}
