package com.andrikmetal.eyelocal;

/** Streaming stereo-linked mastering DSP. One instance per track; no peak ceiling or resampling here. */
final class MasterDsp {
 record Settings(double eqHz,double eqQ,double eqDb,double bassDb,double trebleDb,
                 double compThresholdDb,double compRatio,
                 double dynamicHz,double dynamicThresholdDb,double dynamicDepthDb,
                 double deEssHz,double deEssThresholdDb,double deEssDepthDb,
                 double width,double midDb,double sideDb,double saturation,double presenceDb,long studio) {
  Settings(double eqHz,double eqQ,double eqDb,double bassDb,double trebleDb,double compThresholdDb,double compRatio,
    double dynamicHz,double dynamicThresholdDb,double dynamicDepthDb,double deEssHz,double deEssThresholdDb,
    double deEssDepthDb,double width,double midDb,double sideDb,double saturation,double presenceDb){
   this(eqHz,eqQ,eqDb,bassDb,trebleDb,compThresholdDb,compRatio,dynamicHz,dynamicThresholdDb,dynamicDepthDb,
    deEssHz,deEssThresholdDb,deEssDepthDb,width,midDb,sideDb,saturation,presenceDb,0);
  }
  Settings withStudio(long bits){
   return new Settings(eqHz,eqQ,eqDb,bassDb,trebleDb,compThresholdDb,compRatio,dynamicHz,dynamicThresholdDb,
    dynamicDepthDb,deEssHz,deEssThresholdDb,deEssDepthDb,width,midDb,sideDb,saturation,presenceDb,bits);
  }
  static Settings neutral(){
   return new Settings(1000,1,0,0,0,-18,1,3500,-20,0,7200,-22,0,1,0,0,0,0);
  }
 }

 /** Immutable value carried through preview, export, album rendering and saved profiles. Signed half-dB ticks;
  * zero is the neutral 146 state. Bypass affects only faders, leaving the three tone dials independent. */
 static final class Graphic {
  static final int COUNT=10,MID=10;
  private static final double[] HZ={31.5,63,125,250,500,1000,2000,4000,8000,16000};
  static final long BYPASS=1L<<56;
  static double hz(int i){return i==MID?1000:HZ[i];}
  static boolean supported(int rate,int i){return hz(i)<rate*.49;}
  static double gain(long value,int i){
   if(i<0||i>MID)throw new IllegalArgumentException("Invalid EQ band");
   int bits=i==MID?6:5, shift=i*5, ticks=((int)(value>>>shift))&((1<<bits)-1);
   return (ticks<<(32-bits)>>(32-bits))*.5;
  }
  static long set(long value,int i,double gain){
   if(i<0||i>MID||!Double.isFinite(gain))throw new IllegalArgumentException("Invalid EQ setting");
   int limit=i==MID?12:6,shift=i*5;long mask=i==MID?63L:31L;
   long ticks=Math.round(2*Math.max(-limit,Math.min(limit,gain)));
   return (value&~(mask<<shift))|((ticks&mask)<<shift);
  }
  static long validated(long v){
   if((v>>>57)!=0)throw new IllegalArgumentException("Invalid EQ flags");
   for(int i=0;i<=MID;i++)if(Math.abs(gain(v,i))>(i==MID?12:6))throw new IllegalArgumentException("Invalid EQ gain");
   return v;
  }
  static Filter[] filters(int rate,long v){
   if(v==0)return EMPTY;
   Filter[] list=new Filter[COUNT+1];int n=0;
   for(int i=0;i<=MID;i++){
    double gain=gain(v,i);if(gain==0 || !supported(rate,i) || (i<MID&&(v&BYPASS)!=0))continue;
    list[n++]=Filter.peak(rate,hz(i),i==MID?.70710678:1.41421356,gain);
   }
   return n==0?EMPTY:java.util.Arrays.copyOf(list,n);
  }
  private static final Filter[] EMPTY=new Filter[0];
 }
 private final Filter[][] graphic;
 private final int channels;
 private final boolean stereoAdjust, bypass;
 private final Filter[] bass,eq,treble,presence;
 private final Multiband comp;
 private final BandCut dynamic,deEss;
 private final double mg,sg,drive,mix;

