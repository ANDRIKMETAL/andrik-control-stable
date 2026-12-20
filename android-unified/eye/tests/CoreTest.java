package com.andrikmetal.eyelocal;
public class CoreTest {
 static int count;
 static void expect(Object got,Object expected){
  if(!got.equals(expected))throw new AssertionError(got+" != "+expected);
  count++;
 }
 public static void main(String[] args){
  for(int i=1;i<=30;i++){
   String word=i<=20?Brain.NUM[i]:i==30?"тридцать":"двадцать "+Brain.NUM[i-20];
   String q="Андрик, сделай шортс на "+word+" секунд!";
   expect(Brain.parse(q),Brain.Kind.SHORTS);expect(Brain.duration(q),i);
  }
  for(String q:new String[]{"61 секунду","шестьдесят одну секунду","-5 секунд","1.5 с","9999 с","2 минуты","0 секунд"})expect(Brain.duration("шортс на "+q),0);
  for(String sixty:new String[]{"60 секунд","60с","шестьдесят секунд"})expect(Brain.duration("Сделай шортс на "+sixty),60);
  expect(Brain.duration("сорок пять секунд"),45);
  expect(Brain.duration("тридцать одну секунду"),31);
  expect(Brain.duration("Сделай шортс",15),15);
  expect(Brain.parse("прочитай текст с фото"),Brain.Kind.OCR);
  expect(Brain.parse("проверь параметры ролика"),Brain.Kind.VIDEO);
  expect(Brain.parse("какой заряд батареи?"),Brain.Kind.HEALTH);
  expect(Brain.parse("нажми Аудио затем нажми Музыка"),Brain.Kind.CAPCUT);
  expect(Brain.parse("останови всё"),Brain.Kind.STOP);
  String latest="Андрик, возьми последний клип, проверь качество, исправь дефекты, сделай вертикальный шортс на 30 секунд и покажи результат";
  expect(Brain.parse(latest),Brain.Kind.LATEST_CLIP);
  expect(Brain.duration(latest),30);
  expect(Brain.parse("Андрик выбери последнее видео из выбранной папки и собери Shorts на тридцать секунд"),Brain.Kind.LATEST_CLIP);
  expect(Brain.parse("проверь качество последнего клипа"),Brain.Kind.VIDEO);
  expect(Brain.parse(latest+" и опубликуй"),Brain.Kind.UNKNOWN);
  expect(Brain.parse("не "+latest),Brain.Kind.UNKNOWN);
  expect(LatestClipPolicy.video("video/mp4","Лира.mp4"),true);
  expect(LatestClipPolicy.video("application/octet-stream","Клип.MOV"),true);
  expect(LatestClipPolicy.video("application/pdf","Документ.mp4"),false);
  expect(LatestClipPolicy.video("vnd.android.document/directory","Клипы"),false);
  expect(LatestClipPolicy.video("video/mp4","ANDRIK_1797123456789_aabb1234.mp4"),false);
  expect(LatestClipPolicy.newer(22,"z",21,"a"),true);
  expect(LatestClipPolicy.newer(22,"a",22,"b"),true);
  expect(LatestClipPolicy.newer(21,"a",22,"b"),false);
  for(String q:new String[]{"нажми Удалить","открой банк","не делай шортс","опубликуй ролик","отправь фото","нажми Аудио затем нажми Поделиться"})expect(Brain.parse(q),Brain.Kind.UNKNOWN);
  expect(Brain.limit(15,419,2),"");
  expect(Brain.limit(14,419,2).isEmpty(),false);
  expect(Brain.limit(100,420,2).isEmpty(),false);
  expect(Brain.limit(100,250,3).isEmpty(),false);
  System.out.println("CORE PASS "+count);
 }
}
