package com.andrikmetal.eyelocal;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.view.View;
import java.util.Arrays;
import java.util.Set;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** Check the merged manifest and launcher rather than an allowlist detached from the product. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk={30,31,32,33,34},qualifiers="w360dp-h800dp-port")
public final class StudioIsolation164Test {
 @Test public void opensLocalStudioOnSupportedAndroidWithoutPrivilegedPermissions() throws Exception {
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   var h=controller.get();
   assertEquals("com.andrikmetal.studio.beta.compat",h.getPackageName());
   var p=h.getPackageManager();
   var info=p.getPackageInfo(h.getPackageName(),PackageManager.GET_PERMISSIONS|PackageManager.GET_SERVICES);
   var permissions=info.requestedPermissions==null?Set.of():Set.copyOf(Arrays.asList(info.requestedPermissions));
   for(String perm: new String[]{"INTERNET","ACCESS_NETWORK_STATE","RECORD_AUDIO","USE_BIOMETRIC","MANAGE_EXTERNAL_STORAGE","READ_MEDIA_VIDEO","READ_MEDIA_AUDIO"})
    assertFalse(perm,permissions.contains("android.permission."+perm));
   assertTrue(info.services==null||Arrays.stream(info.services).noneMatch(s->"android.permission.BIND_ACCESSIBILITY_SERVICE".equals(s.permission)));
   for(var key:Set.of("assistant","screen","vps"))assertFalse(key,h.panels.containsKey(key));
   for(var key:Set.of("shorts","sound","montage","video-master","exports","media-library")){
    h.showPanel(key);assertEquals(key,h.activePanel);assertEquals(View.VISIBLE,h.panels.get(key).getVisibility());h.backInside();
   }
   h.showPanel("");
   h.incoming(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,"external"));
   assertEquals("",h.activePanel);
  }
 }
}
