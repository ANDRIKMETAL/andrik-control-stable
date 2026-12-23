package com.andrikmetal.eyelocal;

import android.content.Context;
import android.media.AudioFormat;
import android.net.Uri;
import java.io.File;
import java.nio.*;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class PreviewAudioCache156Test {
 private static final String SOURCE="content://fixture/preview-source";
 private static void write(File file,long from,long to)throws Exception{
  try(var wav=new ClipAudioExtract.Wav(file,from,to,8000,2)){
   var b=ByteBuffer.allocate(800*4).order(ByteOrder.LITTLE_ENDIAN);
   for(int i=0;i<800;i++)b.putShort((short)12345).putShort((short)-12345);
   b.flip();
   wav.pcm(from*1000,b,2,AudioFormat.ENCODING_PCM_16BIT,()->false);
  }
 }
 @Test public void initialDecodeThenTrimReuseAndSourceChangeInvalidates()throws Exception{
  Context c=RuntimeEnvironment.getApplication();var identity=new PreviewAudioCache.Identity(SOURCE,12000,100,4000,"");
  AtomicInteger steps=new AtomicInteger();
  PreviewAudioCache.Decoder decode=(uri,from,to,file,stop,progress)->{steps.incrementAndGet();write(file,from,to);};
  var full=PreviewAudioCache.prepare(c,identity,0,4000,()->false,p->{},decode);
  assertEquals(1,steps.get());assertEquals(0,full.from());assertEquals(4000,full.to());
  assertTrue(StudioPhotoProvider.contains(c,full.uri()));assertEquals("audio/wav",c.getContentResolver().getType(full.uri()));
  assertEquals(4_000_000L,AudioMetadata.read(c,full.uri()).lengthUs());
  var trim=PreviewAudioCache.prepare(c,identity,1000,2500,()->false,p->{},decode);
  assertEquals(full,trim);assertEquals(1,steps.get());
  var source=new PreviewAudioRoute.Piece(Uri.parse(SOURCE),500,2000,1000,100,100);
  var resolved=PreviewAudioCache.rebase(source,trim);
  assertEquals(full.uri(),resolved.uri());assertEquals(1500,resolved.sourceAt(1000));assertEquals(100,resolved.gain());
  var changed=new PreviewAudioCache.Identity(SOURCE,12000,101,4000,"");
  var newFile=PreviewAudioCache.prepare(c,changed,0,4000,()->false,p->{},decode);
  assertEquals(2,steps.get());assertNotEquals(full.uri(),newFile.uri());
 }
 @Test public void shortSelectedSpanInLongVideoUsesOnlySpanAndRebasesSourceTime()throws Exception{
  Context c=RuntimeEnvironment.getApplication();var id=new PreviewAudioCache.Identity(SOURCE+"-long",50000,101,650000,"");
  var wav=PreviewAudioCache.prepare(c,id,204000,206000,()->false,p->{},(uri,from,to,file,stop,progress)->{
   assertEquals(204000,from);assertEquals(206000,to);write(file,from,to);
  });
  assertEquals(204000,wav.from());assertEquals(206000,wav.to());
  var original=new PreviewAudioRoute.Piece(Uri.parse(id.uri()),4000,5000,204000,200,75);
  var actual=PreviewAudioCache.rebase(original,wav);
  assertEquals(0,actual.sourceStart());assertEquals(1000,actual.sourceAt(4500));
  assertEquals(200,actual.speed());assertEquals(75,actual.gain());
 }
 @Test public void cancellationAndDamagedCacheDoNotLeaveSilentPlaceholder()throws Exception{
  Context c=RuntimeEnvironment.getApplication();var id=new PreviewAudioCache.Identity(SOURCE+"-cancel",10000,333,2000,"");
  var target=new File(StudioPhotoProvider.previewAudioRoot(c),PreviewAudioCache.name(id,0,2000));
  try{
   PreviewAudioCache.prepare(c,id,0,2000,()->false,p->{},(u,a,b,f,s,pr)->{try(var out=new java.io.FileOutputStream(f)){out.write(1);}throw new CancellationException();});
   fail("cancellation expected");
  }catch(CancellationException expected){}
  assertFalse(target.exists());
  AtomicInteger calls=new AtomicInteger();PreviewAudioCache.Decoder decode=(u,a,b,f,s,pr)->{calls.incrementAndGet();write(f,a,b);};
  var first=PreviewAudioCache.prepare(c,id,0,2000,()->false,p->{},decode);
  assertEquals(1,calls.get());
  try(var f=new java.io.RandomAccessFile(target,"rw")){f.setLength(1);}
  var recovered=PreviewAudioCache.prepare(c,id,0,2000,()->false,p->{},decode);
  assertEquals(first.uri(),recovered.uri());assertEquals(2,calls.get());assertEquals(2_000_000L,AudioMetadata.read(c,recovered.uri()).lengthUs());
 }
 @Test public void materializedPlanReplacesAllOriginalMp4UrisWithoutTouchingMusic()throws Exception{
  Context c=RuntimeEnvironment.getApplication();
  Uri source=Uri.parse(SOURCE+"-materialize"),music=Uri.parse("content://fixture/existing-music");
  var clip=new Film.Clip(source,1000,4000,0,0,false,100,100,List.of(),0,2,null,MontageEdgeMotion.Settings.NONE,ClipMask.Settings.NONE);
  var schedule=CrossfadeTimeline.plan(List.of(3000L),List.of());
  var mix=TimelineMixPolicy.plan(true,true,100,100,50);
  var original=PreviewAudioRoute.plan(List.of(clip),List.of(true),schedule,mix,music,4000,0,List.of());
  AtomicInteger calls=new AtomicInteger();
  var result=PreviewAudioCache.materialize(c,original,List.of(clip),List.of(5000L),schedule,()->false,p->{},
   (u,a,b,f,stop,progress)->{calls.incrementAndGet();assertEquals(source,u);write(f,a,b);});
  assertEquals(1,calls.get());assertEquals(source,original.clips().get(0).uri());
  assertNotEquals(source,result.clips().get(0).uri());assertTrue(result.clips().get(0).uri().toString().contains("/preview-audio/"));
  assertEquals(original.music(),result.music());assertEquals(0,result.clips().get(0).sourceStart());
  assertEquals(1000,result.clips().get(0).sourceAt(1000));assertEquals(original.clips().get(0).gain(),result.clips().get(0).gain());
 }
}
