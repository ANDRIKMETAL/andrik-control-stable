package com.andrikmetal.eyelocal;
import java.util.Arrays;
import java.util.List;
final class SceneGradeTest {
 static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
 static SceneGrade.Sample sample(int r,int g,int b){
  var meter=new SceneGrade.Meter();
  for(int i=0;i<600;i++){
   meter.add(0xff000000); // black letterbox ignored
   int f=i%31-15;
   meter.add((r+f)<<16|(g+f)<<8|b+f);
  }
  return meter.finish();
 }
 public static void main(String[] args){
  var dim=sample(70,80,87);var bright=sample(153,144,135);
  var output=SceneGrade.match(List.of(dim,bright),new boolean[]{false,false},100);
  var dark=SceneGrade.decode(output[0]);var light=SceneGrade.decode(output[1]);
  check(dark.green()>0&&light.green()<0,"converges");
  check(dark.red()>dark.blue()&&light.blue()>light.red(),"cast match");
  var anchored=SceneGrade.match(List.of(dim,bright),new boolean[]{false,true},70);
  check(anchored[1]==-1&&SceneGrade.decode(anchored[0]).green()>0,"locked reference");
  var partial=SceneGrade.match(Arrays.asList(dim,null),new boolean[2],100);
  check(partial[0]==-1&&partial[1]==-1,"one readable clip must not change");
  check(SceneGrade.match(List.of(dim,dim),new boolean[2],100)[0]==0,"identical neutral transform");
  check(SceneGrade.match(List.of(dim,bright),new boolean[2],0)[0]==0,"zero strength");
  check(!SceneGrade.valid(SceneGrade.TAG|31)&&!SceneGrade.valid(3),"malformed presets");
  check(sample(70,12,240)==null||!sample(70,12,240).neutral(),"saturated lighting not white balanced");
  check(SceneGrade.decode(SceneGrade.pack(-12,12,0,3)).equals(new SceneGrade.Grade(-12,12,0,3)),"roundtrip");
  System.out.println("SceneGradeTest OK");
 }
}
