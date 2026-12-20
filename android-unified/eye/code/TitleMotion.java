package com.andrikmetal.eyelocal;

final class TitleMotion {
 static final int NONE=0, FADE=1, SLIDE=2, PULSE=3;
 private static final long[] RAMPS={650000,400000,230000}, PERIODS={1900000,1250000,800000};
 private static final int[] COLORS={0xff78eadb,0xfff3c54e,0xffff6d76,0xffe6ecff};
 record Pose(float alpha,float scale,float x,float y){}
 static String[] styles(){return new String[]{"Без анимации","Плавное появление","Въезд","Пульс"};}
 static String[] speedLabels(){return new String[]{"Медленно","Обычно","Быстро"};}
 static String[] strengthLabels(){return new String[]{"Мягко","Средне","Сильно"};}
 static String[] directions(){return new String[]{"Снизу","Слева","Справа","Сверху"};}
 static String[] colors(){return new String[]{"Бирюза","Золото","Красный","Лёд"};}
 static int color(int index){return COLORS[index];}
 static int safe(int n,int max,int fallback){return n>=0&&n<=max?n:fallback;}
 static Pose pose(TitleTrackPolicy.Cue cue,long timeUs){
  if(cue.motion()==NONE)return new Pose(1,1,0,0);
  long span=(cue.to()-cue.from())*1000L;
  long elapsed=Math.max(0,Math.min(span,timeUs-cue.from()*1000L));
  long ramp=Math.min(span/3, RAMPS[cue.speed()]);
  double t=Math.min(1,Math.min(elapsed,span-elapsed)/(double)Math.max(1,ramp));
  float ease=(float)(t*t*(3-2*t));
  float amount=(cue.strength()+1)*.05f;
  if(cue.motion()==FADE)return new Pose(ease,1-(1-ease)*amount,0,0);
  if(cue.motion()==SLIDE){
   float d=(1-ease)*amount;
   return switch(cue.direction()){
    case 1->new Pose(ease,1,-d,0);
    case 2->new Pose(ease,1,d,0);
    case 3->new Pose(ease,1,0,d);
    default->new Pose(ease,1,0,-d);
   };
  }
  long period=PERIODS[cue.speed()];
  float pulse=(float)(.5-.5*Math.cos(2*Math.PI*elapsed/period));
  return new Pose(ease,1+pulse*amount*.55f,0,0);
 }
}
