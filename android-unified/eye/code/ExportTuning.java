package com.andrikmetal.eyelocal;

import java.util.Locale;

/** Project export preferences. Zero keeps the legacy encoder and frame cadence. */
final class ExportTuning {
 private static final int[] HD={0,3,5,8}, FULL_HD={0,5,9,15}, FPS={0,24,25,30};
 static int level(int value){return value>=0&&value<HD.length?value:0;}
 static int fpsChoice(int value){return value>=0&&value<FPS.length?value:0;}
 static int videoBps(int heightLimit,int level){return (heightLimit==720?HD:FULL_HD)[level(level)]*1_000_000;}
 static int targetFps(int choice){return FPS[fpsChoice(choice)];}
 static long estimatedBytes(long durationMs,int videoBps,boolean audio){
  if(durationMs<=0||durationMs>600_000||videoBps<=0)return 0;
  // 192 kb/s is a size allowance, not a setting sent to the AAC encoder.
  long payload=(videoBps+(audio?192_000L:0L))*durationMs/8000;
  return payload+payload/100+32_768;
 }
 static String mb(long bytes){return String.format(Locale.forLanguageTag("ru"),"%.1f МБ",bytes/1_000_000.0);}
 static String mbps(int bps){return String.format(Locale.forLanguageTag("ru"),"%.1f Мбит/с",bps/1_000_000.0);}
 static String averageFps(int frameCount,long durationMs){
  if(frameCount<=0||durationMs<=0)return null;
  return String.format(Locale.forLanguageTag("ru"),"%.1f кадр/с",frameCount*1000.0/durationMs);
 }
}
