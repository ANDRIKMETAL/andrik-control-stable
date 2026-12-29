package com.andrikmetal.eyelocal;

import java.io.*;
import java.util.function.BooleanSupplier;

/** Decode uncompressed RIFF/WAVE directly instead of depending on platform PCM conversion. */
final class MasterWav {
 record Info(int rate,int channels,int bits,long frames){}
 @FunctionalInterface interface Sink{void add(int rate,int channels,float left,float right)throws IOException;}
 // InputStream.skipNBytes requires Android 14. Keep an exact skip on Android 13.
 private static void skipFully(java.io.InputStream in,long count)throws java.io.IOException{
  while(count>0){long n=in.skip(count);if(n>0){count-=n;}else if(in.read()==-1){throw new java.io.EOFException();}else{count--;}}
 }
 static final class Unsupported extends IOException{Unsupported(String s){super(s);}}
 private MasterWav(){}
 static Info read(InputStream raw,Sink sink,BooleanSupplier canceled)throws IOException{
  try(DataInputStream s=new DataInputStream(new BufferedInputStream(raw,65536))){
   if(s.readInt()!=0x52494646)throw new Unsupported("Не обычный RIFF/WAV.");
   long remaining=le4(s);
   if(s.readInt()!=0x57415645||remaining<4)throw new Unsupported("Не WAV.");
   remaining-=4;
   int rate=0,channels=0,bits=0,align=0,type=0,validBits=0;
   while(remaining>=8){
    TrackLoudness.check(canceled);
    int id=s.readInt();long len=le4(s);remaining-=8;
    if(len>remaining)throw new IOException("Повреждён заголовок WAV.");
    if(id==0x666d7420){
     if(len<16||len>65535)throw new IOException("Повреждён формат WAV.");
     type=le2(s);channels=le2(s);rate=(int)le4(s);le4(s);align=le2(s);bits=le2(s);validBits=bits;
     if(type==0xfffe){
      if(len<40||le2(s)<22)throw new IOException("Некорректный расширенный WAV.");
      validBits=le2(s);le4(s);long format=le4(s);
      byte[] guid=Compat166.readNBytes(s,12);
      if(guid.length!=12||!java.util.Arrays.equals(guid,new byte[]{0,0,16,0,(byte)128,0,0,(byte)170,0,56,(byte)155,113}))
       throw new Unsupported("Неизвестный формат WAV.");
      type=(int)format;skipFully(s,len-40);
     }else skipFully(s,len-16);
    }else if(id==0x64617461){
     if(rate<8000||rate>192000||channels<1||channels>2||align!=channels*(bits/8)||validBits<1||validBits>bits)
      throw new IOException("WAV: требуется моно или стерео, 8–192 кГц.");
     if((type==1&&bits!=8&&bits!=16&&bits!=24&&bits!=32)||(type==3&&bits!=32)||(type!=1&&type!=3))
      throw new Unsupported("WAV использует сжатый формат.");
     if(align<=0||len%align!=0)throw new IOException("Неполный PCM-кадр WAV.");
     long frames=len/align;
     if(frames<rate*.4||frames*channels*4>TrackLoudness.MAX_BYTES)
      throw new IOException("WAV пуст, короче 0,4 секунды или слишком велик.");
     byte[] buffer=new byte[4096*align];int w=bits/8;
     for(long i=0;i<frames;){
      TrackLoudness.check(canceled);
      int n=(int)Math.min(4096,frames-i);
      s.readFully(buffer,0,n*align);
      for(int f=0,p=0;f<n;f++,p+=align){
       float l=sample(buffer,p,bits,type),r=channels==2?sample(buffer,p+w,bits,type):0;
       sink.add(rate,channels,l,r);
      }
      i+=n;
     }
     return new Info(rate,channels,validBits,frames);
    }else skipFully(s,len);
    remaining-=len;
    if((len&1)!=0&&remaining>0){skipFully(s,1);remaining--;}
   }
   throw new IOException("В WAV нет блока PCM.");
  }
 }
 private static float sample(byte[] b,int p,int bits,int type)throws IOException{
  int a=b[p]&255;
  if(bits==8)return (a-128)/128f;
  int m=a|((b[p+1]&255)<<8);
  if(bits==16)return ((short)m)/32768f;
  int v=m|((b[p+2]&255)<<16);
  if(bits==24)return (v<<8>>8)/8388608f;
  v|=(b[p+3]<<24);
  if(type==1)return v/2147483648f;
  float x=Float.intBitsToFloat(v);
  if(!Float.isFinite(x)||Math.abs(x)>8)throw new IOException("Недопустимый PCM Float.");
  return x;
 }
 private static int le2(DataInputStream in)throws IOException{return in.readUnsignedByte()|(in.readUnsignedByte()<<8);}
 private static long le4(DataInputStream in)throws IOException{return le2(in)|((long)le2(in)<<16);}
}
