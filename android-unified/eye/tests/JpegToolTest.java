package com.andrikmetal.eyelocal;
import java.util.Arrays;
public final class JpegToolTest {
 static void verify(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  verify(Arrays.equals(JpegTool.jpegSize(640,480),new int[]{640,480}));
  int[] large=JpegTool.jpegSize(8000,8000);
  verify(large[0]==large[1]&&(long)large[0]*large[1]<=8_000_000L);
  int[] wide=JpegTool.jpegSize(12000,500);
  verify(wide[0]==4096&&wide[1]==170);
  int[] thin=JpegTool.jpegSize(1,32000);
  verify(thin[0]==1&&thin[1]==4096);
  for(int[] bad:new int[][]{{0,1},{9000,9000},{40000,2}}){
   boolean rejected=false;try{JpegTool.jpegSize(bad[0],bad[1]);}catch(IllegalArgumentException e){rejected=true;}
   verify(rejected);
  }
  verify(JpegTool.allowedSource("content","media","/external_primary/images/media/17"));
  verify(JpegTool.allowedSource("content","com.android.externalstorage.documents","/document/primary:Download/local.jpg"));
  verify(!JpegTool.allowedSource("content","media","/picker/0/provider/media/17"));
  verify(!JpegTool.allowedSource("https","media","/external/images/media/17"));
  verify(!JpegTool.allowedSource("content","com.google.android.apps.docs.storage","/document/1"));
  System.out.println("PASS: JPEG pixel bound, longest-edge bound, no upscale size rejection and local-provider allowlist");
 }
}
