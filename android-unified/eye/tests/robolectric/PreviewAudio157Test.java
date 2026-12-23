package com.andrikmetal.eyelocal;

import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Looper;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowMediaPlayer;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={34,35})
public class PreviewAudio157Test {
 private final Uri a=Uri.parse("content://fixture/a"),b=Uri.parse("content://fixture/b");
 private final List<ShadowMediaPlayer> players=new ArrayList<>();
 private final List<String> errors=new ArrayList<>();
 private int seekDelay,prepareDelay,duration=20000;
 private PreviewAudioRoute route;
 private static PreviewAudioRoute.Piece piece(Uri source,long start,long from){
  return new PreviewAudioRoute.Piece(source,start,start+4000,from,100,75);
 }
 private void use(PreviewAudioRoute.Plan plan){
  ShadowMediaPlayer.setMediaInfoProvider(source->new ShadowMediaPlayer.MediaInfo(duration,prepareDelay));
  ShadowMediaPlayer.setCreateListener((mp,shadow)->{shadow.setSeekDelay(seekDelay);players.add(shadow);});
  route=new PreviewAudioRoute(RuntimeEnvironment.getApplication(),plan,errors::add);
 }
 private void advance(long ms){shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));}
 private ShadowMediaPlayer current(){return players.get(players.size()-1);}
 @After public void close(){if(route!=null)route.close();}
 @Test public void initialPlayDoesNotWaitForRedundantSeekAndSilentGapDropsOldAudio(){
  seekDelay=-1; // No seek completion will be delivered.
  use(new PreviewAudioRoute.Plan(List.of(piece(a,0,0),piece(b,5000,0)),List.of()));
  route.sync(0,false,true);advance(0);assertFalse(current().isReallyPlaying());
  route.sync(0,true,false);advance(0);
  assertEquals(a,current().getSourceUri());assertTrue(current().isReallyPlaying());
  assertEquals(.75f,current().getLeftVolume(),.001f);
  assertEquals(16,route.nextTick(3984));
  route.sync(4000,true,false);advance(0);assertFalse(current().isReallyPlaying());
  route.sync(4999,true,false);assertEquals(1,players.size());
  route.sync(5000,true,false);advance(0);
  assertEquals(b,current().getSourceUri());assertTrue(current().isReallyPlaying());
  assertFalse(players.get(0).isReallyPlaying());
  route.sync(9000,true,false);assertFalse(current().isReallyPlaying());assertTrue(errors.isEmpty());
 }
 @Test public void changingClipsDuringPrepareNeverStartsTheOldPlayer(){
  prepareDelay=150;
  use(new PreviewAudioRoute.Plan(List.of(piece(a,0,0),piece(b,4000,2000)),List.of()));
  route.sync(0,true,false);advance(25);
  route.sync(4800,true,true);advance(150);
  assertEquals(2,players.size());assertFalse(players.get(0).isReallyPlaying());
  assertEquals(b,current().getSourceUri());assertEquals(2800,current().getCurrentPositionRaw());
  assertTrue(current().isReallyPlaying());assertTrue(errors.isEmpty());
  route.sync(4800,false,false);assertFalse(current().isReallyPlaying());
  route.close();advance(200);assertFalse(current().isReallyPlaying());
 }
 @Test public void nextCachedTrackIsWarmAndSilentUntilTheExactCut(){
  prepareDelay=150;
  var app=RuntimeEnvironment.getApplication();
  Uri first=StudioPhotoProvider.previewAudioUri(app,"a".repeat(32)+".wav");
  Uri second=StudioPhotoProvider.previewAudioUri(app,"b".repeat(32)+".wav");
  use(new PreviewAudioRoute.Plan(List.of(piece(first,0,0),piece(second,4000,0)),List.of(),
   List.of(piece(a,0,0),piece(b,4000,0))));
  route.sync(0,true,false);advance(150);assertEquals(1,players.size());
  advance(3600);route.sync(3600,true,false);advance(150);
  assertEquals(2,players.size());assertEquals(second,current().getSourceUri());
  assertTrue(players.get(0).isReallyPlaying());assertFalse(current().isReallyPlaying());
  advance(249);route.sync(3999,true,false);assertFalse(current().isReallyPlaying());
  advance(1);route.sync(4000,true,false);
  assertFalse(players.get(0).isReallyPlaying());assertTrue(current().isReallyPlaying());
  assertEquals(0,current().getCurrentPositionRaw());assertEquals(2,players.size());
  route.close();route.sync(0,true,false);advance(200);assertEquals(2,players.size());assertFalse(current().isReallyPlaying());
 }
 @Test public void latestSeekWinsEvenAfterPlayWhileSeekingAndRepeatedSource(){
  seekDelay=110;
  use(new PreviewAudioRoute.Plan(List.of(piece(a,0,1000),piece(a,4000,8900)),List.of()));
  route.sync(200,false,true);advance(0);
  route.sync(2400,false,true);route.sync(2400,true,false);advance(110);
  assertFalse(current().isReallyPlaying());assertEquals(3400,current().getPendingSeek());
  advance(110);assertTrue(current().isReallyPlaying());assertEquals(3400,current().getCurrentPositionRaw());
  route.sync(2700,false,true);route.sync(4300,true,true);advance(110);
  assertFalse(players.get(0).isReallyPlaying());
  assertEquals(9200,current().getCurrentPositionRaw());assertTrue(current().isReallyPlaying());
  route.sync(4500,false,true);route.close();advance(220);
  assertFalse(current().isReallyPlaying());assertTrue(errors.isEmpty());
 }
 @Test public void failedPcmRetriesThisVideosTrimOnlyAndNextVideoStillStarts(){
  Uri wav=Uri.parse("content://fixture/cache");
  use(new PreviewAudioRoute.Plan(List.of(piece(wav,0,0),piece(b,4000,0)),List.of(),
   List.of(piece(a,0,2600),piece(b,4000,0))));
  route.sync(300,true,false);advance(0);
  assertEquals(wav,current().getSourceUri());current().invokeErrorListener(MediaPlayer.MEDIA_ERROR_UNKNOWN,0);advance(0);
  assertEquals(a,current().getSourceUri());assertEquals(2900,current().getCurrentPositionRaw());
  assertTrue(current().isReallyPlaying());assertTrue(errors.isEmpty());
  current().invokeErrorListener(MediaPlayer.MEDIA_ERROR_UNKNOWN,0);advance(0);
  assertEquals(1,errors.size());assertFalse(current().isReallyPlaying());
  route.sync(310,true,false);advance(0);assertEquals(2,players.size());
  route.sync(4000,true,false);advance(0);
  assertEquals(b,current().getSourceUri());assertTrue(current().isReallyPlaying());
 }
 @Test public void musicKeepsPlayingAcrossACutButPausesAndClosesWithVideo(){
  var track=Uri.parse("content://fixture/independent");
  use(new PreviewAudioRoute.Plan(List.of(piece(a,0,0),piece(b,4000,0)),
   List.of(new PreviewAudioRoute.Piece(track,0,8000,2000,100,30))));
  route.sync(0,true,false);advance(0);assertEquals(2,players.size());
  var music=players.get(1);assertEquals(track,music.getSourceUri());assertTrue(music.isReallyPlaying());
  advance(4000);route.sync(4000,true,false);advance(0);
  assertEquals(3,players.size());assertEquals(b,current().getSourceUri());
  assertFalse(players.get(0).isReallyPlaying());assertTrue(music.isReallyPlaying());assertTrue(current().isReallyPlaying());
  assertEquals(6000,music.getCurrentPositionRaw());assertEquals(.3f,music.getLeftVolume(),.001f);
  route.sync(4000,false,false);assertFalse(current().isReallyPlaying());assertFalse(music.isReallyPlaying());
  route.close();advance(200);assertTrue(players.stream().noneMatch(ShadowMediaPlayer::isReallyPlaying));
 }
 @Test public void missingSeekCallbackDoesNotBlockAllSubsequentClips(){
  seekDelay=-1;duration=3800;
  use(new PreviewAudioRoute.Plan(List.of(piece(a,0,1000),piece(b,4000,0)),List.of()));
  route.sync(0,true,true);advance(1250);route.sync(1250,true,false);
  assertEquals(1,errors.size());assertFalse(current().isReallyPlaying());
  route.sync(4000,true,false);advance(0);assertTrue(current().isReallyPlaying());
  advance(3860);route.sync(7860,true,false);assertFalse(current().isReallyPlaying());
  assertEquals(ShadowMediaPlayer.State.PLAYBACK_COMPLETED,current().getState());
 }
 @Test public void decoderFailureIsLocalAndWrongUriCannotBeSubstituted()throws Exception{
  var app=RuntimeEnvironment.getApplication();
  var c=new Film.Clip(a,1000,5000,0,0,false,100,100,List.of());
  var schedule=CrossfadeTimeline.plan(List.of(4000L),List.of());
  PreviewAudioCache.Decoder unsupported=(source,from,to,file,stop,p)->{throw new IOException("Fixture");};
  var broken=new PreviewAudioRoute.Plan(List.of(piece(b,0,1000)),List.of());
  assertThrows(IOException.class,()->PreviewAudioCache.materialize(app,broken,List.of(c),List.of(5000L),schedule,()->false,p->{},unsupported));
  var original=new PreviewAudioRoute.Plan(List.of(piece(a,0,1000)),List.of());
  var plan=PreviewAudioCache.materialize(app,original,List.of(c),List.of(5000L),schedule,()->false,p->{},unsupported);
  assertEquals(original.clips(),plan.clips());assertEquals(1000,plan.clips().get(0).sourceAt(0));
 }
}
