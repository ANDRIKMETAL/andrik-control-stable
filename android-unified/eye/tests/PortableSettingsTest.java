package com.andrikmetal.eyelocal;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

final class PortableSettingsTest {
 static int n;
 static void expect(boolean v){n++;if(!v)throw new AssertionError("case "+n);}
 static void bad(byte[] bytes){
  boolean failed=false;
  try{PortableSettings.read(new ByteArrayInputStream(bytes));}catch(IOException ex){failed=true;}
  expect(failed);
 }
 public static void main(String[] args)throws Exception{
  var a=new PortableSettings.Snapshot(25,List.of("Сделай шортс на 30 секунд","", "Прочитай текст со скриншота"));
  byte[] good=PortableSettings.write(a);
  expect(PortableSettings.read(new ByteArrayInputStream(good)).equals(a));
  expect(a.count()==2);
  var sixty=new PortableSettings.Snapshot(60,List.of("Сделай шортс на 60 секунд","",""));
  expect(PortableSettings.read(new ByteArrayInputStream(PortableSettings.write(sixty))).equals(sixty));
  expect(PortableSettings.mergedSlots(List.of("Неизвестный старый сценарий", "", "прочитай текст со скриншота"), a)
    .equals(List.of("Неизвестный старый сценарий", "Сделай шортс на 30 секунд", "прочитай текст со скриншота")));
  expect(PortableSettings.mergedSlots(List.of("мой 1","мой 2","мой 3"),a).equals(List.of("мой 1","мой 2","мой 3")));
  expect(PortableSettings.exportable("Андрик, возьми последний клип, проверь качество, исправь дефекты, сделай вертикальный шортс на тридцать секунд и покажи результат"));
  expect(!PortableSettings.exportable("Удали все видео"));
  expect(!PortableSettings.exportable("Открой CapCut"));
  expect(!PortableSettings.exportable("Стоп"));
  expect(!PortableSettings.exportable("Прочитай текст\u202e"));
  expect(!PortableSettings.exportable("сделай шортс\nна 20 секунд"));
  bad(new byte[0]);bad(new byte[4097]);
  String text=new String(good,StandardCharsets.US_ASCII);
  bad(text.replace("/1","/2").getBytes(StandardCharsets.US_ASCII));
  bad(text.replace("\n25\n","\n27\n").getBytes(StandardCharsets.US_ASCII));
  bad((text+"extra=x\n").getBytes(StandardCharsets.US_ASCII));
  bad(("ANDRIK-EYE-SETTINGS/1\n30\n/w==\n\n\n").getBytes(StandardCharsets.US_ASCII));
  String command=Base64.getEncoder().encodeToString("Удали видео".getBytes(StandardCharsets.UTF_8));
  bad(("ANDRIK-EYE-SETTINGS/1\n30\n"+command+"\n\n\n").getBytes(StandardCharsets.US_ASCII));
  System.out.println("PORTABLE SETTINGS PASS "+n);
 }
}
