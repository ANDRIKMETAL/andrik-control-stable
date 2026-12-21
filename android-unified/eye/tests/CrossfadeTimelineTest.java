package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

public final class CrossfadeTimelineTest {
 private static void check(boolean value){if(!value)throw new AssertionError();}
 private static MontageTransitions.Settings fade(int ms){return new MontageTransitions.Settings(MontageTransitions.CROSSFADE,ms,100);}
 public static void main(String[] args){
  var cut=MontageTransitions.Settings.DEFAULT;
  var old=CrossfadeTimeline.plan(List.of(2400L,3000L,1700L),List.of(cut,cut));
  check(!old.active()&&old.cuts().equals(List.of(0L,2400L,5400L,7100L)));
  var mix=CrossfadeTimeline.plan(List.of(2400L,3000L,1700L),List.of(fade(750),fade(550)));
  check(mix.active()&&mix.cuts().equals(List.of(0L,1650L,4100L,5800L)));
  check(mix.visible().equals(List.of(1650L,2450L,1700L))&&mix.head(1)==750&&mix.tail(1)==550);
  check(mix.inOverlap(1650)&&mix.inOverlap(2399)&&!mix.inOverlap(2400)&&!mix.inOverlap(1649));
  check(mix.joins().get(1).incoming()==2&&mix.joins().get(1).endMs()==4650);
  var shorts=CrossfadeTimeline.plan(List.of(675L,690L,720L),List.of(fade(1200),fade(1200)));
  check(shorts.joins().size()==2&&shorts.head(1)+shorts.tail(1)<=690-MontagePolicy.MIN_MS);
  check(shorts.head(1)==162&&shorts.tail(1)==170);
  check(!CrossfadeTimeline.plan(List.of(450L,5000L),List.of(fade(750))).active());
  var base=new TimelinePolicy.Plan(7100,1280,720,true,false,true,0);
  var plan=mix.adjust(base,true,6000000);
  check(plan.durationMs()==5800&&!plan.loopMusic()&&plan.musicEndMs()==5800&&plan.width()==1280);
  check(mix.adjust(base,true,3000000).loopMusic());
  check(CrossfadeTimeline.incomingAlpha(-1,500)==0f);
  check(CrossfadeTimeline.incomingAlpha(125,500)==.25f);
  check(CrossfadeTimeline.incomingAlpha(250,500)==.5f);
  check(CrossfadeTimeline.incomingAlpha(1000,500)==1f);
  check(!MontageTransitions.plan(List.of(2000L,2000L),List.of(fade(500))).active());
  // Each transition frame and solo fragment together cover exactly the new project.
  var random=new java.util.Random(132);
  for(int n=0;n<1000;n++){
   int count=2+random.nextInt(11);
   var lengths=new ArrayList<Long>();var joins=new ArrayList<MontageTransitions.Settings>();
   for(int i=0;i<count;i++){lengths.add(350L+random.nextInt(9000));if(i>0)joins.add(random.nextBoolean()?cut:fade(random.nextInt(1201)));}
   var edit=CrossfadeTimeline.plan(lengths,joins);
   long at=0;
   for(int i=0;i<count;i++){
    long solo=lengths.get(i)-edit.head(i)-edit.tail(i);
    check(solo>=MontagePolicy.MIN_MS&&at==edit.starts().get(i)+edit.head(i));
    at+=solo+edit.tail(i);
   }
   check(at==edit.totalMs());
  }
  System.out.println("CrossfadeTimelineTest OK: true overlap, duration/audio adjustment, compatibility, 1000 timelines");
 }
}
