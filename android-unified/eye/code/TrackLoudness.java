package com.andrikmetal.eyelocal;

import java.io.*;
import java.util.ArrayList;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

/** Local mono/stereo BS.1770 integrated loudness and fixed-gain/peak-safe WAV rendering. */
final class TrackLoudness {
 static final double PEAK=-1, TOLERANCE=.25;
 enum Goal {
  LUFS_14(-14), LUFS_15(-15), LUFS_16(-16);
  static final Goal DEFAULT=LUFS_14;
  final int lufs;
  Goal(int lufs){this.lufs=lufs;}
  static Goal stored(int value){
   for(Goal goal:values())if(goal.lufs==value)return goal;
   return DEFAULT;
  }
  String label(){return "−"+(-lufs)+" LUFS";}
  String directory(){return lufs+" LUFS";}
 }
 static final long MAX_BYTES=1_000_000_000;
 private static final double FLOOR=Math.pow(10,(-70+.691)/10);
 private static final int TAPS=16;
 private static final double[][] FIR=peakKernel();
 record Result(double before, double after, double peak, boolean limited) {
  boolean reached(Goal goal){ return Math.abs(after-goal.lufs)<=TOLERANCE; }
 }

 static final class Meter {
  final int rate, channels, hop, peakHop;
  final ArrayList<Double> energy=new ArrayList<>();
  final ArrayList<Float> blocks=new ArrayList<>();
  private final double[] recent=new double[4];
  private final Biquad[] shelf, highPass;
  private final float[][] history;
  private double sum, truePeak;
  private float sampleBlockPeak;
  private int position, part, inHop, inPeak;
  long frames;
  Meter(int rate,int channels){
   if(rate<8000||rate>192000||channels<1||channels>2) throw new IllegalArgumentException("Поддерживаются только моно и стерео, 8–192 кГц.");
   this.rate=rate;this.channels=channels;hop=(rate+5)/10;peakHop=Math.max(1,rate/200);
   shelf=new Biquad[channels];highPass=new Biquad[channels];history=new float[channels][TAPS*2];
   for(int c=0;c<channels;c++){
    double k=Math.tan(Math.PI*1681.974450955533/rate),q=.7071752369554196,vh=Math.pow(10,3.999843853973347/20),vb=Math.pow(vh,.4996667741545416), d=1+k/q+k*k;
    shelf[c]=new Biquad((vh+vb*k/q+k*k)/d,2*(k*k-vh)/d,(vh-vb*k/q+k*k)/d,2*(k*k-1)/d,(1-k/q+k*k)/d);
    k=Math.tan(Math.PI*38.13547087602444/rate);q=.5003270373238773;d=1+k/q+k*k;
    highPass[c]=new Biquad(1,-2,1,2*(k*k-1)/d,(1-k/q+k*k)/d);
   }
  }
  void add(float left,float right){
   for(int c=0;c<channels;c++){
    float x=c==0?left:right;
    double y=highPass[c].apply(shelf[c].apply(x));
    sum+=y*y;
    sampleBlockPeak=Math.max(sampleBlockPeak,Math.abs(x));
    peakSample(c,x);
   }
   position=(position+1)&(TAPS-1);
   frames++;
   if(++inHop==hop){
    recent[part%4]=sum;part++;
    if(part>=4)energy.add(Math.max(0,(recent[0]+recent[1]+recent[2]+recent[3])/(4*hop)));
    sum=0;inHop=0;
   }
   if(++inPeak==peakHop){blocks.add(sampleBlockPeak);sampleBlockPeak=0;inPeak=0;}
  }
  private void peakSample(int c,float x){
   float[] h=history[c];h[position]=h[position+TAPS]=x;
   truePeak=Math.max(truePeak,Math.abs(x));
   for(double[] kernel:FIR){
    double p=0;int o=position+1;
    for(int i=0;i<TAPS;i++)p+=kernel[i]*h[o+i];
    truePeak=Math.max(truePeak,Math.abs(p));
   }
  }
  void finish(){
   if(inPeak>0)blocks.add(sampleBlockPeak);
   for(int f=0;f<TAPS;f++){
    for(int c=0;c<channels;c++)peakSample(c,0);
    position=(position+1)&(TAPS-1);
   }
  }
  double peakDb(){return 20*Math.log10(truePeak);}
  double integrated(double gainDb){
   double scale=Math.pow(10,gainDb/10),s=0;int n=0;
   for(double x:energy)if(x*scale>=FLOOR){s+=x;n++;}
   if(n==0)return Double.NEGATIVE_INFINITY;
   double gate=Math.max(FLOOR/scale,s/n/10);s=0;n=0;
   for(double x:energy)if(x>=gate){s+=x;n++;}
   return n==0?Double.NEGATIVE_INFINITY:-.691+10*Math.log10(s/n)+gainDb;
  }
 }
 private static final class Biquad {
  final double b0,b1,b2,a1,a2;double z1,z2;
  Biquad(double b0,double b1,double b2,double a1,double a2){this.b0=b0;this.b1=b1;this.b2=b2;this.a1=a1;this.a2=a2;}
  double apply(double x){double y=b0*x+z1;z1=b1*x-a1*y+z2;z2=b2*x-a2*y;return y;}
 }
 private static double[][] peakKernel(){
  double[][] k=new double[3][TAPS];
  for(int p=0;p<3;p++){
   double sum=0;
   for(int i=0;i<TAPS;i++){
    double d=i-(TAPS/2-1)-(p+1)/4.0;
    double a=Math.PI*d;
    k[p][i]=Math.sin(a)/a*(.42+.5*Math.cos(a/(TAPS/2))+.08*Math.cos(2*a/(TAPS/2)));
    sum+=k[p][i];
   }
   for(int i=0;i<TAPS;i++)k[p][i]/=sum;
  }
  return k;
 }
 static void check(BooleanSupplier canceled){if(canceled.getAsBoolean())throw new CancellationException();}
 static Result render(File raw,File wav,Meter input,Goal goal,BooleanSupplier canceled)throws IOException{
  return render(raw,wav,input,goal.lufs,PEAK,canceled);
 }
 static Result render(File raw,File wav,Meter input,double target,double ceiling,BooleanSupplier canceled)throws IOException{
  double before=input.integrated(0);
  if(!Double.isFinite(before))throw new IOException("Тишина или аудио короче 0,4 секунды.");
  double request=target-before;
  // Re-evaluate the absolute gate at the proposed gain, especially for songs with quiet tails.
  for(int i=0;i<4;i++){double at=input.integrated(request);if(!Double.isFinite(at))break;request+=target-at;}
  double master=Math.max(-36,Math.min(36,request));
  for(int pass=0;pass<4;pass++){
   check(canceled);
   boolean limited=input.peakDb()+master>ceiling-.25;
   Meter output=write(raw,wav,input,master,limited,0,ceiling,canceled);
   double after=output.integrated(0),peak=output.peakDb();
   if(peak<=ceiling && (Math.abs(after-target)<=TOLERANCE || pass==3 || !Double.isFinite(after))){
    return new Result(before,after,peak,limited);
   }
   if(pass<3 && Double.isFinite(after)){
    double adjusted=Math.max(-36,Math.min(36,master+Math.max(-8,Math.min(8,target-after))));
    if(Math.abs(adjusted-master)>.04){master=adjusted;continue;}
   }
   // The limiter uses block sample peaks. Verify the actual rendered inter-sample peaks as well.
   if(peak>ceiling){
    double fine=ceiling-peak-.20;
    output=write(raw,wav,input,master,limited,fine,ceiling,canceled);
    after=output.integrated(0);peak=output.peakDb();
    if(peak>ceiling)throw new IOException("Не удалось безопасно ограничить пики.");
   }
   return new Result(before,after,peak,limited);
  }
  throw new IOException("Нормализация не завершена.");
 }
 private static Meter write(File raw,File wav,Meter in,double db,boolean limited,double fine,double ceiling,BooleanSupplier canceled)throws IOException{
  Meter result=new Meter(in.rate,in.channels);int stride=in.channels*3;
  long bytes=in.frames*stride;
  if(bytes<=0||bytes>MAX_BYTES)throw new IOException("Трек слишком большой для экспорта WAV.");
  double base=Math.pow(10,db/20),outGain=Math.pow(10,fine/20);
  double[] boundary=null;
  if(limited){
   int n=in.blocks.size();double[] ceilings=new double[n];
   double peakCeiling=Math.pow(10,(ceiling-.8)/20);
   for(int i=0;i<n;i++)ceilings[i]=Math.min(base,peakCeiling/Math.max(1e-12,in.blocks.get(i)));
   boundary=new double[n+1];boundary[0]=ceilings[0];
   double release=1-Math.exp(-in.peakHop/(.07*in.rate));
   for(int i=1;i<=n;i++){
    double cap=i<n?Math.min(ceilings[i-1],ceilings[i]):ceilings[i-1];
    double previous=boundary[i-1];
    boundary[i]=cap<previous?cap:previous+(cap-previous)*release;
   }
  }
  try(DataInputStream src=new DataInputStream(new BufferedInputStream(new FileInputStream(raw),65536));
      DataOutputStream dst=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(wav),65536))){
   header(dst,in.rate,in.channels,(int)bytes);
   for(long frame=0;frame<in.frames;frame++){
    if((frame&8191)==0)check(canceled);
    double gain=base;
    if(boundary!=null){
     int i=(int)(frame/in.peakHop);double t=(frame%in.peakHop)/(double)in.peakHop;
     gain=boundary[i]+(boundary[i+1]-boundary[i])*t;
    }
    float left=0,right=0;
    for(int c=0;c<in.channels;c++){
     int val=(int)Math.round(src.readFloat()*gain*outGain*8388608.0);
     if(val < -8388608 || val > 8388607)throw new IOException("Не удалось защитить пики от клиппинга.");
     dst.write(val);dst.write(val>>>8);dst.write(val>>>16);
     if(c==0)left=val/8388608f;else right=val/8388608f;
    }
    result.add(left,right);
   }
  }
  result.finish();return result;
 }
 private static void header(DataOutputStream o,int rate,int channels,int bytes)throws IOException{
  o.writeBytes("RIFF");le(o,36+bytes,4);o.writeBytes("WAVEfmt ");le(o,16,4);
  le(o,1,2);le(o,channels,2);le(o,rate,4);le(o,rate*channels*3,4);le(o,channels*3,2);le(o,24,2);
  o.writeBytes("data");le(o,bytes,4);
 }
 private static void le(DataOutputStream o,int x,int n)throws IOException{for(int i=0;i<n;i++)o.write(x>>>(i*8));}
 private TrackLoudness(){}
}
