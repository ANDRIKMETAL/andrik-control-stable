package com.andrikmetal.eyelocal;

final class MasterPresets {
 static final String[] NAMES={"ANDRIK Signature","Suno Mastering","Heavy Metal","Power Metal","Melodic Metal",
  "Symphonic Metal","Atmospheric Metal","Industrial Metal","Acoustic","Live Sound","Streaming","Radio","Custom"};
 // Target, bell Hz/dB, bass, treble, ratio, de-ess, width, saturation, presence at 2.4 kHz.
 // These are starting points. Auto adapts from the selected profile, never from a previous render.
 private static final double[][] MAP={
  {-12,320,-1.55, .25, 1.10,1.24,1.15,1.075,.08,1.45},
  {-14,380,-1.35, .50,-1.15,1.10,2.25,1.025,.04, .65},
  {-12,270,-1.85,1.15,  .30,1.30,1.05,1.045,.11,1.80},
  {-10,350,-1.10, .45, 1.40,1.28,1.20,1.085,.08,1.05},
  {-12,290, -.85, .60,  .70,1.18, .90,1.090,.05,1.30},
  {-13,320, -.65, .05,  .95,1.12, .70,1.110,.03, .55},
  {-14,420, -.40, .30, 1.25,1.06, .55,1.130,.02,-.35},
  {-10,220,-1.45,1.45, -.60,1.38,1.40,1.025,.18,1.10},
  {-16,250, -.55,-.30,  .55,1.05, .45,1.015,  0, .45},
  {-14,315,-1.30,-.70, -.25,1.20,1.00, .965,.04, .85},
  {-14,310, -.35,   0,  .15,1.06, .50,1.000,  0, .35},
  {-12,315, -.90,-.55, -.45,1.34,1.50, .940,.07,1.45},
  {-14,1000,   0,   0,    0,   1,   0,1.000,  0,   0}
 };
 static MasterBackend.Options preset(int n){
  double[] p=MAP[Math.max(0,Math.min(MAP.length-1,n))];
  return new MasterBackend.Options(new MasterDsp.Settings(p[1],1,p[2],p[3],p[4],-16,p[5],
    3500,-21,0,7200,-22,p[6],p[7],0,0,p[8],p[9]),p[0],n==9?-1.5:-1,true,true,false,
    MasterBackend.Format.WAV24,0,320);
 }
 static MasterBackend.Options auto(MasterBackend.Options base,MasterAnalysis.Result x,int intensity,MasterAnalysis.Result ref){
  return auto(base,x,intensity,ref,MasterContent.Hints.NONE);
 }
 static MasterBackend.Options auto(MasterBackend.Options base,MasterAnalysis.Result x,int intensity,
                                   MasterAnalysis.Result ref,MasterContent.Hints hints){
  if(x==null||!Double.isFinite(x.lufsI())||!Double.isFinite(x.rmsDbfs()))return base;
  MasterDsp.Settings p=base.dsp();
  double strength=switch(intensity){case 0->.48;case 2->1.60;default->1;};
  double[] b=x.bandDb(),reference=ref!=null&&Double.isFinite(ref.lufsI())?ref.bandDb():null;
  // Compare energy to the 500 Hz–2 kHz band, independent of input gain. Never copy a reference wholesale.
  double low=relative(b,0,2),body=relative(b,2,4),edge=relative(b,6,7),air=relative(b,8,10);
  double bass=p.bassDb()+correction(low,reference,0,2,.25)-.35*hints.electronic();
  double bell=p.eqDb();
  if(p.eqHz()>=150&&p.eqHz()<=550)bell+=correction(body,reference,2,4,-1.8);
  double presence=p.presenceDb()+correction(edge,reference,6,7,-5.1)+.40*hints.rock()+.35*hints.vocals();
  double treble=p.trebleDb()+correction(air,reference,8,10,-10.5);
  // Don't boost empty bands, excessive sub-bass, or an already hard/bright mix.
  if(low>2.5||power(b,0,1)>power(b,1,2)+3||power(b,0,2)<-32)bass=Math.min(0,bass);
  if(body< -5&&p.eqHz()<=550)bell=Math.max(-.35,bell);
  if(edge> -3||power(b,6,7)<-32)presence=Math.min(0,presence);
  if(air> -7||power(b,8,10)<-36)treble=Math.min(0,treble);
  if(x.rate()<24000)treble=0;

  // Anchor the detectors to measured band levels so quiet prints and hot masters behave similarly.
  double rms=x.rmsDbfs();
  double harsh=excess(edge,-4)*.50+.55*hints.rock();
  double sib=excess(relative(b,7,9),-5)*.55+.45*hints.vocals();
  double dynDepth=amount(p.dynamicDepthDb()+harsh,strength,0,3.2);
  double deDepth=x.rate()<20000?0:amount(p.deEssDepthDb()+sib,strength,0,3.6);
  double dynThreshold=level(rms+power(b,6,7)+3+p.dynamicThresholdDb()+21);
  double deThreshold=level(rms+power(b,7,9)+3+p.deEssThresholdDb()+22);

  double crest=x.crestDb();
  boolean dense=x.clippedSamples()>0||!(crest>7);
  double extra=0;
  if(Double.isFinite(x.lra())&&x.lra()>7&&crest>12){
   double refCrest=reference!=null&&Double.isFinite(ref.crestDb())?ref.crestDb():14;
   extra=clamp((crest-refCrest)*.04,0,.24);
  }
  double dynamics=strength*(1-.45*hints.acoustic())*clamp((crest-7)/5,0,1);
  double ratio=dense?1:1+amount(p.compRatio()-1+extra,dynamics,0,.65);
  double saturation=dense?0:amount(p.saturation(),dynamics,0,.24);
  double threshold=level(rms-3+p.compThresholdDb()+16);
  double corr=x.phaseCorrelation();
  boolean stereo=x.channels()==2&&Double.isFinite(corr)&&x.stereoWidth()>.01;
  boolean safe=stereo&&corr>=.3&&x.stereoWidth()<.60;
  double width=stereo?1+amount(p.width()-1,strength,-.18,.16):1;
  if(!safe)width=Math.min(1,width);
  if(stereo&&corr<.10)width=Math.min(width,1-Math.min(.25,(.1-corr)*.40*strength));
  double mid=stereo?amount(p.midDb(),strength,-2,2):0;
  double side=stereo?amount(p.sideDb(),strength,-2,2):0;
  if(!safe)side=Math.min(side,mid);

  var settings=new MasterDsp.Settings(p.eqHz(),p.eqQ(),amount(bell,strength,-3.5,2.5),
    amount(bass,strength,-3.5,2.5),amount(treble,strength,-3,2.75),threshold,ratio,
    p.dynamicHz(),dynThreshold,dynDepth,p.deEssHz(),deThreshold,deDepth,round(width),mid,side,saturation,
    amount(presence,strength,-2.5,2.8));
  return base.withDsp(settings.withStudio(p.studio()));
 }
 private static double correction(double actual,double[] ref,int from,int to,double target){
  if(!Double.isFinite(actual))return 0;
  double goal=ref==null?Double.NaN:relative(ref,from,to);
  boolean matched=Double.isFinite(goal);
  double delta=(matched?goal:target)-actual;
  double beyond=Math.max(0,Math.abs(delta)-(matched?.35:.7));
  return Math.copySign(Math.min(matched?2.1:1.55,beyond*(matched?.55:.48)),delta);
 }
 private static double relative(double[] bands,int from,int to){
  double mid=power(bands,4,6),region=power(bands,from,to);
  return mid< -36||region< -42?Double.NaN:region-mid;
 }
 private static double power(double[] bands,int from,int to){
  double sum=0;
  for(int i=from;i<to;i++)if(Double.isFinite(bands[i]))sum+=Math.pow(10,bands[i]/10);
  return 10*Math.log10(Math.max(1e-12,sum));
 }
 private static double excess(double x,double threshold){return Double.isFinite(x)?Math.max(0,x-threshold):0;}
 private static double clamp(double x,double min,double max){return Math.max(min,Math.min(max,x));}
 private static double round(double x){return Math.round(x*1000)/1000d;}
 private static double level(double db){return round(clamp(db,-56,-8));}
 private static double amount(double x,double strength,double min,double max){return round(clamp(x*strength,min,max));}

