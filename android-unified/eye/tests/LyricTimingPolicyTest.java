package com.andrikmetal.eyelocal;
import java.util.List;

final class LyricTimingPolicyTest {
 public static void main(String[] args){
  var first=TitleTrackPolicy.checked("Раз",0,2500,2,5000,2,2,2,2,2);
  var second=TitleTrackPolicy.checked("Два",2500,5000,0,5000);
  require(new LyricTimingPolicy(List.of(first,second),5000,true).result().equals(List.of(first,second)));
  var track=new LyricTimingPolicy(List.of(first,second),5000);
  reject(track,"начала");
  track.start(0,480);track.end(0,780);
  reject(track,"0,35");
  track.end(0,1300);track.start(1,1200);track.end(1,4999);
  reject(track,"пересекает");
  track.start(1,1300);
  var cues=track.result();
  require(cues.get(0).from()==480&&cues.get(0).to()==1300&&cues.get(0).position()==2);
  require(cues.get(0).motion()==2&&cues.get(0).speed()==2&&cues.get(0).strength()==2&&cues.get(0).direction()==2&&cues.get(0).color()==2);
  require(cues.get(1).from()==1300&&cues.get(1).to()==5000);
  require(track.active(479)==-1&&track.active(480)==0&&track.active(1300)==1&&track.active(5000)==-1);
  require(TitleTrackPolicy.active(cues,1_300_000).equals(cues.get(1)));
  track.start(0,-11); require(track.from(0)==0&&cues.get(0).from()==480);
  System.out.println("LyricTimingPolicyTest passed");
 }
 private static void reject(LyricTimingPolicy p,String contains){
  try{p.result();throw new AssertionError();}
  catch(IllegalArgumentException ex){
   String actual=ex.getMessage();
   if(!actual.contains(contains)&&!(contains.equals("начала")&&actual.contains("начало")))throw new AssertionError(actual);
  }
 }
 private static void require(boolean result){if(!result)throw new AssertionError();}
}
