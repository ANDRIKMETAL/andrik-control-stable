package com.andrikmetal.eyelocal;
import java.util.List;

public final class ProjectPreviewPolicyTest {
 public static void main(String[] args){
  List<Long> cuts=ProjectPreviewPolicy.cuts(List.of(350L,1500L,4000L));
  check(cuts.equals(List.of(0L,350L,1850L,5850L)));
  check(ProjectPreviewPolicy.nearbyCut(cuts,350,true)==1850);
  check(ProjectPreviewPolicy.nearbyCut(cuts,365,false)==0);
  check(ProjectPreviewPolicy.nearbyCut(cuts,5850,true)==5850);
  check(ProjectPreviewPolicy.window(60_000,20_000,0).equals(new ProjectPreviewPolicy.Window(0,60_000)));
  check(ProjectPreviewPolicy.window(60_000,59_000,1).equals(new ProjectPreviewPolicy.Window(30_000,60_000)));
  check(ProjectPreviewPolicy.window(1200,0,4).equals(new ProjectPreviewPolicy.Window(0,1200)));
  check(ProjectPreviewPolicy.audioLoopAllowed(30_000,1_000_000)&&!ProjectPreviewPolicy.audioLoopAllowed(600_000,500_000));
  try{ProjectPreviewPolicy.cuts(List.of(599_800L,350L));throw new AssertionError();}catch(IllegalArgumentException expected){}
  System.out.println("PROJECT PREVIEW POLICY PASS");
 }
 private static void check(boolean ok){if(!ok)throw new AssertionError();}
}
