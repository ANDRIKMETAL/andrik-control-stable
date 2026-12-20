package com.andrikmetal.eyelocal;

/** A photograph is normalized to an even-sized video frame before hardware encoding. */
final class StudioPhotoPolicy {
 static final int MAX_INPUT_SIDE=16_384, MAX_OUTPUT_SIDE=1_280, FPS=25;
 static final int MAX_AVAILABLE_COUNT=4;
 static final long MAX_INPUT_PIXELS=64_000_000L;
 static final int[] DURATIONS_SECONDS={2,4,6,10};
 static final int COLLAGE_WIDTH=1280,COLLAGE_HEIGHT=720;
 record Size(int width,int height){}
 record Tile(int left,int top,int right,int bottom){}
 record LayerPose(float rearScale,float rearX,float frontScale,float frontX,float frontY){}
 private StudioPhotoPolicy(){}
 static Size dimensions(int width,int height){
  if(width<2||height<2||width>MAX_INPUT_SIDE||height>MAX_INPUT_SIDE||(long)width*height>MAX_INPUT_PIXELS)
   throw new IllegalArgumentException("Фото слишком маленькое или превышает лимит 16384 пикселя / 64 Мп.");
  double scale=Math.min(1.,MAX_OUTPUT_SIDE/(double)Math.max(width,height));
  return new Size(Math.max(2,((int)Math.round(scale*width))&~1),Math.max(2,((int)Math.round(scale*height))&~1));
 }
 /** Small bounded 2D motion. Never extrapolate during seeks or an encoder tail frame. */
 static boolean validSelection(int input,int slots,boolean collage){
  return slots>0&&input>=(collage?2:1)&&input<=MAX_AVAILABLE_COUNT&&(collage||input<=slots);
 }
 static Tile[] tiles(int count){
  final int start=24, end=COLLAGE_WIDTH-24, bottom=COLLAGE_HEIGHT-24;
  if(count==2)return new Tile[]{new Tile(start,start,632,bottom),new Tile(648,start,end,bottom)};
  if(count==3)return new Tile[]{new Tile(start,start,787,bottom),new Tile(803,start,end,352),new Tile(803,368,end,bottom)};
  if(count==4)return new Tile[]{new Tile(start,start,632,352),new Tile(648,start,end,352),
   new Tile(start,368,632,bottom),new Tile(648,368,end,bottom)};
  throw new IllegalArgumentException("Для коллажа выбери от 2 до 4 фотографий.");
 }
 private static float smooth(long timeUs,long endUs){
  if(endUs<=0)throw new IllegalArgumentException("Invalid photo duration");
  double t=Math.min(1.,Math.max(0.,timeUs/(double)endUs));
  return (float)(t*t*(3-2*t));
 }
 static LayerPose layers(long timeUs,long endUs){
  float t=smooth(timeUs,endUs);
  return new LayerPose(1.13f+.10f*t,.035f-.07f*t,.68f+.06f*t,-.12f+.24f*t,.035f-.07f*t);
 }
 static boolean fitsTimeline(long currentMs,int count,int seconds){
  if(currentMs<0||currentMs>600_000L||count<1||count>MAX_AVAILABLE_COUNT)return false;
  for(int allowed:DURATIONS_SECONDS)if(seconds==allowed)return currentMs+count*seconds*1000L<=600_000L;
  return false;
 }
 static float zoom(long timeUs,long endUs,boolean inward){
  float q=smooth(timeUs,endUs);
  return 1f+.12f*(inward?q:1-q);
 }
}
