package com.andrikmetal.eyelocal;

import android.os.Bundle;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public final class StudioRevisionTest {
 @Test public void revisionAndColorComparisonAreReadOnly() throws Exception {
  Bundle state=new Bundle();state.putInt("count",2);state.putString("music","content://fixture/music");
  state.putInt("musicDelay",430);state.putInt("titleCount",1);
  Bundle title=new Bundle();title.putString("text","Припев");title.putInt("from",1100);title.putInt("to",2400);
  state.putBundle("title.0",title);
  for(int n=0;n<2;n++){
   Bundle c=new Bundle();c.putString("uri","content://fixture/"+n);c.putLong("duration",5000L);
   c.putString("from","0");c.putString("to","4");c.putInt("rate",100);state.putBundle("clip."+n,c);
  }
  int grade=SceneGrade.pack(8,4,0,-1);
  state.getBundle("clip.0").putInt("autoGrade",grade);
  state.getBundle("clip.1").putInt("color",2);
  String encoded=MontageDraft.encode(state);
  Bundle replay=MontageDraft.decode(encoded);
  ProjectRevision on=ProjectRevision.read(replay,false),off=ProjectRevision.read(replay,true);
  assertEquals(grade,on.clips().get(0).color());assertEquals(0,off.clips().get(0).color());
  assertEquals(2,on.clips().get(1).color());assertEquals(2,off.clips().get(1).color());
  assertEquals(on.titles(),off.titles());assertEquals(1100,on.titles().get(0).from());
  assertEquals(430,on.musicDelay());assertEquals(on.music(),off.music());
  assertEquals(4000,on.clips().get(0).endMs());
  assertEquals(encoded,MontageDraft.encode(replay));
 }
}
