package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Bounded, streaming mono/stereo mastering measurements.
 * Integrated: K-weighting, full 400 ms windows stepped every 100 ms, -70/-10 LU gating (BS.1770).
 * Short term/LRA: full 3 s windows stepped every 100 ms, -70/-20 LU and P95-P10 for LRA (EBU 3342).
 * Gate distributions use 0.05 dB bins but retain unquantized energy sums for the integrated mean.
 * Interpolation uses a 24-tap, four-phase windowed-sinc true-peak estimator, not a certified meter.
 */
final class MasterAnalysis {
 static final String[] BAND_LABELS={"0–60","60–120","120–250","250–500","500–1k","1–2k","2–4k","4–8k","8–12k","12k+"};
 private static final double[] BAND_EDGES={60,120,250,500,1000,2000,4000,8000,12000};
 private static final double FULL_SCALE_16=(32767.0/32768.0);
 private static final double NEG=Double.NEGATIVE_INFINITY;
 private static final int TAPS=24;
 private static final double[][] FIR=peakKernel();

 record Result(int rate,int channels,long frames,double durationSeconds,double lufsI,double lufsSMax,
               double lra,double truePeakDbtp,double rmsDbfs,double crestDb,
               double phaseCorrelation,double stereoWidth,long clippedSamples,
               double[] bandDb,double[] waveform,double[] lufsSTimeline,SpectrumTimeline spectrumTimeline,
               ClipLevels clipLevels,List<String> recommendations){
  Result {
   bandDb=bandDb.clone();waveform=waveform.clone();lufsSTimeline=lufsSTimeline.clone();
   recommendations=List.copyOf(recommendations);
  }
  @Override public double[] bandDb(){return bandDb.clone();}
  @Override public double[] waveform(){return waveform.clone();}
  @Override public double[] lufsSTimeline(){return lufsSTimeline.clone();}
  double[] spectrumDb(){return bandDb();}
 }

 private final int rate,channels,hop;
 private final Filter[] shelf,highPass;
 private final double[] recent=new double[30];
 private final Histogram integrated=new Histogram(),shortTerm=new Histogram();
 private final ClipLevels clipLevels=new ClipLevels();
 private final Envelope wave=new Envelope(),shortTimeline=new Envelope();
 private final Spectrum spectrum;
 private final float[][] history;
 private long frames,hops,clipped;
 private int position,hopCount;
 private double kEnergy,rollingShort,sumL,sumR,sumLR,samplePeak,truePeak,blockPeak,sMax=NEG;
 private Result result;

 MasterAnalysis(int rate,int channels){
  if(rate<8000||rate>192000||(channels!=1&&channels!=2))
   throw new IllegalArgumentException("Для анализа нужны моно или стерео, 8–192 кГц.");
  this.rate=rate;this.channels=channels;hop=(rate+5)/10;
  shelf=new Filter[channels];highPass=new Filter[channels];history=new float[channels][TAPS*2];
  for(int c=0;c<channels;c++){
   // Bilinear transform of the BS.1770 shelf and RLB stage; 48 kHz matches the tabulated coefficients.
   double k=Math.tan(Math.PI*1681.974450955533/rate),q=.7071752369554196,vh=Math.pow(10,3.999843853973347/20);
   double vb=Math.pow(vh,.4996667741545416),d=1+k/q+k*k;
   shelf[c]=new Filter((vh+vb*k/q+k*k)/d,2*(k*k-vh)/d,(vh-vb*k/q+k*k)/d,2*(k*k-1)/d,(1-k/q+k*k)/d);
   k=Math.tan(Math.PI*38.13547087602444/rate);q=.5003270373238773;d=1+k/q+k*k;
   highPass[c]=new Filter(1,-2,1,2*(k*k-1)/d,(1-k/q+k*k)/d);
  }
  spectrum=new Spectrum(rate,channels);
 }

