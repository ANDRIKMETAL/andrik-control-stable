package com.andrikmetal.eyelocal;

final class FilmChecks {
 private FilmChecks() {}
 static float[] crop(int w,int h,int alignment){
  if(w<=0||h<=0||alignment<0||alignment>2)throw new IllegalArgumentException("dimensions/alignment");
  float width=Math.min(2f,2f*9*h/(16*w)),height=Math.min(2f,2f*16*w/(9*h));
  float left=-1+(2-width)*alignment/2, bottom=-1+(2-height)/2;
  return new float[]{left,left+width,bottom,bottom+height};
 }
 static int luminance(int color){
  return (54*((color>>>16)&255)+183*((color>>>8)&255)+19*(color&255)+128)>>>8;
 }
 static boolean exportMatches(int w,int h,int targetW,int targetH,long gotMs,long targetMs,boolean audio,boolean targetAudio){
  return w==targetW&&h==targetH&&gotMs>0&&targetMs>0&&Math.abs(gotMs-targetMs)<=350&&audio==targetAudio;
 }
 static boolean darkWithDetail(int pixels,long sum,int black,int highlight){
  return pixels>0&&sum>=32L*pixels&&sum<=52L*pixels&&100L*black<=8L*pixels&&100L*highlight<=pixels;
 }
 static boolean mildBrightening(boolean explicitlyRequested,int samples,int darkWithDetail){
  return explicitlyRequested&&samples==7&&darkWithDetail==7;
 }
}
