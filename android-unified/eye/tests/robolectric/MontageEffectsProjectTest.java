package com.andrikmetal.eyelocal;

import android.os.Bundle;
import androidx.media3.transformer.Effects;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public final class MontageEffectsProjectTest {
 private static Bundle fixture(){
  var draft=new Bundle();draft.putInt("count",3);draft.putInt("selected",0);draft.putInt("transition",1);
  for(int n=0;n<3;n++){
   var clip=new Bundle();clip.putString("uri","content://fixture/clip"+n);clip.putLong("duration",5000L);
   clip.putInt("width",1920);clip.putInt("height",1080);clip.putString("from","0");clip.putString("to","4");
   clip.putInt("rate",n==0?200:100);
   draft.putBundle("clip."+n,clip);
  }
  return draft;
 }
 @Test public void oldDraftAndExplicitJoinOverridesSurviveAProjectRoundTrip()throws Exception{
  var draft=fixture();
  var legacy=MontageDecor.readBase(draft);
  assertEquals(MontageTransitions.DIP_BLACK,legacy.style());
  var global=new MontageTransitions.Settings(MontageTransitions.PUSH_LEFT,550,65);
  MontageDecor.write(draft,"transition130",global);
  var clip=draft.getBundle("clip.1");assertNotNull(clip);
  clip.putInt("videoFx",12);clip.putInt("fxIntensity",3);
  MontageDecor.write(clip,"incoming130",MontageTransitions.Settings.DEFAULT);
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");
   home.montage.restore(MontageDraft.decode(MontageDraft.encode(draft)));
   var restored=ProjectRevision.read(home.montage.save(),false);
   assertEquals(global,restored.projectTransition());
   assertEquals(12,restored.clips().get(1).videoFx());
   assertEquals(3,restored.clips().get(1).fxIntensity());
   var joins=MontageDecor.joins(restored.clips(),global);
   assertEquals(List.of(MontageTransitions.Settings.DEFAULT,global),joins);
   var plan=MontageTransitions.plan(List.of(2000L,4000L,4000L),joins);
   assertEquals(1,plan.windows().size());
   assertEquals(6_000_000L,plan.windows().get(0).cutUs());
   assertEquals(1,MontageDecor.withTransitions(Effects.EMPTY,restored.clips(),global).videoEffects.size());
  }
 }
 @Test public void everyMenuEntryHasARealRendererAndOneClipNeedsNoJoin(){
  var clips=ProjectRevision.read(fixture(),false).clips();
  assertTrue(MontageVideoFx.effects(0,2).isEmpty());
  for(int mode=1;mode<MontageVideoFxPolicy.names().length;mode++){
   assertFalse("Video FX "+mode,MontageVideoFx.effects(mode,2).isEmpty());
  }
  for(int style=1;style<MontageTransitions.labels().length;style++){
   var selected=new MontageTransitions.Settings(style,550,65);
   if(style==MontageTransitions.CROSSFADE){
    assertTrue(MontageDecor.crossfade(clips,selected).active());
    assertTrue(MontageDecor.withTransitions(Effects.EMPTY,clips,selected).videoEffects.isEmpty());
   }else assertFalse("Transition "+style,MontageDecor.withTransitions(Effects.EMPTY,clips,selected).videoEffects.isEmpty());
   assertSame(Effects.EMPTY,MontageDecor.withTransitions(Effects.EMPTY,List.of(clips.get(0)),selected));
  }
 }
}
