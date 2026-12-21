package com.andrikmetal.eyelocal;

import java.io.*;
import java.util.function.BooleanSupplier;

/** Local streaming 320 kbps LAME encoder for canonical WAV files produced by TrackLoudness. */
final class TrackMp3 {
 private static final boolean AVAILABLE;
 static {
  boolean loaded=false;
  try {System.loadLibrary("andrik_mp3");loaded=true;} catch(LinkageError ignored){}
  AVAILABLE=loaded;
 }
 static boolean available(){return AVAILABLE;}
 static void encode(File wav,File mp3,BooleanSupplier canceled)throws IOException {
  encode(wav,mp3,320,canceled);
 }
 static void encode(File wav,File mp3,int bitrate,BooleanSupplier canceled)throws IOException {
  if(!available())throw new IOException("Кодировщик MP3 не загрузился. Можно выбрать WAV.");
  try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(wav),65536));
      RandomAccessFile out=new RandomAccessFile(mp3,"rw")){
   out.setLength(0);
   if(in.readInt()!=0x52494646)throw new IOException("Не удалось прочитать WAV.");
   in.readInt();
   if(in.readInt()!=0x57415645||in.readInt()!=0x666d7420||le(in,4)!=16||le(in,2)!=1)throw new IOException("Не удалось прочитать WAV.");
   int channels=le(in,2),rate=le(in,4);le(in,4);
   int stride=le(in,2),bits=le(in,2);
   if((channels!=1&&channels!=2)||stride!=channels*3||bits!=24||in.readInt()!=0x64617461)throw new IOException("Не удалось прочитать PCM 24 бит.");
   int bytes=le(in,4);
   if(bytes<=0||bytes%stride!=0||(bytes+44L!=wav.length()&&bytes+44L+(bytes&1)!=wav.length()))throw new IOException("Размер WAV не совпадает.");
   int left=bytes/stride;
   long handle=open(rate,channels,bitrate);
   if(handle==0)throw new IOException("Кодировщик не поддерживает параметры файла.");
   try{
    int block=4096;byte[] blob=new byte[32768];byte[] pcm=new byte[block*stride];
    float[] samples=new float[block*channels];
    while(left>0){
     TrackLoudness.check(canceled);
     int frames=Math.min(left,block),num=frames*channels;
     in.readFully(pcm,0,num*3);
     for(int s=0,j=0;s<num;s++,j+=3)
      samples[s]=((pcm[j]&255)|((pcm[j+1]&255)<<8)|(pcm[j+2]<<16))/8388608f;
     int written=push(handle,samples,frames,channels,blob);
     if(written<0||written>blob.length)throw new IOException("Ошибка кодирования MP3.");
     out.write(blob,0,written);left-=frames;
    }
    TrackLoudness.check(canceled);
    int end=finish(handle,blob,false);
    if(end<0||end>blob.length)throw new IOException("Ошибка завершения MP3.");
    out.write(blob,0,end);
    int tag=finish(handle,blob,true);
    if(tag<=0||tag>blob.length||tag>=out.length())throw new IOException("Не удалось записать метку длительности MP3.");
    out.seek(0);out.write(blob,0,tag);
   }finally{close(handle);}
  }
 }
 private static int le(DataInputStream s,int n)throws IOException{int x=0;for(int i=0;i<n;i++)x|=s.readUnsignedByte()<<(i*8);return x;}
 private static native long open(int rate,int channels,int bitrate);
 private static native int push(long handle,float[] samples,int frames,int channels,byte[] out);
 private static native int finish(long handle,byte[] out,boolean tag);
 private static native void close(long handle);
 private TrackMp3(){}
}
