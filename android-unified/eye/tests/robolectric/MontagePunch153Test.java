package com.andrikmetal.eyelocal;
import android.graphics.Matrix;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import androidx.media3.common.Effect;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w393dp-h780dp-port")
public class MontagePunch153Test {
 @Test public void actualTransientAnalysisDenseAndQuiet(){
  int count=16000*12;float[] steady=new float[count],song=new float[count];
  for(int i=0;i<count;i++){
   double time=i/16000d;steady[i]=(float)(.09*Math.sin(2*Math.PI*180*time));double hit=-1;
   for(double at:new double[]{1.2,1.7,2.2,4.0,6.35,8.0,9.0,10.5})if(time>=at&&time<at+.19)hit=time-at;
   song[i]=(float)(steady[i]+(hit>=0?.75*Math.exp(-hit*18)*Math.sin(2*Math.PI*86*hit):0));
  }
  assertTrue(detect(steady).isEmpty());assertTrue(detect(new float[count]).isEmpty());
  var hits=detect(song);assertTrue(hits.size()>=8);
  for(double at:new double[]{1.2,1.7,2.2,4,6.35,8,9,10.5})
   assertTrue("Missing transient "+at,hits.stream().anyMatch(h->Math.abs(h.ms()-at*1000)<=40));
 }
 private static List<ShortsPunch.Hit> detect(float[] data){
  var detector=new ShortsPunch.Detector(0,data.length/16,600_000);
  for(int i=0;i<data.length;i+=8000)detector.add(i/16,Arrays.copyOfRange(data,i,Math.min(i+15600,data.length)));
  return detector.finish(true);
 }
 @Test public void cutReorderingShiftAndLoopUseExactSourceClock(){
  var a=new MontagePunch.Analysis("content://fixture/music",0,5000,List.of(new MontagePunch.Range(0,5000)),
   List.of(new MontagePunch.SourceHit(1000,220),new MontagePunch.SourceHit(1300,200),new MontagePunch.SourceHit(4300,260)),new MontagePunch.Settings(30,0,500));
  var edits=List.of(new AudioCutTrack.Span(4000,5000),new AudioCutTrack.Span(500,2000));
  var plan=MontagePunch.place(a,MontagePunch.pieces(6000,700,5000,edits,false));
  assertEquals(List.of(1000L,2200L,2500L),plan.hits());
  var slower=MontagePunch.place(a.withSettings(new MontagePunch.Settings(30,3,500)),MontagePunch.pieces(6000,700,5000,edits,false));
  assertEquals(List.of(1000L,2200L),slower.hits());
  var loop=MontagePunch.place(a,MontagePunch.pieces(10500,0,5000,List.of(),true));
  assertTrue(loop.hits().contains(6000L));assertFalse(loop.hits().contains(11000L));
  assertEquals(a,MontagePunch.restore(MontagePunch.save(a)));
  var incomplete=new MontagePunch.Analysis(a.uri(),0,5000,List.of(new MontagePunch.Range(0,1000)),List.of(),a.settings());
  assertFalse(MontagePunch.covers(incomplete,MontagePunch.pieces(5000,0,5000,List.of(),false)));
 }
 @Test public void matrixReturnsToOriginalAndNeverScalesCaptions(){
  var p=new MontagePunch.Plan(List.of(1200L,4000L),new MontagePunch.Settings(30,2,350));
  var effect=new MontagePunchEffect(p);assertEquals(1,scale(effect.getMatrix(1100000)),.001);
  assertEquals(1.3,scale(effect.getMatrix(1230000)),.001);
  assertEquals(1,scale(effect.getMatrix(1550000)),.001);
  assertEquals(1,scale(effect.getMatrix(3900000)),.001);
  assertEquals(1.3,scale(effect.getMatrix(4030000)),.001);
  var title=new TitleTrackPolicy.Cue("Test",100,5000,1,0,1,1,0,0,0,0);
  var result=ReframeEffect.withTitles(List.of(),List.of(title),null,p);
  assertTrue(result.videoEffects.get(0) instanceof MontagePunchEffect);
  assertTrue(result.videoEffects.size()>1);
 }
 private static float scale(Matrix m){float[] v=new float[9];m.getValues(v);return v[Matrix.MSCALE_X];}
 @Test public void dockHasActualActionAndDraftPersists()throws Exception{
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");
   var m=home.montage;
   Button button=find(m.dock(),"Автоудар");assertNotNull(button);assertTrue(button.performClick());
   Bundle draft=new Bundle();draft.putInt("count",1);draft.putInt("selected",0);draft.putString("music","content://fixture/music");draft.putString("musicSourceMs","10000");
   Bundle clip=new Bundle();clip.putString("uri","content://fixture/video");clip.putLong("duration",10000);clip.putString("to","10");clip.putInt("width",1920);clip.putInt("height",1080);draft.putBundle("clip.0",clip);
   var a=new MontagePunch.Analysis("content://fixture/music",0,10000,List.of(new MontagePunch.Range(0,10000)),List.of(new MontagePunch.SourceHit(1000,200)),MontagePunch.DEFAULT);
   draft.putBundle("montagePunch153",MontagePunch.save(a));m.restore(draft);
   assertEquals(a,MontagePunch.restore(m.save().getBundle("montagePunch153")));
   var grants=MontageProject.class.getDeclaredField("sessionReadable");grants.setAccessible(true);
   ((java.util.Set<String>)grants.get(m)).add("content://fixture/music");
   ((java.util.Set<String>)grants.get(m)).add("content://fixture/video");
   button=find(m.dock(),"Автоудар");assertNotNull(button);assertTrue(button.performClick());
   var dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();assertNotNull(dialog);assertTrue(dialog.isShowing());
   assertEquals("Применить",dialog.getButton(-1).getText());
   var level=seek(dialog.getWindow().getDecorView(),"Сила приближения");assertNotNull(level);level.setProgress(25);
   dialog.getButton(-1).performClick();
   assertEquals(30,MontagePunch.restore(m.save().getBundle("montagePunch153")).settings().strength());
   assertTrue(find(m.dock(),"Автоудар").performClick());
   dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();dialog.getButton(-3).performClick();
   org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
   assertNull(m.save().getBundle("montagePunch153"));
   assertTrue(m.top().undo.performClick());assertNotNull(m.save().getBundle("montagePunch153"));
  }
 }
 private static android.widget.SeekBar seek(View v,String description){
  if(v instanceof android.widget.SeekBar b&&description.equals(b.getContentDescription()))return b;
  if(v instanceof ViewGroup g)for(int n=0;n<g.getChildCount();n++){var b=seek(g.getChildAt(n),description);if(b!=null)return b;}return null;
 }
 private static Button find(View v,String text){
  if(v instanceof Button b&&text.contentEquals(b.getText()))return b;
  if(v instanceof ViewGroup g)for(int n=0;n<g.getChildCount();n++){Button b=find(g.getChildAt(n),text);if(b!=null)return b;}
  return null;
 }
}
