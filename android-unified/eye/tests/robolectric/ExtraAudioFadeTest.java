package com.andrikmetal.eyelocal;

import android.net.Uri;
import androidx.media3.transformer.EditedMediaItemSequence;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public final class ExtraAudioFadeTest{
 @Test public void oldSnapshotsAreUnchangedAndPerLaneFadesSurviveEdits(){
  Uri audio=Uri.parse("content://fixture/lane");
  var cuts=List.of(new AudioCutTrack.Span(0,6000));
  var old=new ExtraAudioTracks.Track(audio,6000,0,85,cuts);
  assertEquals(0,old.fadeInMs());
  assertEquals(0,old.fadeOutMs());
  String oldJson=ExtraAudioTracks.encode(List.of(old));
  assertFalse(oldJson.contains("fadeInMs"));
  assertEquals(old,ExtraAudioTracks.decode(oldJson).get(0));
  var edited=old.withFades(800,1200).withGain(42).withOffset(350).withCuts(List.of(new AudioCutTrack.Span(200,5100)));
  var read=ExtraAudioTracks.decode(ExtraAudioTracks.encode(List.of(edited,old)));
  assertEquals(List.of(edited,old),read);
  assertEquals(800,edited.fadeInMs());
  assertEquals(1200,edited.fadeOutMs());
  assertEquals(5250,edited.endMs());
  assertEquals(0,old.withFades(-1,15_000).fadeInMs());
  assertEquals(StudioAudioPolicy.MAX_FADE_MS,old.withFades(-1,15_000).fadeOutMs());
 }
 @Test public void previewAndExportAttachTheSameFadeWithoutChangingTheAudioLength()throws Exception{
  var plain=ExtraAudioTracks.Track.fromFile(Uri.parse("content://fixture/lane"),6000);
  var faded=plain.withFades(350,900);
  var format=new AudioMetadata(1,1,"audio/mp4a-latm",true,6_000_000L,48000,2);
  var out=new ArrayList<EditedMediaItemSequence>();
  ExtraAudioTracks.appendExport(out,List.of(new ExtraAudioTracks.Input(plain,format),new ExtraAudioTracks.Input(faded,format)),7000,List.of(84,84));
  assertFalse(out.get(0).editedMediaItems.get(0).effects.audioProcessors.get(0) instanceof StudioFade);
  assertTrue(out.get(1).editedMediaItems.get(0).effects.audioProcessors.get(0) instanceof StudioFade);
  assertEquals(out.get(0).editedMediaItems.get(0).durationUs,out.get(1).editedMediaItems.get(0).durationUs);
  assertEquals(out.get(0).editedMediaItems.get(0).mediaItem.clippingConfiguration,out.get(1).editedMediaItems.get(0).mediaItem.clippingConfiguration);
  var preview=new ArrayList<EditedMediaItemSequence>();var gaps=new ArrayList<File>();
  ExtraAudioTracks.appendPreview(RuntimeEnvironment.getApplication(),preview,gaps,List.of(new ExtraAudioTracks.Input(faded,format)),7000,List.of(84),new AtomicLong(-1));
  assertTrue(preview.get(0).editedMediaItems.get(0).effects.audioProcessors.get(0) instanceof StudioFade);
  assertEquals(6_000_000L,preview.get(0).editedMediaItems.get(0).durationUs);
  assertTrue(gaps.isEmpty());
 }
}
