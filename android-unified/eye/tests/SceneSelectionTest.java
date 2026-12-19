package com.andrikmetal.eyelocal;

import java.util.Arrays;
import java.util.List;

public final class SceneSelectionTest {
 private static int count;
 private static void check(boolean ok){if(!ok)throw new AssertionError("case "+(count+1));count++;}
 private static SceneSelection.Frame shade(long time,int y){
  int[] px=new int[SceneSelection.SAMPLES];
  Arrays.fill(px,0xff000000|y*0x010101);
  return new SceneSelection.Frame(time,px);
 }
 private static SceneSelection.Choice frames(long length,int... shades){
  java.util.ArrayList<SceneSelection.Frame> f=new java.util.ArrayList<>();
  for(int n=0;n<shades.length;n++)f.add(shades[n]<0?null:shade(n*SceneSelection.STEP_MS,shades[n]));
  return SceneSelection.choose(length,f);
 }
 public static void main(String[] args){
  SceneSelection.Choice cut=frames(60_000,80,192,190);
  check(cut.transition()&&cut.from()==1000&&cut.to()==31_000&&cut.usable()==3);
  check(!frames(60_000,80,192,81).transition()); // burst, then original scene
  check(!frames(60_000,80,90,104,121,140).transition()); // gradual fade
  check(!frames(60_000,80,220,63,218,49,218).transition()); // no stable transition
  check(!frames(60_000,0,230,230).transition()); // black screen is not confident evidence
  check(!frames(60_000,80,255,255).transition()); // blown-out screen
  check(!frames(60_000,80,-1,205,205).transition()); // missing decode
  check(!SceneSelection.choose(60_000,List.of(shade(0,80),shade(3_000,192),shade(4_000,191))).transition());
  check(frames(60_000,70,130,130,220,220).from()==3_000); // clearer later change
  check(frames(60_000,70,160,160,70,70).from()==1_000); // equal confidence: choose earlier
  check(frames(33_000,70,70,70,160,160).to()==33_000);
  check(!frames(32_000,70,70,70,160,160).transition()); // can't fit 30 seconds after cut
  check(!SceneSelection.choose(60_000,List.of(shade(20_000,80),shade(21_000,192),shade(22_000,190))).transition());
  SceneSelection.Choice shortClip=frames(17_500);
  check(!shortClip.transition()&&shortClip.from()==0&&shortClip.to()==17_500);
  SceneSelection.Choice unknown=frames(71_000);
  check(!unknown.transition()&&unknown.from()==0&&unknown.to()==30_000);
  check(SceneSelection.samplingTimes(30_500).length==0);
  check(SceneSelection.samplingTimes(31_000).length==3);
  check(SceneSelection.samplingTimes(30_000_000).length==22&&SceneSelection.samplingTimes(30_000_000)[21]==21_000);
  System.out.println("SCENE SELECTION PASS "+count);
 }
}
