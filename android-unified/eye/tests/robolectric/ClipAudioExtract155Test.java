package com.andrikmetal.eyelocal;

import android.media.AudioFormat;
import android.net.Uri;
import android.os.Bundle;
import java.io.*;
import java.nio.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w393dp-h780dp-port")
public class ClipAudioExtract155Test {
 @Test public void actualStereoWavKeepsSourcePtsTrimsAndFillsGaps()throws Exception{
  File file=File.createTempFile("clip-extract-", ".wav");
  try{
   int rate=8000;
   try(var w=new ClipAudioExtract.Wav(file,1000,2000,rate,2)){
    w.pcm(950000,pcm(800,10000,-9000),2,AudioFormat.ENCODING_PCM_16BIT,()->false);
    // Duplicate timestamp overlaps part of prior packet: no double-writing.
    w.pcm(1025000,pcm(800,20000,-19000),2,AudioFormat.ENCODING_PCM_16BIT,()->false);
    w.pcm(1500000,pcm(800,30000,-28000),2,AudioFormat.ENCODING_PCM_16BIT,()->false);
    w.pcm(1950000,pcm(800,12000,-10000),2,AudioFormat.ENCODING_PCM_16BIT,()->false);
    assertEquals(2200,w.realFrames);
   }
   List<Float> left=new ArrayList<>(),right=new ArrayList<>();
   var info=MasterWav.read(new FileInputStream(file),(rate2,channels,l,r)->{left.add(l);right.add(r);},()->false);
   assertEquals(8000,info.frames());assertEquals(2,info.channels());
   assertEquals(10000/32768f,left.get(0),.00001);
   assertEquals(-9000/32768f,right.get(399),.00001);
   assertEquals(20000/32768f,left.get(400),.00001);
   assertEquals(0f,left.get(1000),0f); // real gap
   assertEquals(30000/32768f,left.get(4000),.00001);
   assertEquals(-28000/32768f,right.get(4799),.00001);
   var signal=ClipAudioQuality.detachedTimelineSignal(file,1000,()->false);
   assertEquals(30000/32768f,signal.waveform().peak(500,599),.00001);assertEquals(0f,signal.waveform().peak(640,880),0f);
   assertEquals(0f,right.get(4800),0f);
   assertEquals(12000/32768f,left.get(7999),.00001);
  }finally{file.delete();}
 }
 private static ByteBuffer pcm(int frames,int left,int right){
  var b=ByteBuffer.allocate(frames*4).order(ByteOrder.LITTLE_ENDIAN);
  for(int n=0;n<frames;n++)b.putShort((short)left).putShort((short)right);
  b.flip();return b;
 }
 @Test public void privateWavIsReadableViaProviderAndCannotEscapeDirectory()throws Exception{
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var h=controller.get();File dir=StudioPhotoProvider.audioRoot(h);assertTrue(dir.isDirectory()||dir.mkdirs());
   File wav=new File(dir,"a".repeat(32)+".wav");
   try{
    try(var w=new ClipAudioExtract.Wav(wav,0,1000,8000,2)){w.pcm(0,pcm(8000,1000,-1000),2,AudioFormat.ENCODING_PCM_16BIT,()->false);}
    Uri uri=StudioPhotoProvider.audioUri(h,wav.getName());
    assertTrue(StudioPhotoProvider.contains(h,uri));
    assertEquals("audio/wav",h.getContentResolver().getType(uri));
    var verified=AudioMetadata.read(h,uri);assertEquals(1,verified.audioTracks());assertTrue(verified.sample());assertEquals(1_000_000L,verified.lengthUs());
    try(InputStream in=h.getContentResolver().openInputStream(uri)){assertEquals('R',in.read());}
    assertFalse(StudioPhotoProvider.contains(h,Uri.parse(uri+"?unexpected=1")));
    assertFalse(StudioPhotoProvider.contains(h,Uri.parse("content://"+uri.getAuthority()+"/audio/../"+wav.getName())));
   }finally{wav.delete();}
  }
 }
 @Test public void detachCommitPreservesOtherTracksAndIsUndoable()throws Exception{
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var h=controller.get();h.showPanel("montage");var m=h.montage;
   var d=draft();m.restore(d);
   var list=MontageProject.class.getDeclaredField("clips");list.setAccessible(true);
   var clips=(ArrayList<MontageProject.Segment>)list.get(m);
   var attach=MontageProject.class.getDeclaredMethod("attachExtractedAudio",MontageProject.Segment.class,long.class,ClipAudioExtract.Result.class);attach.setAccessible(true);
   File dir=StudioPhotoProvider.audioRoot(h);dir.mkdirs();File wave=new File(dir,"b".repeat(32)+".wav");
   try{
    try(var w=new ClipAudioExtract.Wav(wave,0,2000,8000,2)){w.pcm(0,pcm(16000,2500,-2500),2,AudioFormat.ENCODING_PCM_16BIT,()->false);}
    Uri uri=StudioPhotoProvider.audioUri(h,wave.getName());
    var result=new ClipAudioExtract.Result(uri,wave,2000,1);
    attach.invoke(m,clips.get(0),0L,result);
    Bundle after=m.save();assertEquals(uri.toString(),after.getString("music"));
    assertTrue(after.getBundle("clip.0").getBoolean("mute"));
    assertEquals(List.of(new AudioCutTrack.Span(0,2000)),AudioCutTrack.decode(after.getString("musicCuts")));
    assertEquals(100,after.getInt("musicGain"));assertTrue(after.getBoolean("mixOriginal"));
    assertTrue(m.top().undo.performClick());assertNull(m.save().getString("music"));assertFalse(m.save().getBundle("clip.0").getBoolean("mute"));
    Bundle withMusic=draft();withMusic.putString("music","content://fixture/other");withMusic.putString("musicSourceMs","10000");withMusic.putInt("musicGain",45);m.restore(withMusic);
    attach.invoke(m,clips.get(0),0L,result);
    Bundle extra=m.save();assertEquals("content://fixture/other",extra.getString("music"));assertEquals(45,extra.getInt("musicGain"));
    var tracks=ExtraAudioTracks.decode(extra.getString("extraAudio"));assertEquals(1,tracks.size());assertEquals(uri,tracks.get(0).source());
    assertTrue(extra.getBundle("clip.0").getBoolean("mute"));assertEquals(0,tracks.get(0).offsetMs());
   }finally{wave.delete();}
  }
 }
 private static Bundle draft(){
  Bundle d=new Bundle();d.putInt("count",1);d.putInt("selected",0);Bundle c=new Bundle();
  c.putString("uri","content://fixture/source");c.putLong("duration",5000);c.putString("from","1");c.putString("to","3");
  c.putInt("width",1920);c.putInt("height",1080);c.putBoolean("audio",true);d.putBundle("clip.0",c);return d;
 }
}
