package com.andrikmetal.eyelocal;

final class CreativeAtmosphereSpec {
 static final int OFF=0,EYE=1,PARTICLES=2,HAZE=3,ENERGY=4,VHS=5,ELAPSED=6,COUNTDOWN=7,ALBUM=8;
 private static final String[] MODES={"Без атмосферы","Пульсирующий глаз","Искры","Дымка","Неоновые волны","VHS · строки и ореол","Таймер · прошло","Таймер · осталось","Обложка альбома · винил"};
 private static final String[] COLORS={"Бирюза","Золото","Красный","Фиолетовый"};
 private static final String[] STRENGTHS={"Мягко","Средне","Сильно"};
 private static final int[] RGB={0x69e9ea,0xffbb5b,0xff5874,0xb997ff};
 record Config(int mode,int color,int strength,int speed,boolean reverse){
  Config(int mode,int color,int strength){this(mode,color,strength,1,false);}
  Config{
   mode=safe(mode,MODES.length,OFF);
   color=safe(color,COLORS.length,0);
   strength=safe(strength,STRENGTHS.length,1);speed=safe(speed,3,1);
  }
  boolean enabled(){return mode!=OFF;}
 }
 record Pose(float x,float y,float zoom,float alpha,float rotation){}
 static String[] modes(){return MODES.clone();}
 static String[] colors(){return COLORS.clone();}
 static String[] strengths(){return STRENGTHS.clone();}
 static int color(Config config,int alpha){return (alpha<<24)|RGB[config.color()];}
 static Pose pose(Config config,long timeUs){
  if(!config.enabled())return new Pose(0,0,1,0,0);
  long time=phaseTime(config,timeUs);
  float phase=(float)((time%8_000_000L)/8_000_000d*Math.PI*2);
  float x=(float)Math.sin(phase), y=(float)Math.sin(phase+.9), slow=(float)Math.cos(phase);
  float pulse=(float)(.5+.5*Math.sin((time%2_500_000L)/2_500_000d*Math.PI*2));
  float strength=.42f+.18f*config.strength();
  return switch(config.mode()){
   case EYE->new Pose(x*.015f,y*.018f+.36f,1f+pulse*.11f,strength*(.78f+pulse*.22f),0);
   case PARTICLES->new Pose(x*.045f,y*.035f,1f+slow*.035f,strength*(.85f+pulse*.15f),x*2f);
   case HAZE->new Pose(x*.048f,y*.040f,1.015f+slow*.03f,strength*(.90f+pulse*.10f),x*1.1f);
   case ENERGY->new Pose(x*.028f,y*.022f,1f+slow*.04f,strength*(.79f+pulse*.21f),x*2.7f);
   case ALBUM->new Pose(.11f,-.04f,1f+pulse*.025f,strength, (time%12_000_000L)*.00003f);
   case VHS->new Pose(x*.012f,y*.027f,1.08f,strength*(.89f+pulse*.11f),0);
   case ELAPSED,COUNTDOWN->new Pose(.72f,.83f,1f,.75f+config.strength()*.10f,0);
   default->new Pose(0,0,1,0,0);
  };
 }
 static long phaseTime(Config c,long timeUs){
  long t=Math.max(0,Math.min(timeUs,MontagePolicy.MAX_MS*1000));
  long scaled=c.speed()==0?t*3/5:c.speed()==2?t*8/5:t;
  // 120 seconds is divisible by every cyclic motion period (2.5/7.5/8/12).
  return c.reverse()?120_000_000L-(scaled%120_000_000L):scaled;
 }
 static boolean timer(int mode){return mode==ELAPSED||mode==COUNTDOWN;}
 static long timerSeconds(Config config,long timeUs,long durationMs){
  long elapsed=Math.max(0,timeUs)/1000L;
  long milliseconds=config.mode()==COUNTDOWN?Math.max(0,durationMs-Math.min(elapsed,durationMs)):elapsed;
  long seconds=milliseconds/1000L;
  if(config.mode()==COUNTDOWN&&milliseconds%1000L!=0)seconds++;
  return Math.min(3599,seconds);
 }
 static char[] digits(long seconds){
  int value=(int)Math.max(0,Math.min(3599,seconds));
  int minutes=value/60, withinMinute=value%60;
  return new char[]{(char)('0'+minutes/10),(char)('0'+minutes%10),':',(char)('0'+withinMinute/10),(char)('0'+withinMinute%10)};
 }
 static float trackingY(long timeUs){return .94f-1.88f*(Math.max(0,timeUs)%7_500_000L)/7_500_000f;}
 static float trackingAlpha(Config config,long timeUs){
  float t=1-Math.abs(trackingY(timeUs))/.94f;
  return Math.max(0,Math.min(1,t*5))*(.32f+config.strength()*.12f);
 }
 private static int safe(int n,int length,int fallback){return n>=0&&n<length?n:fallback;}
}
