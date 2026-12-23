package com.andrikmetal.eyelocal;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34,qualifiers="w393dp-h850dp-xhdpi")
public final class StemLibrary150Test {
 static Context app(){return RuntimeEnvironment.getApplication();}
 @Before public void clear(){
  app().getSharedPreferences("studioStemMixer147",0).edit().clear().commit();
  app().getSharedPreferences("studioStemLibrary150",0).edit().clear().commit();
 }
 private static String key(File src)throws Exception{try(InputStream in=new FileInputStream(src)){return StemLibrary.fingerprint(in,()->false);}}
 private static File[] parts(StemSession s,int n,float value)throws IOException{
  File[] files=new File[4];for(int i=0;i<4;i++){files[i]=new File(s.home,"part-"+UUID.randomUUID()+".pcm");
    try(DataOutputStream d=new DataOutputStream(new FileOutputStream(files[i]))){for(int j=0;j<n*2;j++)d.writeFloat(value*(i+1));}}
  return files;
 }
 private static byte[][] peaks(){return new byte[4][StemMix.BINS];}
 @Test public void cacheUsesSourceBytesNotPathOrNameAndRestoresSettingsAfterNewSong()throws Exception{
  var s=new StemSession(app());File a=StemMixer147Test.source(app(),0,44100,1),b=StemMixer147Test.source(app(),1,44100,1);
  String ka=key(a),kb=key(b);assertNotEquals(ka,kb);
  File[] aa=parts(s,44100,.03f),bb=parts(s,44100,.05f);
  s.rememberSeparated(ka,"same-name.wav",aa,peaks());assertTrue(s.openSaved(ka));
  s.setGain(0,3.5f);s.setMute(2,true);
  s.loadLane(1,Uri.fromFile(b),()->false,t->{});File custom=s.load()[1].file();assertNotNull(custom);
  s.rememberSeparated(kb,"same-name.wav",bb,peaks());assertTrue(s.openSaved(kb));
  for(File f:aa){assertTrue(f.isFile());f.setLastModified(1);}
  custom.setLastModified(1);s.sweep();assertTrue(custom.isFile());
  for(File f:aa)assertTrue(f.isFile());
  // Identical bytes under a different provider/URI; no model, memory guard or inference is required.
  StemMixer147Test.register(new StemMixer147Test.FilesProvider(app().getCacheDir(),a),"andrik.cache.a");
  var restarted=new StemSession(app());List<String> states=new ArrayList<>();
  assertTrue(restarted.split(Uri.parse("content://andrik.cache.a/renamed"),()->false,states::add));
  assertTrue(states.stream().noneMatch(t->t.contains("модель")||t.contains("Разделяю")));
  assertEquals(2,restarted.savedSongs().size());assertEquals(aa[3],restarted.load()[0].file());
  assertEquals(3.5f,restarted.load()[0].db(),.001);assertTrue(restarted.load()[2].mute());assertEquals(custom,restarted.load()[1].file());
  assertTrue(restarted.openSaved(kb));assertEquals(bb[3],restarted.load()[0].file());
  // Missing file must never look like a complete cache hit.
  assertTrue(aa[0].delete());assertFalse(restarted.openSaved(ka));assertEquals(1,restarted.savedSongs().size());
 }
 @Test public void previousVersionCurrentSongIsMigratedOnlyAfterMatchingEverySample()throws Exception{
  StemSession s=new StemSession(app());File original=StemMixer147Test.source(app(),0,44100,1);
  byte[] before=Files.readAllBytes(original.toPath());Uri u=Uri.fromFile(original);String title=StemSession.title(app(),u);
  s.loadLane(0,u,()->false,t->{});File vocal=s.load()[0].file();assertNotNull(vocal);
  // 149-style session has no source_key: one actual decoded lane plus three zero lanes.
  var ed=s.prefs.edit();for(int i:new int[]{2,3,5}){
   File zero=new File(s.home,"part-"+UUID.randomUUID()+".pcm");try(RandomAccessFile r=new RandomAccessFile(zero,"rw")){r.setLength(vocal.length());}
   ed.putString("f"+i,zero.getName()).putString("n"+i,title).putString("p"+i,android.util.Base64.encodeToString(new byte[StemMix.BINS],android.util.Base64.NO_WRAP));
  }ed.commit();
  var initial=s.load();assertTrue(StemSession.matchesLegacy(vocal,initial,()->false));
  // A change deep in a different same-length decoded PCM fails the full-content test.
  File altered=new File(app().getCacheDir(),"altered-legacy.pcm");Files.copy(vocal.toPath(),altered.toPath());
  try(RandomAccessFile r=new RandomAccessFile(altered,"rw")){r.seek(altered.length()-8);r.writeFloat(0.9f);}
  assertFalse(StemSession.matchesLegacy(altered,initial,()->false));
  s.setGain(0,4);var oldEntries=s.savedSongs();assertEquals(1,oldEntries.size());
  assertTrue(StemLibrary.legacyKey(oldEntries.get(0).key()));assertTrue(s.openSaved(oldEntries.get(0).key()));
  List<String> states=new ArrayList<>();
  assertTrue(s.split(u,()->false,states::add));assertTrue(states.stream().noneMatch(t->t.contains("модель")||t.contains("Разделяю")));
  assertEquals(1,s.savedSongs().size());assertFalse(StemLibrary.legacyKey(s.savedSongs().get(0).key()));assertEquals(vocal,s.load()[0].file());assertEquals(4f,s.load()[0].db(),.001);
  assertArrayEquals(before,Files.readAllBytes(original.toPath()));
  assertTrue(new StemSession(app()).split(u,()->false,t->{})); // cached, no second decoding
 }
 @Test public void libraryButtonOpensWithoutSourceAndDeletionDoesNotDeleteCurrentFiles()throws Exception{
  StemSession s=new StemSession(app());File original=StemMixer147Test.source(app(),1,44100,1);
  String k=key(original);byte[] before=Files.readAllBytes(original.toPath());File[] f=parts(s,44100,.02f);
  s.rememberSeparated(k,"TEST cached song",f,peaks());
  try(var page=Robolectric.buildActivity(StemMixerActivity.class).setup()){
   var a=page.get();View root=a.getWindow().getDecorView();
   StemMixer147Test.find(root,"Готовые партии").performClick();
   AlertDialog d=ShadowAlertDialog.getLatestAlertDialog();assertNotNull(d.getListView());
   ListView list=d.getListView();assertTrue(list.getAdapter().getItem(0).toString().contains("TEST cached song"));
   list.performItemClick(list.getAdapter().getView(0,null,list),0,list.getAdapter().getItemId(0));
   StemMixer147Test.idleUntil(()->StemMixer147Test.find(root,"Открыто из памяти телефона · без ИИ.")!=null);
   assertNotNull(StemMixer147Test.find(root,"Соло: Вокал"));assertEquals(f[3],new StemSession(app()).load()[0].file());
  }
  var next=new StemSession(app());next.deleteSaved(k);assertEquals(0,next.savedSongs().size());for(File file:f)assertTrue(file.isFile());
  assertArrayEquals(before,Files.readAllBytes(original.toPath()));
 }
}