 void add(float left,float right){
  if(result!=null)throw new IllegalStateException("Анализ завершён.");
  if(!Float.isFinite(left)||(channels==2&&!Float.isFinite(right)))
   throw new IllegalArgumentException("Некорректный отсчёт PCM.");
  if(channels==1)right=0;
  sumL+=(double)left*left;sumR+=(double)right*right;sumLR+=(double)left*right;
  double a=Math.abs(left),b=Math.abs(right);
  if(a>=FULL_SCALE_16)clipped++;
  if(b>=FULL_SCALE_16)clipped++;
  double peak=Math.max(a,b);
  samplePeak=Math.max(samplePeak,peak);
  blockPeak=Math.max(blockPeak,peak);
  for(int c=0;c<channels;c++){
   float x=c==0?left:right;
   double y=highPass[c].sample(shelf[c].sample(x));
   kEnergy+=y*y;
   peakSample(c,x);
  }
  if(++position==TAPS)position=0;
  spectrum.add(left,right);
  frames++;
  if(++hopCount==hop)flushHop();
 }

 private void flushHop(){
  int i=(int)(hops%recent.length);
  rollingShort+=kEnergy-recent[i];recent[i]=kEnergy;
  hops++;
  if(hops>=4){
   double e=(recent[i]+recent[(i+29)%30]+recent[(i+28)%30]+recent[(i+27)%30])/(4*hop);
   integrated.add(e);clipLevels.add(e);
  }
  double s=NEG;
  if(hops>=30){
   double e=Math.max(0,rollingShort/(30*hop));
   shortTerm.add(e);s=lufs(e);sMax=Math.max(sMax,s);
  }
  wave.add(blockPeak);shortTimeline.add(s);
  kEnergy=0;blockPeak=0;hopCount=0;
 }

 private void peakSample(int ch,float x){
  float[] h=history[ch];
  h[position]=h[position+TAPS]=x;
  truePeak=Math.max(truePeak,Math.abs(x));
  int start=position+1;
  for(double[] kernel:FIR){
   double p=0;
   for(int i=0;i<TAPS;i++)p+=kernel[i]*h[start+i];
   truePeak=Math.max(truePeak,Math.abs(p));
  }
 }

 Result finish(){
  if(result!=null)return result;
  // Include zero-extended filter tail; never feed the loudness or spectrum synthetic PCM.
  for(int i=0;i<TAPS;i++){
   for(int c=0;c<channels;c++)peakSample(c,0);
   if(++position==TAPS)position=0;
  }
  if(hopCount>0){wave.add(blockPeak);shortTimeline.add(sMax==NEG?NEG:
     (hops>=30?lufs(Math.max(0,rollingShort/(30*hop))):NEG));}

  double overall=integrated.gated(-10);
  double range=shortTerm.loudnessRange();
  double rms=frames>0?powerDb((sumL+sumR)/(frames*channels)):NEG;
  double phase=channels==2&&sumL>0&&sumR>0?clamp(sumLR/Math.sqrt(sumL*sumR),-1,1):Double.NaN;
  double width=channels==2&&sumL+sumR>0?Math.sqrt(clamp((sumL+sumR-2*sumLR)/(2*(sumL+sumR)),0,1)):Double.NaN;
  double tp=amplitudeDb(truePeak);
  double crest=samplePeak>0&&Double.isFinite(rms)?amplitudeDb(samplePeak)-rms:Double.NaN;
  double[] bands=spectrum.finish();
  result=new Result(rate,channels,frames,(double)frames/rate,overall,sMax,range,tp,rms,crest,phase,width,clipped,
    bands,wave.series(),shortTimeline.series(),spectrum.timeline(),clipLevels,
    advice(overall,range,tp,crest,phase,width,clipped,bands));
  return result;
 }