 MasterDsp(int rate,int channels,Settings settings) {
  if(rate<8000 || rate>192000 || (channels!=1 && channels!=2))throw new IllegalArgumentException("Mono/stereo PCM at 8–192 kHz");
  if(settings==null)throw new NullPointerException("settings");
  this.channels=channels;
  EqShape shape=new EqShape(rate,settings.eqHz,settings.eqQ,settings.eqDb,settings.bassDb,settings.trebleDb,settings.presenceDb,settings.studio);
  graphic=new Filter[shape.extra.length][];for(int i=0;i<graphic.length;i++)graphic[i]=setup(channels,shape.extra[i]);
  bass=shape.bass==null?null:setup(channels,shape.bass);
  eq=shape.bell==null?null:setup(channels,shape.bell);
  presence=shape.presence==null?null:setup(channels,shape.presence);
  treble=shape.treble==null?null:setup(channels,shape.treble);
  double ratio=bound(settings.compRatio,1,1,12);
  comp=ratio==1?null:new Multiband(rate,channels,bound(settings.compThresholdDb,-18,-60,0),ratio);
  double depth=bound(settings.dynamicDepthDb,0,0,18);
  dynamic=depth==0?null:new BandCut(rate,channels,hz(rate,settings.dynamicHz,3500),1.9,
    bound(settings.dynamicThresholdDb,-20,-65,0),depth,12,100);
  depth=bound(settings.deEssDepthDb,0,0,18);
  deEss=depth==0?null:new BandCut(rate,channels,hz(rate,settings.deEssHz,7200),1.15,
    bound(settings.deEssThresholdDb,-22,-65,0),depth,3,68);
  double wd=bound(settings.width,1,0,2);
  mg=amp(bound(settings.midDb,0,-18,9));
  sg=wd*amp(bound(settings.sideDb,0,-18,9));
  stereoAdjust=mg!=1 || (channels==2&&sg!=1);
  mix=bound(settings.saturation,0,0,1);drive=1+1.5*mix;
  bypass=graphic.length==0&&bass==null&&eq==null&&presence==null&&treble==null&&comp==null&&dynamic==null&&deEss==null&&!stereoAdjust&&mix==0;
 }

 /** Interleaved float PCM, sample-for-sample in place. Allows sample peaks above 0 dBFS for later limiting. */
 void process(float[] interleaved,int frames) {
  if(frames<0||frames>interleaved.length/channels)throw new IllegalArgumentException("Invalid PCM frame count");
  if(bypass)return;
  boolean isStereo=channels==2;
  for(int i=0,end=frames*channels;i<end;i+=channels){
   double l=equalize(safe(interleaved[i]),0);
   double r=isStereo?equalize(safe(interleaved[i+1]),1):l;
   if(comp!=null){comp.apply(l,r);l=comp.left;r=comp.right;}
   if(dynamic!=null){dynamic.apply(l,r);l=dynamic.left;r=dynamic.right;}
   if(deEss!=null){deEss.apply(l,r);l=deEss.left;r=deEss.right;}
   if(stereoAdjust){
    if(isStereo){
     double mid=(l+r)*.5*mg,side=(l-r)*.5*sg;
     l=mid+side;r=mid-side;
    }else l*=mg;
   }
   if(mix!=0){
    l=l*(1-mix)+Math.tanh(l*drive)*(mix/drive);
    if(isStereo)r=r*(1-mix)+Math.tanh(r*drive)*(mix/drive);
   }
   interleaved[i]=(float)l;
   if(isStereo)interleaved[i+1]=(float)r;
  }
 }

