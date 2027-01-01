package com.andrikmetal.eyelocal;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.UriPermission;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowMediaMetadataRetriever;
import org.robolectric.shadows.util.DataSource;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w360dp-h800dp-port")
public class GalleryHome144Test {
 static Button find(View v,String label){
  if(v instanceof Button b&&label.equals(b.getText().toString().split("\n")[0]))return b;
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){var b=find(g.getChildAt(i),label);if(b!=null)return b;}
  return null;
 }
 static void layout(View v,int w,int h){
  v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));v.layout(0,0,w,h);
 }
 static AlertDialog choose(Home h,String entry){
  var view=h.findViewById(android.R.id.content);
  Button b=find(view,entry);assertNotNull(entry,b);assertTrue(b.performClick());
  AlertDialog d=ShadowAlertDialog.getLatestAlertDialog();assertNotNull(d);assertTrue(d.isShowing());return d;
 }
 static Button option(AlertDialog d,String name){return find(d.getWindow().getDecorView(),name);}
 @Test public void portraitHomeKeepsThreePrimaryActionsAtBottomAndNoJpgActivity(){
  RuntimeEnvironment.setFontScale(1.3f);
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var h=controller.get();layout(h.findViewById(android.R.id.content),Home.px(h,360),Home.px(h,800));
   var first=find(h.hub,"Создать клип");assertNotNull(first);assertSame(h.hub,first.getParent());
   assertEquals(7,h.hub.getChildCount());assertNull(find(h.hub,"Фото"));assertNull(find(h.hub,"Video Master"));
   var tools=find(h.hub,"Другие инструменты");assertNotNull(tools);assertTrue(tools.getTop()<first.getTop());
   String[] names={"Создать клип","Сделать Shorts","Улучшить звук"},routes={"montage","shorts","sound"};
   for(int i=0;i<3;i++){
    var button=find(h.hub,names[i]);assertSame(button,h.hub.getChildAt(i+4));
    assertTrue(button.getWidth()>=Home.px(h,48));
    assertEquals(first.getWidth(),button.getWidth());
    assertTrue(button.getHeight()>=Home.px(h,52));
    if(i>0)assertTrue(button.getTop()>=h.hub.getChildAt(i+3).getBottom());
    assertTrue(button.performClick());assertEquals(routes[i],h.activePanel);h.showPanel("");
   }
   assertThrows(android.content.pm.PackageManager.NameNotFoundException.class,()->h.getPackageManager().getActivityInfo(new android.content.ComponentName(h,JpegTool.class),0));
  }finally{RuntimeEnvironment.setFontScale(1f);}
 }
 @Test public void realMontageChoiceGalleryOnLeftFilesOnRightAndBothCancellationsLeaveDraft()throws Exception{
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var h=controller.get();h.showPanel("montage");
   String original=MontageDraft.encode(h.montage.save());
   var d=choose(h,"Добавить видео");
   var gal=option(d,"Галерея");var file=option(d,"Файлы");assertNotNull(gal);assertNotNull(file);
   var row=(LinearLayout)gal.getParent();assertSame(gal,row.getChildAt(0));assertSame(file,row.getChildAt(1));
   d.cancel();assertNull(shadowOf(h).getNextStartedActivityForResult());assertEquals(original,MontageDraft.encode(h.montage.save()));
   d=choose(h,"Добавить видео");assertTrue(option(d,"Файлы").performClick());var take=shadowOf(h).getNextStartedActivityForResult();
   assertEquals(Intent.ACTION_OPEN_DOCUMENT,take.intent.getAction());assertTrue(take.intent.hasCategory(Intent.CATEGORY_OPENABLE));
   assertTrue(take.intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE,false));assertFalse(take.intent.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY,false));
   assertEquals("video/*",take.intent.getType());h.onActivityResult(take.requestCode,Activity.RESULT_CANCELED,null);
   assertEquals(original,MontageDraft.encode(h.montage.save()));
   d=choose(h,"Добавить видео");assertTrue(option(d,"Галерея").performClick());take=shadowOf(h).getNextStartedActivityForResult();
   assertEquals(MediaStore.ACTION_PICK_IMAGES,take.intent.getAction());assertEquals("video/*",take.intent.getType());assertEquals(Math.min(12,MediaStore.getPickImagesMaxLimit()),take.intent.getIntExtra(MediaStore.EXTRA_PICK_IMAGES_MAX,-1));
   h.onActivityResult(take.requestCode,Activity.RESULT_CANCELED,null);assertEquals(original,MontageDraft.encode(h.montage.save()));
  }
 }
 @Test public void twoGalleryVideosEnterDraftInOrderAndSurviveHomeReopenWithReadOnlyGrants()throws Exception{
  var uris=List.of(Uri.parse("content://media/picker/0/video/8"),Uri.parse("content://media/picker/0/video/2"));
  try(var c=Robolectric.buildActivity(Home.class).setup()){
   var h=c.get();h.showPanel("montage");var d=choose(h,"Добавить видео");option(d,"Галерея").performClick();
   var pick=shadowOf(h).getNextStartedActivityForResult();
   for(Uri u:uris){
    var src=DataSource.toDataSource(h,u);ShadowMediaMetadataRetriever.addMetadata(src,MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH,"1920");
    ShadowMediaMetadataRetriever.addMetadata(src,MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT,"1080");
    ShadowMediaMetadataRetriever.addMetadata(src,MediaMetadataRetriever.METADATA_KEY_DURATION,"1200");
   }
   var clips=ClipData.newRawUri("videos",uris.get(0));clips.addItem(new ClipData.Item(uris.get(1)));
   var data=new Intent();data.setClipData(clips);data.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
   h.onActivityResult(pick.requestCode,Activity.RESULT_OK,data);
   long until=System.nanoTime()+5_000_000_000L;
   while(h.montage.loading()&&System.nanoTime()<until){shadowOf(Looper.getMainLooper()).idle();Thread.sleep(10);}
   assertFalse("read didn't finish",h.montage.loading());var s=h.montage.save();assertEquals(2,s.getInt("count"));
   for(int i=0;i<2;i++)assertEquals(uris.get(i).toString(),s.getBundle("clip."+i).getString("uri"));
   var grants=h.getContentResolver().getPersistedUriPermissions();
   assertTrue(grants.stream().filter(grant->grant.isReadPermission()&&!grant.isWritePermission()).map(UriPermission::getUri).collect(Collectors.toSet()).containsAll(uris));
  }
  try(var c=Robolectric.buildActivity(Home.class).setup()){
   var s=c.get().montage.save();assertEquals(2,s.getInt("count"));assertEquals(uris.get(1).toString(),s.getBundle("clip.1").getString("uri"));
  }
 }
 @Test public void directSingleVideoEntryPointsOfferGalleryWithoutMultiSelect(){
  try(var c=Robolectric.buildActivity(Home.class).setup()){
   var h=c.get();shadowOf(h.getSystemService(android.os.BatteryManager.class)).setIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY,85);
   for(String[] pair:new String[][]{{"shorts","Выбрать видео"},{"shorts","Выбрать клип для сравнения"},{"video-master","Выбрать исходник"},{"sound","Извлечь звук из видео"}}){
    h.showPanel(pair[0]);var d=choose(h,pair[1]);assertTrue(option(d,"Галерея").performClick());
    var result=shadowOf(h).getNextStartedActivityForResult();assertNotNull(result);assertEquals(MediaStore.ACTION_PICK_IMAGES,result.intent.getAction());
    assertEquals("video/*",result.intent.getType());assertFalse(result.intent.hasExtra(MediaStore.EXTRA_PICK_IMAGES_MAX));
    h.onActivityResult(result.requestCode,Activity.RESULT_CANCELED,null);
   }
  }
 }
 @Test public void resultWithoutAReadGrantCannotCreateAnUnopenableDraft(){
  try(var c=Robolectric.buildActivity(Home.class).setup()){
   var h=c.get();h.showPanel("montage");var d=choose(h,"Добавить видео");option(d,"Галерея").performClick();
   var choice=shadowOf(h).getNextStartedActivityForResult();
   h.onActivityResult(choice.requestCode,Activity.RESULT_OK,new Intent().setData(Uri.parse("content://fixture/no-read")));
   assertEquals(0,h.montage.save().getInt("count"));assertFalse(h.montage.loading());
  }
 }
}