 private static List<String> advice(double loudness,double lra,double tp,double crest,double phase,
                                    double width,long clipped,double[] bands){
  List<String> tips=new ArrayList<>();
  if(!Double.isFinite(loudness)){
   tips.add("Громкость не определена: фрагмент слишком короткий или ниже абсолютного порога.");
   return tips;
  }
  if(clipped>0)tips.add("Есть отсчёты у цифрового потолка. Проверь исходник на клиппинг: снижение уровня не восстановит срезанные пики.");
  else if(tp>-1)tips.add("Мало запаса по пикам. Проверь потолок True Peak после обработки и кодирования.");
  if(crest<7)tips.add("Невысокий пик-фактор. Начни без компрессии, чтобы не потерять атаку.");
  else if(lra>14)tips.add("Заметный диапазон громкости. Проверь тихие и громкие фрагменты перед компрессией.");
  if(phase<-.10||width>.80)tips.add("Возможны фазовые потери в моно. Проверь совместимость, не расширяй стерео вслепую.");
  if(bands[0]>-4&&bands[0]>bands[1]+4)tips.add("Много энергии ниже 60 Гц. Проверь, не забирает ли суббас запас у бочки и баса.");
  if(Math.max(bands[7],bands[8])>-9&&Math.max(bands[7],bands[8])>bands[5]+2)
   tips.add("Много энергии в верхних полосах. Проверь резкость; динамическая коррекция предпочтительнее постоянного среза.");
  if(tips.isEmpty())tips.add("Явных технических предупреждений нет. Сравни на выровненной громкости и обрабатывай только при необходимости.");
  return tips;
 }

 private static double lufs(double e){return -.691+powerDb(e);}
 private static double powerDb(double e){return e>0?10*Math.log10(e):NEG;}
 private static double amplitudeDb(double e){return e>0?20*Math.log10(e):NEG;}
 private static double clamp(double x,double lo,double hi){return Math.max(lo,Math.min(x,hi));}

 private static final class Filter {
  final double b0,b1,b2,a1,a2;double z1,z2;
  Filter(double b0,double b1,double b2,double a1,double a2){this.b0=b0;this.b1=b1;this.b2=b2;this.a1=a1;this.a2=a2;}
  double sample(double x){double y=b0*x+z1;z1=b1*x-a1*y+z2;z2=b2*x-a2*y;return y;}
 }

 private static double[][] peakKernel(){
  double[][] k=new double[3][TAPS];
  for(int phase=0;phase<3;phase++){
   double sum=0;
   for(int i=0;i<TAPS;i++){
    double d=i-(TAPS/2-1)-(phase+1)/4.0,a=Math.PI*d;
    k[phase][i]=Math.sin(a)/a*(.42+.5*Math.cos(a/(TAPS/2))+.08*Math.cos(2*a/(TAPS/2)));
    sum+=k[phase][i];
   }
   for(int i=0;i<TAPS;i++)k[phase][i]/=sum;
  }
  return k;
 }

 /** Keep the same 400 ms K-weighted blocks used for LUFS-I, at most 256 KiB per track.
  * A/B can gate just the chosen excerpt even if the song has a much louder chorus. */
 static final class ClipLevels {
  private static final int CAP=65536;
  private float[] blocks=new float[128];
  private int size;
  private void add(double energy){
   if(size==CAP)return;
   if(size==blocks.length)blocks=Arrays.copyOf(blocks,size*2);
   blocks[size++]=(float)energy;
  }
  double integrated(int fromMs,int toMs){
   int first=Math.max(0,(int)Math.ceil(fromMs/100.0));
   int last=(int)Math.floor(toMs/100.0)-4;
   if(first>last||last>=size)return Double.NaN;
   Histogram clip=new Histogram();
   for(int i=first;i<=last;i++)clip.add(blocks[i]);
   return clip.gated(-10);
  }

