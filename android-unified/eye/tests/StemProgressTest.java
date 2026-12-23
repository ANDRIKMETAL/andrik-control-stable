package com.andrikmetal.eyelocal;
public final class StemProgressTest {
 public static void main(String[] args){
  StemProgress p=new StemProgress(1000);
  assert p.update(1,10,6000).contains("оцениваю");
  String s=p.update(2,10,10000);
  assert s.contains("20%")&&s.contains("0:37"):s;
  assert StemProgress.percent(s)==20;
  assert p.update(10,10,50000).contains("100%");
  assert StemProgress.percent("Рисую формы волн…")==-1;
  assert StemProgress.percent("Загружаю модель · 77%")==77;
  System.out.println("Stem progress OK");
 }
}
