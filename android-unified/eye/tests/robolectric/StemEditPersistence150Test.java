package com.andrikmetal.eyelocal;
import android.content.*;import android.net.Uri;
import java.io.*;import java.nio.file.*;import java.util.*;
import org.junit.*;import org.junit.runner.RunWith;
import org.robolectric.*;import org.robolectric.annotation.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public final class StemEditPersistence150Test{
 Context c;StemSession s;File[] aa,bb;String ka,kb;
 static final int FR=44100;
 static String key(int k)throws Exception{return StemLibrary.fingerprint(new ByteArrayInputStream(new byte[]{1,2,(byte)k}),()->false);}
 static File[] sources(StemSession s,int k)throws Exception{File[] f=new File[4];for(int i=0;i<4;i++){f[i]=new File(s.home,"part-"+UUID.randomUUID()+".pcm");
  try(var d=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(f[i])))){for(int t=0;t<FR;t++){
   d.writeFloat((float)(.020*(i+1)+.01*Math.sin(k+t*.014)));d.writeFloat((float)(.015*(i+1)+.01*Math.cos(k+t*.022)));}}}return f;}
 @Before public void init()throws Exception{c=RuntimeEnvironment.getApplication();c.getSharedPreferences("studioStemMixer147",0).edit().clear().commit();
  c.getSharedPreferences("studioStemLibrary150",0).edit().clear().commit();s=new StemSession(c);aa=sources(s,0);bb=sources(s,1);ka=key(1);kb=key(2);
  s.rememberSeparated(ka,"A",aa,new byte[4][256]);s.rememberSeparated(kb,"B",bb,new byte[4][256]);assertTrue(s.openSaved(ka));}
 static float[] mix(StemSession s)throws Exception{var lanes=s.load();int len=(int)s.editedDuration(lanes);
  float[] result=new float[len*2],chunk=new float[2048];var lev=new StemMix.Levels(new float[6],new boolean[6],-1);
  try(var r=new StemMix.Reader(StemSession.paths(lanes),0,s.edits())){int pos=0,n;while((n=r.read(chunk,lev,true))>0){System.arraycopy(chunk,0,result,pos,n*2);pos+=n*2;}}return result;}
 @Test public void copyIsFrozenAndMixPersistsWhenOpeningAnotherSongAndRestarting()throws Exception{
  byte[] sourceBytes=Files.readAllBytes(aa[3].toPath());
  var raw=s.copyClip(2,2000,11000,()->false,x->{});assertEquals(aa[0],raw.file());assertEquals(2000,raw.start());
  s.addRegion(0,2000,8500,StemEdits.Kind.MUTE);
  s.addRegion(2,1700,7150,StemEdits.Kind.FADE_OUT);
  var composite=s.copyClip(2,2000,11000,()->false,x->{});assertNotEquals(raw.file(),composite.file());assertEquals(0,composite.start());
  s.pasteClip(1,40000,composite);assertEquals(49000,s.editedDuration(s.load()));assertEquals(1,s.library.get(ka).edits().clips().size());
  assertTrue(s.canUndoEdit());float[] before=mix(s);assertTrue(s.undoEdit());assertEquals(FR,s.editedDuration(s.load()));
  composite.file().setLastModified(1);s.sweep();assertTrue(composite.file().isFile());
  assertTrue(s.canRedoEdit());assertTrue(s.redoEdit());assertArrayEquals(before,mix(s),0);
  assertTrue(s.openSaved(kb));assertTrue(s.edits().empty());assertFalse(s.canUndoEdit());s.sweep();assertTrue(composite.file().exists());
  var fresh=new StemSession(c);assertTrue(fresh.openSaved(ka));assertEquals(2,fresh.edits().regions().size());assertEquals(1,fresh.edits().clips().size());
  assertArrayEquals(before,mix(fresh),0);assertArrayEquals(sourceBytes,Files.readAllBytes(aa[3].toPath()));
 }
 @Test public void safInsertAtPlayheadAndPublishedWavContainsExactEdits()throws Exception{
  File additional=StemMixer147Test.source(c,0,44100,1);byte[] untouched=Files.readAllBytes(additional.toPath());
  s.addRegion(0,1471,17381,StemEdits.Kind.MUTE);s.importAt(1,12345,Uri.fromFile(additional),()->false,t->{});
  assertNull(s.load()[1].file());assertEquals(12345+FR,s.editedDuration(s.load()));
  var media=new StemMixer147Test.FilesProvider(c.getCacheDir(),null);StemMixer147Test.register(media,"media");
  float[] expected=mix(s);var levels=new StemMix.Levels(new float[6],new boolean[6],2); // Solo is audition-only.
  s.export(s.load(),levels,-1,()->false,t->{});assertTrue(media.published);int[] ix={0};
  try(var in=new FileInputStream(media.saved)){var info=MasterWav.read(in,(rate,ch,l,r)->{assertEquals(expected[ix[0]++],l,3e-7);assertEquals(expected[ix[0]++],r,3e-7);},()->false);
   assertEquals(24,info.bits());assertEquals(FR+12345,info.frames());}assertEquals(expected.length,ix[0]);
  s.export(s.load(),levels,1,()->false,t->{}); // clip-only lane, preserving time offset
  int[] count={0};try(var in=new FileInputStream(media.saved)){var info=MasterWav.read(in,(rate,ch,l,r)->{if(count[0]++<12345){assertEquals(0,l,0);assertEquals(0,r,0);}},()->false);
   assertEquals(FR+12345,info.frames());}
  assertArrayEquals(untouched,Files.readAllBytes(additional.toPath()));
  assertThrows(java.util.concurrent.CancellationException.class,()->s.copyClip(1,0,22050,()->true,t->{}));assertArrayEquals(expected,mix(s),0);
 }
}
