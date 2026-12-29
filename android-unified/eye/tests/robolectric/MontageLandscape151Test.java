package com.andrikmetal.eyelocal;

import android.content.res.Configuration;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.file.*;
import java.util.Base64;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowMediaMetadataRetriever;
import org.robolectric.shadows.util.DataSource;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w393dp-h850dp-port-xhdpi")
public final class MontageLandscape151Test {
 private static void lay(Home h,boolean landscape){
  int w=Home.px(h,landscape?850:393),height=Home.px(h,landscape?393:850);
  View decor=h.getWindow().getDecorView();
  for(int n=0;n<3;n++){
   // The shadow WindowManager may enqueue a stale portrait traversal. Drain it
   // before applying the new real display dimensions, not after.
   shadowOf(Looper.getMainLooper()).idle();
   decor.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
   decor.layout(0,0,w,height);
  }
  assertEquals(w,decor.getWidth());assertEquals(height,decor.getHeight());
 }
 private static void turn(Home h,boolean land){
  RuntimeEnvironment.setQualifiers(land?"w850dp-h393dp-land-xhdpi":"w393dp-h850dp-port-xhdpi");
  var cfg=new Configuration(h.getResources().getConfiguration());cfg.orientation=land?Configuration.ORIENTATION_LANDSCAPE:Configuration.ORIENTATION_PORTRAIT;
  h.onConfigurationChanged(cfg);lay(h,land);
 }
 private static <T> T first(View v,Class<T> cls){
  if(cls.isInstance(v))return cls.cast(v);
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){T r=first(g.getChildAt(i),cls);if(r!=null)return r;}return null;
 }
 private static Object field(Object o,String name)throws Exception{
  var f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);
 }
 private static long n(Object o,String f)throws Exception{return ((Number)field(o,f)).longValue();}
 private static int[] xy(View v){int[] point=new int[2];v.getLocationOnScreen(point);return point;}
 // A deterministic colour-bar slate is supplied as decoded test media. All UI in the captured image is drawn by the app.
 private static Bitmap slate(){
  Bitmap b=Bitmap.createBitmap(480,270,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);Paint p=new Paint();
  int[] colors={0xffdbdbdb,0xffdbd45c,0xff63c5c6,0xff75b986,0xffaa74ad,0xffd26860,0xff5d74b5};
  for(int i=0;i<7;i++){p.setColor(colors[i]);c.drawRect(i*480/7f,0,(i+1)*480/7f,196,p);}
  p.setColor(0xff182027);c.drawRect(0,196,480,270,p);p.setColor(-1);p.setTextSize(20);p.setAntiAlias(true);
  p.setTypeface(Typeface.MONOSPACE);c.drawText("ANDRIK   /   VIDEO TEST",24,240,p);return b;
 }
 private static Bundle fixture(Home home,Bitmap card)throws Exception{
  var dir=StudioPhotoProvider.importRoot(home);assertTrue(dir.isDirectory()||dir.mkdirs());
  var f=new File(dir,"29567890123456789012345678901234.mp4");
  Files.write(f.toPath(),Base64.getMimeDecoder().decode(Files.readAllBytes(java.nio.file.Path.of("tests/fixtures/navy-silent-1s.b64"))));
  Uri uri=StudioPhotoProvider.importUri(home,f.getName());
  DataSource ds=DataSource.toDataSource(home,uri);ShadowMediaMetadataRetriever.addScaledFrame(ds,0,160,90,card);
  var draft=new Bundle();draft.putInt("count",2);draft.putInt("selected",1);
  // Declared sequence durations exercise scaling/a 24s edit; no real media export is attempted in this view test.
  for(int i=0;i<2;i++){var part=new Bundle();part.putString("uri",uri.toString());part.putLong("duration",12000);
   part.putString("from","0");part.putString("to","12");part.putInt("width",1920);part.putInt("height",1080);
   draft.putBundle("clip."+i,part);}
  return draft;
 }
 @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) public void liveEditorRotatesAndKeepsSelectionRulerZoomUndoAndJob() throws Exception{
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   var h=page.get();h.showPanel("montage");var m=h.montage;var header=m.top();var card=slate();m.restore(fixture(h,card));lay(h,false);
   var lane=first(m,AudioCutLane.class);assertNotNull(lane);
   // Real edit through the existing duplicate command, then a timeline seek and zoom.
   var duplicate=MontageProject.class.getDeclaredMethod("duplicateSegment");duplicate.setAccessible(true);duplicate.invoke(m);
   var seek=MontageProject.class.getDeclaredMethod("seekTimeline",long.class);seek.setAccessible(true);seek.invoke(m,26500L);
   var zoom=AudioCutLane.class.getDeclaredMethod("changeZoom",double.class);zoom.setAccessible(true);zoom.invoke(lane,2d);
   lay(h,false);long selected=m.save().getInt("selected"),at=n(m,"audioCursor");
   assertEquals(2,selected);assertEquals(3,m.save().getInt("count"));assertTrue(header.undo.isEnabled());
   double z=((Number)field(lane,"zoom")).doubleValue();assertTrue(z>1);
   ViewGroup host=(ViewGroup)header.getParent();assertSame(host,h.dashboard.getParent());
   // A live export owner must not be re-created, cancelled or re-started by the UI reflow.
   var film=h.film;film.busy=true;film.canceled=false;
   try{
    turn(h,true);assertSame(m,h.montage);assertSame(film,h.film);assertTrue(film.busy);assertFalse(film.canceled);
    assertSame(host,header.getParent());assertSame(host,h.dashboard.getParent());
    assertEquals(selected,m.save().getInt("selected"));assertEquals(at,n(m,"audioCursor"));assertEquals(z,((Number)field(lane,"zoom")).doubleValue(),0);
    assertTrue(header.undo.isEnabled());
   }finally{film.busy=false;}
   int[] left=xy(header.projectFrame),right=xy(h.dashboard);assertTrue(left[0]+header.projectFrame.getWidth()<=right[0]);
   assertTrue("Preview needs a usable height: frame="+header.projectFrame.getHeight()+", header="+header.getWidth()+"x"+header.getHeight()+", visible="+header.projectFrame.isShown()+", cfg="+h.getResources().getConfiguration()+", decor="+h.getWindow().getDecorView().getWidth()+"x"+h.getWindow().getDecorView().getHeight()+", host="+host.getWidth()+"x"+host.getHeight()+", frameLP="+header.projectFrame.getLayoutParams().height,header.projectFrame.getHeight()>=Home.px(h,95));
   View canvas=first(lane,HorizontalScrollView.class).getChildAt(0);assertTrue("Ruler to the right of live preview",xy(canvas)[0]>=right[0]||((HorizontalScrollView)canvas.getParent()).getScrollX()>0);
   h.dashboard.scrollTo(0,0);lay(h,true);
   String path=System.getenv("ANDRIK_MONTAGE_LANDSCAPE_SCREENSHOT");if(path!=null&&!path.isBlank()){
    header.showPoster(card);View root=h.getWindow().getDecorView();Bitmap b=Bitmap.createBitmap(root.getWidth(),root.getHeight(),Bitmap.Config.ARGB_8888);
    root.draw(new Canvas(b));try(OutputStream out=new FileOutputStream(path)){assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,out));}b.recycle();
   }
   turn(h,false);assertSame(m,h.montage);assertEquals(at,n(m,"audioCursor"));assertTrue(header.undo.performClick());assertEquals(2,m.save().getInt("count"));
   assertTrue(header.redo.performClick());assertEquals(3,m.save().getInt("count"));
  }
 }
 @Test public void toolsAndShortsControlsReflowInPlaceOnRotation(){
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   Home h=page.get();h.showPanel("video-master");lay(h,false);var row=first(h.master,VideoWidePair.class);assertNotNull(row);
   assertFalse(row.sideBySide());View choose=row.getChildAt(0);turn(h,true);assertTrue("sideBySide row width="+row.getWidth()+", phone="+h.getWindow().getDecorView().getWidth()+"x"+h.getWindow().getDecorView().getHeight()+", resource="+row.getResources().getConfiguration(),row.sideBySide());assertSame(choose,row.getChildAt(0));
   assertTrue(choose.getRight()<=row.getChildAt(1).getLeft());
   h.showPanel("shorts");
   assertTrue(GalleryHome144Test.find(h.panels.get("shorts"),"Автоматический подбор фрагментов").performClick());
   lay(h,true);var shortsRow=first(h.smartShorts,VideoWidePair.class);assertTrue(shortsRow.sideBySide());
   var pick=shortsRow.getChildAt(0);turn(h,false);assertFalse(shortsRow.sideBySide());assertSame(pick,shortsRow.getChildAt(0));assertTrue(pick.getBottom()<=shortsRow.getChildAt(1).getTop());
  }
 }
}
