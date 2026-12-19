package com.andrikmetal.eyelocal;

public final class FilmChecksTest {
 private static void verify(boolean condition){if(!condition)throw new AssertionError();}
 public static void main(String[] args) {
  float[] left=FilmChecks.crop(1920,1080,0),center=FilmChecks.crop(1920,1080,1),right=FilmChecks.crop(1920,1080,2);
  verify(left[0]==-1&&right[1]==1&&Math.abs(center[0]+center[1])<1e-6);
  verify(left[0]<center[0]&&center[0]<right[0]);
  verify(Math.abs((left[1]-left[0])*1920/(left[3]-left[2])/1080-9f/16)<1e-6);
  for(int i=0;i<3;i++){float[] p=FilmChecks.crop(1080,1920,i);verify(p[0]==-1&&p[1]==1&&p[2]==-1&&p[3]==1);}
  verify(FilmChecks.luminance(0xff000000)==0&&FilmChecks.luminance(0xffffffff)==255);
  verify(FilmChecks.exportMatches(1080,1920,1080,1920,1020,1000,true,true));
  verify(!FilmChecks.exportMatches(1080,1920,1080,1920,1020,1000,false,true));
  verify(!FilmChecks.exportMatches(1080,1920,1080,1920,1400,1000,true,true));
  verify(!FilmChecks.exportMatches(1920,1080,1080,1920,1000,1000,true,true));
  verify(FilmChecks.darkWithDetail(1000,40000,30,4));
  verify(!FilmChecks.darkWithDetail(1000,5000,970,0));
  verify(!FilmChecks.darkWithDetail(1000,40000,30,19));
  verify(!FilmChecks.darkWithDetail(1000,65000,30,4));
  verify(FilmChecks.mildBrightening(true,7,7));
  verify(!FilmChecks.mildBrightening(true,6,6));
  verify(!FilmChecks.mildBrightening(true,7,6));
  verify(!FilmChecks.mildBrightening(false,7,7));
  System.out.println("PASS: crop geometry, luminance, output size/duration/audio validation");
 }
}
