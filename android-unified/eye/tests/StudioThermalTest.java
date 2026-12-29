package com.andrikmetal.eyelocal;
final class StudioThermalTest {
 public static void main(String[] args) {
  if(!StudioThermal.limit(13,300,0).contains("13 %"))throw new AssertionError("Low charge");
  if(!StudioThermal.limit(100,421,0).contains("нагрелась"))throw new AssertionError("High temperature");
  if(!StudioThermal.limit(100,300,3).contains("перегрет"))throw new AssertionError("Thermal throttle");
  if(!StudioThermal.limit(15,419,2).isEmpty())throw new AssertionError("False pause");
 }
}
