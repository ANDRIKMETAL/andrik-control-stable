package com.andrikmetal.eyelocal;

final class StudioPhotoPolicyTest {
 public static void main(String[] args){
  check(StudioPhotoPolicy.dimensions(4000,3000).equals(new StudioPhotoPolicy.Size(1280,960)));
  check(StudioPhotoPolicy.dimensions(3000,4000).equals(new StudioPhotoPolicy.Size(960,1280)));
  check(StudioPhotoPolicy.dimensions(501,499).equals(new StudioPhotoPolicy.Size(500,498)));
  check(StudioPhotoPolicy.dimensions(1279,2).height()==2);
  reject(1,512);reject(16500,800);reject(10000,10000);
  check(StudioPhotoPolicy.fitsTimeline(580_000,2,10));
  check(!StudioPhotoPolicy.fitsTimeline(580_001,2,10));
  check(!StudioPhotoPolicy.fitsTimeline(0,5,4));
  check(!StudioPhotoPolicy.fitsTimeline(0,2,3));
  check(StudioPhotoPolicy.zoom(-1,4_000_000,true)==1f);
  check(StudioPhotoPolicy.zoom(5_000_000,4_000_000,true)==1.12f);
  check(StudioPhotoPolicy.zoom(-1,4_000_000,false)==1.12f);
  check(StudioPhotoPolicy.zoom(4_000_001,4_000_000,false)==1f);
  check(StudioPhotoPolicy.zoom(2_000_000,4_000_000,true)==StudioPhotoPolicy.zoom(2_000_000,4_000_000,false));
  check(!StudioPhotoPolicy.validSelection(1,1,true));
  check(StudioPhotoPolicy.validSelection(4,1,true));
  check(!StudioPhotoPolicy.validSelection(4,1,false));
  check(!StudioPhotoPolicy.validSelection(5,4,true));
  check(!StudioPhotoPolicy.validSelection(2,0,true));
  for(int n=2;n<=4;n++){
   var tiles=StudioPhotoPolicy.tiles(n);
   check(tiles.length==n);
   for(int i=0;i<n;i++){
    var tile=tiles[i];
    check(tile.left()>=0&&tile.top()>=0&&tile.right()<=1280&&tile.bottom()<=720);
    check(tile.right()>tile.left()&&tile.bottom()>tile.top());
    for(int j=0;j<i;j++){
     var prior=tiles[j];
     check(prior.right()<=tile.left()||tile.right()<=prior.left()||prior.bottom()<=tile.top()||tile.bottom()<=prior.top());
    }
   }
  }
  var a=StudioPhotoPolicy.layers(-100,4_000_000);
  var b=StudioPhotoPolicy.layers(2_000_000,4_000_000);
  var c=StudioPhotoPolicy.layers(5_000_000,4_000_000);
  check(a.rearX()>b.rearX()&&b.rearX()>c.rearX());
  check(a.frontX()<b.frontX()&&b.frontX()<c.frontX());
  check(a.rearScale()>1f&&c.rearScale()>1f&&c.frontScale()<1f);
  check(c.equals(StudioPhotoPolicy.layers(4_000_000,4_000_000)));
  System.out.println("PHOTO IMPORT POLICY PASS");
 }
 private static void reject(int w,int h){try{StudioPhotoPolicy.dimensions(w,h);throw new AssertionError();}catch(IllegalArgumentException expected){}}
 private static void check(boolean yes){if(!yes)throw new AssertionError();}
}
