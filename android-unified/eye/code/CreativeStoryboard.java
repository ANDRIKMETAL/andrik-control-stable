package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

/** Pure offline plan. Only source indices can refer to user media. No model can return a URI. */
final class CreativeStoryboard {
 enum Mode {
  BRIEF("Видео по описанию",2,4,1),
  SCRIPT("Видео по сценарию",2,6,0),
  SONG("Клип по тексту песни",2,6,1),
  LYRICS("Lyric Video",2,8,1),
  VISUALIZER("Музыкальный визуализатор",2,4,3),
  TRAILER("Трейлер альбома",2,5,2),
  SHORT("Shorts и Reels",1,5,2),
  AD("Рекламный ролик",2,4,2),
  SLIDES("Анимированная презентация",2,6,1);
  final String label;final int aspect,scenes,motion;
  Mode(String l,int a,int s,int m){label=l;aspect=a;scenes=s;motion=m;}
 }
 record Source(long length,int rate,boolean locked,String title,String note){}
 record BeatLine(String section,String action){}
 record Piece(int source,long offset,long length,String name,String note,String caption,int motion){}
 record Plan(Mode mode,int aspect,long length,List<Piece> pieces,int variant){}
 static final int MAX_OPTIONS=3;
 private static final long MIN=MontagePolicy.MIN_MS;
 private static final String[] CAM={"общий план","средний боковой план","крупный план","плавный отъезд","деталь","низкий ракурс"};
 static Plan build(List<Source> media,String raw,long desired,int aspect,int pace,int variant,Mode mode,BeatGrid.Grid beat,long musicDelay){
  if(media.isEmpty()||media.size()>12)throw new IllegalArgumentException("Добавь от одного до 12 видео.");
  if(desired<MIN||desired>MontagePolicy.MAX_MS||aspect<1||aspect>3||pace<0||pace>2||variant<0||variant>=MAX_OPTIONS)
   throw new IllegalArgumentException("Проверь длительность, формат и темп.");
  List<BeatLine> text=lines(raw);
  if(text.isEmpty()&&mode!=Mode.VISUALIZER)
   throw new IllegalArgumentException("Напиши описание, сценарий или текст песни.");
  long capacity=0;
  for(Source s:media){
   if(s.length()<MIN||s.length()>MontagePolicy.MAX_MS||!ClipRatePolicy.valid(ClipRatePolicy.sourceOffset(s.length(),s.rate()),s.rate()))
    throw new IllegalArgumentException("Проверь границы исходных клипов.");
   capacity+=s.length();
  }
  long length=Math.min(desired,capacity);
  long step=pace==0?2800:pace==1?4600:7200;
  int wanted=(int)Math.max(media.size(),Math.min(12,Math.max(mode.scenes,(length+step-1)/step)));
  ArrayList<Piece> pieces=new ArrayList<>();
  // Each locked scene remains in the same relative order and may not be shortened or rewritten.
  long locked=media.stream().filter(Source::locked).mapToLong(Source::length).sum();
  if(locked>length)throw new IllegalArgumentException("Закреплённые сцены длиннее выбранной длительности.");
  List<Long> points=BeatGrid.points(beat,musicDelay,length+1);
  long toUse=length-locked;
  int unlocked=(int)media.stream().filter(s->!s.locked()).count();
  long pos=0;boolean preserveOrder=media.stream().anyMatch(Source::locked);
  for(int n=0;n<media.size();n++){
   int idx=preserveOrder?n:(n+variant)%media.size();
   Source src=media.get(idx);
   long portion=src.length();
   if(!src.locked()){
    long fair=(toUse+unlocked-1)/unlocked;
    long remaining=0;
    for(int k=n+1;k<media.size();k++){
     Source other=media.get(preserveOrder?k:(k+variant)%media.size());
     if(!other.locked())remaining+=other.length();
    }
    portion=Math.min(portion,Math.max(fair,toUse-remaining));
    if(portion<MIN)portion=toUse>=MIN?Math.min(src.length(),toUse):0;
    toUse-=portion;
    unlocked--;
   }
   if(portion<MIN)continue;
   long start=src.locked()?0:Math.min(src.length()-portion,(src.length()-portion)*variant/2);
   int room=12-pieces.size()-(media.size()-n-1);
   int cuts=src.locked()?1:(int)Math.max(1,Math.min(Math.max(1,room),Math.min(wanted/media.size(),portion/MIN)));
   long used=0;
   for(int part=0;part<cuts;part++){
    long edge=portion*(part+1)/cuts;
    if(part!=cuts-1&&beat!=null){
     long snap=BeatGrid.nearest(points,pos+edge-used,220);
     long internal=snap-pos+used;
     if(snap>=0&&internal>=used+MIN&&internal<=portion-(cuts-part-1)*MIN)edge=internal;
    }
    if(edge-used<MIN)continue;
    int index=pieces.size();
    var beatLine=text.isEmpty()?new BeatLine("",""):text.get(Math.min(text.size()-1,index));
    String line=beatLine.action();
    String name=src.locked()?src.title():Compat166.blank(beatLine.section())?name(mode,index):shorten(beatLine.section(),SceneDraftPolicy.NAME_LIMIT);
    String note=src.locked()?src.note():note(mode,index,variant,line);
    boolean show=mode==Mode.LYRICS||mode==Mode.SLIDES||mode==Mode.TRAILER||mode==Mode.AD||mode==Mode.SHORT;
    String caption=show&&!src.locked()&&index<8&&index<text.size()?shorten(line,100):"";
    pieces.add(new Piece(idx,start+used,edge-used,name,note,caption,mode.motion));
    pos+=edge-used;
    used=edge;
   }
  }
  if(pieces.isEmpty()||pos<MIN)throw new IllegalArgumentException("Для выбранной длительности нет читаемых сцен.");
  return new Plan(mode,aspect,pos,List.copyOf(pieces),variant);
 }
 private static List<BeatLine> lines(String raw){
  if(raw==null||Compat166.blank(raw))return List.of();
  if(raw.length()>6000)throw new IllegalArgumentException("Максимум 6000 символов.");
  List<BeatLine> parsed=new ArrayList<>();String section="";
  for(String rawLine:Compat166.lines(Compat166.strip(raw)).collect(Compat166.immutableList())){
   String line=Compat166.strip(rawLine);if(line.isEmpty())continue;
   if(line.startsWith("[")&&line.indexOf(']')>1){
    int close=line.indexOf(']');section=Compat166.strip(line.substring(1,close));
    line=Compat166.strip(line.substring(close+1));if(line.isEmpty())continue;
   }
   parsed.add(new BeatLine(section,line));
   if(parsed.size()==24)break;
  }
  return List.copyOf(parsed);
 }
 static String name(Mode mode,int index){
  String[] names=switch(mode){
   case SONG,LYRICS->new String[]{"Вступление","Куплет","Припев","Инструментал","Бридж","Финал"};
   case TRAILER,AD->new String[]{"Завязка","Главный образ","Детали","Кульминация","Финальная карточка"};
   case SLIDES->new String[]{"Заголовок","Контекст","Идея","Пример","Вывод"};
   case SHORT->new String[]{"Первый кадр","Действие","Деталь","Акцент","Финал"};
   default->new String[]{"Общий план","Действие","Деталь","Развязка"};
  };
  return index<names.length?names[index]:"Сцена "+(index+1);
 }
 static String note(Mode mode,int index,int variant,String line){
  String action=mode==Mode.SONG||mode==Mode.LYRICS?new String[]{"Исполнитель","Сюжет","Группа","Сюжет","Исполнитель","Группа"}[index%6]:"Сцена";
  return shorten(action+" · "+CAM[(index+variant)%CAM.length]+(Compat166.blank(line)?"":"\n"+line),SceneDraftPolicy.NOTE_LIMIT);
 }
 static String shorten(String text,int max){
  String clean=Compat166.strip(text.replaceAll("[\\p{Cc}&&[^\\n]]|[\\u2028\\u2029]"," "));
  if(clean.length()<=max)return clean;
  int end=max-1;if(Character.isHighSurrogate(clean.charAt(end-1)))end--;
  return Compat166.stripTrailing(clean.substring(0,end))+"…";
 }
 static String prompts(Plan plan){
  StringBuilder out=new StringBuilder(plan.mode().label).append(" · ").append(MontagePolicy.seconds(plan.length())).append(" с\n")
   .append("Соотношение кадра: ").append(new String[]{"","9:16","16:9","1:1"}[plan.aspect()]).append('\n');
  long time=0;
  for(Piece s:plan.pieces()){
   long end=time+s.length();
   out.append("\n").append(MontagePolicy.clock(time)).append(" → ").append(MontagePolicy.clock(end))
    .append(" · ").append(Compat166.blank(s.name())?"Сцена":s.name()).append('\n').append(s.note())
    .append("\nПромпт Kling / Flow: используй выбранный референс; сохрани внешность, одежду и свет; ")
    .append(s.note().replace('\n',' ')).append(". Плавное естественное движение. Без надписей, логотипов и водяных знаков.\n");
   time=end;
  }
  return out.toString();
 }
}
