package com.andrikmetal.eyelocal;

final class MasterEqShapeTest {
 public static void main(String[] args){
  MasterDsp.EqShape off=new MasterDsp.EqShape(48000,500,2,0,0,0,0);
  check(off.dbAt(20)==0&&off.dbAt(20000)==0,"Disabled EQ must be flat");
  MasterDsp.EqShape bell=new MasterDsp.EqShape(48000,500,2,-6,0,0,0);
  near(bell.dbAt(500),-6,.0001,"Bell center gain");
  check(Math.abs(bell.dbAt(150))<Math.abs(new MasterDsp.EqShape(48000,500,.5,-6,0,0,0).dbAt(150)),"Raising Q narrows the bell");
  MasterDsp.EqShape legacy=new MasterDsp.EqShape(8000,20000,.2,18,0,0,0);
  near(new MasterDsp.EqShape(48000,500,2,0,0,0,2.4).dbAt(2400),2.4,.001,"Presence center gain");
  near(legacy.centerHz,3520,.001,"Native-rate center clamp");
  near(legacy.dbAt(legacy.centerHz),12,.0001,"Legacy knob gets actual DSP gain clamp");
  MasterDsp.Settings n=MasterDsp.Settings.neutral();
  for(int rate:new int[]{8000,44100,48000,96000}){
   var d=new MasterDsp.Settings(710,1.9,-6.8,4.1,-3.6,n.compThresholdDb(),n.compRatio(),
    n.dynamicHz(),n.dynamicThresholdDb(),n.dynamicDepthDb(),n.deEssHz(),n.deEssThresholdDb(),n.deEssDepthDb(),
    n.width(),n.midDb(),n.sideDb(),n.saturation(),2.1);
   MasterDsp.EqShape graph=new MasterDsp.EqShape(rate,d.eqHz(),d.eqQ(),d.eqDb(),d.bassDb(),d.trebleDb(),d.presenceDb());
   for(double hz:new double[]{20,120,350,710,1900,2400,Math.min(8500,rate*.4),Math.min(19800,rate*.49)}){
    float[] samples=new float[rate*3];
    for(int i=0;i<samples.length;i++)samples[i]=(float)(.11*Math.sin(2*Math.PI*hz*i/rate));
    double input=power(samples,rate*2);
    new MasterDsp(rate,1,d).process(samples,samples.length);
    near(graph.dbAt(hz),10*Math.log10(power(samples,rate*2)/input),.015,"Static EQ curve matches rendered PCM @ "+rate+"/"+hz);
   }
  }
  System.out.println("MasterEqShapeTest: bypass, center, bounds, Q and 32 per-frequency rendered-PCM comparisons passed");
 }
 private static double power(float[] values,int start){
  double power=0;
  for(int i=start;i<values.length;i++)power+=values[i]*values[i];
  return power;
 }
 private static void near(double actual,double expected,double tolerance,String message){
  check(Math.abs(actual-expected)<=tolerance,message+": actual="+actual+" expected="+expected);
 }
 private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
