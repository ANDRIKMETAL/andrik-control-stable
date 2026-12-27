package com.andrikmetal.eyelocal;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Comparative ALBUM MASTER, separate from the legacy linked-gain and folder-auto workflows. */
final class AlbumMaster {
 private AlbumMaster(){}
 static final double DEFAULT_CENTER=-14, DEFAULT_CEILING=-1.5;
 record Track(MasterBackend.Scan scan, MasterBackend.Options options) implements MasterBackend.AlbumTrack {}
 static String runId(){
  return "AM-"+DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss",Locale.ROOT).format(LocalDateTime.now())
         +"-"+UUID.randomUUID().toString().substring(0,8);
 }
 static List<Track> plan(List<MasterBackend.Scan> scans,double center,double ceiling,boolean preserveContrast,MasterBackend.Format format){
  if(scans==null||scans.isEmpty())throw new IllegalArgumentException("Для плана нужны измеримые треки.");
  if(!Double.isFinite(center)||center< -30||center> -4||!Double.isFinite(ceiling)||ceiling< -6||ceiling>0||format==null)
   throw new IllegalArgumentException("Проверь целевую громкость, потолок и формат.");
  int n=scans.size();double[] loud=new double[n],time=new double[n],crest=new double[n],offset=new double[n];
  double[][] bands=new double[n][];
  for(int i=0;i<n;i++){
   var s=scans.get(i);var x=s==null?null:s.stats();
   if(x==null||!Double.isFinite(x.lufsI())||!Double.isFinite(x.truePeakDbtp())||!Double.isFinite(x.rmsDbfs())
       ||!(x.durationSeconds()>0)||!Double.isFinite(x.durationSeconds()))
    throw new IllegalArgumentException("Нет измеримой громкости у одного из треков.");
   loud[i]=x.lufsI();time[i]=x.durationSeconds();crest[i]=x.crestDb();bands[i]=x.bandDb();
  }
  // bandDb contains fractions of total spectral power in dB, not absolute levels.
  // An isolated track with strong sub-bass or high recording gain must not define the album sound.
  double[] consensus=new double[MasterAnalysis.BAND_LABELS.length];
  for(int j=0;j<consensus.length;j++){
   double[] col=new double[n];for(int i=0;i<n;i++)col[i]=bands[i][j];consensus[j]=median(col);
  }
  double middle=median(loud);
  var ref=new MasterAnalysis.Result(48000,2,0,0,middle,Double.NaN,Double.NaN,Double.NaN,Double.NaN,
       median(crest),Double.NaN,Double.NaN,0,consensus,new double[0],new double[0],null,null,List.of());
  // Keep 35% of the original ordering in LU, bounding the full spread to five LU.
  // Recenter in duration-weighted energy, not by an arithmetic average of decibels.
  double lo=Math.max(-30,center-2.5),hi=Math.min(-4,center+2.5);
  for(int i=0;i<n;i++)offset[i]=preserveContrast?clamp((loud[i]-middle)*.35,-2.5,2.5):0;
  double a=-4,b=4;
  for(int k=0;k<48;k++){
   double delta=(a+b)*.5,power=0,secs=0;
   for(int i=0;i<n;i++){power+=time[i]*Math.pow(10,(clamp(center+offset[i]+delta,lo,hi)-center)/10);secs+=time[i];}
   if(power>secs)b=delta;else a=delta;
  }
  var out=new ArrayList<Track>(n);
  for(int i=0;i<n;i++){
   var scan=scans.get(i);double target=preserveContrast?clamp(center+offset[i]+(a+b)*.5,lo,hi):center;
   var signed=MasterPresets.auto(MasterPresets.preset(0),scan.stats(),1,ref).dsp();
   // Only small changes to a finished stereo mix. Preserve transient attack, don't brighten
   // already harsh tracks; per-track spectral, clipping and phase guards are inherited from Auto.
   var gentle=new MasterDsp.Settings(signed.eqHz(),signed.eqQ(),signed.eqDb(),clamp(signed.bassDb(),-2.5,1.3),
     clamp(signed.trebleDb(),-2.5,.7),signed.compThresholdDb(),Math.min(1.20,signed.compRatio()),signed.dynamicHz(),
     signed.dynamicThresholdDb(),signed.dynamicDepthDb(),signed.deEssHz(),signed.deEssThresholdDb(),signed.deEssDepthDb(),
     Math.min(1.06,signed.width()),signed.midDb(),signed.sideDb(),Math.min(.06,signed.saturation()),
     clamp(signed.presenceDb(),-2,2),signed.studio());
   out.add(new Track(scan,new MasterBackend.Options(gentle,target,ceiling,true,true,
       format==MasterBackend.Format.WAV16,format,0,320)));
  }
  return List.copyOf(out);
 }
 private static double clamp(double x,double lo,double hi){return Math.max(lo,Math.min(hi,x));}
 private static double median(double[] sample){
  double[] a=Arrays.stream(sample).filter(Double::isFinite).sorted().toArray();
  int n=a.length;return n==0?Double.NaN:n%2==1?a[n/2]:(a[n/2-1]+a[n/2])*.5;
 }
}
