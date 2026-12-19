package com.andrikmetal.eyelocal;

import java.util.List;

public final class MontageEditorTest {
 private static void verify(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  verify(MontagePolicy.canSplit(0,350,700));
  verify(!MontagePolicy.canSplit(0,349,700));
  verify(!MontagePolicy.canSplit(0,351,700));
  verify(!MontagePolicy.canSplit(0,1000,700));
  verify(!MontagePolicy.canSplit(350,0,500));
  verify(!MontagePolicy.canSplit(-1,500,2000));
  var input=new TimelinePolicy.Input(1000,0,1000,1920,1080,1,1,true);
  var square=TimelinePolicy.plan(List.of(input),MontagePolicy.SQUARE,1080,false,0);
  verify(square.width()==1080&&square.height()==1080&&square.expectedAudio());
  var small=TimelinePolicy.plan(List.of(input),MontagePolicy.SQUARE,720,true,400_000);
  verify(small.width()==720&&small.height()==720&&small.loopMusic());
  var vertical=TimelinePolicy.plan(List.of(input),MontagePolicy.VERTICAL,720,false,0);
  verify(vertical.width()==720&&vertical.height()==1280);
  verify(TimelinePolicy.fadeUs(350_000,350_000)==87_500);
  System.out.println("MONTAGE EDITOR POLICY PASS");
 }
}