 /** Static tonal filters only (excludes signal-dependent effects). Also drives the Pro graph. */
 static final class EqShape {
  final int rate;
  final double centerHz;
  private final Filter bass,bell,treble,presence;
  final Filter[] extra;
  EqShape(int rate,double centerHz,double q,double bellDb,double bassDb,double trebleDb,double presenceDb){
   this(rate,centerHz,q,bellDb,bassDb,trebleDb,presenceDb,0);
  }
  EqShape(int rate,double centerHz,double q,double bellDb,double bassDb,double trebleDb,double presenceDb,long studio){
   extra=Graphic.filters(rate,studio);
   this.rate=rate;
   this.centerHz=hz(rate,centerHz,1000);
   double db=bound(bassDb,0,-12,12);
   bass=db==0?null:Filter.shelf(rate,120,db,false);
   db=bound(bellDb,0,-12,12);
   bell=db==0?null:Filter.peak(rate,this.centerHz,bound(q,1,.25,12),db);
   db=bound(presenceDb,0,-6,6);
   presence=db==0?null:Filter.peak(rate,2400,.85,db);
   db=bound(trebleDb,0,-12,12);
   treble=db==0?null:Filter.shelf(rate,Math.min(8500,rate*.4),db,true);
  }
  double fixedDbAt(double frequency){
   double w=angle(frequency);
   double out=0;for(Filter f:extra)out+=f.dbAt(w);
   return out+(bass==null?0:bass.dbAt(w))+(treble==null?0:treble.dbAt(w))+(presence==null?0:presence.dbAt(w));
  }
  double dbAt(double frequency){
   return fixedDbAt(frequency)+(bell==null?0:bell.dbAt(angle(frequency)));
  }
  private double angle(double frequency){
   return 2*Math.PI*bound(frequency,0,0,rate*.5)/rate;
  }
 }

 private double equalize(double x,int channel){
  if(bass!=null)x=bass[channel].apply(x);
  if(eq!=null)x=eq[channel].apply(x);
  if(presence!=null)x=presence[channel].apply(x);
  if(treble!=null)x=treble[channel].apply(x);
  for(Filter[] f:graphic)x=f[channel].apply(x);
  return x;
 }

 private static double bound(double x,double fallback,double min,double max){
  return Double.isFinite(x)?Math.max(min,Math.min(max,x)):fallback;
 }
 private static double hz(int rate,double x,double fallback){return bound(x,Math.min(fallback,rate*.44),20,rate*.44);}
 private static double safe(float v){return Float.isFinite(v)?Math.max(-8,Math.min(8,v)):0;}
 private static double amp(double db){return Math.pow(10,.05*db);}
 private static double smoothing(int rate,double ms){return -Math.expm1(-1000/(ms*rate));}
 private static Filter[] setup(int channels,Filter a){return channels==1?new Filter[]{a}:new Filter[]{a,a.copy()};}

 /** TPT first-order low pass. Difference bands reconstruct the source exactly at unity. */
 private static final class Pole {
  final double g;
  double z;
  Pole(int rate,double hz){double t=Math.tan(Math.PI*hz/rate);g=t/(1+t);}
  double low(double x){double v=g*(x-z),out=z+v;z=out+v;return out;}
 }

 private static final class Multiband {
  final Pole lowL,wideL,lowR,wideR;
  final Envelope low,mid,high;
  double left,right;
  Multiband(int rate,int channels,double threshold,double ratio){
   lowL=new Pole(rate,170);
   wideL=new Pole(rate,Math.min(3200,.4*rate));
   lowR=channels==2?new Pole(rate,170):null;
   wideR=channels==2?new Pole(rate,Math.min(3200,.4*rate)):null;
   double slope=1-1/ratio;
   // Broad crossover and moderate low-band attack preserve kick/snare attacks.
   low=new Envelope(rate,26,135,threshold,slope,14,5);
   mid=new Envelope(rate,17,100,threshold,slope,14,5);
   high=new Envelope(rate,9,72,threshold,slope,14,5);
  }
  void apply(double l,double r){
   double loL=lowL.low(l),broadL=wideL.low(l),midL=broadL-loL,hiL=l-broadL;
   double loR=lowR==null?loL:lowR.low(r),broadR=wideR==null?broadL:wideR.low(r);
   double midR=broadR-loR,hiR=r-broadR;
   double lG=low.gain(loL,loR),mG=mid.gain(midL,midR),hG=high.gain(hiL,hiR);
   left=l+(lG-1)*loL+(mG-1)*midL+(hG-1)*hiL;
   right=r+(lG-1)*loR+(mG-1)*midR+(hG-1)*hiR;
  }
 }

