package com.andrikmetal.eyelocal;
import android.os.Bundle;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35)
public class SubtitleStylesTest {
 @Test public void denseSubtitleTrackReopensAndPreservesLooks() throws Exception {
  List<TitleTrackPolicy.Cue> cues=new ArrayList<>();
  for(int i=0;i<80;i++)cues.add(TitleTrackPolicy.checked("Тест · English "+i,i*900,i*900+800,0,80_000,1,1,1,0,3,i%5,i%5));
  Bundle saved=new Bundle();SubtitleStorage.write(saved,cues);
  var reloaded=MontageDraft.decode(MontageDraft.encode(saved));
  assertEquals(cues,SubtitleStorage.read(reloaded,80_000));
  assertEquals(80,reloaded.getInt("titleCount"));
 }
 @Test public void oldDraftUsesOriginalLook() {
  Bundle legacy=new Bundle(), cue=new Bundle();
  cue.putString("text","ANDRIK");cue.putInt("from",100);cue.putInt("to",700);cue.putInt("motion",TitleMotion.FADE);
  legacy.putInt("titleCount",1);legacy.putBundle("title.0",cue);
  var result=SubtitleStorage.read(legacy,1000);
  assertEquals(1,result.size());assertEquals(0,result.get(0).font());assertEquals(0,result.get(0).look());
  assertEquals(TitleMotion.FADE,result.get(0).motion());
 }
}
