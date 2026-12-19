package com.andrikmetal.eyelocal;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;

/** Closed policy for editor navigation; screen text is never an instruction source. */
final class EyeActionPolicy {
 private static final Set<String> NAV=Set.of("аудио","текст","звуки","музыка","эффекты","фильтры",
  "стикеры","переходы","audio","text","sounds","music","effects","filters","stickers","transitions");

 private EyeActionPolicy() {}

 static String clean(String value){
  if(value==null)return "";
  return Normalizer.normalize(value,Normalizer.Form.NFKC).trim().replaceAll("\\s+"," ").toLowerCase(Locale.ROOT);
 }

 static boolean safeEditorClick(String label,String details){
  if(!NAV.contains(clean(label)))return false;
  String v=clean(details);
  return !v.matches(".*(удал|стереть|опублик|публикац|поделит|отправ|плат|подпис|купить|разреш|доступ|войти|парол|сброс|подтверд|аккаунт|авторизац|delete|remove|publish|share|send|pay|buy|subscri|allow|permission|login|password|confirm|purchase|sign in|checkout|reset|post|discard|account|authorize|platb|zdieľ|odstrá|vyma|prihl|odosla|видал|надісл|оплат|[0-9]{6}).*");
 }

 static boolean permitCurrent(int current,int issued,long now,long deadline){
  return current==issued&&now<deadline;
 }
}
