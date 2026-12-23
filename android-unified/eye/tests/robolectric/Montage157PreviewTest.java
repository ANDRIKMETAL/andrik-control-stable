package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.graphics.*;
import android.media.*;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.*;
import java.nio.file.Files;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import org.robolectric.shadows.util.DataSource;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={34,35},qualifiers="w360dp-h800dp-port-xhdpi")
public final class Montage157PreviewTest {
 private static final String DIR=System.getenv("ANDRIK_PREVIEW_157_DIR");
 private static Object field(Object o,String name)throws Exception{
  var f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);
 }
 private static Object call(Object o,String method,Class<?>[] types,Object... args)throws Exception{
  var m=o.getClass().getDeclaredMethod(method,types);m.setAccessible(true);return m.invoke(o,args);
 }
 private static <T> T first(View v,Class<T> cls){
  if(cls.isInstance(v))return cls.cast(v);
  if(v instanceof ViewGroup g)for(int n=0;n<g.getChildCount();n++){
   T found=first(g.getChildAt(n),cls);if(found!=null)return found;
  }
  return null;
 }
 private static Uri video(Home h,String color,int frequency,boolean retrieverFlag)throws Exception{
  File dir=StudioPhotoProvider.importRoot(h);assertTrue(dir.isDirectory()||dir.mkdirs());
  File file=new File(dir,("red".equals(color)?"a":"b").repeat(32)+".mp4");
  Files.write(file.toPath(),DIR==null?new byte[]{1,2}:Files.readAllBytes(new File(DIR,color+".mp4").toPath()));
  var uri=StudioPhotoProvider.importUri(h,file.getName());
  DataSource key=DataSource.toDataSource(h,uri);
  ShadowMediaMetadataRetriever.addMetadata(key,MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH,"320");
  ShadowMediaMetadataRetriever.addMetadata(key,MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT,"180");
  ShadowMediaMetadataRetriever.addMetadata(key,MediaMetadataRetriever.METADATA_KEY_DURATION,"2400");
  if(retrieverFlag)ShadowMediaMetadataRetriever.addMetadata(key,MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO,"yes");
  if(frequency>0){
   // Optional real AAC fixtures are decoded to mono PCM by FFmpeg. The Android extractor
   // shadow supplies those samples to the actual WAV writer and preview cache.
   var pcm=ByteBuffer.allocate(38400*2).order(ByteOrder.LITTLE_ENDIAN);
   for(int i=0;i<38400;i++)pcm.putShort((short)(8000*Math.sin(2*Math.PI*frequency*i/16000)));
   byte[] samples=DIR==null?pcm.array():Files.readAllBytes(new File(DIR,color+".pcm").toPath());
   assertEquals(pcm.capacity(),samples.length);
   var format=MediaFormat.createAudioFormat("audio/raw",16000,1);
   format.setLong(MediaFormat.KEY_DURATION,2400000L);
   ShadowMediaExtractor.addTrack(DataSource.toDataSource(h,uri,null),format,samples);
  }
  return uri;
 }
 private static Bundle clip(Uri uri,boolean muted){
  var c=new Bundle();c.putString("uri",uri.toString());c.putLong("duration",2400);
  c.putInt("width",320);c.putInt("height",180);c.putBoolean("audio",true);c.putBoolean("mute",muted);
  return c;
 }
 private static Bundle draft(Uri uri,boolean muted){
  Bundle d=new Bundle();d.putInt("count",1);d.putInt("selected",0);d.putBundle("clip.0",clip(uri,muted));return d;
 }
 private static void importVideo(Home h,Uri uri)throws Exception{
  var m=h.montage;m.addFiles(List.of(uri),false,h.generation);
  long deadline=System.nanoTime()+5_000_000_000L;
  while(m.loading()&&System.nanoTime()<deadline){shadowOf(Looper.getMainLooper()).idle();Thread.yield();}
  assertFalse(m.loading());
 }
 private static ProjectPreview preview(MontageProject m)throws Exception{
  return (ProjectPreview)call(m,"makeProjectPreview",new Class[]{boolean.class},m.top().videoSound.isSelected());
 }
 private static void checkTone(Home h,PreviewAudioRoute.Piece p,int hz)throws Exception{
  var file=StudioPhotoProvider.detachedAudio(h,p.uri());assertNotNull("Expected a decoded PCM track",file);
  byte[] bytes=Files.readAllBytes(file.toPath());
  var wav=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);assertEquals(16000,wav.getInt(24));
  int zeroes=0;boolean positive=false;
  for(int n=1600;n<17600;n++){
   boolean next=wav.getShort(44+n*2)>0;if(next&&!positive)zeroes++;positive=next;
  }
  assertEquals(hz,zeroes,2);
  if(DIR!=null)Files.write(new File(DIR,"preview-"+hz+".wav").toPath(),bytes);
 }
 @Test public void actualImportUsesNewClipAtCutWithIndependentTonesAndNoAddedMusic()throws Exception{
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   var h=page.get();h.showPanel("montage");var m=h.montage;
   Uri a=video(h,"red",440,true),b=video(h,"blue",880,false);
   importVideo(h,a);call(m,"seekTimeline",new Class[]{long.class},1710L);
   importVideo(h,b);var state=m.save();
   assertEquals(2,state.getInt("count"));assertTrue(state.getBundle("clip.1").getBoolean("audio"));
   assertEquals(1,state.getInt("selected"));assertEquals(2400L,field(m,"audioCursor"));
   assertEquals(0L,field(m,"playhead"));assertTrue(m.top().videoSound.isSelected());
   assertNull(state.getString("music"));assertNull(state.getString("extraAudio"));
   var p=preview(m);try{
    Object info=call(p,"inspect",new Class[]{});
    var route=(PreviewAudioRoute.Plan)field(info,"nativePlan");
    assertEquals(a,PreviewAudioRoute.at(route.videoSources(),2399).uri());
    assertEquals(b,PreviewAudioRoute.at(route.videoSources(),2400).uri());
    assertTrue(route.music().isEmpty());assertEquals(2,route.clips().size());
    var left=PreviewAudioRoute.at(route.clips(),2399);var right=PreviewAudioRoute.at(route.clips(),2400);
    assertNotEquals(left.uri(),right.uri());assertEquals(0,right.sourceAt(2400));
    checkTone(h,left,440);checkTone(h,right,880);
   }finally{p.dismiss();}
   // A tap inside the first clip must keep exactly this offset.
   call(m,"seekTimeline",new Class[]{long.class},930L);
   call(m,"select",new Class[]{int.class,boolean.class},0,true);
   assertEquals(930L,field(m,"audioCursor"));assertEquals(930L,field(m,"playhead"));
   assertTrue(m.top().projectStatus.getText().toString().contains("Клип 1"));
   call(m,"select",new Class[]{int.class},1);
   assertEquals(2400L,field(m,"audioCursor"));
  }
 }
 @Test public void oldMutedClipCanBeHeardWithoutEditingMixOrExport()throws Exception{
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   var h=page.get();h.showPanel("montage");var m=h.montage;
   Uri a=video(h,"red",440,true),b=video(h,"blue",880,true);
   var d=draft(a,true);d.putString("music",b.toString());d.putString("musicSourceMs","2400");
   d.putBoolean("mixOriginal",false);d.putInt("originalGain",0);d.getBundle("clip.0").putInt("gain",0);
   d.putString("extraAudio",ExtraAudioTracks.encode(List.of(ExtraAudioTracks.Track.fromFile(b,2400))));
   m.restore(d);String before=MontageDraft.encode(m.save());
   assertTrue(m.top().projectMix.isSelected());assertTrue(m.top().videoSound.performClick());
   var original=preview(m);try{
    var c=(Film.Clip)((List<?>)field(original,"clips")).get(0);
    assertEquals(a,c.uri());assertFalse(c.mute());assertEquals(100,c.gain());
    assertEquals(100,field(original,"originalGain"));assertNull(field(original,"music"));
    assertEquals(List.of(),field(original,"extraTracks"));
   }finally{original.dismiss();}
   assertTrue(m.top().projectMix.performClick());var mix=preview(m);
   try{
    var c=(Film.Clip)((List<?>)field(mix,"clips")).get(0);
    assertTrue(c.mute());assertEquals(0,c.gain());assertEquals(0,field(mix,"originalGain"));
    assertEquals(b,field(mix,"music"));assertEquals(1,((List<?>)field(mix,"extraTracks")).size());
   }finally{mix.dismiss();}
   assertEquals(before,MontageDraft.encode(m.save()));
   importVideo(h,b);assertTrue(m.top().videoSound.isSelected());assertEquals(b.toString(),m.save().getString("music"));
   assertEquals(2400L,field(m,"audioCursor"));assertTrue(m.save().getBundle("clip.0").getBoolean("mute"));
   call(m,"seekTimeline",new Class[]{long.class},3333L);
   var clips=(List<?>)field(m,"clips");m.changeMute((MontageProject.Segment)clips.get(1),true);
   assertTrue(m.top().projectMix.isSelected());
   assertTrue(m.top().undo.performClick());assertTrue(m.top().videoSound.isSelected());
   assertEquals(3333L,field(m,"audioCursor"));assertFalse(m.save().getBundle("clip.1").getBoolean("mute"));
   assertTrue(m.top().redo.performClick());assertTrue(m.top().projectMix.isSelected());
   assertEquals(3333L,field(m,"audioCursor"));assertTrue(m.save().getBundle("clip.1").getBoolean("mute"));
  }
 }
 @Test public void missingMusicDoesNotBlockVideoAndSilentVideoDoesNotInheritAnOlderTrack()throws Exception{
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   var h=page.get();h.showPanel("montage");var m=h.montage;
   var state=draft(video(h,"red",440,true),false);
   state.putString("music","content://missing/old");state.putString("musicSourceMs","6000");m.restore(state);
   assertTrue(m.top().project.isEnabled());assertTrue(m.top().videoSound.isSelected());
   assertFalse(m.top().projectMix.isEnabled());assertFalse(((Button)field(m,"export")).isEnabled());
   var b=video(h,"blue",0,false);importVideo(h,b);
   assertFalse(m.save().getBundle("clip.1").getBoolean("audio"));
   assertTrue(m.top().projectStatus.getText().toString().contains("без аудио"));
   var p=preview(m);try{
    var route=(PreviewAudioRoute.Plan)field(call(p,"inspect",new Class[]{}),"nativePlan");
    assertNull(PreviewAudioRoute.at(route.clips(),2400));assertTrue(route.music().isEmpty());
   }finally{p.dismiss();}
  }
 }
 private static ClipAudioExtract.Result extracted(Home h)throws Exception{
  File dir=StudioPhotoProvider.audioRoot(h);assertTrue(dir.isDirectory()||dir.mkdirs());
  File file=new File(dir,"d".repeat(32)+".wav");
  try(var wav=new ClipAudioExtract.Wav(file,0,2400,8000,1)){
   ByteBuffer b=ByteBuffer.allocate(19200*2).order(ByteOrder.LITTLE_ENDIAN);
   for(int i=0;i<19200;i++)b.putShort((short)(i%500*12));
   b.flip();wav.pcm(0,b,1,AudioFormat.ENCODING_PCM_16BIT,()->false);
  }
  return new ClipAudioExtract.Result(StudioPhotoProvider.audioUri(h,file.getName()),file,2400,1);
 }
 private static void delete(MontageProject m)throws Exception{
  assertTrue(((MontageTimelinePanel)field(m,"timeline")).removeVideo.performClick());shadowOf(Looper.getMainLooper()).idle();
 }
 private static void attach(MontageProject m,ClipAudioExtract.Result r)throws Exception{
  var clip=((List<?>)field(m,"clips")).get(0);
  call(m,"attachExtractedAudio",new Class[]{MontageProject.Segment.class,long.class,ClipAudioExtract.Result.class},clip,0L,r);
 }
 @Test public void musicFadePreservesOriginalClipRouteWithoutPlayingMusicTwice()throws Exception{
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   var h=page.get();h.showPanel("montage");var m=h.montage;
   var r=extracted(h);var a=video(h,"red",440,true);var d=draft(a,false);
   d.putString("music",r.uri().toString());d.putString("musicSourceMs","2400");d.putBoolean("mixOriginal",true);
   d.putInt("musicGain",25);var studio=new Bundle();studio.putInt("in",500);d.putBundle("studioAudio",studio);
   var keep=new Bundle();keep.putString(r.uri().toString(),"independent");d.putBundle("linkedAudio157",keep);
   m.restore(d);assertTrue(m.top().projectMix.performClick());
   var p=preview(m);try{
    var info=call(p,"inspect",new Class[]{});
    var plan=(PreviewAudioRoute.Plan)field(info,"nativePlan");
    assertEquals(a,PreviewAudioRoute.at(plan.videoSources(),500).uri());assertTrue(plan.music().isEmpty());
    assertEquals(1,((List<?>)field(info,"audio")).size());
    var item=(androidx.media3.transformer.EditedMediaItem)((List<?>)field(info,"video")).get(0);
    assertTrue(item.removeAudio);assertEquals(1,plan.clips().size());
   }finally{p.dismiss();}
  }
 }
 @Test public void deletingLinkedExtractionIsOneUndoStepAndKeepsSourceFiles()throws Exception{
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   var h=page.get();h.showPanel("montage");var m=h.montage;
   Uri video=video(h,"red",440,true);m.restore(draft(video,false));
   var result=extracted(h);attach(m,result);
   var saved=MontageDraft.decode(MontageDraft.encode(m.save()));
   assertEquals(result.uri().toString(),saved.getBundle("clip.0").getString("detached157"));
   m.restore(saved);delete(m);assertEquals(0,m.save().getInt("count"));assertNull(m.save().getString("music"));
   assertTrue(result.file().isFile());assertTrue(StudioPhotoProvider.contains(h,video));
   assertTrue(m.top().undo.performClick());assertEquals(1,m.save().getInt("count"));
   assertEquals(result.uri().toString(),m.save().getString("music"));assertTrue(m.save().getBundle("clip.0").getBoolean("mute"));
   call(m,"removeMusic",new Class[]{});
   assertFalse(m.save().getBundle("clip.0").getBoolean("mute"));
   assertNull(m.save().getBundle("clip.0").getString("detached157"));
  }
 }
 @Test public void oldUnlinkedAudioClearsOnEmptyAndNeverFollowsNextVideo()throws Exception{
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   var h=page.get();h.showPanel("montage");var m=h.montage;
   var r=extracted(h);var d=draft(video(h,"red",440,true),true);
   d.putString("music",r.uri().toString());d.putString("musicSourceMs","2400");d.putBoolean("mixOriginal",true);
   m.restore(d);assertTrue(m.top().videoSound.isSelected());
   delete(m);assertNull(m.save().getString("music"));assertEquals(0,m.save().getInt("count"));
   importVideo(h,video(h,"blue",880,true));assertEquals(0L,field(m,"audioCursor"));
   assertTrue(m.top().videoSound.isSelected());var p=preview(m);
   try{assertNull(field(p,"music"));}finally{p.dismiss();}
   assertTrue(m.top().projectMix.performClick());
   delete(m);
   assertNull(m.save().getString("music"));assertTrue(r.file().isFile());
  }
 }
 @Test public void externalMusicAndLinkedExtractionSurviveDeletionOfCopyButClearOnLast()throws Exception{
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   var h=page.get();h.showPanel("montage");var m=h.montage;
   var state=draft(video(h,"red",440,true),false);var music=video(h,"blue",880,true);
   state.putString("music",music.toString());state.putString("musicSourceMs","2400");m.restore(state);
   var r=extracted(h);attach(m,r);call(m,"duplicateSegment",new Class[]{});
   delete(m);
   assertEquals(1,m.save().getInt("count"));assertEquals(music.toString(),m.save().getString("music"));
   assertEquals(r.uri(),ExtraAudioTracks.decode(m.save().getString("extraAudio")).get(0).source());
   delete(m);assertNull(m.save().getString("extraAudio"));
   assertNull(m.save().getString("music"));
  }
 }
 private static void layout(Home h){
  View root=h.findViewById(android.R.id.content);
  var config=h.getResources().getConfiguration();int w=Home.px(h,config.screenWidthDp),height=Home.px(h,config.screenHeightDp);
  for(int n=0;n<3;n++){
   shadowOf(Looper.getMainLooper()).idle();
   root.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
   root.layout(0,0,w,height);
  }
 }
 private static void visible(View v){
  Rect rect=new Rect();assertTrue(v.getGlobalVisibleRect(rect));
  assertEquals(v.getWidth(),rect.width());assertEquals(v.getHeight(),rect.height());
  assertTrue(v.getWidth()>=Home.px(v.getContext(),42));assertTrue(v.isEnabled());
 }
 @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
 public void compactControlsFitAndDeleteNeedsNoScrollingAndCanBeUndone()throws Exception{
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   var h=page.get();h.showPanel("montage");var m=h.montage;
   var r=extracted(h);var d=draft(video(h,"red",440,true),true);
   d.putInt("count",2);d.putInt("selected",1);d.putBundle("clip.1",clip(video(h,"blue",880,true),false));
   d.putString("music",r.uri().toString());d.putString("musicSourceMs","2400");
   m.restore(d);call(m,"tab",new Class[]{int.class,boolean.class},1,false);h.dashboard.scrollTo(0,0);layout(h);
   var header=m.top();visible(header.videoSound);visible(header.projectMix);visible(header.project);
   var timeline=(MontageTimelinePanel)field(m,"timeline");visible(timeline.removeVideo);
   assertEquals("Удалить клип 2 из монтажа",timeline.removeVideo.getContentDescription());
   View actions=(View)field(m.dock(),"tools");var row=(ViewGroup)first(actions,HorizontalScrollView.class).getChildAt(0);
   assertEquals("Удалить",((Button)row.getChildAt(0)).getText());visible(row.getChildAt(0));visible(row.getChildAt(1));
   if(DIR!=null){
    Bitmap color=Bitmap.createBitmap(320,180,Bitmap.Config.ARGB_8888);color.eraseColor(0xff143c79);
    header.showPoster(color);View root=h.findViewById(android.R.id.content);
    Bitmap pic=Bitmap.createBitmap(root.getWidth(),root.getHeight(),Bitmap.Config.ARGB_8888);
    root.draw(new Canvas(pic));
    try(var file=new FileOutputStream(new File(DIR,"editor.png"))){assertTrue(pic.compress(Bitmap.CompressFormat.PNG,100,file));}
    pic.recycle();
   }
   assertEquals(2,m.save().getInt("count"));assertEquals(1,m.save().getInt("selected"));
   delete(m);assertEquals(1,m.save().getInt("count"));assertEquals(0L,field(m,"audioCursor"));
   assertTrue(m.top().undo.performClick());assertEquals(2,m.save().getInt("count"));assertEquals(2400L,field(m,"audioCursor"));
  }
 }
 @Test public void existingDot158BindingMigratesAndFollowsTrimAndOwner()throws Exception{
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   var h=page.get();h.showPanel("montage");var m=h.montage;
   var r=extracted(h);var a=video(h,"red",440,true);var b=video(h,"blue",880,true);
   var d=draft(a,true);var c=d.getBundle("clip.0");String id="a".repeat(32);c.putString("clipId157",id);
   d.putString("music",r.uri().toString());d.putString("musicSourceMs","2400");d.putBoolean("mixOriginal",true);
   var map=new Bundle();map.putString(r.uri().toString(),new org.json.JSONObject().put("owner",id).put("source",a.toString()).put("from",0).put("to",2400).put("muted",false).toString());d.putBundle("linkedAudio157",map);
   m.restore(d);var saved=m.save();assertEquals(r.uri().toString(),saved.getBundle("clip.0").getString("detached157"));
   var owner=(MontageProject.Segment)((List<?>)field(m,"clips")).get(0);owner.from="0.5";owner.to="2";m.refresh();
   assertEquals(List.of(new AudioCutTrack.Span(500,2000)),AudioCutTrack.decode(m.save().getString("musicCuts")));
   importVideo(h,b);call(m,"select",new Class[]{int.class},0);delete(m);
   assertEquals(1,m.save().getInt("count"));assertNull(m.save().getString("music"));assertFalse(m.save().getBundle("clip.0").getBoolean("mute"));assertTrue(r.file().isFile());
  }
 }
 @Test public void emptyLegacyDraftClearsAllRowsAndUndoRestoresProject()throws Exception{
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   var h=page.get();h.showPanel("montage");var m=h.montage;
   var r=extracted(h);var d=new Bundle();d.putString("music",r.uri().toString());d.putString("musicSourceMs","2400");d.putString("extraAudio",ExtraAudioTracks.encode(List.of(ExtraAudioTracks.Track.fromFile(r.uri(),2400))));
   m.restore(d);assertNull(m.save().getString("music"));assertNull(m.save().getString("extraAudio"));
   var a=video(h,"red",440,true);d=draft(a,false);d.putString("music",r.uri().toString());d.putString("musicSourceMs","2400");m.restore(d);delete(m);
   assertNull(m.save().getString("music"));assertEquals(0,m.save().getInt("count"));assertTrue(m.top().undo.performClick());assertEquals(1,m.save().getInt("count"));assertEquals(r.uri().toString(),m.save().getString("music"));
  }
 }

 @Test public void mixRoutesPlainExtraLaneNativelyWithoutDuplicateAudio()throws Exception{
  try(var page=Robolectric.buildActivity(Home.class).setup()){
   var h=page.get();h.showPanel("montage");var m=h.montage;
   var a=video(h,"red",440,true);var b=video(h,"blue",880,true);var d=draft(a,false);
   d.putBoolean("mixOriginal",true);d.putString("extraAudio",ExtraAudioTracks.encode(List.of(ExtraAudioTracks.Track.fromFile(b,2400))));
   m.restore(d);var p=preview(m);try{
    var info=call(p,"inspect",new Class[]{});var route=(PreviewAudioRoute.Plan)field(info,"nativePlan");
    assertEquals(1,route.extras().size());assertEquals(b,PreviewAudioRoute.at(route.extras().get(0),100).uri());
    assertEquals(a,PreviewAudioRoute.at(route.videoSources(),100).uri());assertTrue(((List<?>)field(info,"audio")).isEmpty());
   }finally{p.dismiss();}
  }
 }

}
