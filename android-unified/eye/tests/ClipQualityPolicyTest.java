package com.andrikmetal.eyelocal;
import java.util.Arrays;
import java.util.List;
import static com.andrikmetal.eyelocal.ClipQualityPolicy.Kind.*;
final class ClipQualityPolicyTest {
 public static void main(String[] args) {
  ClipQualityPolicy p=new ClipQualityPolicy(500);
  p.accept(0,grid(55,85));p.accept(500,grid(0,0));p.accept(1000,grid(13,17));
  p.accept(1500,grid(85,55));p.accept(2000,grid(86,55));p.accept(2500,grid(85,55));
  p.accept(3000,grid(165,135));p.accept(3500,grid(55,165));
  check(p.finish().equals(List.of(new ClipQualityPolicy.Finding(BLACK,500,1000),new ClipQualityPolicy.Finding(FREEZE,1500,2500),new ClipQualityPolicy.Finding(BRIGHTNESS_JUMP,3000,3000))),"basic");
  check(p.finish().size()==3&&!p.truncated(),"idempotent");
  ClipQualityPolicy gap=new ClipQualityPolicy(500);
  gap.accept(0,grid(0,1));gap.accept(1000,grid(0,0));gap.accept(1500,grid(31,35));
  gap.accept(2000,grid(31,35));gap.accept(2500,grid(31,35));gap.accept(3000,grid(33,40));
  check(gap.finish().isEmpty(),"gap / uniform backdrop");
  ClipQualityPolicy missing=new ClipQualityPolicy(500);
  missing.accept(0,grid(0,1));missing.gap();missing.accept(500,grid(0,0));
  check(missing.finish().isEmpty(),"explicit decode gap");
  ClipQualityPolicy white=new ClipQualityPolicy(500);
  white.accept(0,grid(240,250));white.accept(500,grid(245,255));white.accept(1000,grid(100,120));
  check(white.finish().equals(List.of(new ClipQualityPolicy.Finding(WHITE,0,500))),"white segment");
  ClipQualityPolicy drift=new ClipQualityPolicy(500);
  for(int i=0;i<20;i++)drift.accept(500L*i,grid(60+i,90+i));
  check(drift.finish().isEmpty(),"drift not freeze");
  ClipQualityPolicy cap=new ClipQualityPolicy(500);
  for(int i=0;i<55;i++){
   cap.accept(1500L*i,grid(0,0));cap.accept(1500L*i+500,grid(0,0));cap.accept(1500L*i+1000,grid(60,85));
  }
  check(cap.finish().size()==ClipQualityPolicy.LIMIT&&cap.truncated()&&cap.finish().get(0).startMs()==0,"bounded");
  try {cap.accept(90000,grid(0,0));throw new AssertionError("accept after finish");}
  catch(IllegalStateException expected){}
  byte[] buffer=grid(50,90);
  ClipQualityPolicy reused=new ClipQualityPolicy(500);
  reused.accept(0,buffer);Arrays.fill(buffer,(byte)80);reused.accept(500,buffer);
  reused.accept(1000,grid(50,90));check(reused.finish().isEmpty(),"reused input buffer");
  System.out.println("CLIP QUALITY POLICY PASS");
 }
 private static byte[] grid(int a,int b) {
  byte[] out=new byte[128];
  for(int i=0;i<out.length;i++)out[i]=(byte)(i%2==0?a:b);
  return out;
 }
 private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
}
