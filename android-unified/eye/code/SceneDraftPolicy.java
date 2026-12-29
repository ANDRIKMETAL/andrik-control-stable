package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

/** Pure planner: scene metadata and template cues never edit or generate source media. */
final class SceneDraftPolicy {
 static final int NAME_LIMIT=48, NOTE_LIMIT=320;
 static String name(String raw){return validate(raw,NAME_LIMIT,false);}
 static String note(String raw){return validate(raw,NOTE_LIMIT,true);}
 private static String validate(String raw,int limit,boolean lines){
  String value=raw==null?"":raw.strip();
  if(value.length()>limit||value.codePoints().anyMatch(c->(Character.isISOControl(c)&&!(lines&&c=='\n'))||c==0x2028||c==0x2029))
   throw new IllegalArgumentException("Проверь текст сцены: максимум "+limit+" символов.");
  return value;
 }
 static String modelLines(String raw){
  List<String> lines=(raw==null?"":raw).lines().map(String::strip).filter(s->!s.isEmpty()).collect(java.util.stream.Collectors.toUnmodifiableList());
  if(lines.size()!=4||lines.stream().anyMatch(s->s.length()>60||s.startsWith("```")||s.startsWith("#")
      ||s.startsWith("- ")||s.matches("^[0-9]{1,2}[.):].*")))
   throw new IllegalArgumentException("Не получены четыре короткие строки. Попробуй другое описание или введи текст вручную.");
  return String.join("\n",lines);
 }
 static List<TitleTrackPolicy.Cue> distribute(String raw,long total,int motion){
  if(raw==null||raw.length()>2048)throw new IllegalArgumentException("Вставь до 8 строк титров.");
  List<String> lines=raw.lines().map(String::strip).filter(s->!s.isEmpty()).collect(java.util.stream.Collectors.toUnmodifiableList());
  if(lines.isEmpty()||lines.size()>TitleTrackPolicy.LYRIC_CAP)
   throw new IllegalArgumentException("Нужно от 1 до 8 непустых строк.");
  if(total>MontagePolicy.MAX_MS||total<lines.size()*MontagePolicy.MIN_MS)
   throw new IllegalArgumentException("Не хватает времени: каждой строке нужно не меньше 0,35 с.");
  ArrayList<TitleTrackPolicy.Cue> result=new ArrayList<>(lines.size());
  for(int i=0;i<lines.size();i++)result.add(TitleTrackPolicy.checked(lines.get(i),total*i/lines.size(),total*(i+1)/lines.size(),
   0,total,motion,1,1,0,0));
  return List.copyOf(result);
 }
}
