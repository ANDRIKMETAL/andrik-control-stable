package com.andrikmetal.eyelocal;
import java.util.List;

public final class DirectorPlanTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  var style=DirectorPlan.Style.CINEMATIC;
  var grid=new BeatGrid.Grid(500,0,0,20_000,0);
  var lengths=List.of(10_000L,10_000L,10_000L,10_000L);
  var plain=DirectorPlan.choose(lengths,20_000,style,null);
  check(plain.length()==16_800&&plain.aligned()==0);
  var beats=DirectorPlan.choose(lengths,20_000,style,grid);
  check(beats.pieces().size()==4&&beats.length()==16_000&&beats.aligned()==4);
  var shortMusic=DirectorPlan.choose(lengths,8500,style,grid);
  check(shortMusic.length()<=8500&&shortMusic.pieces().size()==2);
  var skips=DirectorPlan.choose(List.of(500L,2000L,3000L),30_000,style,null);
  check(skips.pieces().equals(List.of(new DirectorPlan.Piece(1,2000),new DirectorPlan.Piece(2,3000))));
  var fast=DirectorPlan.choose(java.util.Collections.nCopies(24,8000L),100_000,DirectorPlan.Style.HEAVY,null);
  check(fast.pieces().size()==DirectorPlan.CAP&&fast.length()==26_400);
  System.out.println("AUTO DIRECTOR PLAN PASS");
 }
}
