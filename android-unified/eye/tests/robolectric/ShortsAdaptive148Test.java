package com.andrikmetal.eyelocal;

import android.graphics.Matrix;
import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowMediaMetadataRetriever;
import org.robolectric.shadows.util.DataSource;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public final class ShortsAdaptive148Test {
 static final int W=ShortsComposition.COLS,H=ShortsComposition.ROWS;
 static final double A=16d/9;
 private static int[] image(int lo,int hi,int otherLo,int otherHi){
  int[] p=new int[W*H];Arrays.fill(p,0x151515);
  for(int y=5;y<H-3;y++)for(int x=1;x<W-1;x++)if(x>=lo&&x<=hi||x>=otherLo&&x<=otherHi)
   p[y*W+x]=((x/2+y/2)%2==0?0xb98659:0x735547);
  return p;
 }
 private static ShortsComposition.Image noFace(long t,int[] rgb){return new ShortsComposition.Image(t,rgb,1,0);}
 private static float v(Matrix m,int at){float[] vals=new float[9];m.getValues(vals);return vals[at];}
 @Test public void actualExportMatrixCanProducePortraitSquareAndWideWithoutFaces(){
  int[] masked=image(33,39,-1,-1),centerPair=image(22,28,44,50),wideBand=image(4,11,60,67);
  assertEquals(9d/16/A,ShortsComposition.frame(noFace(0,masked),null,A).width(),.005);
  assertEquals(1/A,ShortsComposition.frame(noFace(0,centerPair),null,A).width(),.005);
  assertEquals(1,ShortsComposition.frame(noFace(0,wideBand),null,A).width(),.005);
  var images=List.of(noFace(0,masked),noFace(750,masked),noFace(1500,centerPair),noFace(2250,centerPair),
                     noFace(3000,wideBand),noFace(3750,wideBand));
  var effect=new ShortsAutoFrame(new ShortsAutoFrame.Scan(images,6));
  var size=effect.configure(1920,1080);assertEquals(1080,size.getWidth());assertEquals(1920,size.getHeight());
  assertEquals(1,v(effect.getMatrix(64_000_000),Matrix.MSCALE_Y),.01);    // no skip to last key at offset 64s
  assertEquals(9d/16,v(effect.getMatrix(66_250_000),Matrix.MSCALE_Y),.02);
  assertEquals(9d/16/A,v(effect.getMatrix(67_750_000),Matrix.MSCALE_Y),.02);
  // One missing sample between known single subjects no longer forces all neighbors wide.
  var gap=ShortsComposition.plan(List.of(noFace(0,masked),noFace(750,null),noFace(1500,masked)),A);
  for(var f:gap.views())assertEquals(9d/16/A,f.width(),.005);
  assertEquals(1,ShortsComposition.frame(noFace(0,masked),null,9d/16).width(),.001);
  assertEquals(1,ShortsComposition.frame(noFace(0,new int[W*H]),null,A).width(),.001);
 }
 @Test public void scannerReadsTheSelectedRangeAndUsesRealPixelDataWhenFacesAreUnavailable()throws Exception{
  var context=RuntimeEnvironment.getApplication();Uri source=Uri.parse("content://fixture/masked-band-148");
  var ds=DataSource.toDataSource(context,source);
  ShadowMediaMetadataRetriever.addMetadata(ds,MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH,"1920");
  ShadowMediaMetadataRetriever.addMetadata(ds,MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT,"1080");
  ShadowMediaMetadataRetriever.addMetadata(ds,MediaMetadataRetriever.METADATA_KEY_DURATION,"120000");
  Film.Meta meta=new Film.Meta(context,source);
  long[] times=ShortsFraming.times(4000);
  for(long t:times){
   int[] rgb=t<1500?image(33,39,-1,-1):t<2800?image(22,28,44,50):image(4,11,60,67);
   // Use an already scaled grid: the Android retriever contract specifies a maximum, not
   // necessarily exact requested pixel dimensions. Smaller opaque thumbnail is still valid.
   for(int i=0;i<rgb.length;i++)rgb[i]|=0xff000000;
   Bitmap bitmap=Bitmap.createBitmap(rgb,W,H,Bitmap.Config.ARGB_8888);
   ShadowMediaMetadataRetriever.addScaledFrame(ds,(64000+t)*1000,512,288,bitmap);
  }
  var scan=ShortsAutoFrame.analyze(context,source,meta,64000,68000,()->false,x->{});
  assertEquals(times.length,scan.found());
  var effect=new ShortsAutoFrame(scan);effect.configure(1920,1080);
  assertEquals(1,v(effect.getMatrix(64_000_000),Matrix.MSCALE_Y),.02);
  assertEquals(9d/16,v(effect.getMatrix(66_250_000),Matrix.MSCALE_Y),.02);
  assertEquals(9d/16/A,v(effect.getMatrix(67_750_000),Matrix.MSCALE_Y),.02);
 }
 @Test public void wideGroupRetainsBothFacesAndSeparatedShotsDoNotSweep(){
  int[] dark=image(12,18,-1,-1),bright=dark.clone();
  for(int i=0;i<bright.length;i++)bright[i]=0xf0f0f0;
  var a=new ShortsComposition.Image(0,dark,.05,.18);
  var b=new ShortsComposition.Image(500,bright,.80,.95);
  var c=new ShortsComposition.Image(1000,bright,.06,.94);
  var plan=ShortsComposition.plan(List.of(a,b,c),A);
  assertTrue(plan.cuts()[1]);assertEquals(plan.views().get(0),plan.at(100));
  assertTrue(plan.at(300).center()>.8);assertEquals(1,plan.at(1000).width(),.001);
 }
 @Test public void musicPunchUsesSoundtrackAttackNotClockAndResetsBetweenClips(){
  int start=64000,seconds=8;float[] steady=new float[seconds*16000],song=new float[steady.length];
  for(int i=0;i<song.length;i++){
   steady[i]=(float)(.09*Math.sin(2*Math.PI*180*i/16000));
   double t=i/16000d-3.20;
   song[i]=(float)(steady[i]+(t>=0&&t<.22?.77*Math.exp(-t*14)*Math.sin(2*Math.PI*86*t):0));
  }
  assertTrue(hits(start,new float[steady.length]).isEmpty());assertTrue(hits(start,steady).isEmpty());
  var hits=hits(start,song);assertEquals(1,hits.size());long hit=hits.get(0).ms();
  assertTrue(Math.abs(hit-3200)<=40);
  var effect=new ShortsPunchFrame(hits);effect.configure(1080,1920);
  assertEquals(1,v(effect.getMatrix(64_000_000),Matrix.MSCALE_X),.001);
  assertTrue(v(effect.getMatrix(64_000_000+(hit+35)*1000),Matrix.MSCALE_X)>1.1);
  assertEquals(1,v(effect.getMatrix(64_000_000+(hit+440)*1000),Matrix.MSCALE_Y),.001);
  effect.configure(1080,1920);assertEquals(1,v(effect.getMatrix(0),Matrix.MSCALE_X),.001);
 }
 private static List<ShortsPunch.Hit> hits(long from,float[] song){
  var d=new ShortsPunch.Detector(from,song.length/16);
  for(int i=0;i<song.length;i+=8000)d.add(from+i/16,Arrays.copyOfRange(song,i,Math.min(i+15600,song.length)));
  return d.finish();
 }
}
