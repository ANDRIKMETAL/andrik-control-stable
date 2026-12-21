package com.andrikmetal.eyelocal;

import android.os.Bundle;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public final class CrossfadeWorkflowTest {
 @Test public void revisionAndUndoSnapshotDoNotMoveAudioOrChangeSourceTrim()throws Exception{
  var draft=new Bundle();draft.putInt("count",2);draft.putInt("selected",0);
  draft.putString("music","content://fixture/music");draft.putInt("musicDelay",500);
  draft.putString("audioMarks","1500,3300");
  for(int n=0;n<2;n++){
   var clip=new Bundle();clip.putString("uri","content://fixture/video"+n);clip.putLong("duration",6000);
   clip.putString("from","1");clip.putString("to","3.4");clip.putInt("width",1920);clip.putInt("height",1080);
   draft.putBundle("clip."+n,clip);
  }
  var cross=new MontageTransitions.Settings(MontageTransitions.CROSSFADE,750,100);
  MontageDecor.write(draft,"transition130",cross);
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");
   home.montage.restore(MontageDraft.decode(MontageDraft.encode(draft)));
   var read=home.montage.save();
   assertEquals(cross,MontageDecor.readBase(read));
   assertEquals("1500,3300",read.getString("audioMarks"));
   var revision=ProjectRevision.read(read,false);
   var clock=MontageDecor.crossfade(revision.clips(),MontageDecor.readBase(read));
   assertEquals(List.of(0L,1650L,4050L),clock.cuts());
   assertEquals(1000,revision.clips().get(0).startMs());
   assertEquals(3400,revision.clips().get(0).endMs());
   assertEquals(500,revision.musicDelay());
   assertTrue(MontageDecor.withTransitions(androidx.media3.transformer.Effects.EMPTY,
    revision.clips(),cross,clock).videoEffects.isEmpty());
  }
 }
 @Test public void media3CompositorReceivesTwoWeightedPixelsAtMidpoint(){
  var settings=CrossfadeRender.settings(320,180,800_000);
  assertEquals(0f,settings.getOverlaySettings(0,0).getAlphaScale(),0);
  assertEquals(.5f,settings.getOverlaySettings(0,400_000).getAlphaScale(),0);
  assertEquals(1f,settings.getOverlaySettings(1,400_000).getAlphaScale(),0);
  assertEquals(1f,settings.getOverlaySettings(0,800_000).getAlphaScale(),0);
 }
}
