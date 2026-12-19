package com.andrikmetal.eyelocal;

import java.util.List;

public final class TitleTrackPolicyTest {
 public static void main(String[] args){
  var first=new TimelinePolicy.Input(10000,500,4500,1280,720,0,0,true,50);
  var second=new TimelinePolicy.Input(8000,2000,5000,1280,720,0,0,true,150);
  long total=TimelinePolicy.plan(List.of(first,second),0,720,false,0).durationMs();
  check(total==10000);
  var intro=TitleTrackPolicy.checked(" Андрик ",1000,2200,0,total);
  var next=TitleTrackPolicy.checked("Лира\nНа крыше",7950,9000,2,total);
  var cues=TitleTrackPolicy.edit(TitleTrackPolicy.edit(List.of(),null,next),null,intro);
  check(cues.equals(List.of(intro,next)));
  check(intro.text().equals("Андрик"));
  check(TitleTrackPolicy.active(cues,999999)==null);
  check(TitleTrackPolicy.active(cues,1000000).equals(intro));
  check(TitleTrackPolicy.active(cues,2200000)==null);
  check(TitleTrackPolicy.active(cues,8000000).equals(next));
  check(TitleTrackPolicy.active(cues,8999999).equals(next)&&TitleTrackPolicy.active(cues,9000000)==null);
  check(TitleTrackPolicy.suggestion(cues,total,350)==0);
  check(TitleTrackPolicy.suggestedEnd(cues,0,total)==1000);
  check(TitleTrackPolicy.edit(cues,intro,null).equals(List.of(next)));
  reject(()->TitleTrackPolicy.checked("X",9651,10000,0,total));
  reject(()->TitleTrackPolicy.checked("X",9620,10001,0,total));
  reject(()->TitleTrackPolicy.checked("X\na\nb\nc",1000,2000,0,total));
  reject(()->TitleTrackPolicy.edit(cues,null,TitleTrackPolicy.checked("X",2000,2400,0,total)));
  System.out.println("TITLE TRACK POLICY PASS");
 }
 private static void reject(Runnable r){try{r.run();throw new AssertionError();}catch(IllegalArgumentException expected){}}
 private static void check(boolean yes){if(!yes)throw new AssertionError();}
}
