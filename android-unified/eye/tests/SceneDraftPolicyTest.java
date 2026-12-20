package com.andrikmetal.eyelocal;

final class SceneDraftPolicyTest {
 public static void main(String[] args){
  var cues=SceneDraftPolicy.distribute("  Лира\n\nЛес\nФинал  ",1001+100,TitleMotion.SLIDE);
  check(cues.size()==3&&cues.get(0).text().equals("Лира")&&cues.get(2).to()==1101);
  check(cues.get(0).to()==cues.get(1).from()&&cues.get(1).to()==cues.get(2).from());
  check(TitleMotion.pose(cues.get(0),0).alpha()==0);
  check(TitleMotion.pose(cues.get(0),183000).alpha()==1);
  check(TitleMotion.pose(cues.get(0),0).y()<0);
  var slide=TitleTrackPolicy.checked("Кадр",0,2000,1,2000,2,2,2,2,2);
  check(TitleMotion.pose(slide,0).x()>0);
  check(TitleMotion.pose(slide,300000).x()==0);
  check(TitleMotion.pose(slide,2000000).alpha()==0);
  var pulse=TitleTrackPolicy.checked("Кадр",0,2000,0,2000,3,1,1,0,0);
  check(TitleMotion.pose(pulse,625000).scale()>1f);
  var legacy=TitleTrackPolicy.checked("Кадр",0,1000,0,1000);
  check(legacy.motion()==0&&legacy.color()==0&&TitleMotion.pose(legacy,0).alpha()==1);
  check(SceneDraftPolicy.modelLines("A\nB\nC\nD").equals("A\nB\nC\nD"));
  reject(()->SceneDraftPolicy.modelLines("1. A\nB\nC\nD"));
  check(SceneDraftPolicy.note("  Лира\nРека ").equals("Лира\nРека"));
  reject(()->SceneDraftPolicy.name("Лира\nРека"));
  reject(()->SceneDraftPolicy.distribute("A\nB",699,1));
  reject(()->SceneDraftPolicy.distribute("a\nb\nc\nd\ne\nf\ng\nh\ni",10000,1));
  reject(()->SceneDraftPolicy.distribute("x".repeat(141),10000,1));
  check(SceneDraftPolicy.distribute("x",600000,1).get(0).to()==600000);
  reject(()->SceneDraftPolicy.distribute("x",600001,1));
  System.out.println("CREATIVE SCENE & MOTION PASS");
 }
 private static void reject(Runnable r){try{r.run();throw new AssertionError();}catch(IllegalArgumentException expected){}}
 private static void check(boolean yes){if(!yes)throw new AssertionError();}
}
