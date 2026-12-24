package com.andrikmetal.eyelocal;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Closed, deterministic planner. A model may propose this grammar, never invoke tools. */
final class EyeAgentPlan {
 enum Framing { AUTO, CENTER, PANORAMA }
 record Plan(int seconds, Framing framing,int panTicks,boolean requireAudio) {
  Plan {
   if(seconds<1||seconds>60||framing==null||panTicks<1||panTicks>12||
      framing!=Framing.PANORAMA&&panTicks!=4)throw new IllegalArgumentException("Invalid plan");
  }
  String description(){return "Последний клип → первые "+seconds+" с → 9:16 · "+
    switch(framing){case AUTO->"авто по композиции";case CENTER->"по центру";case PANORAMA->"панорама "+String.format(Locale.ROOT,"%.2f",panTicks/4.0)+"×";}+
    "\nПроверить видео, длительность и звук → сохранить новую копию."+
    (requireAudio?"\nОбязательно наличие звуковой дорожки.":"\nЕсли исходник без звука, не добавлять звук.");}
 }
 private static final Pattern MAIN=Pattern.compile("^(?:(?:андрик|eye|агент)\u0020)*(?:(?:возьми|найди|выбери|открой) )?(?:(?:последний|последнее) (?:клип|видео|ролик)(?: из (?:выбранной )?папки)? )?(?:и )?(?:сделай|собери|создай|подготовь)? ?(?:вертикальный )?(?:шортс|shorts)(?: на)? ([0-9]{1,2}|[а-я]+(?: [а-я]+)?) (?:секунд[аыу]?|сек|с)(?= |$)(.*)$");
 private static final Pattern PAN=Pattern.compile("^(?:и )?(?:(?:добавь|включи|сделай) )?(?:с )?панорам[ауойы]*(?: (?:скорость|со скоростью))?(?: ([0-9]+(?:[.,][0-9]+)?) ?(?:[xх×]|раза?))?(?= |$)(.*)$");
 private static final Pattern AUDIO=Pattern.compile("^(?:и )?(?:проверь|проверить) (?:звук|аудио)(?= |$)(.*)$");
 private static final Pattern SAVE=Pattern.compile("^(?:и )?(?:сохрани|сохранить)(?: (?:копию|результат|шортс))?(?= |$)(.*)$");
 private static final Pattern CENTER=Pattern.compile("^(?:и )?(?:кадрирование )?по центру(?= |$)(.*)$");
 private static final Pattern AUTO=Pattern.compile("^(?:и )?(?:авто|автокадрирование|авто по композиции)(?= |$)(.*)$");
 private EyeAgentPlan(){}
 static boolean routed(String raw){
  String t=normalize(raw);
  return t.startsWith("агент ")||t.startsWith("eye агент ")||
      (t.contains("шортс")||t.contains("shorts"))&&(t.contains("панорам")||t.contains("проверь звук"));
 }
 static boolean safeRequest(String raw){
  if(raw==null||raw.length()>250)return false;
  String t=normalize(raw);
  return !t.isEmpty()&&!t.matches(".*(удал|стерет|парол|плат|банк|покуп|купи|публик|вылож|отправ|поделит|vps|впс|ssh|терминал|root|нажми|capcut|капкат|перезап|отключ|разреш).*");
 }
 static String normalize(String s){return s==null?"":s.toLowerCase(Locale.ROOT).replace('ё','е')
  .replaceAll("(?<![0-9])[,.]|[,.](?![0-9])"," ").replaceAll("[;!?、]"," ").replaceAll("\\s+"," ").strip();}
 static Plan parse(String raw){
  if(!safeRequest(raw))throw new IllegalArgumentException("Разрешены только локальные задачи Shorts, без удаления, публикации или внешних действий.");
  Matcher m=MAIN.matcher(normalize(raw));
  if(!m.matches())throw new IllegalArgumentException("Например: сделай шортс на 40 секунд, панорама 0,5×, проверь звук и сохрани.");
  String number=m.group(1);int sec;
  if(number.matches("[0-9]+"))sec=Integer.parseInt(number);
  else sec=Brain.duration(number+" секунд",0);
  if(sec<1||sec>60)throw new IllegalArgumentException("Длительность от 1 до 60 секунд.");
  String tail=m.group(2).strip();Framing framing=Framing.AUTO;int ticks=4;boolean framed=false,audio=false,saved=false;
  for(int n=0;!tail.isEmpty()&&n<5;n++){
   m=PAN.matcher(tail);
   if(m.matches()&&!framed){
    if(m.group(1)!=null){
     double rate=Double.parseDouble(m.group(1).replace(',','.'));double q=rate*4;
     if(!Double.isFinite(q)||q<1||q>12||Math.abs(q-Math.rint(q))>0.00001)
      throw new IllegalArgumentException("Скорость панорамы: 0,25–3×, шаг 0,25.");
     ticks=(int)Math.rint(q);
    }
    framing=Framing.PANORAMA;framed=true;tail=m.group(2).strip();continue;
   }
   m=CENTER.matcher(tail);if(m.matches()&&!framed){framing=Framing.CENTER;framed=true;tail=m.group(1).strip();continue;}
   m=AUTO.matcher(tail);if(m.matches()&&!framed){framed=true;tail=m.group(1).strip();continue;}
   m=AUDIO.matcher(tail);if(m.matches()&&!audio){audio=true;tail=m.group(1).strip();continue;}
   m=SAVE.matcher(tail);if(m.matches()&&!saved){saved=true;tail=m.group(1).strip();continue;}
   throw new IllegalArgumentException("Не понял дополнительное действие. План не запущен.");
  }
  if(!tail.isEmpty())throw new IllegalArgumentException("Слишком много действий.");
  return new Plan(sec,framing,ticks,audio);
 }
}
