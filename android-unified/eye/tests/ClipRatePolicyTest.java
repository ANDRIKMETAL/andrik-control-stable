package com.andrikmetal.eyelocal;

import java.util.List;

public final class ClipRatePolicyTest {
 public static void main(String[] args){
  check(ClipRatePolicy.duration(6000,50)==12000);
  check(ClipRatePolicy.duration(6000,75)==8000);
  check(ClipRatePolicy.duration(6000,125)==4800);
  check(ClipRatePolicy.sourceOffset(2000,150)==3000);
  check(!ClipRatePolicy.valid(699,200)&&ClipRatePolicy.valid(700,200));
  check(ClipRatePolicy.maxSource(50)==300000&&!ClipRatePolicy.valid(300001,50));
  check(ClipRatePolicy.sanitize(999)==100);
  var range=TimelineDragPolicy.trim(3200,new TimelineDragPolicy.Range(1000,2500),true,2499,200);
  check(range.from()==1800&&range.to()==2500);
  var first=new TimelinePolicy.Input(10000,500,4500,1280,720,0,0,true,50);
  var second=new TimelinePolicy.Input(8000,2000,5000,1280,720,0,0,true,150);
  TimelinePolicy.Plan plan=TimelinePolicy.plan(List.of(first,second),0,720,true,12_000_000);
  check(plan.durationMs()==10_000&&plan.musicEndMs()==10_000&&!plan.loopMusic());
  var cue=AccentPolicy.locate(List.of(8000L,2000L),9000);
  check(cue.clip()==1&&ClipRatePolicy.sourceOffset(cue.offset(),150)==1500);
  check(ProjectPreviewPolicy.cuts(List.of(8000L,2000L)).equals(List.of(0L,8000L,10000L)));
  System.out.println("CLIP RATE POLICY PASS");
 }
 private static void check(boolean yes){if(!yes)throw new AssertionError();}
}
