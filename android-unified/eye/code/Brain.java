package com.andrikmetal.eyelocal;
import java.util.*;
final class Brain {
 static String clean(String q){return q.toLowerCase(Locale.ROOT).replace('ё','е').replaceAll("[^а-яa-z0-9]+"," ").trim();}
 static int classify(String s){
  String t=clean(s);
  if(blocked(t))return 4;
  if(t.matches(".*(заряд|батаре|температур|нагрев|состояние телефона|свободно памяти).*"))return 2;
  if(t.matches(".*(распозна|прочитай|считай|текст с|текст на|ocr).*"))return 1;
  if(t.matches(".*(проверь|проверка|параметры|разрешение|длительность|размер|анализ).*(видео|ролик|файл|клип|шортс).*"))return 3;
  if(t.matches(".*(шортс|shorts?|обрежь|нарежь|сделай ролик|создай клип).*"))return 0;
  byte[] w=Base64.getDecoder().decode(Weights.DATA);
  boolean[] x=new boolean[512];int count=0;
  for(String word:t.split(" ")){
   String q="^"+word+"$";
   for(int i=0;i<q.length()-2;i++){
    int j=(q.charAt(i)*961+q.charAt(i+1)*31+q.charAt(i+2))%512;
    if(!x[j]){x[j]=true;count++;}
   }
  }
  double[] y=new double[5];
  for(int h=0;h<20;h++){
   double a=0;
   for(int j=0;j<512;j++)if(x[j])a+=w[j*20+h];
   a=Math.tanh(a/(Math.sqrt(Math.max(1,count))*Weights.SCALE));
   for(int k=0;k<5;k++)y[k]+=a*w[10240+h*5+k]/Weights.SCALE;
  }
  int best=0;double sum=0;
  for(int i=0;i<5;i++){sum+=Math.exp(y[i]);if(y[i]>y[best])best=i;}
  return Math.exp(y[best])/sum>=.82?best:4;
 }
 static boolean blocked(String t){
  return t.isEmpty()||t.length()>150||t.matches(".*(удал|оплат|платеж|переведи|отправ|публи|вылож|поделит|поделис|отмен|банк|покуп|парол|купи|сотр|стереть|стоп|delete|send|publish|share|pay).*")||(" "+t+" ").contains(" не ");
 }
 enum Kind { SHORTS, OCR, HEALTH, VIDEO, UNKNOWN, CAPCUT, STOP, LATEST_CLIP }
 static Kind parse(String raw){
  String t=clean(raw);
  if(t.matches("(стоп|отмена|останови|остановись|прекрати)( все| работу| обработку)?"))return Kind.STOP;
  if(raw.length()>150||blocked(t))return Kind.UNKNOWN;
  if(LatestClipPolicy.matches(t))return Kind.LATEST_CLIP;
  if(t.matches("(нажми|прокрути|открой) .+"))return Kind.CAPCUT;
  return Kind.values()[classify(t)];
 }
 static final String[] NUM=("ноль один два три четыре пять шесть семь восемь девять десять одиннадцать двенадцать тринадцать четырнадцать пятнадцать шестнадцать семнадцать восемнадцать девятнадцать двадцать").split(" ");
 static int duration(String raw){return duration(raw,30);}
 static int duration(String raw,int fallback){
  String t=clean(raw);
  if(raw.matches(".*([−-] *[0-9]|[0-9][.,:][0-9]).*")||t.matches(".*(минут|час|миллисек).*"))return 0;
  t=(" "+t+" ").replace(" одну "," один ").replace(" одна "," один ").replace(" две "," два ").replace(" тридцать "," 30 ").replace(" сорок "," 40 ").replace(" пятьдесят "," 50 ").replace(" шестьдесят "," 60 ");
  for(int i=0;i<NUM.length;i++)t=t.replace(" "+NUM[i]+" "," "+i+" ");
  t=t.trim().replaceAll("(?<![а-яa-z0-9])([2-5])0 ([1-9])(?= |$)","$1$2");
  java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?:^| )([0-9]+) *(?:секунд[аыу]?|сек|с|s)(?= |$)").matcher(t);
  if(!m.find()){
   if(t.matches(".*(?:^| )(секунд[аыу]?|сек|с|s)(?: |$).*"))return 0;
   if(!t.matches(".*[0-9].*"))return fallback;
   m=java.util.regex.Pattern.compile("(?:^| )([0-9]+)$").matcher(t);
   if(!m.find())return 0;
  }
  if(m.group(1).length()>2||t.substring(0,m.start()).matches(".*([0-9]|сорок|пятьдесят|сто)$")||t.substring(m.end()).matches(".*[0-9].*"))return 0;
  int i=Integer.parseInt(m.group(1));return i>=1&&i<=ShortsFraming.MAX_SECONDS?i:0;
 }
 static String limit(int percent,int tenths,int thermal){
  if(thermal>=3)return "Пауза · телефон перегрет. Дай ему остыть.";
  if(tenths>=420)return "Пауза · батарея нагрелась до "+tenths/10.0+" °C.";
  if(percent>=0&&percent<15)return "Пауза · заряд "+percent+" %. Заряди до 15 %.";
  return "";
 }
}
