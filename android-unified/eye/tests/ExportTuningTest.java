package com.andrikmetal.eyelocal;
final class ExportTuningTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  check(ExportTuning.videoBps(720,0)==0&&ExportTuning.videoBps(1080,99)==0);
  check(ExportTuning.videoBps(720,2)==5_000_000&&ExportTuning.videoBps(1080,2)==9_000_000);
  check(ExportTuning.videoBps(720,3)==8_000_000&&ExportTuning.videoBps(1080,3)==15_000_000);
  check(ExportTuning.targetFps(2)==25&&ExportTuning.targetFps(-1)==0);
  check(ExportTuning.estimatedBytes(60_000,8_000_000,false)==60_632_768L);
  check(ExportTuning.estimatedBytes(60_000,8_000_000,true)==62_087_168L);
  check(ExportTuning.estimatedBytes(600_001,8_000_000,false)==0);
  check(ExportTuning.estimatedBytes(10_000,0,true)==0);
  check(ExportTuning.averageFps(300,10_000).equals("30,0 кадр/с"));
  check(ExportTuning.averageFps(0,10_000)==null);
  System.out.println("ExportTuningTest OK");
 }
}
