package com.andrikmetal.eyelocal;

final class OcrQualityTest {
 public static void main(String[] args) {
  int[] d=OcrQuality.dimensions(1200,2664);
  check(d[0]==1200&&d[1]==2664,"Honor screenshot preserved");
  d=OcrQuality.dimensions(16000,16000);
  check(d[0]==d[1]&&(long)d[0]*d[1]<=5_000_000,"oversize image bounded");
  d=OcrQuality.dimensions(1,Integer.MAX_VALUE);
  check(d[0]==1&&d[1]==3000,"panorama bounded without zero size");
  try{OcrQuality.dimensions(0,20);throw new AssertionError("zero image accepted");}
  catch(IllegalArgumentException expected){}

  var a=new OcrQuality.Result("  АНДРИК\u202e 123\r\nLOCAL\u0000 456  ",55);
  var b=new OcrQuality.Result("АНДРИК 123\nLOCAL 456",83);
  check(a.text.equals(b.text)&&a.lowConfidence()&&!b.lowConfidence(),"controls and confidence");
  check(OcrQuality.choose(a,b)==b,"alternate reading selected");
  check(OcrQuality.choose(a,new OcrQuality.Result("1",95))==a,"short confident noise ignored");
  check(OcrQuality.choose(b,new OcrQuality.Result("",99))==b,"empty alternate ignored");
  check(OcrQuality.choose(new OcrQuality.Result(null,100),b)==b,"blank primary fallback");
  check(new OcrQuality.Result("A".repeat(16383)+"😀",110).text.length()==16383,"surrogate safe truncation");
  System.out.println("OCR policy: 9 checks passed");
 }
 private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
}
