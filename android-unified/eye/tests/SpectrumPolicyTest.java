package com.andrikmetal.eyelocal;
final class SpectrumPolicyTest {
 public static void main(String[] args){
  var capture=new SpectrumPolicy.Capture();
  int rate=48000;
  for(int n=0;n<rate*2;n++){
   double a=n<rate?.5*Math.sin(2*Math.PI*330*n/rate):.5*Math.sin(2*Math.PI*1900*n/rate);
   capture.sample(n*1_000_000L/rate,rate,a);
  }
  var result=capture.finish(2000);
  check(result.rows()==16&&result.musicMs()==2000);
  check(result.band(2,2)>result.band(2,5)+75&&result.band(12,5)>result.band(12,2)+75);
  var read=SpectrumPolicy.decode(result.encode(),result.musicMs());
  check(read.band(12,5)==result.band(12,5)&&read.band(2,2)==result.band(2,2));
  check(SpectrumPolicy.decode("!",100).rows()==0);
  check(new SpectrumPolicy.Capture().finish(900).rows()==0);
  System.out.println("SPECTRUM POLICY PASS");
 }
 private static void check(boolean yes){if(!yes)throw new AssertionError();}
}
