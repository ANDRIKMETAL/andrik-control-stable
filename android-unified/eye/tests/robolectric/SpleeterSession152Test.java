package com.andrikmetal.eyelocal;

import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.CancellationException;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** No network, external dependencies or preloaded AI model: exercise persisted real private PCM refs. */
@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public final class SpleeterSession152Test {
 Context c; StemSession s; File song; Uri uri; byte[] original;
 static final int FR=44100;
 @Before public void init()throws Exception{
  c=RuntimeEnvironment.getApplication();
  c.getSharedPreferences("studioStemMixer147",0).edit().clear().commit();
  c.getSharedPreferences("studioStemLibrary150",0).edit().clear().commit();
  s=new StemSession(c);song=StemMixer147Test.source(c,0,44100,1);uri=Uri.fromFile(song);
  original=Files.readAllBytes(song.toPath());
 }
 String key(int n)throws Exception{
  try(var stream=new FileInputStream(song)){
   return n==0?StemLibrary.fingerprint(stream,()->false):StemLibrary.spleeterFingerprint(stream,n,()->false);
  }
 }
 File[] parts(int n)throws IOException{
  File[] files=new File[n];
  for(int i=0;i<n;i++){files[i]=new File(s.home,"part-"+UUID.randomUUID()+".pcm");
   try(RandomAccessFile r=new RandomAccessFile(files[i],"rw")){r.setLength(FR*8L);r.seek(24);r.writeFloat((i+1)*.07f);}
  }
  return files;
 }
 File[] cache(int n)throws Exception{
  File[] files=parts(n==0?4:n);s.rememberSeparated(key(n),"one-song.wav",files,new byte[files.length][StemMix.BINS]);return files;
 }
 boolean hit(int n)throws Exception{
  List<String> statuses=new ArrayList<>();boolean ok=n==0?s.split(uri,()->false,statuses::add):s.splitSpleeter(uri,n,()->false,statuses::add);
  assertTrue(statuses.stream().noneMatch(t->t.contains("Проверяю модел")||t.contains("Разделяю на телефоне")||t.contains("Загружаю")));
  return ok;
 }
 @Test public void sameSongHasIndependentPresetsMappingsEditsAndReferencesAcrossRecreation()throws Exception{
  var sc=cache(0);var two=cache(2);var five=cache(5);
  assertEquals(3,new HashSet<>(List.of(key(0),key(2),key(5))).size());assertEquals(3,s.savedSongs().size());
  assertTrue(hit(0));assertEquals(0,s.activeSpleeterStems());s.setGain(0,4);s.addRegion(0,0,1100,StemEdits.Kind.FADE_IN);
  assertTrue(hit(2));assertEquals(2,s.activeSpleeterStems());assertEquals(two[0],s.load()[0].file());assertEquals(two[1],s.load()[5].file());
  for(int i:new int[]{1,2,3,4})assertNull(s.load()[i].file());assertTrue(s.edits().empty());
  s.setGain(0,-4);s.setMute(5,true);s.addRegion(5,1000,2200,StemEdits.Kind.MUTE);
  var copy=s.copyClip(0,100,2100,()->false,t->{});assertEquals(two[0],copy.file());
  assertTrue(hit(5));assertEquals(5,s.activeSpleeterStems());assertTrue(s.edits().empty());
  int[] lanes={2,3,5,0,4};for(int i=0;i<5;i++)assertEquals(five[i],s.load()[lanes[i]].file());
  assertNull(s.load()[1].file());s.pasteClip(1,0,copy);s.setGain(4,3);
  assertTrue(hit(0));assertEquals(sc[3],s.load()[0].file());assertEquals(4f,s.load()[0].db(),0);
  assertEquals(StemEdits.Kind.FADE_IN,s.edits().regions().get(0).kind());
  s=new StemSession(c);assertTrue(hit(2));assertTrue(s.load()[5].mute());assertEquals(-4f,s.load()[0].db(),0);
  assertEquals(StemEdits.Kind.MUTE,s.edits().regions().get(0).kind());assertTrue(s.edits().clips().isEmpty());
  assertTrue(hit(5));assertEquals(3f,s.load()[4].db(),0);assertEquals(copy.file(),s.edits().clips().get(0).clip().file());
  s.deleteSaved(key(2));assertTrue(two[0].setLastModified(1));s.sweep();
  assertTrue(two[0].isFile());assertFalse(two[1].exists()); // five-mode edit still needs two-mode vocal.
  assertTrue(hit(0));assertEquals(2,s.savedSongs().size());for(File f:sc)assertTrue(f.isFile());
  assertArrayEquals(original,Files.readAllBytes(song.toPath()));
 }
 @Test public void incompleteWrongLengthDuplicateAndWrongPresetCannotBecomeHits()throws Exception{
  var sc=cache(0);var five=cache(5);var two=cache(2);assertTrue(hit(2));s.setGain(5,1.7f);
  assertThrows(IOException.class,()->s.rememberSeparated(key(2),"bad",five,new byte[5][StemMix.BINS]));
  assertThrows(IOException.class,()->s.rememberSeparated(key(2),"bad",new File[]{two[0],two[0]},new byte[2][StemMix.BINS]));
  var changed=parts(2);try(var file=new RandomAccessFile(changed[1],"rw")){file.setLength(FR*8L-8);}
  assertThrows(IOException.class,()->s.rememberSeparated(key(2),"bad",changed,new byte[2][StemMix.BINS]));
  assertTrue(five[4].delete());assertNull(s.library.get(key(5)));assertFalse(s.openSaved(key(5)));
  assertEquals(2,s.activeSpleeterStems());assertEquals(1.7f,s.load()[5].db(),0);assertEquals(2,s.savedSongs().size());
  assertEquals("Spleeter · 2 партии",StemLibrary.modeLabel(key(2)));assertEquals("Spleeter · 5 партий",StemLibrary.modeLabel(key(5)));
  assertEquals("SCNet · 4 партии",StemLibrary.modeLabel(key(0)));
  assertFalse(StemLibrary.validKey(key(2)+"x"));assertFalse(StemLibrary.validKey(key(5).substring(0,key(5).length()-2)));
  assertThrows(IllegalArgumentException.class,()->s.splitSpleeter(uri,4,()->false,t->{}));
  assertThrows(CancellationException.class,()->s.splitSpleeter(uri,5,()->true,t->{}));
  assertTrue(hit(2));assertEquals(two[1],s.load()[5].file());for(File f:sc)assertTrue(f.isFile());
  assertArrayEquals(original,Files.readAllBytes(song.toPath()));
 }
 @Test public void legacyMixIsArchivedBeforeOpeningAlreadyCachedPresetWithoutClobberingGain()throws Exception{
  var cached=cache(2);var old=parts(4);var ed=s.prefs.edit();int[] slots=StemSession.AUTO;
  for(int i=0;i<slots.length;i++)ed.putString("f"+slots[i],old[i].getName()).putString("n"+slots[i],"pre150")
   .putString("p"+slots[i],android.util.Base64.encodeToString(new byte[StemMix.BINS],android.util.Base64.NO_WRAP));
  ed.putFloat("g0",4.5f).commit();
  assertTrue(hit(2));assertEquals(cached[0],s.load()[0].file());
  var previous=s.savedSongs().stream().filter(e->StemLibrary.legacyKey(e.key())).findFirst().orElseThrow();
  assertEquals(2,s.savedSongs().size());assertEquals(4.5f,previous.mix()[0].db(),0);assertEquals(old[3],previous.base()[0].file());
  assertTrue(s.openSaved(previous.key()));assertEquals(0,s.activeSpleeterStems());assertEquals(old[3],s.load()[0].file());
 }
}
