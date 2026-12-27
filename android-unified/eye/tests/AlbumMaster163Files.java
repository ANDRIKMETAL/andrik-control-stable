package com.andrikmetal.eyelocal;
import java.io.*;import java.util.*;import java.nio.file.*;

/** Independent FFmpeg decoder accompanies the actual Java planner, mastering DSP/writer and JNI MP3 encoder. */
final class AlbumMaster163Files {
 static final int RATE=44100,CH=2;
 static DataInputStream read(File f)throws IOException{return new DataInputStream(new BufferedInputStream(new FileInputStream(f)));}
 static DataOutputStream write(File f)throws IOException{return new DataOutputStream(new BufferedOutputStream(new FileOutputStream(f)));}
 static MasterAnalysis.Result measure(File f)throws IOException{
  var m=new MasterAnalysis(RATE,CH);
  try(var r=read(f)){for(long i=0;i<f.length()/8;i++)m.add(r.readFloat(),r.readFloat());}return m.finish();
 }
 static void exec(String...cmd)throws Exception{
  var p=new ProcessBuilder(cmd).inheritIO().start();if(p.waitFor()!=0)throw new IOException(Arrays.toString(cmd));
 }
 public static void main(String[] args)throws Exception{
  File root=new File(args[0]);var scans=new ArrayList<MasterBackend.Scan>();
  for(int i=1;i<=2;i++){var r=measure(new File(root,i+".pcm"));scans.add(new MasterBackend.Scan(null,r,"fixture "+i));}
  for(var fmt:List.of(MasterBackend.Format.MP3,MasterBackend.Format.FLAC)){
   var plan=AlbumMaster.plan(scans,-14,-1.5,true,fmt);
   for(int i=1;i<=plan.size();i++){
    var t=plan.get(i-1);var opt=t.options();var cfg=opt.dsp();File input=new File(root,i+".pcm"),fx=new File(root,"fx.pcm"),
      lev=new File(root,"level.pcm"),decoded=new File(root,"verified.pcm"),wave=new File(root,"staging.wav"),
      output=new File(root,i+fmt.ext);
    var m=new TrackLoudness.Meter(RATE,CH);
    try(var r=read(input);var w=write(fx)){MasterSignal.dsp(r,w,input.length()/8,CH,new MasterDsp(RATE,CH,cfg),m,()->false,(s,p)->{});}
    double ceiling=opt.ceiling()-(fmt.mp3()?.65:.12),want=opt.target();
    for(int pass=0;pass<4;pass++){
     double gain=Math.min(MasterSignal.needed(m,want),ceiling-m.peakDb()+1.75);
     try(var r=read(fx);var w=write(lev)){MasterSignal.level(r,w,m,gain,ceiling,true,()->false,(s,p)->{});}
     MasterFormats.write(lev,fmt.mp3()?wave:output,RATE,RATE,CH,m.frames,1,
       fmt.mp3()?MasterFormats.Format.WAV24:MasterFormats.Format.FLAC,false,()->false);
     if(fmt.mp3())TrackMp3.encode(wave,output,320,()->false);
     exec("ffmpeg","-v","error","-nostdin","-y","-i",output.toString(),"-ac","2","-ar","44100","-f","f32be",decoded.toString());
     var checked=measure(decoded);
     if(checked.truePeakDbtp()>opt.ceiling()||checked.clippedSamples()>0){
      if(pass==3)throw new AssertionError("Peak ceiling not met");ceiling-=Math.max(.25,checked.truePeakDbtp()-opt.ceiling()+.2);continue;
     }
     double delta=opt.target()-checked.lufsI();
     if(Math.abs(delta)>.32&&pass<2&&!(delta>0&&checked.truePeakDbtp()>opt.ceiling()-.22)){
      want=Math.max(-30,Math.min(-4,want+Math.max(-2,Math.min(2,delta))));continue;
     }
     if(Math.abs(delta)>.45)throw new AssertionError("Fixture target missed: "+delta);
     Files.writeString(new File(root,i+fmt.ext+".target").toPath(),Double.toString(opt.target()));
     System.out.printf(Locale.ROOT,"%s #%d: before %.2f LUFS / %.2f dBTP; target %.2f; decoded %.2f LUFS / %.2f dBTP; %d encode pass(es)%n",
       fmt,i,t.scan().stats().lufsI(),t.scan().stats().truePeakDbtp(),opt.target(),checked.lufsI(),checked.truePeakDbtp(),pass+1);break;
    }
   }
  }
 }
}
