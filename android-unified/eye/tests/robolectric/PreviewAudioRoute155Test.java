package com.andrikmetal.eyelocal;
import android.net.Uri;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class PreviewAudioRoute155Test {
 @Test public void originalVideoSoundIsMappedWithoutExternalMusic(){
  var a=new Film.Clip(Uri.parse("content://fixture/a"),1000,5000,0,0,false,100,100,List.of(),0,2,null,MontageEdgeMotion.Settings.NONE,ClipMask.Settings.NONE);
  var b=new Film.Clip(Uri.parse("content://fixture/b"),2000,6000,0,0,false,60,200,List.of(),0,2,null,MontageEdgeMotion.Settings.NONE,ClipMask.Settings.NONE);
  var schedule=CrossfadeTimeline.plan(List.of(4000L,2000L),List.of());
  var plan=PreviewAudioRoute.plan(List.of(a,b),List.of(true,true),schedule,TimelineMixPolicy.plan(false,false,100,100,100),null,0,0,List.of());
  assertTrue(plan.active());assertEquals(2,plan.clips().size());assertEquals(0,plan.music().size());
  assertEquals(1250,PreviewAudioRoute.at(plan.clips(),250).sourceAt(250));
  assertEquals(3000,PreviewAudioRoute.at(plan.clips(),4500).sourceAt(4500));
  assertEquals(60,PreviewAudioRoute.at(plan.clips(),4500).gain());
  assertNull(PreviewAudioRoute.at(plan.clips(),6000));
 }
 @Test public void extractedMusicPlaysWithoutDuplicateOriginalAndRespectsTrimDelay(){
  var a=new Film.Clip(Uri.parse("content://fixture/a"),1000,5000,0,0,true,100,100,List.of(),0,2,null,MontageEdgeMotion.Settings.NONE,ClipMask.Settings.NONE);
  var schedule=CrossfadeTimeline.plan(List.of(4000L),List.of());
  var route=PreviewAudioRoute.plan(List.of(a),List.of(true),schedule,TimelineMixPolicy.plan(true,true,0,100,100),
   Uri.parse("content://fixture/wave"),4000,500,List.of(new AudioCutTrack.Span(200,1200),new AudioCutTrack.Span(2000,4000)));
  assertTrue(route.active());assertTrue(route.clips().isEmpty());assertEquals(2,route.music().size());
  assertNull(PreviewAudioRoute.at(route.music(),499));assertEquals(200,PreviewAudioRoute.at(route.music(),500).sourceAt(500));
  assertEquals(2500,PreviewAudioRoute.at(route.music(),2000).sourceAt(2000));
  assertNull(PreviewAudioRoute.at(route.music(),3500));
 }
}
