package com.andrikmetal.eyelocal;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.*;
import org.robolectric.shadows.util.DataSource;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class SourceRelink145Test {
 static final Uri OLD=Uri.parse("content://relink.old/document/a"),NEXT=Uri.parse("content://relink.new/document/b"),OTHER=Uri.parse("content://relink.other/document/c");
 static final int READ=Intent.FLAG_GRANT_READ_URI_PERMISSION, KEEP=Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION;
 static TextView find(View v,String label){
  if(v instanceof TextView t&&label.equals(t.getText().toString()))return t;
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){var n=find(g.getChildAt(i),label);if(n!=null)return n;}
  return null;
 }
 static void load(Home h){
  h.showPanel("montage");
  Bundle s=h.montage.save();s.putInt("count",3);s.putInt("selected",2);
  for(int i=0;i<3;i++){
   Bundle c=new Bundle();s.putBundle("clip."+i,c);c.putString("uri",(i==1?OTHER:OLD).toString());c.putLong("duration",8000);
   c.putInt("width",1920);c.putInt("height",1080);c.putBoolean("audio",true);c.putString("from",i==2?"4":"0");c.putString("to",i==2?"7.35":"4");
   c.putInt("gain",i==2?56:64);c.putBoolean("mute",i==2);c.putString("sceneName","Сцена "+i);c.putBoolean("sceneLocked",i==0);
   c.putInt("turn",i%2);c.putInt("color",1);c.putInt("videoFx",1);c.putString("reframe",ReframePolicy.encode(List.of(new ReframePolicy.Key(4500,160,1,-1))));
  }
  s.putString("music",OLD.toString());s.putString("musicSourceMs","8000");s.putString("musicCuts",AudioCutTrack.encode(List.of(new AudioCutTrack.Span(200,1900),new AudioCutTrack.Span(2200,4000))));
  s.putString("audioMarks",AccentPolicy.encode(List.of(500L,2000L)));
  s.putString("partMarkers131",PartMarkerBank.encode(Map.of(OLD.toString(),List.of(new PartMarkerBank.Mark(2,450,86)))));
  s.putString("extraAudio",ExtraAudioTracks.encode(List.of(ExtraAudioTracks.Track.fromFile(OLD,8000).withFades(100,300))));
  Bundle hits=new Bundle();hits.putString(OLD.toString(),AccentPolicy.encode(List.of(90L,600L)));s.putBundle("timelineHits138",hits);
  h.montage.restore(s);
  var tab=find(h.montage.dock(),"Клип");assertNotNull(tab);tab.performClick();
 }
 static int pick(Home h){
  var b=find(h.montage,"Найти исходник");assertNotNull(b);assertTrue("visible clip panel",b.isShown());assertTrue(b.performClick());
  var take=shadowOf(h).getNextStartedActivityForResult();assertNotNull(take);assertEquals(MontageRelink.PICK,take.requestCode);
  assertEquals(Intent.ACTION_OPEN_DOCUMENT,take.intent.getAction());assertEquals("video/*",take.intent.getType());assertTrue(take.intent.hasCategory(Intent.CATEGORY_OPENABLE));
  assertEquals(READ|KEEP,take.intent.getFlags()&(READ|KEEP|Intent.FLAG_GRANT_WRITE_URI_PERMISSION));return take.requestCode;
 }
 static void candidate(Home h,Uri uri,int ms){
  var src=DataSource.toDataSource(h,uri);
  ShadowMediaMetadataRetriever.addMetadata(src,MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH,"1920");
  ShadowMediaMetadataRetriever.addMetadata(src,MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT,"1080");
  ShadowMediaMetadataRetriever.addMetadata(src,MediaMetadataRetriever.METADATA_KEY_DURATION,Integer.toString(ms));
  ShadowMediaMetadataRetriever.addMetadata(src,MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO,"yes");
 }
 static void waitFor(java.util.function.BooleanSupplier ready)throws Exception{
  long until=System.nanoTime()+6_000_000_000L;
  do{shadowOf(Looper.getMainLooper()).idle();if(ready.getAsBoolean())return;Thread.sleep(10);}while(System.nanoTime()<until);
  fail("asynchronous result not reached");
 }
 static String snapshot(Home h)throws Exception{return MontageDraft.encode(h.montage.save());}
 static void respond(Home h,int ms)throws Exception{
  int request=pick(h);candidate(h,NEXT,ms);h.onActivityResult(request,Activity.RESULT_OK,new Intent().setData(NEXT).addFlags(READ|KEEP));
  waitFor(()->!h.montage.loading());
 }
 @Test public void actualPickerRebindsOnlySplitSourceAndLinkedAudioThenUndoRedoAndReopen()throws Exception{
  String after;
  try(var c=Robolectric.buildActivity(Home.class).setup()){
   var h=c.get();load(h);String before=snapshot(h);
   respond(h,8000);var dlg=ShadowAlertDialog.getLatestAlertDialog();assertNotNull(dlg);assertTrue(dlg.isShowing());assertEquals(before,snapshot(h));
   dlg.getButton(DialogInterface.BUTTON_POSITIVE).performClick();shadowOf(Looper.getMainLooper()).idle();
   Bundle state=h.montage.save();after=snapshot(h);assertNotEquals(before,after);
   assertEquals(NEXT.toString(),state.getBundle("clip.0").getString("uri"));assertEquals(NEXT.toString(),state.getBundle("clip.2").getString("uri"));assertEquals(OTHER.toString(),state.getBundle("clip.1").getString("uri"));
   assertEquals("4",state.getBundle("clip.2").getString("from"));assertEquals("7.35",state.getBundle("clip.2").getString("to"));assertEquals(56,state.getBundle("clip.2").getInt("gain"));
   assertTrue(state.getBundle("clip.0").getBoolean("sceneLocked"));assertEquals("Сцена 2",state.getBundle("clip.2").getString("sceneName"));
   assertEquals(ReframePolicy.encode(List.of(new ReframePolicy.Key(4500,160,1,-1))),state.getBundle("clip.2").getString("reframe"));assertEquals(1,state.getBundle("clip.2").getInt("videoFx"));
   assertEquals(NEXT.toString(),state.getString("music"));assertEquals(NEXT,ExtraAudioTracks.decode(state.getString("extraAudio")).get(0).source());
   assertTrue(PartMarkerBank.decode(state.getString("partMarkers131")).containsKey(NEXT.toString()));assertTrue(state.getBundle("timelineHits138").containsKey(NEXT.toString()));
   assertTrue(h.getContentResolver().getPersistedUriPermissions().stream().anyMatch(g->NEXT.equals(g.getUri())&&g.isReadPermission()&&!g.isWritePermission()));
   assertTrue(h.montage.top().undo.performClick());assertEquals(before,snapshot(h));assertTrue(h.montage.top().redo.performClick());assertEquals(after,snapshot(h));
   h.montage.flushPending();
  }
  try(var c=Robolectric.buildActivity(Home.class).setup()){assertEquals(after,snapshot(c.get()));}
 }
 @Test public void incompatibleFileBothCancellationsAndMissingPermissionLeaveOriginalDraftAndNoNewGrant()throws Exception{
  try(var c=Robolectric.buildActivity(Home.class).setup()){
   var h=c.get();load(h);String before=snapshot(h);
   h.onActivityResult(pick(h),Activity.RESULT_CANCELED,null);assertEquals(before,snapshot(h));
   h.onActivityResult(pick(h),Activity.RESULT_OK,new Intent().setData(NEXT));assertEquals(before,snapshot(h));assertFalse(h.montage.loading());
   respond(h,8001);assertEquals(before,snapshot(h));
   respond(h,8000);var d=ShadowAlertDialog.getLatestAlertDialog();assertTrue(d.isShowing());d.getButton(DialogInterface.BUTTON_NEGATIVE).performClick();shadowOf(Looper.getMainLooper()).idle();
   assertEquals(before,snapshot(h));assertFalse(h.getContentResolver().getPersistedUriPermissions().stream().anyMatch(g->NEXT.equals(g.getUri())));
  }
 }
 public static class MovedProvider extends ContentProvider {
  public boolean onCreate(){return true;}
  public Cursor query(Uri u,String[] p,String w,String[] a,String o){return null;}
  public String getType(Uri u){return "video/mp4";}
  public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
  public int delete(Uri u,String w,String[] a){throw new UnsupportedOperationException();}
  public int update(Uri u,ContentValues v,String w,String[] a){throw new UnsupportedOperationException();}
  public android.os.ParcelFileDescriptor openFile(Uri u,String mode)throws java.io.FileNotFoundException{throw new java.io.FileNotFoundException("moved");}
 }
 @Test public void retainedGrantToDeletedFileStillOffersRecoveryWithoutDeletingFragments()throws Exception{
  try(var c=Robolectric.buildActivity(Home.class).setup()){
   var h=c.get();var provider=new MovedProvider();provider.attachInfo(h,null);ShadowContentResolver.registerProviderInternal(OLD.getAuthority(),provider);
   h.getContentResolver().takePersistableUriPermission(OLD,READ);load(h);String before=snapshot(h);h.montage.recheckMedia();
   waitFor(()->find(h.montage,"Исходный файл недоступен. Выбери тот же ролик заново.")!=null);
   h.onActivityResult(pick(h),Activity.RESULT_CANCELED,null);assertEquals(before,snapshot(h));
  }
 }
}
