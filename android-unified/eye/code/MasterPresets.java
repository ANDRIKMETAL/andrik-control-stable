package com.andrikmetal.eyelocal;

import java.util.Locale;

final class MasterPresets {
 static final String[] NAMES={"ANDRIK Signature","Suno Mastering","Heavy Metal","Power Metal","Melodic Metal",
  "Symphonic Metal","Atmospheric Metal","Industrial Metal","Acoustic","Live Sound","Streaming","Radio","Custom"};
 // target, EQ frequency, EQ dB, low shelf, high shelf, compression ratio, de-ess depth, stereo width, saturation
 private static final double[][] MAP={
  {-12,320,-.8,-.4,.15,1.22,.55,1.02,.08},{-14,340,-.55,-.25,-.2,1.12,.8,1,.04},
  {-12,280,-1,-.35,.2,1.24,.55,1,.06},{-10,340,-.7,-.15,.45,1.27,.45,1.025,.07},
  {-12,280,-.65,-.3,.22,1.19,.45,1.025,.05},{-13,320,-.35,-.3,.2,1.14,.42,1.04,.04},
  {-14,420,-.25,-.35,.04,1.07,.22,1.045,.025},{-10,220,-.85,.08,-.2,1.36,.65,1,.14},
  {-16,250,-.35,-.35,.14,1.05,.35,1,0},{-14,315,-.62,-.48,-.1,1.22,.50,.96,.04},
  {-14,1000,0,0,0,1,0,1,0},{-12,315,-.4,-.25,-.2,1.30,.65,.95,.05},
  {-14,1000,0,0,0,1,0,1,0}
 };
 static MasterBackend.Options preset(int n){
  double[] p=MAP[Math.max(0,Math.min(MAP.length-1,n))];
  return new MasterBackend.Options(new MasterDsp.Settings(p[1],1,p[2],p[3],p[4],-16,p[5],
    3500,-21,0,7200,-22,p[6],p[7],0,0,p[8]),p[0],n==9?-1.5:-1,true,true,false,
    MasterBackend.Format.WAV24,0,320);
 }
 static MasterBackend.Options auto(MasterBackend.Options base,MasterAnalysis.Result x,int intensity,MasterAnalysis.Result ref){
  if(x==null)return base;
  double strength=switch(intensity){case 0->.50;case 2->1.35;default->.85;};
  double[] b=x.bandDb(),reference=ref==null?null:ref.bandDb();
  double low=relative(b,0,1,b,2,4),mud=relative(b,2,4,b,4,7),edge=relative(b,6,8,b,3,6),air=relative(b,8,10,b,5,8);
  double lowRef=reference==null?-2:relative(reference,0,1,reference,2,4);
  double mudRef=reference==null?3:relative(reference,2,4,reference,4,7);
  double edgeRef=reference==null?-1:relative(reference,6,8,reference,3,6);
  double airRef=reference==null?-6:relative(reference,8,10,reference,5,8);
  double bass=-reduction(low-lowRef,3,2.4,strength);
  double eq=-reduction(mud-mudRef,2.5,2.1,strength);
  double dyn=reduction(edge-edgeRef,2.0,2.8,strength);
  double de=reduction(air-airRef,2.1,2.5,strength);
  double crest=x.crestDb(),lra=x.lra(),shortGap=x.lufsSMax()-x.lufsI();
  double r0=ref==null?14:ref.crestDb();
  double ratio=1;
  if(Double.isFinite(crest)&&crest>Math.max(11,r0+2)&&
     ((Double.isFinite(lra)&&lra>7.5)||(Double.isFinite(shortGap)&&shortGap>4.5))&&x.clippedSamples()==0){
   ratio+=Math.min(.55,(crest-Math.max(11,r0+2))*.045*strength);
  }
  double corr=x.phaseCorrelation(),width=Double.isFinite(corr)&&corr<.10?1-Math.min(.25,(.1-corr)*.40*strength):1;
  if(Math.abs(bass)<.07)bass=0;if(Math.abs(eq)<.07)eq=0;if(dyn<.07)dyn=0;if(de<.07)de=0;
  MasterDsp.Settings settings=new MasterDsp.Settings(310,.93,eq,bass,0,Math.max(-24,Math.min(-12,x.rmsDbfs()+5)),ratio,
    3600,-22,dyn,7100,-24,de,width,0,0,0);
  return new MasterBackend.Options(settings,base.target(),base.ceiling(),base.normalize(),base.limit(),
    base.dither(),base.format(),base.rate(),base.bitrate());
 }
 private static double reduction(double imbalance,double skip,double max,double strength){
  return Math.min(max,Math.max(0,imbalance-skip)*.38*strength);
 }
 private static double relative(double[] a,int i,int j,double[] b,int k,int l){return power(a,i,j)-power(b,k,l);}
 private static double power(double[] a,int first,int end){
  double sum=0;for(int i=first;i<Math.min(a.length,end);i++)if(Double.isFinite(a[i]))sum+=Math.pow(10,a[i]/10);
  return 10*Math.log10(Math.max(1e-12,sum));
 }
 static String encode(MasterBackend.Options o){
  MasterDsp.Settings s=o.dsp();
  StringBuilder b=new StringBuilder("1|").append(o.format()).append('|').append(o.rate()).append('|').append(o.bitrate())
    .append('|').append(o.normalize()).append('|').append(o.limit()).append('|').append(o.dither());
  for(double x:new double[]{o.target(),o.ceiling(),s.eqHz(),s.eqQ(),s.eqDb(),s.bassDb(),s.trebleDb(),
      s.compThresholdDb(),s.compRatio(),s.dynamicHz(),s.dynamicThresholdDb(),s.dynamicDepthDb(),s.deEssHz(),
      s.deEssThresholdDb(),s.deEssDepthDb(),s.width(),s.midDb(),s.sideDb(),s.saturation()}) b.append('|').append(x);
  return b.toString();
 }
 static MasterBackend.Options decode(String saved,MasterBackend.Options fallback){
  if(saved==null)return fallback;
  try{
   String[] p=saved.split("\\|");if(p.length!=26||!"1".equals(p[0]))return fallback;
   double[] d=new double[19];for(int i=0;i<19;i++){d[i]=Double.parseDouble(p[i+7]);if(!Double.isFinite(d[i]))return fallback;}
   return new MasterBackend.Options(new MasterDsp.Settings(d[2],d[3],d[4],d[5],d[6],d[7],d[8],d[9],
     d[10],d[11],d[12],d[13],d[14],d[15],d[16],d[17],d[18]),d[0],d[1],Boolean.parseBoolean(p[4]),
     Boolean.parseBoolean(p[5]),Boolean.parseBoolean(p[6]),MasterBackend.Format.valueOf(p[1]),
     Integer.parseInt(p[2]),Integer.parseInt(p[3]));
  }catch(RuntimeException malformed){return fallback;}
 }
 private MasterPresets(){}
}