 /** Parallel band rejection with a linked detector and independently configurable maximum depth. */
 private static final class BandCut {
  final Filter lo,ro;
  final Envelope envelope;
  double left,right;
  BandCut(int rate,int channels,double hz,double q,double threshold,double depth,double a,double r){
   lo=Filter.band(rate,hz,q);ro=channels==2?lo.copy():null;
   envelope=new Envelope(rate,a,r,threshold,.8,depth,3);
  }
  void apply(double l,double r){
   double bl=lo.apply(l),br=ro==null?bl:ro.apply(r);
   double g=envelope.gain(bl,br)-1;
   left=l+g*bl;right=r+g*br;
  }
 }

 /**
  * Linked RMS power envelope; soft-knee decibel target at a fixed sample-clock cadence.
  * A separate fast gain smoother avoids zippering across control updates.
  */
 private static final class Envelope {
  final double rise,fall,attack,release,threshold,slope,maximum,knee;
  final int step;
  int phase;
  double power,target=1,gain=1;
  Envelope(int rate,double a,double r,double threshold,double slope,double maximum,double knee){
   rise=smoothing(rate,a);fall=smoothing(rate,r);
   attack=smoothing(rate,Math.min(6,a*.45));release=smoothing(rate,Math.min(28,r*.35));
   this.threshold=threshold;this.slope=slope;this.maximum=maximum;this.knee=knee;
   step=Math.max(1,rate/2400);
  }
  double gain(double l,double r){
   double energy=Math.max(l*l,r*r);
   power+=(energy-power)*(energy>power?rise:fall);
   if(++phase==step){
    phase=0;
    double over=10*Math.log10(Math.max(1e-14,power))-threshold, half=knee*.5;
    double reduction=over<=-half?0:over>=half?slope*over:slope*(over+half)*(over+half)/(2*knee);
    target=amp(-Math.min(maximum,reduction));
   }
   gain+=(target-gain)*(target<gain?attack:release);
   return gain;
  }
 }

 /** Normalized transposed-direct-form II biquad; audio cookbook peak/shelf and 0 dB band-pass forms. */
 private static final class Filter {
  final double b0,b1,b2,a1,a2;
  double z1,z2;
  Filter(double b0,double b1,double b2,double a0,double a1,double a2){
   this.b0=b0/a0;this.b1=b1/a0;this.b2=b2/a0;this.a1=a1/a0;this.a2=a2/a0;
  }
  Filter copy(){return new Filter(b0,b1,b2,1,a1,a2);}
  double apply(double x){double y=b0*x+z1;z1=b1*x-a1*y+z2;z2=b2*x-a2*y;return y;}

  double dbAt(double w){
   double c=Math.cos(w),sin=Math.sin(w),c2=Math.cos(2*w),sin2=Math.sin(2*w);
   double reNum=b0+b1*c+b2*c2, imNum=b1*sin+b2*sin2;
   double reDen=1+a1*c+a2*c2, imDen=a1*sin+a2*sin2;
   return 10*Math.log10((reNum*reNum+imNum*imNum)/(reDen*reDen+imDen*imDen));
  }

  static Filter peak(int rate,double hz,double q,double db){
   double w=2*Math.PI*hz/rate,c=Math.cos(w),alpha=Math.sin(w)/(2*q),A=Math.pow(10,db/40);
   return new Filter(1+alpha*A,-2*c,1-alpha*A,1+alpha/A,-2*c,1-alpha/A);
  }
  static Filter band(int rate,double hz,double q){
   double w=2*Math.PI*hz/rate,alpha=Math.sin(w)/(2*q);
   return new Filter(alpha,0,-alpha,1+alpha,-2*Math.cos(w),1-alpha);
  }
  static Filter shelf(int rate,double hz,double db,boolean high){
   double A=Math.pow(10,db/40),w=2*Math.PI*hz/rate,c=Math.cos(w);
   double t=Math.sqrt(2*A)*Math.sin(w),p=A+1,m=A-1;
   if(high)return new Filter(A*(p+m*c+t),-2*A*(m+p*c),A*(p+m*c-t),
      p-m*c+t,2*(m-p*c),p-m*c-t);
   return new Filter(A*(p-m*c+t),2*A*(m-p*c),A*(p-m*c-t),
      p+m*c+t,-2*(m+p*c),p+m*c-t);
  }
 }
}
