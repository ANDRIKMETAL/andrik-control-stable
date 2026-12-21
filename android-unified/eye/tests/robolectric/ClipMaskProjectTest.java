package com.andrikmetal.eyelocal;

import android.os.Bundle;
import androidx.media3.common.Effect;
import java.util.ArrayList;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public final class ClipMaskProjectTest {
 @Test public void actualHomeMontagePreservesMaskAcrossSaveAndReload()throws Exception{
  var mask=new ClipMask.Settings(ClipMask.CIRCLE,20,60,55,12,true);
  var draft=new Bundle();draft.putInt("count",1);
  var clip=new Bundle();clip.putString("uri","content://fixture/clip");
  clip.putLong("duration",5000L);clip.putInt("width",1920);clip.putInt("height",1080);
  clip.putString("from","0");clip.putString("to","4");
  ClipMask.write(clip,mask);draft.putBundle("clip.0",clip);
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");
   home.montage.restore(MontageDraft.decode(MontageDraft.encode(draft)));
   var restored=ProjectRevision.read(MontageDraft.decode(MontageDraft.encode(home.montage.save())),false);
   assertEquals(mask,restored.clips().get(0).mask());
  }
 }
 @Test public void oldDraftNeverAddsAShaderAndNewShapesHaveARealGlEffect(){
  var draft=new Bundle();var filters=new ArrayList<Effect>();
  assertEquals(ClipMask.Settings.NONE,ClipMask.read(draft));
  ClipMask.append(filters,ClipMask.read(draft));assertTrue(filters.isEmpty());
  ClipMask.write(draft,new ClipMask.Settings(ClipMask.RECT,-5,115,130,38,false));
  var shape=ClipMask.read(draft);assertEquals(new ClipMask.Settings(ClipMask.RECT,0,100,100,35,false),shape);
  ClipMask.append(filters,shape);assertEquals(1,filters.size());assertTrue(filters.get(0) instanceof ClipMask);
  ClipMask.write(draft,ClipMask.Settings.NONE);assertEquals(ClipMask.Settings.NONE,ClipMask.read(draft));
 }
}
