package com.andrikmetal.eyelocal;
import java.util.ArrayList;
import java.util.List;

public final class SubtitlePolicyTest {
 public static void main(String[] args){
  var words=List.of(new SubtitlePolicy.Word("hello",100,500),new SubtitlePolicy.Word("world",570,990),
    new SubtitlePolicy.Word("привет",2000,2350),new SubtitlePolicy.Word("мир",2450,2670));
  var first=SubtitlePolicy.cues(words,1500,100,3000,9000);
  check(first.size()==2&&first.get(0).text().equals("hello world")&&first.get(1).text().equals("привет мир"));
  check(first.get(0).from()==1600&&first.get(1).from()==3500&&first.get(0).to()<first.get(1).from()&&first.get(0).look()==1);
  var fast=SubtitlePolicy.cues(words,1200,200,3000,2700);
  check(fast.get(0).from()==1250&&fast.get(1).from()==2200&&fast.get(1).to()<=2700);
  var keep=TitleTrackPolicy.checked("Outro",6000,7000,0,9000);
  var stale=TitleTrackPolicy.checked("Old",2500,3000,0,9000);
  check(SubtitlePolicy.replace(List.of(stale,keep),first,1500,4500).equals(List.of(first.get(0),first.get(1),keep)));
  var many=new ArrayList<SubtitlePolicy.Word>();
  for(int n=0;n<40;n++)many.add(new SubtitlePolicy.Word("testing",n*1000,n*1000+420));
  check(SubtitlePolicy.cues(many,0,100,45_000,45_000).size()==40);
  System.out.println("SUBTITLE POLICY PASS");
 }
 private static void check(boolean yes){if(!yes)throw new AssertionError();}
}
