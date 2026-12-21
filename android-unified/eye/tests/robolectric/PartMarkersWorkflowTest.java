package com.andrikmetal.eyelocal;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import androidx.media3.transformer.Effects;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public final class PartMarkersWorkflowTest {
 private static Bundle fixture(){
  var draft=new Bundle();draft.putInt("count",1);draft.putInt("selected",0);
  draft.putString("music","content://fixture/music");draft.putString("musicSourceMs","10000");
  var clip=new Bundle();clip.putString("uri","content://fixture/video");clip.putLong("duration",6000L);
  clip.putString("from","0");clip.putString("to","6");clip.putInt("width",1920);clip.putInt("height",1080);
  draft.putBundle("clip.0",clip);
  return draft;
 }
 @Test public void partSuggestionsRoundTripWithoutChangingClipsOrManualMarks()throws Exception{
  var draft=fixture();
  var marks=List.of(new PartMarkerBank.Mark(0,2000,81),new PartMarkerBank.Mark(2,3400,63),new PartMarkerBank.Mark(PartMarkerBank.GROWL,4600,57));
  draft.putString("partMarkers131",PartMarkerBank.encode(Map.of("content://fixture/music",marks)));
  draft.putString("audioMarks","1500");
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");
   home.montage.restore(MontageDraft.decode(MontageDraft.encode(draft)));
   var footer=(android.widget.LinearLayout)home.montage.dock().getChildAt(0);
   footer.getChildAt(2).performClick();
   assertNotNull(find(home.montage,"Автометки партий"));
   Bundle result=home.montage.save();
   assertEquals(1,result.getInt("count"));assertEquals("6",result.getBundle("clip.0").getString("to"));
   assertEquals("1500",result.getString("audioMarks"));
   assertEquals("Возможный гроул",PartMarkerBank.title(PartMarkerBank.GROWL));
   assertEquals(marks,PartMarkerBank.decode(result.getString("partMarkers131")).get("content://fixture/music"));
  }
 }
 @Test public void edgeMotionAndSfxFadesAreKeptByPreviewRevision(){
  var draft=fixture();var edge=new MontageEdgeMotion.Settings(3,550,1,750);
  MontageDecor.writeEdge(draft.getBundle("clip.0"),edge);
  var sound=new Bundle();sound.putString("uri","content://fixture/sfx");sound.putInt("start",0);
  sound.putInt("end",1500);sound.putInt("offset",1000);sound.putInt("sfxIn",200);sound.putInt("sfxOut",300);
  draft.putBundle("studioAudio",sound);
  var revision=ProjectRevision.read(draft,false);
  assertEquals(edge,revision.clips().get(0).edgeMotion());
  assertFalse(MontageDecor.withTransitions(Effects.EMPTY,revision.clips(),MontageTransitions.Settings.DEFAULT).videoEffects.isEmpty());
  assertEquals(200,revision.audio().effect().fadeInMs());
  assertEquals(300,revision.audio().effect().fadeOutMs());
 }
 private static Button find(View view,String text){
  if(view instanceof Button button&&text.contentEquals(button.getText()))return button;
  if(view instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){
   Button match=find(group.getChildAt(i),text);if(match!=null)return match;
  }
  return null;
 }
}