  // Avoid comparing a silent intro with itself on the first tap. Require a sustained
  // passage, not a single loud transient. Once the listener seeks, their cursor wins.
  int firstPassage(int lengthMs,int durationMs,double trackLufs){
   int span=lengthMs/100-3,available=Math.min(size,durationMs/100-3);
   if(span<=0||available<=span||!Double.isFinite(trackLufs))return 0;
   double gate=Math.pow(10,(Math.max(-70,trackLufs-8)+.691)/10);
   int active=0,best=0,from=0;
   for(int end=0;end<available;end++){
    if(blocks[end]>=gate)active++;
    if(end>=span&&blocks[end-span]>=gate)active--;
    int start=end-span+1;
    if(start<0||blocks[start]<gate||active<=best)continue;
    best=active;from=start*100;
    if(active*5>=span*4)break;
   }
   return from;
  }
 }

 private static final class Histogram {
  static final double FLOOR=-70,STEP=.05;
  static final int BINS=3000;
  final long[] count=new long[BINS];
  final double[] sum=new double[BINS];
  long n;double total;
  void add(double e){
   double l=lufs(e);
   if(l<FLOOR||!Double.isFinite(l))return;
   int i=index(l);
   count[i]++;sum[i]+=e;n++;total+=e;
  }
  private int index(double l){return (int)clamp(Math.floor((l-FLOOR)/STEP),0,BINS-1);}
  private int start(double relative){return index(Math.max(FLOOR,lufs(total/n)+relative));}
  double gated(double relative){
   if(n==0)return NEG;
   int first=start(relative);long good=0;double energy=0;
   for(int i=first;i<BINS;i++){good+=count[i];energy+=sum[i];}
   return good>0?lufs(energy/good):NEG;
  }
  double loudnessRange(){
   if(n<2)return Double.NaN;
   int first=start(-20);long good=0;
   for(int i=first;i<BINS;i++)good+=count[i];
   if(good<2)return Double.NaN;
   return percentile(first,good,.95)-percentile(first,good,.10);
  }
  private double percentile(int first,long good,double p){
   long target=(long)Math.floor((good-1)*p+.5),running=0;
   for(int i=first;i<BINS;i++){
    running+=count[i];
    if(running>target)return lufs(sum[i]/count[i]);
   }
   throw new IllegalStateException("Пустой диапазон.");
  }
 }

 /** Pairwise maximum compaction; only the last point may cover a partial time bin. */
 private static final class Envelope {
  private static final int LIMIT=512;
  final double[] values=new double[LIMIT];
  int size;long stride=1,used;
  void add(double value){
   if(size==LIMIT){
    for(int i=0;i<LIMIT/2;i++)values[i]=Math.max(values[2*i],values[2*i+1]);
    size=LIMIT/2;stride*=2;
   }
   values[size]=used==0?value:Math.max(values[size],value);
   if(++used==stride){used=0;size++;}
  }
  double[] series(){return Arrays.copyOf(values,size+(used>0?1:0));}
 }

 /** Packed, bounded snapshots of channel-averaged band power in dBFS, paired with actual FFT times. */
 static final class SpectrumTimeline {
  private final int[] time;
  private final byte[] levels;
  private SpectrumTimeline(int[] time,byte[] levels){this.time=time;this.levels=levels;}
  int size(){return time.length;}
  double dbAt(int ms,int band){
   if(time.length==0||band<0||band>=BAND_LABELS.length)return -90;
   int i=Arrays.binarySearch(time,ms),n=BAND_LABELS.length;
   if(i>=0)return levels[i*n+band];
   i=-i-1;
   if(i==0)return levels[band];
   if(i>=time.length)return levels[(time.length-1)*n+band];
   double t=(ms-time[i-1])/(double)(time[i]-time[i-1]);
   return levels[(i-1)*n+band]*(1-t)+levels[i*n+band]*t;
  }
 }

