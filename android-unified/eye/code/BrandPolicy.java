package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

final class BrandPolicy {
 static final int TEXT_LIMIT=72, LINK_LIMIT=72, MAX_LINKS=3;
 private static final long FADE_US=320_000L;
 private BrandPolicy(){}
 static int bound(int n,int min,int max){return Math.max(min,Math.min(max,n));}
 static String clean(String s,int max){
  if(s==null)return "";
  String v=Compat166.strip(s.replaceAll("[\\p{Cc}\\p{Zl}\\p{Zp}]"," "));
  if(v.length()<=max)return v;
  int i=Character.isHighSurrogate(v.charAt(max-1))?max-1:max;
  return Compat166.stripTrailing(v.substring(0,i));
 }
 static List<String> links(String input){
  if(input==null||input.length()>600)return List.of();
  ArrayList<String> values=new ArrayList<>(MAX_LINKS);
  Compat166.lines(input).map(s->clean(s,LINK_LIMIT)).filter(s->!s.isEmpty()).distinct().limit(MAX_LINKS).forEach(values::add);
  return List.copyOf(values);
 }
 static long windowUs(long durationMs,int seconds,boolean intro,boolean outro){
  long total=Math.max(0,Math.min(600_000,durationMs))*1000;
  return Math.min(intro&&outro?total/2:total,(long)bound(seconds,1,7)*1_000_000L);
 }
 static float alpha(long presentationUs,long beginUs,long endUs){
  if(presentationUs<beginUs||presentationUs>=endUs||endUs<=beginUs)return 0;
  long edge=Math.max(1,Math.min(FADE_US,(endUs-beginUs)/3));
  float t=Math.max(0f,Math.min(1f,(float)Math.min(presentationUs-beginUs,endUs-presentationUs)/edge));
  return t*t*(3-2*t);
 }
 static boolean right(int position){return position==1||position==3;}
 static boolean top(int position){return position<2;}
}
