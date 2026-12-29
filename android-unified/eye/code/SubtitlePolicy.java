package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

/** Group timestamped offline ASR output without guessing word timing from plain text. */
final class SubtitlePolicy {
 record Word(String text,long from,long to){}
 static List<TitleTrackPolicy.Cue> cues(List<Word> words,long offset,int rate,long sourceLength,long total){
  ArrayList<TitleTrackPolicy.Cue> out=new ArrayList<>();
  StringBuilder line=new StringBuilder();long start=0,end=0,previousEnd=0;
  for(Word w:words){
   String text=w.text==null?"":w.text.strip();
   if(text.isEmpty()||text.length()>45||text.codePoints().anyMatch(Character::isISOControl)||w.from<0||w.to<=w.from||w.from>=sourceLength)continue;
   long a=offset+Math.round(w.from*100.0/rate),b=Math.min(total,offset+Math.round(Math.min(w.to,sourceLength)*100.0/rate));
   if(a<previousEnd||a>=b)continue;
   if(line.length()>0&&(a-end>450||a-start>2800||line.length()+1+text.length()>42)){
    add(out,line,start,end,a);
    line.setLength(0);
   }
   if(line.length()==0)start=a;
   else line.append(' ');
   line.append(text);end=b;previousEnd=b;
  }
  long sourceEnd=Math.min(total,offset+Math.round(sourceLength*100.0/rate));
  if(line.length()>0)add(out,line,start,end,sourceEnd);
  return List.copyOf(out);
 }
 private static void add(ArrayList<TitleTrackPolicy.Cue> out,StringBuilder line,long a,long b,long limit){
  long to=Math.min(limit,Math.max(a+MontagePolicy.MIN_MS,b+100));
  if(to-a>=MontagePolicy.MIN_MS){
   if(out.size()>=TitleTrackPolicy.CAP)throw new IllegalArgumentException("Слишком много фраз. Выбери более короткий фрагмент.");
   out.add(TitleTrackPolicy.checked(line.toString(),a,to,0,MontagePolicy.MAX_MS,0,1,1,0,0,0,1));
  }
 }
 static List<TitleTrackPolicy.Cue> replace(List<TitleTrackPolicy.Cue> existing,List<TitleTrackPolicy.Cue> fresh,long start,long end){
  List<TitleTrackPolicy.Cue> out=existing.stream().filter(c->c.to()<=start||c.from()>=end).collect(java.util.stream.Collectors.toUnmodifiableList());
  for(var c:fresh)out=TitleTrackPolicy.edit(out,null,c);
  return out;
 }
}
