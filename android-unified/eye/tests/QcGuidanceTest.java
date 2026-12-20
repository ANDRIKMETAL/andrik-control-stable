package com.andrikmetal.eyelocal;
final class QcGuidanceTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  check(QcGuidance.pages(0)==0&&QcGuidance.pages(8)==1&&QcGuidance.pages(9)==2);
  check(QcGuidance.pages(40)==5&&QcGuidance.pages(Integer.MAX_VALUE)==5);
  check(QcGuidance.previewFrame(1000,3000,3500)==2000);
  check(QcGuidance.previewFrame(1000,1000,3500)==1000);
  check(QcGuidance.previewFrame(3000,4000,2000)==1999);
  check(QcGuidance.previewFrame(-10,80,100)==40);
  check(QcGuidance.previewFrame(0,0,0)==-1);
  for(var kind:QcGuidance.Kind.values())check(!kind.label.isBlank()&&!kind.hint.isBlank());
  check(QcGuidance.Kind.CLIPPING.hint.contains("не восстановит"));
  System.out.println("QC GUIDANCE PASS");
 }
}
