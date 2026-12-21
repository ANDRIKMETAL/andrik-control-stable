package com.andrikmetal.eyelocal;

import android.net.Uri;
import java.io.*;
import java.util.*;
import java.util.concurrent.CancellationException;

public final class MasteringRealTest {
 static final int RATE=44100,CH=2;
 private static DataInputStream in(File f)throws IOException{return new DataInputStream(new BufferedInputStream(new FileInputStream(f),65536));}
 private static DataOutputStream out(File f)throws IOException{return new DataOutputStream(new BufferedOutputStream(new FileOutputStream(f),65536));}
 private static void must(boolean hit,String message)throws Exception{if(!hit)throw new IOException(message);}
 static MasterAnalysis.Result stats(File f)throws Exception{
  MasterAnalysis m=new MasterAnalysis(RATE,CH);
  try(DataInputStream s=in(f)){for(long i=0;i<f.length()/8;i++)m.add(s.readFloat(),s.readFloat());}
  return m.finish();
 }
 private static void shape(File raw,File fx,MasterDsp.Settings cfg,TrackLoudness.Meter m)throws Exception{
  try(DataInputStream s=in(raw);DataOutputStream d=out(fx)){
   MasterSignal.dsp(s,d,raw.length()/8,CH,new MasterDsp(RATE,CH,cfg),m,()->false,(l,p)->{});
  }
 }
 private static void gain(File fx,File lev,TrackLoudness.Meter m,double db,double ceiling,boolean limit)throws Exception{
  try(DataInputStream s=in(fx);DataOutputStream d=out(lev)){
   MasterSignal.level(s,d,m,db,ceiling,limit,()->false,(l,p)->{});
  }
 }
 private static File render(File root,String name,File raw,MasterAnalysis.Result before,MasterBackend.Options cfg,
                            MasterFormats.Format fmt,double albumGain)throws Exception{
  File fx=new File(root,name+"-fx.pcm"),lev=new File(root,name+"-level.pcm");
  File dst=new File(root,name+(fmt==MasterFormats.Format.FLAC?".flac":".wav"));
  TrackLoudness.Meter m=new TrackLoudness.Meter(RATE,CH);
  shape(raw,fx,cfg.dsp(),m);
  double gain=Double.isFinite(albumGain)?albumGain:MasterSignal.needed(m,cfg.target());
  gain(fx,lev,m,gain,cfg.ceiling()-.5,cfg.limit());
  MasterFormats.write(lev,dst,RATE,RATE,CH,m.frames,1,fmt,cfg.dither(),()->false,new MasterFormats.Tags("Test","ANDRIK",null));
  System.out.printf(Locale.ROOT,"%s: %.2f LUFS / %.2f dBTP before; gain %.2f dB%n",name,before.lufsI(),before.truePeakDbtp(),gain);
  fx.delete();lev.delete();return dst;
 }
 public static void main(String[] args)throws Exception{
  File root=new File(args[0]),a=new File(root,"a.pcm"),b=new File(root,"b.pcm");
  MasterAnalysis.Result ar=stats(a),br=stats(b);
  must(ar.lufsI()<0&&br.lufsI()<0,"Could not measure real track");
  for(int p=0;p<MasterPresets.NAMES.length;p++){
   MasterBackend.Options o=MasterPresets.preset(p);
   must(o.equals(MasterPresets.decode(MasterPresets.encode(o),null)),"Preset roundtrip "+p);
  }
  must(MasterPresets.decode("bad",null)==null,"Invalid settings not rejected");
  MasterBackend.Options cfg=MasterPresets.auto(MasterPresets.preset(10),ar,1,br);
  must(MasterPresets.decode(MasterPresets.encode(cfg),null).equals(cfg),"Adaptive settings roundtrip");
  File aw=render(root,"single-a",a,ar,cfg,MasterFormats.Format.WAV24,Double.NaN);
  MasterAnalysis meter=new MasterAnalysis(RATE,CH);
  MasterWav.Info info=MasterWav.read(new FileInputStream(aw),(r,c,l,h)->meter.add(l,h),()->false);
  must(info.bits()==24&&info.frames()==ar.frames(),"Native-depth WAV reader");
  must(Math.abs(meter.finish().lufsI()+14)<.4,"WAV remeasurement");
  // MP3 intermediates are untagged on Android; remove the WAV INFO metadata for this standalone LAME check.
  File ac=new File(root,"single-a-canonical.wav");
  try(InputStream s=new FileInputStream(aw);OutputStream d=new FileOutputStream(ac)){
   byte[] h=s.readNBytes(44);int n=0;for(int i=0;i<4;i++)n|=(h[40+i]&255)<<(8*i);
   must(n==ar.frames()*CH*3&&h[36]=='d',"WAV layout");
   int riff=36+n;for(int i=0;i<4;i++)h[4+i]=(byte)(riff>>>(8*i));d.write(h);
   for(byte[] z=new byte[65536];n>0;){int k=s.read(z,0,Math.min(n,z.length));must(k>0,"PCM truncated");d.write(z,0,k);n-=k;}
  }
  TrackMp3.encode(ac,new File(root,"single-a-192.mp3"),192,()->false);
  TrackMp3.encode(ac,new File(root,"single-a-320.mp3"),320,()->false);
  MasterBackend.Options neutral=MasterPresets.preset(12);
  double shift=MasterBackend.albumShift(List.of(new MasterBackend.Scan(null,ar,""),new MasterBackend.Scan(null,br,"")),neutral);
  must(Double.isFinite(shift),"Album shift");
  render(root,"album-a",a,ar,neutral,MasterFormats.Format.FLAC,shift);
  render(root,"album-b",b,br,neutral,MasterFormats.Format.FLAC,shift);
  try{
   TrackMp3.encode(ac,new File(root,"canceled.mp3"),128,()->true);
   throw new AssertionError("Cancellation not honored");
  }catch(CancellationException expected){}
  System.out.printf(Locale.ROOT,"Album common gain %.2f dB; source contrast %.2f LU.%n",shift,ar.lufsI()-br.lufsI());
 }
}
