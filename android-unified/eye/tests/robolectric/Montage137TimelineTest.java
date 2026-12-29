package com.andrikmetal.eyelocal;

import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.Button;
import org.robolectric.RuntimeEnvironment;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w393dp-h780dp-port")
public class Montage137TimelineTest {
 private static void layout(View target,int w,int h){
  target.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
   View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
  target.layout(0,0,w,h);
 }
 @Test public void initialLayoutPinsPlayerAboveRulerAndKeepsExportDock(){
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");
   var m=home.montage;var header=m.top();
   assertTrue(header.isShown());assertNotNull(header.projectFrame);
   assertFalse(m.dock().isShown());
   assertTrue(findTextButton(m,"Открыть инструменты монтажа").performClick());
   layout(home.findViewById(android.R.id.content),Home.px(home,393),Home.px(home,780));
   assertTrue(header.getBottom()<=home.dashboard.getTop());
   assertTrue(home.dashboard.getBottom()<=m.dock().getTop());
   assertEquals("Воспроизвести монтаж",header.project.getContentDescription());
  }
 }
 @Test public void tapRulerAndJoinShareTimeAndZoomKeepsPivot(){
  AtomicLong time=new AtomicLong(-1);AtomicInteger join=new AtomicInteger(-1);
  var c=RuntimeEnvironment.getApplication();
  var ruler=new AudioCutLane(c,new AudioCutLane.Actions(){
   @Override public void seek(long value){time.set(value);}
   @Override public void openJoin(int incoming){join.set(incoming);}
  });
  var v=List.of(new AudioCutLane.Span(0,30_000,"Лира"),new AudioCutLane.Span(30_000,60_000,"Группа"));
  ruler.show(v,List.of(List.of()),List.of(),List.of(),List.of(5000L),60_000,0,0,0,true);
  ruler.videoArt(List.of(),0,List.of(new AudioCutLane.Join(30_000,1,true)));
  int width=Home.px(c,393),height=Home.px(c,400);
  layout(ruler,width,height);shadowOf(Looper.getMainLooper()).idle();layout(ruler,width,height);
  var scroll=findScroll(ruler);assertNotNull(scroll);
  var canvas=scroll.getChildAt(0);assertTrue(canvas.getWidth()>0);
  int mid=canvas.getWidth()/2;
  tap(canvas,mid,Home.px(c,10));
  assertEquals(30_000,time.get(),300);
  tap(canvas,mid,Home.px(c,45));
  assertEquals(1,join.get());
  var plus=findButton(ruler,"Увеличить масштаб таймлайна");assertNotNull(plus);assertTrue(plus.performClick());
  layout(ruler,width,height);
  assertTrue(scroll.getChildAt(0).getWidth()>scroll.getWidth());
  assertTrue(scroll.getScrollX()>0);
  tap(canvas,scroll.getScrollX()+mid,Home.px(c,10));
  assertEquals(30_000,time.get(),350);
 }
 @Test public void twoFingerGestureDoesNotTapOrMoveAnEdit(){
  AtomicLong time=new AtomicLong(-1);
  var c=RuntimeEnvironment.getApplication();
  var ruler=new AudioCutLane(c,new AudioCutLane.Actions(){
   @Override public void seek(long value){time.set(value);}
  });
  ruler.show(List.of(new AudioCutLane.Span(0,60_000,"Клип")),List.of(),List.of(),60_000,0,-1,true);
  int width=Home.px(c,393),height=Home.px(c,400);
  layout(ruler,width,height);shadowOf(Looper.getMainLooper()).idle();layout(ruler,width,height);
  var viewport=findScroll(ruler);assertNotNull(viewport);
  int original=viewport.getChildAt(0).getWidth();float middle=viewport.getWidth()/2f,y=Home.px(c,34);
  int finger=MotionEvent.ACTION_POINTER_INDEX_SHIFT;
  event(viewport,0,MotionEvent.ACTION_DOWN,y,middle-25);
  event(viewport,15,MotionEvent.ACTION_POINTER_DOWN|(1<<finger),y,middle-25,middle+25);
  event(viewport,33,MotionEvent.ACTION_MOVE,y,middle-55,middle+55);
  event(viewport,50,MotionEvent.ACTION_MOVE,y,middle-85,middle+85);
  event(viewport,67,MotionEvent.ACTION_MOVE,y,middle-115,middle+115);
  event(viewport,84,MotionEvent.ACTION_POINTER_UP|(1<<finger),y,middle-115,middle+115);
  event(viewport,100,MotionEvent.ACTION_UP,y,middle-115);
  layout(ruler,width,height);
  assertEquals(-1,time.get());
  assertTrue("Pinch did not expand shared time canvas",viewport.getChildAt(0).getWidth()>original);
 }
 @Test public void visibleQuickButtonsCutVideoAndAudioAndOpenAutoMarks() throws Exception {
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");
   var m=home.montage;
   var draft=new android.os.Bundle();
   draft.putInt("count",1);draft.putInt("selected",0);draft.putString("music","content://fixture/main");
   draft.putString("musicSourceMs","10000");
   var clip=new android.os.Bundle();clip.putString("uri","content://fixture/clip");
   clip.putLong("duration",10_000);clip.putString("from","0");clip.putString("to","10");
   clip.putInt("width",1920);clip.putInt("height",1080);draft.putBundle("clip.0",clip);
   var rhythm=new android.os.Bundle();rhythm.putString("content://fixture/main","5000");
   draft.putBundle("timelineHits138",rhythm);
   m.restore(MontageDraft.decode(MontageDraft.encode(draft)));
   View root=home.findViewById(android.R.id.content);
   int w=Home.px(home,393),h=Home.px(home,780);
   layout(root,w,h);shadowOf(Looper.getMainLooper()).idle();layout(root,w,h);
   var lane=findLane(m);assertNotNull(lane);
   var scroll=findScroll(lane);assertNotNull(scroll);
   var canvas=scroll.getChildAt(0);assertTrue(canvas.getWidth()>0);
   var video=findButton(lane,"Разделить видео у указателя");
   var audio=findButton(lane,"Разделить аудио у указателя");
   var auto=findTextButton(lane,"Автометки");
   assertTrue(video.isShown());assertTrue(audio.isShown());assertTrue(auto.isShown());
   tap(canvas,canvas.getWidth()/2f,Home.px(home,10));
   assertTrue(video.performClick());
   assertEquals(2,m.save().getInt("count"));
   assertEquals("5",m.save().getBundle("clip.0").getString("to"));
   assertEquals("5",m.save().getBundle("clip.1").getString("from"));
   assertNull(m.save().getString("musicCuts"));
   assertTrue(audio.performClick());
   assertEquals(List.of(new AudioCutTrack.Span(0,5000),new AudioCutTrack.Span(5000,10000)),
    AudioCutTrack.decode(m.save().getString("musicCuts")));
   assertEquals("5000",m.save().getBundle("timelineHits138").getString("content://fixture/main"));
   assertTrue(auto.performClick());
   var dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
   assertNotNull(dialog);
   assertEquals("Удары и акценты",dialog.getListView().getAdapter().getItem(0));
   assertEquals(2,dialog.getListView().getCount());dialog.dismiss();
   tap(canvas,canvas.getWidth()/2f,Home.px(home,45));
   assertNotSame(dialog,org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog());
  }
 }
 @Test public void rhythmMarksFollowReorderedTrimmedAudioAndDoNotEscapeProject(){
  var cuts=List.of(new AudioCutTrack.Span(3000,5000),new AudioCutTrack.Span(100,1000));
  assertEquals(List.of(500L,2000L,2700L),TimelineHits.place(List.of(0L,300L,800L,3000L,4500L,5000L),cuts,500,3100));
  assertEquals(List.of(),TimelineHits.place(List.of(3000L),cuts,500,300));
 }
 private static AudioCutLane findLane(View v){
  if(v instanceof AudioCutLane a)return a;
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){var r=findLane(g.getChildAt(i));if(r!=null)return r;}
  return null;
 }
 private static Button findTextButton(View v,String label){
  if(v instanceof Button b&&label.contentEquals(b.getText()))return b;
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){var r=findTextButton(g.getChildAt(i),label);if(r!=null)return r;}
  return null;
 }
 @Test public void actualLongPressReordersCutVideoAndAudioInTheirOwnRows(){
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");
   var m=home.montage;
   var draft=new android.os.Bundle();
   draft.putInt("count",3);draft.putInt("selected",0);draft.putString("music","content://fixture/main");
   draft.putString("musicSourceMs","9000");
   var a=new AudioCutTrack.Span(0,3000);var b=new AudioCutTrack.Span(3000,6000);var c=new AudioCutTrack.Span(6000,9000);
   draft.putString("musicCuts",AudioCutTrack.encode(List.of(a,b,c)));
   for(int n=0;n<3;n++){
    var clip=new android.os.Bundle();clip.putString("uri","content://fixture/same-source");
    clip.putLong("duration",9000);clip.putString("from",Integer.toString(n*3));clip.putString("to",Integer.toString(n*3+3));
    clip.putInt("width",1920);clip.putInt("height",1080);draft.putBundle("clip."+n,clip);
   }
   m.restore(draft);
   var root=home.findViewById(android.R.id.content);
   int w=Home.px(home,393),h=Home.px(home,780);
   layout(root,w,h);shadowOf(Looper.getMainLooper()).idle();layout(root,w,h);
   var lane=findLane(m);var scroll=findScroll(lane);assertNotNull(scroll);
   float width=scroll.getWidth(),videoY=Home.px(home,45),audioY=Home.px(home,102);
   assertTrue(width>0);
   tap(scroll,width*.55f,Home.px(home,10));
   String before=m.top().projectClock.getText().toString();
   drag(scroll,width*.16f,width*.91f,videoY,videoY);
   assertEquals("3",m.save().getBundle("clip.0").getString("from"));
   assertEquals("6",m.save().getBundle("clip.1").getString("from"));
   assertEquals("0",m.save().getBundle("clip.2").getString("from"));
   assertEquals(before,m.top().projectClock.getText().toString());
   assertEquals(List.of(a,b,c),AudioCutTrack.decode(m.save().getString("musicCuts")));
   drag(scroll,width*.50f,width*.09f,audioY,audioY);
   assertEquals(List.of(b,a,c),AudioCutTrack.decode(m.save().getString("musicCuts")));
   drag(scroll,width*.16f,width*.91f,videoY,audioY);
   assertEquals("3",m.save().getBundle("clip.0").getString("from"));
   assertEquals("0",m.save().getBundle("clip.2").getString("from"));
   assertEquals(before,m.top().projectClock.getText().toString());
   assertTrue(m.top().undo.performClick());
   assertEquals(List.of(a,b,c),AudioCutTrack.decode(m.save().getString("musicCuts")));
  }
 }
 @Test public void tappedClipShowsDockAndKeyframeUsesRulerTimeWithUndo(){
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");var m=home.montage;
   var draft=new android.os.Bundle();draft.putInt("count",1);draft.putInt("selected",0);
   var row=new android.os.Bundle();
   row.putString("uri","content://fixture/clip");
   row.putLong("duration",9000);row.putString("from","1");row.putString("to","9");
   row.putInt("width",1920);row.putInt("height",1080);draft.putBundle("clip.0",row);m.restore(draft);
   var root=home.findViewById(android.R.id.content);
   int w=Home.px(home,393),h=Home.px(home,780);
   layout(root,w,h);shadowOf(Looper.getMainLooper()).idle();layout(root,w,h);
   var canvas=findScroll(findLane(m)).getChildAt(0);
   tap(canvas,canvas.getWidth()/2f,Home.px(home,45));layout(root,w,h);
   assertNotNull(findTextButton(m.dock(),"Копия"));
   assertEquals(View.GONE,m.dock().getChildAt(0).getVisibility());
   var key=m.top().key;assertTrue(key.isEnabled());assertEquals("◇+",key.getText().toString());
   assertTrue(key.performClick());
   var dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
   assertNotNull(dialog);assertTrue(dialog.getButton(-1).performClick());
   var keys=ReframePolicy.decode(m.save().getBundle("clip.0").getString("reframe"),9000);
   assertEquals(1,keys.size());assertEquals(5000,keys.get(0).ms(),100);
   assertEquals("◇−",key.getText().toString());assertTrue(key.performClick());
   assertNull(m.save().getBundle("clip.0").getString("reframe"));
   assertTrue(m.top().undo.performClick());
   assertEquals(keys,ReframePolicy.decode(m.save().getBundle("clip.0").getString("reframe"),9000));
   assertTrue(findButton(m.dock(),"Закрыть инструменты клипа").performClick());
   assertEquals(View.VISIBLE,m.dock().getChildAt(0).getVisibility());
  }
 }
 @SuppressWarnings("unchecked")
 @Test public void clipTabOpensPinnedMuteAndCopyWithoutASwipe() throws Exception {
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");
   var m=home.montage;
   var draft=new android.os.Bundle();draft.putInt("count",1);draft.putInt("selected",0);
   var row=new android.os.Bundle();String uri="content://fixture/dock-audio";
   row.putString("uri",uri);row.putLong("duration",5000);row.putString("from","0");row.putString("to","5");
   row.putInt("width",1920);row.putInt("height",1080);row.putBoolean("audio",true);
   draft.putBundle("clip.0",row);m.restore(draft);
   var grants=MontageProject.class.getDeclaredField("sessionReadable");grants.setAccessible(true);
   ((java.util.Set<String>)grants.get(m)).add(uri);
   var root=home.findViewById(android.R.id.content);
   int w=Home.px(home,393),h=Home.px(home,780);
   layout(root,w,h);
   var captions=findTextButton(m.dock(),"Субтитры");assertTrue(captions.isShown());
   assertTrue(captions.performClick());
   var subtitleDialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
   assertNotNull(subtitleDialog);
   assertEquals("Распознать",subtitleDialog.getButton(-1).getText());subtitleDialog.dismiss();
   assertTrue(findTextButton(m.dock(),"Клип").performClick());
   layout(root,w,h);
   var mute=findTextButton(m.dock(),"Выкл. звук");var copy=findTextButton(m.dock(),"Копия");
   assertTrue(mute.isEnabled());assertTrue(copy.isEnabled());
   var unlink=findButton(m.dock(),"Отвязать звук");assertNotNull(unlink);
   assertEquals(copy.getTop(),unlink.getTop());assertEquals(copy.getHeight(),unlink.getHeight());
   assertEquals(1,copy.getMaxLines());assertEquals(1,unlink.getMaxLines());
   assertNull(findTextButton(m,"Появление и уход"));
   for(var button:List.of(mute,copy,findButton(m.dock(),"Все инструменты клипа"))){
    var visible=new android.graphics.Rect();
    assertTrue(button.getGlobalVisibleRect(visible));assertEquals(button.getWidth(),visible.width());
   }
   assertTrue(mute.performClick());assertTrue(m.save().getBundle("clip.0").getBoolean("mute"));
   assertEquals("Вкл. звук",mute.getText());
   assertTrue(copy.performClick());assertEquals(2,m.save().getInt("count"));
   assertEquals(uri,m.save().getBundle("clip.1").getString("uri"));
   assertTrue(m.top().undo.performClick());assertEquals(1,m.save().getInt("count"));
   assertTrue(findButton(m.dock(),"Закрыть инструменты клипа").performClick());
   assertTrue(findTextButton(m,"Инструменты клипа").performClick());
   assertTrue(findTextButton(m.dock(),"Вкл. звук").isShown());
  }
 }
 private static void drag(View viewport,float from,float to,float y,float endY){
  long t=android.os.SystemClock.uptimeMillis();long held=android.view.ViewConfiguration.getLongPressTimeout()+20L;
  MotionEvent down=MotionEvent.obtain(t,t,MotionEvent.ACTION_DOWN,from,y,0);
  viewport.dispatchTouchEvent(down);down.recycle();
  shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(held));
  MotionEvent move=MotionEvent.obtain(t,t+held,MotionEvent.ACTION_MOVE,to,endY,0);
  viewport.dispatchTouchEvent(move);move.recycle();
  MotionEvent up=MotionEvent.obtain(t,t+held+15,MotionEvent.ACTION_UP,to,endY,0);
  viewport.dispatchTouchEvent(up);up.recycle();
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
 private static Button findButton(View v,String content){
  if(v instanceof Button b&&content.equals(b.getContentDescription()))return b;
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){var r=findButton(g.getChildAt(i),content);if(r!=null)return r;}
  return null;
 }
 private static HorizontalScrollView findScroll(View v){
  if(v instanceof HorizontalScrollView s)return s;
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){var r=findScroll(g.getChildAt(i));if(r!=null)return r;}
  return null;
 }
 private static void tap(View view,float x,float y){
  MotionEvent down=MotionEvent.obtain(0,0,MotionEvent.ACTION_DOWN,x,y,0);
  MotionEvent up=MotionEvent.obtain(0,16,MotionEvent.ACTION_UP,x,y,0);
  view.dispatchTouchEvent(down);view.dispatchTouchEvent(up);down.recycle();up.recycle();
 }
}
