package com.andrikmetal.eyelocal;

import java.util.Arrays;

/** Conservative extra cue for rough low/mid voiced sound; not a trained growl recognizer. */
final class AudioMarkerGrowl {
 private static final int WINDOW=15_600,RATE=16_000,SIZE=1024,STEP=512,FRAMES=(WINDOW-SIZE)/STEP+1;
 private static final int[] REVERSE=new int[SIZE];
 private static final float[] HANN=new float[SIZE],COS=new float[SIZE/2],SIN=new float[SIZE/2];
 static {
  for(int i=0;i<SIZE;i++){
   REVERSE[i]=Integer.reverse(i)>>>22;
   HANN[i]=(float)(.5-.5*Math.cos(2*Math.PI*i/(SIZE-1)));
  }
  for(int i=0;i<SIZE/2;i++){
   COS[i]=(float)Math.cos(-2*Math.PI*i/SIZE);SIN[i]=(float)Math.sin(-2*Math.PI*i/SIZE);
  }
 }
 record Labels(float harshHuman,float animalGrowling,float animalContext){}
 record Texture(float coverage,float low,float mouth,float periodicity,float periodicFloor,float flatness){}
 private static final Texture QUIET=new Texture(0,0,0,0,0,0);
 private final float[] real=new float[SIZE],imag=new float[SIZE],down=new float[SIZE/4],power=new float[SIZE/4+1];
 private final float[] rms=new float[FRAMES],lows=new float[FRAMES],mouths=new float[FRAMES],
  periodic=new float[FRAMES],flat=new float[FRAMES];

 /** Cheap semantic prefilter, then PCM evidence; generic model "Growling" is an animal label. */
 float score(float[] mono,Labels labels,float vocal,float speech){
  if(labels==null||mono==null||mono.length!=WINDOW)return 0;
  float human=clean(labels.harshHuman),animal=clean(labels.animalGrowling),spoken=clean(speech),song=clean(vocal);
  if(spoken>=.57f||song>=.60f||human<.11f&&animal<.24f)return 0;
  return evidence(assess(mono),labels,song,spoken);
 }
 static float evidence(Texture t,Labels labels,float vocal,float speech){
  float human=clean(labels.harshHuman),animal=clean(labels.animalGrowling),context=clean(labels.animalContext);
  if(!Float.isFinite(t.coverage+t.low+t.mouth+t.periodicity+t.periodicFloor+t.flatness))return 0;
  if(speech>=.57f||vocal>=.60f||t.coverage<.67f||t.periodicity>.68f||t.periodicFloor<.17f||t.flatness<.18f)return 0;
  // A low harsh phrase can still show up as groan, grunt or bellow in the base model.
  if(human>=.125f&&(t.low>=.15f||human>=.43f&&t.mouth>=.27f)&&!(t.low>.96f&&t.mouth<.035f&&human<.22f))
   return Math.min(.72f,.30f+.48f*human);
  // Very conservative fallback for the ambiguous growling class: mid-formant body + irregular voicing.
  // A dog, dark rumble, distorted instrument or high unvoiced sound cannot enter by score alone.
  if(animal>=.24f&&context<.70f&&t.low>=.23f&&t.low<=.76f&&t.mouth>=.20f&&
     t.periodicity<=.42f&&t.flatness>=.31f)
   return Math.min(.56f,.29f+.27f*animal);
  return 0;
 }
 Texture assess(float[] x){
  float peak=0;
  for(int frame=0;frame<FRAMES;frame++){
   int at=frame*STEP;double energy=0;
   for(int i=0;i<SIZE;i++){float v=finite(x[at+i]);energy+=v*v;}
   rms[frame]=(float)Math.sqrt(energy/SIZE);peak=Math.max(peak,rms[frame]);
  }
  if(peak<.004f)return QUIET;
  float threshold=Math.max(.004f,.23f*peak);int used=0;
  for(int frame=0;frame<FRAMES;frame++){
   if(rms[frame]<=threshold)continue;
   int at=frame*STEP;
   Arrays.fill(imag,0f);
   float mean=0;
   for(int i=0;i<SIZE/4;i++){
    int j=at+4*i;
    float sample=(finite(x[j])+finite(x[j+1])+finite(x[j+2])+finite(x[j+3]))*.25f;
    down[i]=sample;mean+=sample;
   }
   mean/=down.length;power[0]=0;
   for(int i=0;i<down.length;i++){down[i]-=mean;power[i+1]=power[i]+down[i]*down[i];}
   float h=0;
   for(int lag=13;lag<88;lag++){
    double dot=0;
    for(int i=lag;i<down.length;i++)dot+=down[i]*down[i-lag];
    double energy=power[down.length-lag]*(power[down.length]-power[lag]);
    if(energy>1e-14)h=Math.max(h,(float)(dot/Math.sqrt(energy)));
   }
   for(int i=0;i<SIZE;i++)real[REVERSE[i]]=finite(x[at+i])*HANN[i];
   fft();
   double total=0,low=0,mouth=0,sum=0,logs=0;int bins=0;
   for(int i=7;i<=467;i++){
    double band=real[i]*real[i]+imag[i]*imag[i]+1e-10;
    float hz=i*(RATE/(float)SIZE);total+=band;
    if(hz<480)low+=band;else if(hz<1650)mouth+=band;
    if(hz>=450&&hz<=4200){double amp=Math.sqrt(band);sum+=amp;logs+=Math.log(amp);bins++;}
   }
   lows[used]=(float)(low/total);mouths[used]=(float)(mouth/total);
   periodic[used]=Math.min(1,h);flat[used]=(float)(Math.exp(logs/bins)/(sum/bins));
   used++;
  }
  if(used==0)return QUIET;
  Arrays.sort(periodic,0,used);
  return new Texture(used/(float)FRAMES,median(lows,used),median(mouths,used),
    middle(periodic,used),periodic[(used-1)/4],median(flat,used));
 }
 private void fft(){
  for(int size=2;size<=SIZE;size*=2){
   int half=size/2,step=SIZE/size;
   for(int start=0;start<SIZE;start+=size)for(int j=0;j<half;j++){
    int a=start+j,b=a+half,c=j*step;
    float re=real[b]*COS[c]-imag[b]*SIN[c],im=real[b]*SIN[c]+imag[b]*COS[c];
    real[b]=real[a]-re;imag[b]=imag[a]-im;real[a]+=re;imag[a]+=im;
   }
  }
 }
 private static float median(float[] v,int n){Arrays.sort(v,0,n);return middle(v,n);}
 private static float middle(float[] v,int n){return (v[(n-1)/2]+v[n/2])*.5f;}
 private static float clean(float x){return Float.isFinite(x)?Math.max(0,Math.min(1,x)):0;}
 private static float finite(float x){return Float.isFinite(x)?Math.max(-1,Math.min(1,x)):0;}
}
