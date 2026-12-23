package com.andrikmetal.eyelocal;

final class MasterStudioEqTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static void near(double a,double b,double tol,String m){check(Math.abs(a-b)<tol,m+" actual "+a+" expected "+b);}
 public static void main(String[] args){
  long settings=0;
  for(int i=0;i<11;i++){double gain=(i%2==0?1:-1)*Math.min(i+1,6)*.5;settings=MasterDsp.Graphic.set(settings,i,gain);}
  check(MasterDsp.Graphic.validated(settings)==settings,"Exact bit representation");
  var n=MasterDsp.Settings.neutral();
  for(int rate:new int[]{8000,16000,22050,44100,48000,96000}){
   var d=n.withStudio(settings);
   var graph=new MasterDsp.EqShape(rate,1000,1,0,0,0,0,settings);
   for(double hz:new double[]{31.5,63,125,250,500,710,1000,2000,2400,4000,8000,16000,19600}){
    if(hz>=rate*.495)continue;
    int count=rate;float[] stereo=new float[2*count];double before=0,after=0;
    for(int i=0;i<count;i++){float x=(float)(.1*Math.sin(i*(2*Math.PI*hz/rate)));stereo[2*i]=x;if(i>=count/2)before+=x*x;}
    MasterDsp dsp=new MasterDsp(rate,2,d);dsp.process(stereo,count);
    for(int i=count/2;i<count;i++){after+=stereo[2*i]*stereo[2*i];check(stereo[2*i+1]==0,"no crosstalk");}
    near(10*Math.log10(after/before),graph.dbAt(hz),.06,"Rendered PCM @"+rate+":"+hz);
   }
  }
  long bypass=MasterDsp.Graphic.set(settings,10,0)|MasterDsp.Graphic.BYPASS;
  float[] pcm={.37f,-.21f,-.17f,.83f};float[] copy=pcm.clone();
  new MasterDsp(48000,2,n.withStudio(bypass)).process(copy,2);
  check(java.util.Arrays.equals(pcm,copy),"All flat or bypassed must be bit-transparent");
  var mid=new MasterDsp.EqShape(48000,1000,1,0,0,0,0,MasterDsp.Graphic.set(bypass,10,3));
  near(mid.dbAt(1000),3,.0001,"Mid control independent from fader bypass");
  System.out.println("MasterStudioEqTest passed: 6 rates, stereo isolation, calibrated response, neutral bypass & independent mids");
 }
}
