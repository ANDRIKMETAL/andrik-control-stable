package com.andrikmetal.eyelocal;
/** Only intensive work is gated; opening files and editing stay available. */
final class StudioThermal {
 private StudioThermal(){}
 static String limit(int percent,int tenths,int thermal){
  if(thermal>=3)return "Пауза · телефон перегрет. Дай ему остыть.";
  if(tenths>=420)return "Пауза · батарея нагрелась до "+tenths/10.0+" °C.";
  if(percent>=0&&percent<15)return "Пауза · заряд "+percent+" %. Заряди до 15 %.";
  return "";
 }
}
