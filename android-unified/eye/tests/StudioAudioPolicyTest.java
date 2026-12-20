package com.andrikmetal.eyelocal;

final class StudioAudioPolicyTest {
 public static void main(String[] args) {
  require(StudioAudioPolicy.fadeMs(-1)==0 && StudioAudioPolicy.fadeMs(20_000)==10_000);
  near(StudioAudioPolicy.ramp(0,8_000_000,1_000_000,2_000_000),0f);
  near(StudioAudioPolicy.ramp(500_000,8_000_000,1_000_000,2_000_000),.5f);
  near(StudioAudioPolicy.ramp(2_000_000,8_000_000,1_000_000,2_000_000),1f);
  near(StudioAudioPolicy.ramp(7_500_000,8_000_000,1_000_000,2_000_000),.25f);
  near(StudioAudioPolicy.ramp(8_000_000,8_000_000,1_000_000,2_000_000),0f);
  near(StudioAudioPolicy.ramp(0,8_000_000,0,0),1f);
  var old=TimelineMixPolicy.plan(true,true,83,70,65);
  require(StudioAudioPolicy.mix(true,true,83,70,65,0).soundtrack().equals(old));
  for(int peak=0;peak<=100;peak+=5)for(int a=0;a<=100;a+=5)for(int m=0;m<=100;m+=5)
   for(int f=5;f<=100;f+=5){
    var mix=StudioAudioPolicy.mix(true,true,peak,a,m,f);
    int sum=mix.soundtrack().clip(peak)+mix.soundtrack().musicGain()+mix.effectGain();
    require(sum<=100);
   }
  var fx=StudioAudioPolicy.mix(false,false,0,100,100,100);
  require(fx.effectGain()==100&&fx.soundtrack().musicGain()==0);
  var music=StudioAudioPolicy.mix(true,false,100,100,100,100);
  require(music.soundtrack().clip(100)==0&&music.soundtrack().musicGain()==49&&music.effectGain()==49);
  require(StudioAudioPolicy.effectEnd(500,1800,3900,5000,2_000_000)==1600);
  require(StudioAudioPolicy.effectEnd(500,1800,0,5000,2_000_000)==1800);
  reject(()->StudioAudioPolicy.effectEnd(500,1800,4999,5000,2_000_000));
  reject(()->StudioAudioPolicy.effectEnd(500,1801,0,5000,1_800_000));
  System.out.println("StudioAudioPolicyTest passed");
 }
 private static void near(float a,float b){require(Math.abs(a-b)<.0001f);}
 private static void require(boolean ok){if(!ok)throw new AssertionError();}
 private static void reject(Runnable r){
  try{r.run();throw new AssertionError();}catch(IllegalArgumentException ex){}
 }
}
