package com.andrikmetal.eyelocal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class SceneCutPolicyTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 static SceneSelection.Frame frame(int time,int gray){
  int[] pixel=new int[SceneSelection.SAMPLES];Arrays.fill(pixel,gray*0x010101);
  return new SceneSelection.Frame(time*350L,pixel);
 }
 static SceneCutPolicy.Report scenes(int... values){
  ArrayList<SceneSelection.Frame> frames=new ArrayList<>();
  for(int n=0;n<values.length;n++)frames.add(values[n]<0?null:frame(n,values[n]));
  return SceneCutPolicy.analyze(350,values.length,frames);
 }
 public static void main(String[] args){
  check(SceneCutPolicy.step(4000)==350);
  long step=SceneCutPolicy.step(600_000);check((600_000+step-1)/step<=SceneCutPolicy.SAMPLE_CAP);
  var report=scenes(60,61,163,165,161,63,61);
  check(report.cuts().size()==2&&report.cuts().get(0).beforeMs()==350&&report.cuts().get(0).afterMs()==700);
  check(scenes(65,65,215,65,65).cuts().isEmpty());
  check(scenes(65,65,255,65,65).cuts().isEmpty());
  check(scenes(65,85,105,125,145,165).cuts().isEmpty());
  check(scenes(65,65,-1,155,155,155).cuts().isEmpty());
  check(scenes(65,65,-1,155,155,155).missed()==1);
  check(scenes(0,0,0,255,0,0).informative()==0);
  check(scenes(65,65,65,65).cuts().isEmpty());
  var partial=SceneCutPolicy.analyze(350,10,List.of(frame(0,65),frame(1,65),frame(2,155),frame(3,155)));
  check(partial.planned()==10&&partial.attempted()==4&&partial.lastMs()==1050&&partial.cuts().size()==1);
  var longClip=new int[240];for(int i=0;i<longClip.length;i++)longClip[i]=i/3%2==0?65:155;
  var limited=scenes(longClip);
  check(limited.totalCuts()>40&&limited.cuts().size()==40);
  System.out.println("SCENE CUT POLICY PASS");
 }
}
