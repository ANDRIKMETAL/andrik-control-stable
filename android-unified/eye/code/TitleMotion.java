package com.andrikmetal.eyelocal;

final class TitleMotion {
 static final int NONE=0, FADE=1, SLIDE=2, PULSE=3, GROW=4, GLITCH=5, SWEEP=6, WORD_REVEAL=7, TYPEWRITER=8, GLASS_CARD=9, END_CARD=10;
 static final int MAX_STYLE=END_CARD;
 private static final long[] RAMPS={650000,400000,230000}, PERIODS={1900000,1250000,800000},
   REVEAL_TIMES={3000000,2100000,1300000};
 private static final int[] COLORS={0xff78eadb,0xfff3c54e,0xffff6d76,0xffe6ecff};
 private static final String[] STYLES={"Без анимации","Плавное появление","Въезд","Пульс",
   "Масштабирование","Глитч","Световой акцент","По словам","Печатная машинка","Стеклянная карточка","Финальная карточка"};
 private static final Pose IDLE=new Pose(1,1,0,0);
 record Pose(float alpha,float scale,float x,float y){}
 static String[] styles(){return STYLES.clone();}
 static String style(int index){return STYLES[safe(index,MAX_STYLE,NONE)];}
 static String[] speedLabels(){return new String[]{"Медленно","Обычно","Быстро"};}
 static String[] strengthLabels(){return new String[]{"Мягко","Средне","Сильно"};}
 static String[] directions(){return new String[]{"Снизу","Слева","Справа","Сверху"};}
 static String[] colors(){return new String[]{"Бирюза","Золото","Красный","Лёд"};}
 static int color(int index){return COLORS[safe(index,COLORS.length-1,0)];}
 static int safe(int n,int max,int fallback){return n>=0&&n<=max?n:fallback;}
 static boolean needsReveal(int motion){return motion==WORD_REVEAL||motion==TYPEWRITER;}
 static Pose pose(TitleTrackPolicy.Cue cue,long timeUs){
  if(cue.motion()==NONE)return IDLE;
  long span=span(cue), elapsed=elapsed(cue,timeUs), remain=span-elapsed;
  long ramp=Math.min(span/3, RAMPS[cue.speed()]);
  float ease=smooth(Math.min(elapsed,remain)/(double)Math.max(1,ramp));
  float amount=(cue.strength()+1)*.05f;
  return switch(cue.motion()){
   case FADE->ease==1?IDLE:new Pose(ease,1-(1-ease)*amount,0,0);
   case SLIDE->{
    float d=(1-ease)*amount;
    yield ease==1?IDLE:switch(cue.direction()){
     case 1->new Pose(ease,1,-d,0);
     case 2->new Pose(ease,1,d,0);
     case 3->new Pose(ease,1,0,d);
     default->new Pose(ease,1,0,-d);
    };
   }
   case PULSE->{
    float pulse=(float)(.5-.5*Math.cos(2*Math.PI*elapsed/PERIODS[cue.speed()]));
    yield new Pose(ease,1+pulse*amount*.55f,0,0);
   }
   case GROW->ease==1?IDLE:new Pose(ease,1-(1-ease)*(.16f+amount),0,0);
   case GLITCH->{
    // Deterministic short bursts. Preview seeks and MP4 renders agree at equal timestamps.
    long period=PERIODS[cue.speed()], tick=elapsed/38000L;
    long phase=elapsed%period;
    if(phase>=Math.min(period/5,165000L))yield ease==1?IDLE:new Pose(ease,1,0,0);
    int index=(int)(((tick*5+tick/3*3)%11)-5);
    float x=index/5f*amount*.20f;
    float y=(tick%2==0?1:-1)*amount*.06f;
    // Keep opacity readable except for the normal entry/exit fade.
    yield new Pose(ease*(tick%3==1?.84f:1),1.01f,x,y);
   }
   case GLASS_CARD->ease==1?IDLE:new Pose(ease,1-(1-ease)*amount,0,-(1-ease)*.055f);
   case END_CARD->ease==1?IDLE:new Pose(ease,1+(1-ease)*(amount+.05f),0,0);
   case SWEEP,WORD_REVEAL,TYPEWRITER->ease==1?IDLE:new Pose(ease,1,0,0);
   default->IDLE;
  };
 }
 static long span(TitleTrackPolicy.Cue cue){return (cue.to()-cue.from())*1000L;}
 static long elapsed(TitleTrackPolicy.Cue cue,long timeUs){return Math.max(0,Math.min(span(cue),timeUs-cue.from()*1000L));}
 static int revealStep(TitleTrackPolicy.Cue cue,long timeUs,int steps){
  if(steps<=0)return 0;
  long elapsed=elapsed(cue,timeUs);
  long duration=Math.max(1,Math.min(span(cue)*3/4,REVEAL_TIMES[cue.speed()]));
  return (int)Math.min(steps,elapsed*steps/duration);
 }
 static float sweepX(TitleTrackPolicy.Cue cue,long timeUs){
  long span=span(cue), elapsed=elapsed(cue,timeUs), limit=Math.max(1,Math.min(span,REVEAL_TIMES[cue.speed()]));
  float t=smooth(elapsed/(double)limit);
  return cue.direction()==1 ? .33f-.66f*t : -.33f+.66f*t;
 }
 static float sweepAlpha(TitleTrackPolicy.Cue cue,long timeUs){
  long elapsed=elapsed(cue,timeUs),limit=Math.max(1,Math.min(span(cue),REVEAL_TIMES[cue.speed()]));
  double t=elapsed/(double)limit;
  return t>=1?0f:smooth(Math.min(t,1-t)*7)*(.48f+cue.strength()*.16f);
 }
 private static float smooth(double v){
  double t=Math.min(1,Math.max(0,v));return (float)(t*t*(3-2*t));
 }
}
