package com.andrikmetal.eyelocal;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Set;
import java.util.HashSet;

public final class Mobile101RoutesTest {
 public static void main(String[] args)throws Exception {
  for(String panel:new String[]{"montage","video-master","assistant","screen","media-library","shorts","sound","files","vps","phone","history","settings",""}){
   if(!"".equals(Home.parentOf(panel)))throw new AssertionError(panel);
  }
  if(!"".equals(Home.parentOf("computer")))throw new AssertionError("computer");
  Set<Integer> codes=new HashSet<>(Set.of(10,11,12,18,20,VpsPanel.KEY,VpsPanel.SEND,VideoMaster.PICK));
  for(Field f:Home.class.getDeclaredFields())if(f.getName().startsWith("PICK_")&&f.getType()==int.class&&Modifier.isStatic(f.getModifiers())){
   f.setAccessible(true);if(!codes.add(f.getInt(null)))throw new AssertionError(f.getName());
  }
  System.out.println("MOBILE 101 ROUTES PASS");
 }
}
