package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class TitleTrackPolicy {
 static final int CAP=320, LYRIC_CAP=8, TEXT_LIMIT=140;
 record Cue(String text,int from,int to,int position,int motion,int speed,int strength,int direction,int color,int font,int look){}
 static String[] positions(){return new String[]{"Снизу","По центру","Сверху"};}
 static Cue checked(String raw,long from,long to,int position,long total){
  return checked(raw,from,to,position,total,0,1,1,0,0);
 }
 static Cue checked(String raw,long from,long to,int position,long total,int motion,int speed,int strength,int direction,int color){
  return checked(raw,from,to,position,total,motion,speed,strength,direction,color,0,0);
 }
 static Cue checked(String raw,long from,long to,int position,long total,int motion,int speed,int strength,int direction,int color,int font,int look){
  String text=raw==null?"":Compat166.strip(raw);
  if(text.isEmpty()||text.length()>TEXT_LIMIT||Compat166.lines(text).count()>3||
     text.codePoints().anyMatch(c->c!='\n'&&(Character.isISOControl(c)||c==0x2028||c==0x2029)))
   throw new IllegalArgumentException("Напиши до 140 символов, максимум три строки.");
  if(from<0||to-from<MontagePolicy.MIN_MS||to>Math.min(total,MontagePolicy.MAX_MS))
   throw new IllegalArgumentException("Титр должен быть внутри проекта и длиться не меньше 0,35 с.");
  if(position<0||position>=3)throw new IllegalArgumentException("Выбери положение текста.");
  return new Cue(text,(int)from,(int)to,position,TitleMotion.safe(motion,TitleMotion.MAX_STYLE,0),
   TitleMotion.safe(speed,2,1),TitleMotion.safe(strength,2,1),TitleMotion.safe(direction,3,0),TitleMotion.safe(color,3,0),TitleMotion.safe(font,4,0),TitleMotion.safe(look,4,0));
 }
 static List<Cue> edit(List<Cue> existing,Cue prior,Cue next){
  ArrayList<Cue> copy=new ArrayList<>(existing);
  if(prior!=null&&!copy.remove(prior))throw new IllegalArgumentException("Этот титр больше не в проекте.");
  if(next!=null){
   if(copy.size()>=CAP)throw new IllegalArgumentException("В проекте уже 320 титров.");
   for(Cue cue:copy)if(next.from<cue.to&&cue.from<next.to)throw new IllegalArgumentException("Титры не должны перекрывать друг друга.");
   copy.add(next);
  }
  copy.sort(Comparator.comparingInt(Cue::from));
  return List.copyOf(copy);
 }
 static Cue active(List<Cue> cues,long timeUs){
  if(timeUs<0)return null;
  for(Cue cue:cues){
   if(timeUs<cue.from*1000L)return null;
   if(timeUs<cue.to*1000L)return cue;
  }
  return null;
 }
 static long suggestion(List<Cue> cues,long total,long minimum){
  long at=0;
  for(Cue cue:cues){
   if(cue.from-at>=minimum&&at+minimum<=total)return at;
   at=Math.max(at,cue.to);
  }
  return total-at>=minimum?at:-1;
 }
 static long suggestedEnd(List<Cue> cues,long at,long total){
  long end=Math.min(total,at+3000);
  for(Cue cue:cues)if(cue.from>=at){end=Math.min(end,cue.from);break;}
  return end;
 }
}