 /** Sparse Hann-windowed FFT, accumulating power per channel (anti-phase does not cancel bands). */
 private static final class Spectrum {
  final int rate,channels,n,shift,spread,mask;
  final int[] rev,bandAt;
  final float[][] history;
  final double[] cos,sin,window,re,im,power=new double[BAND_LABELS.length];
  private static final int CAP=8192;
  final int[] times=new int[CAP];
  final byte[] levels=new byte[CAP*BAND_LABELS.length];
  final double[] local=new double[BAND_LABELS.length];
  int kept,skip=1;
  long samples,windows;
  int write,leftToFft;
  Spectrum(int rate,int channels){
   this.rate=rate;this.channels=channels;
   n=rate>=88200?8192:4096;shift=Integer.numberOfTrailingZeros(n);mask=n-1;
   spread=Math.max(n/2,rate/8);leftToFft=n;
   history=new float[channels][n];rev=new int[n];bandAt=new int[n/2+1];
   cos=new double[n/2];sin=new double[n/2];window=new double[n];
   re=new double[n];im=new double[n];
   for(int i=0;i<n;i++){
    rev[i]=Integer.reverse(i)>>>(32-shift);
    window[i]=.5-.5*Math.cos(2*Math.PI*i/(n-1));
    if(i<n/2){cos[i]=Math.cos(2*Math.PI*i/n);sin[i]=-Math.sin(2*Math.PI*i/n);}
   }
   for(int i=0;i<bandAt.length;i++){
    double f=(double)i*rate/n;int b=0;
    while(b<BAND_EDGES.length&&f>=BAND_EDGES[b])b++;
    bandAt[i]=b;
   }
  }
  void add(float l,float r){
   history[0][write]=l;if(channels==2)history[1][write]=r;
   write=(write+1)&mask;samples++;
   if(--leftToFft==0){analyze(n);leftToFft=spread;}
  }
  void analyze(int filled){
   Arrays.fill(local,0);
   for(int ch=0;ch<channels;ch++){
    for(int i=0;i<n;i++){
     double hann=filled==n?window[i]:i<filled&&filled>1?.5-.5*Math.cos(2*Math.PI*i/(filled-1)):1;
     re[rev[i]]=i<filled?history[ch][(write-filled+i)&mask]*hann:0;
     im[rev[i]]=0;
    }
    for(int size=2;size<=n;size*=2){
     int half=size/2,step=n/size;
     for(int off=0;off<n;off+=size)for(int j=0;j<half;j++){
      int a=off+j,b=a+half,k=j*step;
      double x=re[b]*cos[k]-im[b]*sin[k],y=re[b]*sin[k]+im[b]*cos[k];
      re[b]=re[a]-x;im[b]=im[a]-y;re[a]+=x;im[a]+=y;
     }
    }
    for(int k=1;k<=n/2;k++)local[bandAt[k]]+=(re[k]*re[k]+im[k]*im[k])*(k==n/2?1:2);
   }
   for(int i=0;i<local.length;i++)power[i]+=local[i];
   if(windows%skip==0){
    if(kept==CAP){
     for(int j=0;j<CAP/2;j++){
      times[j]=times[j*2];
      System.arraycopy(levels,j*2*local.length,levels,j*local.length,local.length);
     }
     kept=CAP/2;skip*=2;
    }
    times[kept]=(int)Math.min(Integer.MAX_VALUE,(samples-filled*.5)*1000/rate);
    // Mean squared PCM, correcting Parseval and the Hann window's energy.
    double divisor=n*(double)filled*channels*.375;
    for(int j=0;j<local.length;j++)
     levels[kept*local.length+j]=(byte)Math.round(Math.max(-90,Math.min(0,powerDb(local[j]/divisor))));
    kept++;
   }
   windows++;
  }
  SpectrumTimeline timeline(){return new SpectrumTimeline(Arrays.copyOf(times,kept),
      Arrays.copyOf(levels,kept*local.length));}

  double[] finish(){
   if(windows==0&&samples>1)analyze((int)Math.min(samples,n));
   else if(windows>0&&leftToFft<spread/2)analyze(n);
   double total=0;for(double e:power)total+=e;
   double[] r=new double[power.length];
   for(int i=0;i<r.length;i++){
    double lo=i==0?0:BAND_EDGES[i-1];
    r[i]=lo>rate/2.0||!(total>0)?Double.NaN:Math.max(-120,powerDb(power[i]/total));
   }
   return r;
  }
 }
}
