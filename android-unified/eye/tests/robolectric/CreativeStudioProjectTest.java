package com.andrikmetal.eyelocal;

import android.os.Bundle;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public final class CreativeStudioProjectTest {
 @Test public void makesIndependentProjectWithLockedSceneAndEditableCues() throws Exception {
  Bundle source=new Bundle();source.putInt("count",2);source.putInt("selected",1);
  source.putInt("titleCount",1);source.putString("music","content://fixture/music");
  Bundle previous=new Bundle();previous.putString("text","Original title");previous.putInt("from",5500);previous.putInt("to",7000);source.putBundle("title.0",previous);
  for(int n=0;n<2;n++){
   Bundle clip=new Bundle();clip.putString("uri","content://fixture/v"+n);clip.putLong("duration",5000L);
   clip.putString("from","0");clip.putString("to","5");clip.putInt("rate",100);
   if(n==1){clip.putBoolean("sceneLocked",true);clip.putString("sceneName","Original scene");clip.putString("sceneNote","Keep this angle.");}
   source.putBundle("clip."+n,clip);
  }
  var original=MontageDraft.encode(source);
  var plan=CreativeStoryboard.build(List.of(new CreativeStoryboard.Source(5000,100,false,"",""),
   new CreativeStoryboard.Source(5000,100,true,"Original scene","Keep this angle.")),
   "Вступление\nПрипев",8000,1,1,0,CreativeStoryboard.Mode.LYRICS,null,0);
  Bundle saved=MontageDraft.decode(MontageDraft.encode(CreativeStudio.draft(source,plan)));
  assertEquals(original,MontageDraft.encode(source));assertEquals(1,saved.getInt("aspect"));
  assertEquals(plan.pieces().size(),saved.getInt("count"));assertEquals("content://fixture/music",saved.getString("music"));
  assertEquals("3",saved.getBundle("clip."+(plan.pieces().size()-2)).getString("to"));
  Bundle pinned=saved.getBundle("clip."+(plan.pieces().size()-1));
  assertEquals("Original scene",pinned.getString("sceneName"));assertTrue(pinned.getBoolean("sceneLocked"));
  assertEquals("Вступление",saved.getBundle("title.0").getString("text"));
  assertEquals(plan.pieces().get(0).length(),saved.getBundle("title.0").getInt("to"));
  Bundle restored=saved.getBundle("title."+(saved.getInt("titleCount")-1));
  assertEquals("Original title",restored.getString("text"));assertEquals(3500,restored.getInt("from"));assertEquals(5000,restored.getInt("to"));
 }
 @Test public void restoresSpectrumAndAtmosphereWithoutRequiringAModel(){
  byte[] bands={(byte)1,(byte)2,(byte)3,(byte)4,(byte)5,(byte)6,(byte)7,(byte)8};
  var config=new CreativeAtmosphereSpec.Config(CreativeAtmosphereSpec.EYE,2,1);
  var visual=new StudioVisualizer.Settings(true,0xff123456,60,125,false,new SpectrumPolicy.Spectrum(bands,0),config);
  var reloaded=StudioVisualizer.Settings.restore(visual.save());
  assertTrue(reloaded.active());assertEquals(8,reloaded.bandData().band(0,7));assertEquals(config,reloaded.atmosphere());
  assertFalse(reloaded.noSpectrum().active());assertTrue(reloaded.noSpectrum().rendering());
 }
}