 static String encode(MasterBackend.Options o){
  MasterDsp.Settings s=o.dsp();
  StringBuilder b=new StringBuilder("3|").append(o.format()).append('|').append(o.rate()).append('|').append(o.bitrate())
    .append('|').append(o.normalize()).append('|').append(o.limit()).append('|').append(o.dither());
  for(double x:new double[]{o.target(),o.ceiling(),s.eqHz(),s.eqQ(),s.eqDb(),s.bassDb(),s.trebleDb(),
      s.compThresholdDb(),s.compRatio(),s.dynamicHz(),s.dynamicThresholdDb(),s.dynamicDepthDb(),s.deEssHz(),
      s.deEssThresholdDb(),s.deEssDepthDb(),s.width(),s.midDb(),s.sideDb(),s.saturation(),s.presenceDb()}) b.append('|').append(x);
  return b.append('|').append(s.studio()).toString();
 }
 static MasterBackend.Options decode(String saved,MasterBackend.Options fallback){
  if(saved==null)return fallback;
  try{
   String[] p=saved.split("\\|");
   boolean legacy=p.length==26&&"1".equals(p[0]);
   boolean extended=p.length==28&&"3".equals(p[0]);
   if(!legacy&&!extended&&!(p.length==27&&"2".equals(p[0])))return fallback;
   long studio=extended?MasterDsp.Graphic.validated(Long.parseLong(p[27])):0;
   double[] d=new double[20];
   for(int i=0;i<(legacy?19:20);i++){d[i]=Double.parseDouble(p[i+7]);if(!Double.isFinite(d[i]))return fallback;}
   return new MasterBackend.Options(new MasterDsp.Settings(d[2],d[3],d[4],d[5],d[6],d[7],d[8],d[9],
     d[10],d[11],d[12],d[13],d[14],d[15],d[16],d[17],d[18],d[19],studio),d[0],d[1],Boolean.parseBoolean(p[4]),
     Boolean.parseBoolean(p[5]),Boolean.parseBoolean(p[6]),MasterBackend.Format.valueOf(p[1]),
     Integer.parseInt(p[2]),Integer.parseInt(p[3]));
  }catch(RuntimeException malformed){return fallback;}
 }
 private MasterPresets(){}
}
