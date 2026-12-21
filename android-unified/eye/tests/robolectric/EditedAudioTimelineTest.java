package com.andrikmetal.eyelocal;

import android.net.Uri;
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
public final class EditedAudioTimelineTest {
 @Test public void opensOldDraftAndRoundTripsEditedLanesWithoutTouchingVideo()throws Exception{
  Bundle state=new Bundle();
  state.putInt("count",1);state.putInt("selected",0);state.putString("music","content://fixture/main");
  Bundle clip=new Bundle();clip.putString("uri","content://fixture/video");clip.putLong("duration",10000L);
  clip.putString("from","0");clip.putString("to","10");clip.putInt("width",1920);clip.putInt("height",1080);
  state.putBundle("clip.0",clip);
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var home=controller.get();home.showPanel("montage");
   var m=home.montage;m.restore(state);
   assertNull(m.save().getString("musicCuts"));
   var main=List.of(new AudioCutTrack.Span(0,2000),new AudioCutTrack.Span(5000,7100));
   var extras=List.of(ExtraAudioTracks.Track.fromFile(Uri.parse("content://fixture/music2"),8000).withOffset(1000).withGain(30),
    ExtraAudioTracks.Track.fromFile(Uri.parse("content://fixture/music3"),3000).withGain(20));
   state.putString("musicCuts",AudioCutTrack.encode(main));state.putString("musicSourceMs","10000");
   state.putString("extraAudio",ExtraAudioTracks.encode(extras));state.putString("audioMarks","1500");
   m.restore(MontageDraft.decode(MontageDraft.encode(state)));
   m.showAudioLane();Bundle readBack=m.save();
   assertEquals(main,AudioCutTrack.decode(readBack.getString("musicCuts")));
   assertEquals(extras,ExtraAudioTracks.decode(readBack.getString("extraAudio")));
   assertEquals("content://fixture/video",readBack.getBundle("clip.0").getString("uri"));
   assertEquals("10",readBack.getBundle("clip.0").getString("to"));
   var preview=ProjectRevision.read(readBack,false);
   assertEquals(main,preview.musicCuts());assertEquals(extras,preview.extraTracks());
   assertEquals(1,preview.clips().size());
  }
 }
}
