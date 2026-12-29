package com.andrikmetal.eyelocal;

import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.nio.file.Files;
import java.util.concurrent.CancellationException;
import org.junit.*;
import org.junit.runner.RunWith;
import org.junit.rules.TemporaryFolder;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** No network fixtures: an invalid or interrupted import must not publish model bytes. */
@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public final class StudioOfflineModelTest {
 @Rule public TemporaryFolder temp=new TemporaryFolder();
 @Test public void scnetAbsentCorruptOrCanceledNeverPublishes() throws Exception {
  File target=ScnetModelStore.path(temp.getRoot());
  assertThrows(IOException.class,()->ScnetModelStore.ensure(target,()->false,n->{}));
  byte[] wrong={1,2,3};
  assertThrows(IOException.class,()->ScnetModelStore.importModel(target,new ByteArrayInputStream(wrong),()->false,n->{}));
  assertFalse(target.exists());assertEquals(0,target.getParentFile().list().length);
  Files.write(target.toPath(),wrong);
  assertThrows(CancellationException.class,()->ScnetModelStore.importModel(target,new ByteArrayInputStream(new byte[8]),()->true,n->{}));
  assertArrayEquals(wrong,Files.readAllBytes(target.toPath()));
  assertThrows(IOException.class,()->ScnetModelStore.ensure(target,()->false,n->{}));
 }
 @Test public void spleeterAbsentCorruptOrCanceledNeverPublishes() throws Exception {
  File root=temp.getRoot();assertFalse(SpleeterStore.installed(root));
  assertThrows(IOException.class,()->SpleeterStore.ensure(root,()->false,n->{}));
  assertThrows(IOException.class,()->SpleeterStore.ensure(root,()->false,n->{},true));
  assertThrows(IOException.class,()->SpleeterStore.importModel(root,new ByteArrayInputStream(new byte[15]),()->false,n->{}));
  File target=SpleeterStore.path(root,0);
  assertFalse(target.exists());assertEquals(0,target.getParentFile().list().length);
  Files.write(target.toPath(),new byte[]{9});
  assertThrows(CancellationException.class,()->SpleeterStore.importModel(root,new ByteArrayInputStream(new byte[8]),()->true,n->{}));
  assertArrayEquals(new byte[]{9},Files.readAllBytes(target.toPath()));
  assertFalse(SpleeterStore.installed(root));
 }
 @Test public void wrongSubtitleArchiveRejectedAndCleanupComplete() throws Exception {
  Context c=RuntimeEnvironment.getApplication();File f=temp.newFile("bogus.zip");
  Files.write(f.toPath(),new byte[]{1,2,3,4});
  var lang=OfflineSubtitles.Language.RU;
  assertFalse(OfflineSubtitles.ready(c,lang));
  assertThrows(IOException.class,()->OfflineSubtitles.importModel(c,lang,Uri.fromFile(f),()->false,s->{}));
  assertFalse(OfflineSubtitles.ready(c,lang));
  assertEquals(0,new File(c.getFilesDir(),"speech-models").list().length);
  assertArrayEquals(new byte[]{1,2,3,4},Files.readAllBytes(f.toPath()));
 }
}
