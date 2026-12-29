package com.andrikmetal.eyelocal;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import androidx.media3.effect.MatrixTransformation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w393dp-h780dp-port")
public class PreviewPinch143Test {
 private static void layout(View target,int w,int h){
  target.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
  target.layout(0,0,w,h);
 }
 private static <T> T find(View v,Class<T> cls){
  if(cls.isInstance(v))return cls.cast(v);
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){T c=find(g.getChildAt(i),cls);if(c!=null)return c;}return null;
 }
 private static void event(View view,long now,int action,float y,float... xs){
  var props=new MotionEvent.PointerProperties[xs.length];var coords=new MotionEvent.PointerCoords[xs.length];
  for(int n=0;n<xs.length;n++){
   props[n]=new MotionEvent.PointerProperties();props[n].id=n;props[n].toolType=MotionEvent.TOOL_TYPE_FINGER;
   coords[n]=new MotionEvent.PointerCoords();coords[n].x=xs[n];coords[n].y=y;coords[n].pressure=1;coords[n].size=1;
  }
  var event=MotionEvent.obtain(0,now,action,xs.length,props,coords,0,0,1,1,0,0,android.view.InputDevice.SOURCE_TOUCHSCREEN,0);
  view.dispatchTouchEvent(event);event.recycle();
 }
 private static void tap(View view,float x,float y){event(view,0,MotionEvent.ACTION_DOWN,y,x);event(view,16,MotionEvent.ACTION_UP,y,x);}
 private static void pinch(View view,float ratio,boolean cancel){
  float x=view.getWidth()/2f,y=view.getHeight()/2f,d=Math.min(32,view.getWidth()/10f);
  event(view,0,MotionEvent.ACTION_DOWN,y,x-d);
  event(view,16,MotionEvent.ACTION_POINTER_DOWN|256,y,x-d,x+d);
  event(view,32,MotionEvent.ACTION_MOVE,y,x-d*ratio,x+d*ratio);
  event(view,48,cancel?MotionEvent.ACTION_CANCEL:MotionEvent.ACTION_POINTER_UP|256,y,x-d*ratio,x+d*ratio);
  if(!cancel)event(view,64,MotionEvent.ACTION_UP,y,x-d*ratio);
 }
 private static Bundle draft(Home home) throws Exception{
  var d=new Bundle();d.putInt("count",2);d.putInt("selected",0);
  var dir=StudioPhotoProvider.importRoot(home);assertTrue(dir.isDirectory()||dir.mkdirs());
  var f=new java.io.File(dir,"12345678901234567890123456789012.mp4");
  Files.write(f.toPath(),Base64.getMimeDecoder().decode(Files.readAllBytes(Path.of("tests/fixtures/navy-silent-1s.b64"))));
  for(int i=0;i<2;i++){
   var clip=new Bundle();clip.putString("uri",StudioPhotoProvider.importUri(home,f.getName()).toString());
   clip.putLong("duration",1000);clip.putString("from","0");clip.putString("to","1");clip.putInt("width",320);clip.putInt("height",180);
   d.putBundle("clip."+i,clip);
  }
  return d;
 }
 private static List<ReframePolicy.Key> keys(MontageProject m,int i){return ReframePolicy.decode(m.save().getBundle("clip."+i).getString("reframe"),1000);}
 private static void layout(Home home){var v=home.findViewById(android.R.id.content);int w=Home.px(home,393),h=Home.px(home,780);
  layout(v,w,h);shadowOf(Looper.getMainLooper()).idle();layout(v,w,h);}
 @Test public void actualSelectedFragmentPinchUndoRedoRoundtripAndRenderMatrix() throws Exception{
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");var m=home.montage;m.restore(draft(home));layout(home);
   var frame=m.top().projectFrame;assertTrue(frame.isShown());assertTrue(frame.getWidth()>0);
   var lane=find(find(m,AudioCutLane.class),HorizontalScrollView.class).getChildAt(0);int width=lane.getWidth(),y=Home.px(home,46);
   // Select second piece cut from the same URI through the actual video row.
   tap(lane,width*.75f,y);assertEquals(1,m.save().getInt("selected"));layout(home);
   pinch(frame,2,true);assertTrue(keys(m,0).isEmpty());assertTrue(keys(m,1).isEmpty());
   pinch(frame,2,false);assertTrue(keys(m,0).isEmpty());assertEquals(200,keys(m,1).get(0).zoom());
   long firstSource=keys(m,1).get(0).ms();
   assertEquals(width,lane.getWidth());assertTrue(m.top().undo.performClick());assertTrue(keys(m,1).isEmpty());
   assertTrue(m.top().redo.performClick());assertEquals(200,keys(m,1).get(0).zoom());
   layout(home);tap(lane,width*.87f,y);layout(home);pinch(frame,.25f,false);
   var k=keys(m,1);assertEquals(1,k.size());assertEquals(firstSource,k.get(0).ms());assertEquals(50,k.get(0).zoom());
   var serial=MontageDraft.decode(MontageDraft.encode(m.save()));m.restore(serial);assertEquals(k,keys(m,1));
   var segments=MontageProject.class.getDeclaredField("clips");segments.setAccessible(true);
   @SuppressWarnings("unchecked") var source=(List<MontageProject.Segment>)segments.get(m);
   var render=ReframeEffect.withTitles(source.stream().map(MontageProject.Segment::filmClip).toList(),List.of());
   var actual=(MatrixTransformation)render.videoEffects.get(0);float[] values=new float[9];
   actual.getMatrix(500_000).getValues(values);assertEquals(1f,values[0],.001f);
   actual.getMatrix(1_500_000).getValues(values);assertEquals(.5f,values[0],.001f);
  }
 }
 @Test public void existingAnimationKeepsBothEndsAndAddsOnlyOneCursorKey() throws Exception{
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");var m=home.montage;
   var d=draft(home);d.getBundle("clip.1").putString("reframe","0,100,0,0;1000,180,50,0;");
   m.restore(d);layout(home);var lane=find(find(m,AudioCutLane.class),HorizontalScrollView.class).getChildAt(0);
   tap(lane,lane.getWidth()*.75f,Home.px(home,46));assertEquals(1,m.save().getInt("selected"));layout(home);
   pinch(m.top().projectFrame,1.3f,false);var k=keys(m,1);assertEquals(3,k.size());assertEquals(100,k.get(0).zoom());assertEquals(180,k.get(2).zoom());
   assertTrue(k.get(1).ms()>35&&k.get(1).ms()<965);pinch(m.top().projectFrame,1.2f,false);
   assertEquals(3,keys(m,1).size());assertEquals(k.get(1).ms(),keys(m,1).get(1).ms());assertTrue(keys(m,1).get(1).zoom()>k.get(1).zoom());
  }
 }
 @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) public void pausedPosterUsesFixedViewportAndActuallyChangesPixels(){
  var p=new PreviewFraming.Poster(RuntimeEnvironment.getApplication());layout(p,160,90);
  var raw=Bitmap.createBitmap(160,90,Bitmap.Config.ARGB_8888);raw.eraseColor(Color.BLUE);
  var brush=new android.graphics.Paint();brush.setColor(Color.RED);new Canvas(raw).drawRect(60,0,100,90,brush);
  p.setImageBitmap(raw);p.geometry(160,90,160,90,0,false);
  for(int zoom:new int[]{100,200,50}){
   var dst=Bitmap.createBitmap(160,90,Bitmap.Config.ARGB_8888);p.pose(ReframePolicy.pose(zoom,0,0));p.draw(new Canvas(dst));
   assertEquals(Color.RED,dst.getPixel(80,45));
   assertEquals(zoom==200?Color.RED:Color.BLUE,dst.getPixel(48,45));
   assertEquals(zoom==50?Color.BLACK:Color.BLUE,dst.getPixel(5,45));
  }
 }
}
