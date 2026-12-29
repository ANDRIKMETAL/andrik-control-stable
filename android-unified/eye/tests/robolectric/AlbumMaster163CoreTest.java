package com.andrikmetal.eyelocal;

import android.content.*;import android.content.pm.ProviderInfo;import android.database.*;import android.net.Uri;
import android.os.ParcelFileDescriptor;import android.provider.MediaStore;
import org.junit.Test;import org.junit.runner.RunWith;import org.robolectric.*;
import org.robolectric.annotation.Config;import org.robolectric.shadows.ShadowContentResolver;
import java.io.*;import java.nio.file.Files;import java.util.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk={30,31,32,35})
public class AlbumMaster163CoreTest {
 static final int RATE=32000,N=4*RATE;
 static File wav(File dst,double amplitude,double warmth)throws Exception{
  var random=new Random(731);double smooth=0;
  try(var o=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(dst)))){
   o.writeBytes("RIFF");o.writeInt(Integer.reverseBytes(36+N*2));o.writeBytes("WAVEfmt ");o.writeInt(Integer.reverseBytes(16));
   o.writeShort(Short.reverseBytes((short)1));o.writeShort(Short.reverseBytes((short)1));
   o.writeInt(Integer.reverseBytes(RATE));o.writeInt(Integer.reverseBytes(RATE*2));o.writeShort(Short.reverseBytes((short)2));
   o.writeShort(Short.reverseBytes((short)16));o.writeBytes("data");o.writeInt(Integer.reverseBytes(N*2));
   for(int f=0;f<N;f++){
    double w=random.nextDouble()*2-1;smooth=.94*smooth+.06*w;
    double x=amplitude*(warmth*smooth+(1-warmth)*w)*(.8+.2*f/N);
    o.writeShort(Short.reverseBytes((short)Math.round(30000*x)));
   }
  }return dst;
 }
 static class Media extends ContentProvider{
  final File dir;final Map<Uri,File> files=new HashMap<>();final List<String> dirs=new ArrayList<>();
  int count,reads,published,deleted;boolean corrupt;
  Media(Context c,File dir){this.dir=dir;ProviderInfo i=new ProviderInfo();i.authority="media";i.exported=false;
   attachInfo(c,i);ShadowContentResolver.registerProviderInternal("media",this);}
  public boolean onCreate(){return true;}
  public Cursor query(Uri u,String[] p,String w,String[] a,String o){return new MatrixCursor(new String[]{"_display_name"});}
  public Uri insert(Uri u,ContentValues v){
   assertEquals(Integer.valueOf(1),v.getAsInteger("is_pending"));dirs.add(v.getAsString("relative_path"));
   Uri result=ContentUris.withAppendedId(u,++count);files.put(result,new File(dir,"out-"+count+".wav"));return result;
  }
  public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
   boolean write=mode.contains("w");File f=files.get(u);
   if(!write){
    reads++;
    if(corrupt)try(var h=new RandomAccessFile(f,"rw")){h.seek(0);h.writeInt(7);}catch(IOException e){throw new FileNotFoundException();}
   }
   return ParcelFileDescriptor.open(f,write?ParcelFileDescriptor.MODE_READ_WRITE|ParcelFileDescriptor.MODE_CREATE|ParcelFileDescriptor.MODE_TRUNCATE:ParcelFileDescriptor.MODE_READ_ONLY);
  }
  public int update(Uri u,ContentValues v,String w,String[] a){
   assertEquals(Integer.valueOf(0),v.getAsInteger("is_pending"));published++;return 1;
  }
  public int delete(Uri u,String w,String[] a){deleted++;files.get(u).delete();return 1;}
  public String getType(Uri u){return "audio/wav";}
 }
 static MasterBackend.Scan scan(MasterBackend b,File f)throws Exception{
  return b.analyze(new MasterBackend.Source(Uri.fromFile(f),f.getName()),()->false,(s,p)->{});
 }
 @Test public void signedAlbumUsesAllTracksThenVerifiesActualPendingFiles()throws Exception{
  Context app=RuntimeEnvironment.getApplication();File d=new File("build/reports/album163");assertTrue(d.isDirectory()||d.mkdirs());
  var media=new Media(app,d);var backend=new MasterBackend(app);File a=wav(new File(d,"in-quiet.wav"),.24,.86),b=wav(new File(d,"in-hot.wav"),.65,.23);
  var hashA=Files.readAllBytes(a.toPath());var hashB=Files.readAllBytes(b.toPath());
  var scans=List.of(scan(backend,a),scan(backend,b));
  var tracks=AlbumMaster.plan(scans,-14,-1.5,true,MasterBackend.Format.WAV24);
  assertEquals(2,tracks.size());assertTrue(tracks.get(0).options().target()<tracks.get(1).options().target());
  assertTrue(tracks.get(0).options().target()>=-16.5);assertTrue(tracks.get(1).options().target()<=-11.5);
  double energy=0;for(var t:tracks)energy+=Math.pow(10,t.options().target()/10);
  assertEquals(-14,10*Math.log10(energy/2),1e-8);
  assertNotEquals(tracks.get(0).options().dsp(),tracks.get(1).options().dsp());
  assertEquals(-14,AlbumMaster.plan(scans,-14,-1.5,false,MasterBackend.Format.MP3).get(0).options().target(),0);
  assertEquals(-15,AlbumMaster.plan(scans,-15,-1.5,false,MasterBackend.Format.MP3).get(1).options().target(),0);
  var reversed=AlbumMaster.plan(List.of(scans.get(1),scans.get(0)),-14,-1.5,true,MasterBackend.Format.WAV24);
  assertEquals(tracks.get(0).options(),reversed.get(1).options());
  String id=AlbumMaster.runId();int i=0;
  for(var t:tracks){
   var r=backend.renderAlbumMaster(t,id,()->false,(s,p)->{});
   try{
    assertNotNull(r.saved());assertTrue(r.after().truePeakDbtp()<=-1.5);assertEquals(0,r.after().clippedSamples());
    assertEquals(t.options().target(),r.after().lufsI(),.42);
    assertEquals("Music/ANDRIK Studio/MASTERING/ALBUM/"+id+"/",media.dirs.get(i));assertEquals(++i,media.published);
    assertEquals(r.after().lufsI(),scan(backend,media.files.get(r.saved())).stats().lufsI(),.001);
    System.out.printf(Locale.ROOT,"Album163 #%d: %.3f => %.3f LUFS (target %.3f), final %.3f dBTP%n",i,t.scan().stats().lufsI(),r.after().lufsI(),t.options().target(),r.after().truePeakDbtp());
   }finally{r.file().delete();}
  }
  assertTrue(media.reads>=4);assertArrayEquals(hashA,Files.readAllBytes(a.toPath()));assertArrayEquals(hashB,Files.readAllBytes(b.toPath()));
 }
 @Test public void changedInputAndCorruptOutputNeverReportedAsReady()throws Exception{
  var app=RuntimeEnvironment.getApplication();File d=app.getCacheDir();var media=new Media(app,d);var b=new MasterBackend(app);
  File f=wav(new File(d,"bar.wav"),.6,.6);
  var t=AlbumMaster.plan(List.of(scan(b,f)),-14,-1.5,true,MasterBackend.Format.WAV16).get(0);String id=AlbumMaster.runId();
  wav(f,.21,.6);
  assertThrows(IOException.class,()->b.renderAlbumMaster(t,id,()->false,(s,p)->{}));assertEquals(0,media.count);
  wav(f,.6,.6);media.corrupt=true;
  assertThrows(Exception.class,()->b.renderAlbumMaster(t,id,()->false,(s,p)->{}));
  assertEquals(1,media.count);assertEquals(0,media.published);assertEquals(1,media.deleted);
  assertThrows(java.util.concurrent.CancellationException.class,()->b.renderAlbumMaster(t,id,()->true,(s,p)->{}));
  assertEquals(1,media.count);
 }
}
