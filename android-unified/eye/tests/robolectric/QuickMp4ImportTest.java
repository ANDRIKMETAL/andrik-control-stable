package com.andrikmetal.eyelocal;

import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import java.io.File;
import java.nio.file.Files;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={30,31,32,34})
public final class QuickMp4ImportTest {
 private static final Uri VIDEO=Uri.parse("content://fixture/a");
 private static Intent share(Uri value){
  return new Intent(Intent.ACTION_SEND).setType("video/mp4")
   .putExtra(Intent.EXTRA_STREAM,value).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
 }
 @Test public void acceptsOnlyOneReadGrantedContentStream(){
  assertEquals(VIDEO,QuickMp4Import.selectedShare(share(VIDEO)));
  assertNull(QuickMp4Import.selectedShare(share(Uri.parse("file:///data/example.mp4"))));
  assertNull(QuickMp4Import.selectedShare(share(Uri.parse("https://example.org/a.mp4"))));
  assertNull(QuickMp4Import.selectedShare(share(VIDEO).setFlags(0)));
  assertNull(QuickMp4Import.selectedShare(share(VIDEO).setType("text/plain")));
  var mismatched=share(VIDEO);
  mismatched.setClipData(ClipData.newRawUri("other",Uri.parse("content://fixture/b")));
  assertNull(QuickMp4Import.selectedShare(mismatched));
  var many=share(VIDEO);
  ClipData clips=ClipData.newRawUri("video",VIDEO);
  clips.addItem(new ClipData.Item(Uri.parse("content://fixture/b")));
  many.setClipData(clips);assertNull(QuickMp4Import.selectedShare(many));
 }
 @Test public void cloudPickerOpensViaMontageButtonAndSupportsDrive(){
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   Home home=controller.get();home.showPanel("montage");
   assertTrue(find(home.montage,"Другие способы импорта").performClick());
   Button button=find(home.montage,"Импорт MP4 · Диск и файлы");
   assertNotNull(button);assertTrue(button.performClick());
   Intent picker=shadowOf(home).getNextStartedActivity();
   assertNotNull(picker);assertEquals(Intent.ACTION_OPEN_DOCUMENT,picker.getAction());
   assertEquals("video/mp4",picker.getType());assertTrue(picker.hasCategory(Intent.CATEGORY_OPENABLE));
   assertFalse(picker.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY,false));
  }
 }
 @Test public void shareRequiresConsentAndCancelDoesNotChangeDraft()throws Exception{
  try(var controller=Robolectric.buildActivity(Home.class,share(VIDEO)).setup()){
   Home home=controller.get();var before=MontageDraft.encode(home.montage.save());
   var dialog=ShadowAlertDialog.getLatestAlertDialog();
   assertNotNull(dialog);assertTrue(dialog.isShowing());
   assertEquals(before,MontageDraft.encode(home.montage.save()));
   dialog.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick();
   assertEquals(before,MontageDraft.encode(home.montage.save()));
  }
 }
 @Test public void privateCopyUriIsReadOnlyAndNeverAliasesPhotos()throws Exception{
  var context=RuntimeEnvironment.getApplication();
  File root=StudioPhotoProvider.importRoot(context);
  assertTrue(root.isDirectory()||root.mkdirs());
  String name="9a352794b7684025905a3412caad742e.mp4";
  File file=new File(root,name);
  Files.write(file.toPath(),new byte[]{1,2,3,4});
  Uri uri=StudioPhotoProvider.importUri(context,name);
  assertTrue(StudioPhotoProvider.contains(context,uri));
  assertFalse(StudioPhotoProvider.contains(context,StudioPhotoProvider.uri(context,name)));
  assertFalse(StudioPhotoProvider.contains(context,uri.buildUpon().appendQueryParameter("a","b").build()));
  assertFalse(StudioPhotoProvider.contains(context,uri.buildUpon().encodedPath("/import/%2e%2e").build()));
  try(var fd=context.getContentResolver().openFileDescriptor(uri,"r")){
   assertNotNull(fd);assertEquals(4,fd.getStatSize());
  }
  assertThrows(java.io.FileNotFoundException.class,()->context.getContentResolver().openFileDescriptor(uri,"w"));
  assertEquals(4,file.length());
 }
 private static Button find(View view,String label){
  if(view instanceof Button button&&label.contentEquals(button.getText()))return button;
  if(view instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){
   Button found=find(group.getChildAt(i),label);if(found!=null)return found;
  }
  return null;
 }
}
