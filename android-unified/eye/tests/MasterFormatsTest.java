package com.andrikmetal.eyelocal;

import java.io.*;
import java.util.Arrays;
import java.util.SplittableRandom;
import java.util.concurrent.CancellationException;

public final class MasterFormatsTest {
 static final int RATE=48000, FRAMES=4096*132+11; // tests multi-byte FLAC frame numbers and short final block
 static final MasterFormats.Tags TAGS=new MasterFormats.Tags("Вне имён","ANDRIK","Master test");
 static void assertThat(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static void write(File root,File source,String output,int rate,int target,int channels,int frames,
                   MasterFormats.Format fmt,boolean dithering,double gain,boolean tags)throws IOException{
  MasterFormats.write(source,new File(root,output),rate,target,channels,frames,gain,fmt,dithering,()->false,tags?TAGS:null);
 }
 static void fixture(File path,int samples,int channels,int rate)throws IOException{
  SplittableRandom r=new SplittableRandom(106);
  try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(path)))){
   for(int i=0;i<samples;i++){
    double t=i/(double)rate;
    for(int c=0;c<channels;c++){
     double x=i<4096?0:(i<8192?r.nextDouble(-.5,.5):
      .31*Math.sin(t*440*2*Math.PI+c*.3)+.09*Math.sin(t*1700*2*Math.PI));
     out.writeFloat((float)x);
    }
   }
  }
 }
 public static void main(String[] args)throws Exception {
  File root=new File(args[0]);
  File raw=new File(root,"stereo.raw");
  fixture(raw,FRAMES,2,RATE);
  write(root,raw,"reference.wav",RATE,RATE,2,FRAMES,MasterFormats.Format.WAV24,false,.63,false);
  write(root,raw,"stereo.flac",RATE,RATE,2,FRAMES,MasterFormats.Format.FLAC,false,.63,true);
  write(root,raw,"float.wav",RATE,RATE,2,FRAMES,MasterFormats.Format.WAV32,false,.63,true);
  write(root,raw,"sixteen.wav",RATE,96000,2,FRAMES,MasterFormats.Format.WAV16,true,.63,true);
  assertThat(new File(root,"stereo.flac").length()<new File(root,"reference.wav").length()*.8,"FLAC compression");
  File mono=new File(root,"mono.raw");fixture(mono,8193,1,44100);
  write(root,mono,"mono.wav",44100,44100,1,8193,MasterFormats.Format.WAV24,false,1,false);
  write(root,mono,"mono.flac",44100,44100,1,8193,MasterFormats.Format.FLAC,false,1,false);
  assertThat(new File(root,"mono.wav").length()==44+8193*3+1,"Odd WAV padding");
  // A 30 kHz tone above target Nyquist must not fold into the audible passband.
  File alias=new File(root,"alias.raw");
  try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(alias)))){
   for(int i=0;i<96000;i++)
    out.writeFloat((float)(.45*Math.sin(i*2*Math.PI*1000/96000)+.45*Math.sin(i*2*Math.PI*30000/96000)));
  }
  write(root,alias,"down.wav",96000,44100,1,96000,MasterFormats.Format.WAV32,false,1,false);
  double pass=0,stop=0;
  try(RandomAccessFile f=new RandomAccessFile(new File(root,"down.wav"),"r")){
   f.seek(58+4410*4);
   for(int j=4410;j<44100-4410;j++){
    float s=Float.intBitsToFloat(Integer.reverseBytes(f.readInt()));
    pass+=s*Math.sin(2*Math.PI*j*1000/44100);
    stop+=s*Math.sin(2*Math.PI*j*14100/44100);
   }
  }
  assertThat(Math.abs(pass*2/(44100-8820)/.45-1)<.01,"Resample passband gain");
  assertThat(Math.abs(stop/pass)<.00033,"Resample alias rejection > 69 dB");
  File silence=new File(root,"silence.raw");
  try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(silence)))){
   for(int i=0;i<4096;i++)out.writeFloat(0);
  }
  write(root,silence,"nodither.wav",48000,48000,1,4096,MasterFormats.Format.WAV16,false,1,false);
  write(root,silence,"dither.wav",48000,48000,1,4096,MasterFormats.Format.WAV16,true,1,false);
  try(InputStream off=new FileInputStream(new File(root,"nodither.wav"));
      InputStream on=new FileInputStream(new File(root,"dither.wav"))){
   byte[] und=off.readAllBytes(),d=on.readAllBytes();
   assertThat(!Arrays.equals(und,d),"TPDF changed integer silence");
   int noise=0;
   for(int j=44;j<d.length;j+=2){
    int value=(short)((d[j]&255)|((d[j+1]&255)<<8));
    assertThat(value>=-1&&value<=1&&und[j]==0&&und[j+1]==0,"TPDF is no more than one quantized LSB here");
    if(value!=0)noise++;
   }
   assertThat(noise>400&&noise<1800,"TPDF expected small proportion of nonzero samples");
  }
  File canceled=new File(root,"canceled.flac");int[] p={0};
  try{
   MasterFormats.write(raw,canceled,RATE,RATE,2,FRAMES,1,MasterFormats.Format.FLAC,false,()->++p[0]>=3);
   throw new AssertionError("Cancellation not propagated");
  }catch(CancellationException expected){assertThat(!canceled.exists(),"Partial canceled export removed");}
  try{
   MasterFormats.write(raw,raw,RATE,RATE,2,FRAMES,1,MasterFormats.Format.FLAC,false,()->false);
   throw new AssertionError("Source overwrite allowed");
  }catch(IOException expected){assertThat(raw.length()==FRAMES*8L,"Source preserved");}
  System.out.println("MasterFormats Java tests passed: WAV/FLAC, tags, frame counts, dither, resample, cancel.");
 }
}
