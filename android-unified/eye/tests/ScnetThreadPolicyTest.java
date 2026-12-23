package com.andrikmetal.eyelocal;
public final class ScnetThreadPolicyTest {
 public static void main(String[] args) {
  int[] cores={1,2,3,4,6,8,12}, expected={1,1,2,2,3,4,4};
  for(int i=0;i<cores.length;i++) if(ScnetSeparator.workerCount(cores[i])!=expected[i])throw new AssertionError(cores[i]);
  if(ScnetSeparator.chunkCount(44100L*299,false)!=54||ScnetSeparator.chunkCount(44100L*299,true)!=36)throw new AssertionError("chunk count");
  for(long n:new long[]{1,ScnetSeparator.SEG-1,ScnetSeparator.SEG,ScnetSeparator.SEG+1,ScnetSeparator.SEG+ScnetSeparator.STEP_FAST,ScnetSeparator.SEG+ScnetSeparator.STEP_FAST+1}){
   int t=ScnetSeparator.chunkCount(n,true);if(t<1||(t-1L)*ScnetSeparator.STEP_FAST+ScnetSeparator.SEG<n||t>1&&(t-2L)*ScnetSeparator.STEP_FAST+ScnetSeparator.SEG>=n)throw new AssertionError(n);
  }
  System.out.println("PASS: bounded CPU thread policy on 1, 2, 3, 4, 6, 8, 12 cores");
 }
}
