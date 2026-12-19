package com.andrikmetal.eyelocal;

public class EyeActionPolicyTest {
 static int count;
 static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);count++;}
 public static void main(String[] args) {
  for(String allowed:new String[]{"Аудио"," МУЗЫКА ","Text","Ｓｏｕｎｄｓ","Filters"})
   check(EyeActionPolicy.safeEditorClick(allowed,"toolbar"),"known edit menu: "+allowed);
  for(String blocked:new String[]{"Опубликовать","Поделиться","Удалить","Купить","Войти","Разрешить","Установить","Подтвердить","Отправить","OK","Export","Continue","Recover","?",null})
   check(!EyeActionPolicy.safeEditorClick(blocked,"toolbar"),"unknown or protected action: "+blocked);
  for(String hidden:new String[]{"send","delete","диалог отправки","purchase","sign in","123456","permission"})
   check(!EyeActionPolicy.safeEditorClick("Аудио",hidden),"protected metadata: "+hidden);
  check(EyeActionPolicy.permitCurrent(2,2,900,1000),"fresh permit");
  check(!EyeActionPolicy.permitCurrent(3,2,900,1000),"consumed permit");
  check(!EyeActionPolicy.permitCurrent(2,2,1000,1000),"expired permit");
  System.out.println("EYE ACTION POLICY PASS "+count);
 }
}
