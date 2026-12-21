package com.andrikmetal.eyelocal;

import java.util.ArrayList;

/** Stable persisted preset IDs. Add new entries at the end; never reorder. */
final class MontageVideoFxPolicy {
 static final int NONE=0,NOIR=1,SEPIA=2,GOLD=3,ICE=4,TEAL_ORANGE=5,BLEACH=6,
  PURPLE=7,FOREST=8,MOON=9,CROSS_PROCESS=10,FADED=11,
  VIGNETTE=12,GRAIN=13,COLOR_FRINGE=14,POSTER=15,MOSAIC=16,SOFT=17,SHARP=18,
  GLOW=19,INK=20,BREATHE=21,SWAY=22,RIPPLE=23,TWIST=24,LIGHT_LEAK=25;
 static final int MAX_MODE=LIGHT_LEAK;
 private static final String[] NAMES={"Без видеоэффекта","Чёрно-белый нуар","Сепия","Золотой час","Ледяной тон",
  "Бирюза и янтарь","Выбеленная плёнка","Пурпурный неон","Лесной тон","Лунная ночь",
  "Кросс-процесс","Выцветшая плёнка","Виньетка","Зерно плёнки","Цветные каёмки",
  "Постеризация","Пиксельная мозаика","Мягкий фокус","Резкость","Свечение бликов",
  "Рисунок тушью","Дыхание кадра","Плавное качание","Рябь","Скручивание линзы","Засветка плёнки"};
 private static final String[] GROUPS={"Исходник","Цвет","Фактура и оптика","Движение"};
 private MontageVideoFxPolicy(){}
 static int safeMode(int mode){return mode>=0&&mode<=MAX_MODE?mode:NONE;}
 static int safeIntensity(int intensity){return Math.max(1,Math.min(3,intensity));}
 static String[] names(){return NAMES.clone();}
 static String name(int mode){return NAMES[safeMode(mode)];}
 static String[] groups(){return GROUPS.clone();}
 static int groupIndex(int mode){
  int value=safeMode(mode);return value==NONE?0:value<=FADED?1:value<=INK?2:3;
 }
 static String group(int mode){return GROUPS[groupIndex(mode)];}
 static int[] modesForGroup(int group){
  if(group<0||group>=GROUPS.length)return new int[0];
  ArrayList<Integer> ids=new ArrayList<>();
  for(int mode=0;mode<=MAX_MODE;mode++)if(groupIndex(mode)==group)ids.add(mode);
  return ids.stream().mapToInt(Integer::intValue).toArray();
 }
 static float amount(int mode,int intensity){
  if(safeMode(mode)==NONE)return 0;
  return switch(safeIntensity(intensity)){case 1->.34f;case 2->.63f;default->.96f;};
 }
 static boolean usesTexel(int mode){
  return switch(safeMode(mode)){
   case COLOR_FRINGE,MOSAIC,SOFT,SHARP,GLOW,INK->true;
   default->false;
  };
 }
 static boolean usesTime(int mode){
  return switch(safeMode(mode)){case GRAIN,BREATHE,SWAY,RIPPLE,TWIST,LIGHT_LEAK->true;default->false;};
 }
 static float seconds(long presentationTimeUs){
  // 120 s period, chosen so every time-varying sinusoid in the shader loops continuously.
  return Math.floorMod(presentationTimeUs,120_000_000L)/1_000_000f;
 }
}
