package com.andrikmetal.eyelocal;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.SplittableRandom;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

/** Bounded, streaming PCM export. FLAC framing follows RFC 9639. */
final class MasterFormats {
 enum Format { WAV16,WAV24,WAV32,FLAC }
 record Tags(String title,String artist,String album) {}
 private static final int FLAC_BLOCK=4096;
 private static final long UINT32=0xffff_ffffL;
 private MasterFormats(){}

 static long frameCount(long frames,int sourceRate,int targetRate){
  if(frames<=0 || frames>=1L<<36 || !rateOK(sourceRate) || !rateOK(targetRate))
   throw new IllegalArgumentException("Invalid lengths or sample rates.");
  return Math.max(1,(frames*targetRate+sourceRate/2)/sourceRate);
 }
 private static boolean rateOK(int rate){return rate>=8000&&rate<=192000;}
 static long estimateBytes(long frames,int sourceRate,int targetRate,int channels,Format format){
  long n=frameCount(frames,sourceRate,targetRate);
  int bytes=format==Format.WAV16?2:format==Format.WAV32?4:3;
  return n*channels*bytes+(format==Format.FLAC?((n+FLAC_BLOCK-1)/FLAC_BLOCK)*64:0)+16384;
 }

 static void write(File raw,File dst,int sourceRate,int targetRate,int channels,long frames,double gain,
                   Format format,boolean dither,BooleanSupplier canceled)throws IOException {
  write(raw,dst,sourceRate,targetRate,channels,frames,gain,format,dither,canceled,null);
 }
 static void write(File raw,File dst,int sourceRate,int targetRate,int channels,long frames,double gain,
                   Format format,boolean dither,BooleanSupplier canceled,Tags tags)throws IOException {
  Objects.requireNonNull(raw);Objects.requireNonNull(dst);Objects.requireNonNull(format);Objects.requireNonNull(canceled);
  if(channels<1||channels>2||!Double.isFinite(gain)||gain<0||gain>10000) throw new IOException("Недопустимый формат PCM.");
  long outFrames;
  try {outFrames=frameCount(frames,sourceRate,targetRate);} catch(IllegalArgumentException ex){throw new IOException(ex.getMessage(),ex);}
  if(raw.getCanonicalFile().equals(dst.getCanonicalFile()))throw new IOException("Нельзя перезаписать PCM-источник.");
  if(raw.length()!=frames*channels*4)throw new IOException("Длина исходного PCM не совпадает.");
  if(format==Format.FLAC&&outFrames>=1L<<36)throw new IOException("Файл слишком большой для FLAC.");
  check(canceled);
  boolean complete=false;
  try{
   try(BufferedInputStream buffer=new BufferedInputStream(new FileInputStream(raw),65536);
      DataInputStream in=new DataInputStream(buffer);
      BufferedOutputStream out=new BufferedOutputStream(new FileOutputStream(dst),65536)){
   Pcm stream=new Pcm(in,frames,channels,sourceRate,targetRate);
   Dither noise=dither&&format!=Format.WAV32?new Dither():null;
   if(format==Format.FLAC)flac(stream,out,outFrames,targetRate,channels,gain,noise,canceled,tags);
   else wave(stream,out,outFrames,targetRate,channels,gain,noise,format,canceled,tags);
    out.flush();check(canceled);
   }
   complete=true;
  }finally{if(!complete)dst.delete();}
 }
 private static void check(BooleanSupplier canceled){if(canceled.getAsBoolean()||Thread.currentThread().isInterrupted())throw new CancellationException();}
 private static final class Dither {
  private final SplittableRandom random=new SplittableRandom();
  double next(){return random.nextDouble()-random.nextDouble();}
 }
 private static int quantize(double x,int bits,Dither noise){
  double max=1L<<(bits-1);double scaled=x*max+(noise==null?0:noise.next());
  return (int)Math.max(-max,Math.min(max-1,Math.floor(scaled+.5)));
 }

 private static final class Pcm {
  private static final int PHASES=1024, PHASE_BITS=10;
  private final boolean direct;
  private final DataInputStream in;
  private final long size;
  private final int channels,source,target,half,mask;
  private final float[][] rings,coeffs;
  private long nextRead,position;
  private int frac;
  final double[] result=new double[2];
  Pcm(DataInputStream in,long frames,int channels,int source,int target){
   this.in=in;size=frames;this.channels=channels;this.source=source;this.target=target;
   direct=source==target;half=target*2>=source?32:64;
   int ring=4*half;mask=ring-1;
   rings=direct?null:new float[channels][ring];
   coeffs=direct?null:new float[PHASES+1][half*2];
   if(!direct){
    double cutoff=.95*Math.min(1,target/(double)source);
    for(int p=0;p<=PHASES;p++){
     double sum=0;
     for(int k=0;k<half*2;k++){
      double delta=k-half+1-p/(double)PHASES;
      double phase=Math.PI*delta/half;
      double a=Math.PI*cutoff*delta;
      double val=(Math.abs(a)<1e-12?cutoff:Math.sin(a)/(Math.PI*delta))*(.42+.5*Math.cos(phase)+.08*Math.cos(2*phase));
      coeffs[p][k]=(float)val;sum+=val;
     }
     for(int k=0;k<half*2;k++)coeffs[p][k]/=(float)sum;
    }
   }
  }
  private float read()throws IOException {
   float x=in.readFloat();
   if(!Float.isFinite(x))throw new IOException("В PCM обнаружены недопустимые отсчёты.");
   return x;
  }
  void next()throws IOException {
   if(direct){for(int c=0;c<channels;c++)result[c]=read();return;}
   long first=position-half+1;
   long last=Math.min(size-1,position+half);
   for(;nextRead<=last;nextRead++){
    int j=(int)nextRead&mask;
    for(int c=0;c<channels;c++)rings[c][j]=read();
   }
   int p=((frac<<PHASE_BITS)+(target/2))/target;
   float[] k=coeffs[p];
   for(int c=0;c<channels;c++){
    float[] r=rings[c];
    double y=0;
    for(int j=0;j<k.length;j++){
     long i=first+j;
     int idx=(int)Math.max(0,Math.min(size-1,i))&mask;
     y+=k[j]*r[idx];
    }
    result[c]=y;
   }
   int phase=frac+source;
   position+=phase/target;frac=phase%target;
  }
 }

 private static void le(OutputStream out,long val,int bytes)throws IOException{
  for(int k=0;k<bytes;k++)out.write((int)(val>>>(8*k))&255);
 }
 private static void be(OutputStream out,long val,int bytes)throws IOException{
  for(int k=bytes-1;k>=0;k--)out.write((int)(val>>>(8*k))&255);
 }
 private static void ascii(OutputStream out,String s)throws IOException {
  out.write(s.getBytes(StandardCharsets.US_ASCII));
 }
 private static byte[] utf8(String value){
  if(value==null||value.isBlank())return new byte[0];
  return value.replace("\u0000","").codePoints().limit(512)
   .collect(StringBuilder::new,StringBuilder::appendCodePoint,StringBuilder::append)
   .toString().getBytes(StandardCharsets.UTF_8);
 }
 private static byte[] waveTags(Tags t)throws IOException {
  if(t==null)return new byte[0];
  ByteArrayOutputStream body=new ByteArrayOutputStream();
  ascii(body,"INFO");
  riffTag(body,"INAM",t.title());riffTag(body,"IART",t.artist());riffTag(body,"IPRD",t.album());
  if(body.size()==4)return new byte[0];
  ByteArrayOutputStream list=new ByteArrayOutputStream();
  ascii(list,"LIST");le(list,body.size(),4);body.writeTo(list);
  return list.toByteArray();
 }
 private static void riffTag(OutputStream out,String code,String value)throws IOException{
  byte[] s=utf8(value);
  if(s.length==0)return;
  ascii(out,code);le(out,s.length+1,4);out.write(s);out.write(0);
  if(((s.length+1)&1)!=0)out.write(0);
 }
 private static void wave(Pcm stream,OutputStream out,long count,int rate,int channels,double gain,Dither noise,
                          Format format,BooleanSupplier canceled,Tags tags)throws IOException {
  boolean floating=format==Format.WAV32;
  int width=format==Format.WAV16?2:floating?4:3;
  byte[] metadata=waveTags(tags);
  long len=count*channels*width,pad=len&1;
  long header=(floating?58:44)+metadata.length;
  long riffSize=header-8+len+pad;
  if(riffSize>UINT32)throw new IOException("Для WAV превышен предел 4 ГБ.");
  ascii(out,"RIFF");le(out,riffSize,4);ascii(out,"WAVEfmt ");le(out,floating?18:16,4);
  le(out,floating?3:1,2);le(out,channels,2);le(out,rate,4);le(out,(long)rate*channels*width,4);
  le(out,channels*width,2);le(out,width*8,2);
  if(floating){
   le(out,0,2);ascii(out,"fact");le(out,4,4);le(out,count,4);
  }
  ascii(out,"data");le(out,len,4);
  byte[] b=new byte[4096*channels*width];
  int offset=0;
  for(long f=0;f<count;f++){
   if((f&1023)==0)check(canceled);
   stream.next();
   for(int c=0;c<channels;c++){
    double x=stream.result[c]*gain;
    float fp=(float)x;
    if(floating&&!Float.isFinite(fp))throw new IOException("Слишком большой уровень для Float PCM.");
    int sample=floating?Float.floatToIntBits(fp):quantize(x,width*8,noise);
    for(int k=0;k<width;k++)b[offset++]=(byte)(sample>>>(8*k));
   }
   if(offset==b.length){out.write(b);offset=0;}
  }
  if(offset>0)out.write(b,0,offset);
  if(pad!=0)out.write(0);
  out.write(metadata);
 }
 private static byte[] flacTags(Tags tags)throws IOException{
  ByteArrayOutputStream body=new ByteArrayOutputStream();
  byte[] vendor=utf8("ANDRIK Mastering Studio");
  le(body,vendor.length,4);body.write(vendor);
  ByteArrayOutputStream entries=new ByteArrayOutputStream();
  int n=0;
  if(tags!=null){
   n+=flacTag(entries,"TITLE",tags.title());
   n+=flacTag(entries,"ARTIST",tags.artist());
   n+=flacTag(entries,"ALBUM",tags.album());
  }
  le(body,n,4);entries.writeTo(body);
  return body.toByteArray();
 }
 private static int flacTag(OutputStream out,String key,String value)throws IOException{
  byte[] val=utf8(value);
  if(val.length==0)return 0;
  le(out,key.length()+1+val.length,4);ascii(out,key+"=");out.write(val);return 1;
 }
 private static void flac(Pcm stream,OutputStream out,long count,int rate,int channels,double gain,Dither noise,
                          BooleanSupplier canceled,Tags tags)throws IOException {
  ascii(out,"fLaC");
  out.write(0);be(out,34,3);
  be(out,FLAC_BLOCK,2);be(out,FLAC_BLOCK,2);
  be(out,0,3);be(out,0,3); // min/max compressed frame sizes unknown (one pass).
  be(out,((long)rate<<44)|((long)(channels-1)<<41)|(23L<<36)|count,8);
  out.write(new byte[16]); // optional audio MD5 unknown.
  byte[] comment=flacTags(tags);
  out.write(0x84);be(out,comment.length,3);out.write(comment);
  int[][] pcm=new int[channels][FLAC_BLOCK];
  int[][] residual=new int[2][FLAC_BLOCK];
  for(long f=0,frame=0;f<count;f+=FLAC_BLOCK,frame++){
   check(canceled);
   int n=(int)Math.min(FLAC_BLOCK,count-f);
   for(int j=0;j<n;j++){
    stream.next();
    for(int c=0;c<channels;c++)pcm[c][j]=quantize(stream.result[c]*gain,24,noise);
   }
   ByteArrayOutputStream bytes=new ByteArrayOutputStream(n*channels*3+32);
   bytes.write(0xff);bytes.write(0xf8); // sync, fixed-block strategy.
   bytes.write(0x70|rateCode(rate)); // 16-bit block size-1 follows; common rates encoded explicitly.
   bytes.write(((channels-1)<<4)|0x0c); // independent channels, 24-bit samples.
   codeFrameNumber(bytes,frame);
   be(bytes,n-1,2);
   byte[] hdr=bytes.toByteArray();bytes.write(crc8(hdr));
   Bits bits=new Bits(bytes);
   for(int c=0;c<channels;c++) writeSubframe(bits,pcm[c],n,residual[0],residual[1]);
   bits.pad();
   byte[] payload=bytes.toByteArray();
   out.write(payload);be(out,crc16(payload),2);
  }
 }
 private static int rateCode(int rate){ return switch(rate){
  case 88200->1;case 176400->2;case 192000->3;case 8000->4;case 16000->5;
  case 22050->6;case 24000->7;case 32000->8;case 44100->9;case 48000->10;case 96000->11;
  default->0;
 };}
 private static void codeFrameNumber(OutputStream out,long n)throws IOException {
  if(n<128){out.write((int)n);return;}
  int length=2;
  while(n>=(1L<<(5*length+1)))length++;
  int prefix=(0xff<<(8-length))&255;
  out.write(prefix|(int)(n>>>(6*(length-1))));
  for(int i=length-2;i>=0;i--)out.write(0x80|((int)(n>>>(6*i))&63));
 }
 private static final int[] CRC16=crc16Table();
 private static int[] crc16Table(){
  int[] a=new int[256];
  for(int j=0;j<256;j++){
   int c=j<<8;
   for(int i=0;i<8;i++)c=((c<<1)^((c&0x8000)!=0?0x8005:0))&65535;
   a[j]=c;
  }
  return a;
 }
 private static int crc8(byte[] values){
  int crc=0;
  for(byte b:values){
   crc^=b&255;
   for(int i=0;i<8;i++)crc=((crc<<1)^((crc&128)!=0?7:0))&255;
  }
  return crc;
 }
 private static int crc16(byte[] values){
  int crc=0;
  for(byte b:values)crc=((crc<<8)&65535)^CRC16[((crc>>>8)^b)&255];
  return crc;
 }
 private static final class Bits {
  final ByteArrayOutputStream out;
  int value,num;
  Bits(ByteArrayOutputStream out){this.out=out;}
  void write(int val,int len){
   if(len==0)return;
   value=(value<<len)|(val&((1<<len)-1));num+=len;
   while(num>=8){num-=8;out.write(value>>>num);}
  }
  void unary(int zeros){
   while(zeros>=8){write(0,8);zeros-=8;}
   write(1,zeros+1);
  }
  void pad(){if(num>0)write(0,8-num);}
 }
 private static int folded(int sample){return (sample<<1)^(sample>>31);}
 private static int predictor(int[] data,int i,int order){return switch(order){
  case 1->data[i-1];case 2->2*data[i-1]-data[i-2];
  case 3->3*(data[i-1]-data[i-2])+data[i-3];
  case 4->4*(data[i-1]+data[i-3])-6*data[i-2]-data[i-4];
  default->0;
 };}
 private static void writeSubframe(Bits bits,int[] pcm,int n,int[] tmp,int[] best){
  boolean constant=true;
  for(int j=1;j<n;j++)if(pcm[j]!=pcm[0]){constant=false;break;}
  if(constant){bits.write(0,8);bits.write(pcm[0],24);return;}
  long cost=(long)n*24;
  int bestOrder=-1,kBest=0;
  for(int order=0;order<=4&&order<n;order++){
   long sum=0;
   for(int i=order;i<n;i++){int u=folded(pcm[i]-predictor(pcm,i,order));tmp[i]=u;sum+=u;}
   long mean=sum/(n-order);
   int estimate=mean==0?0:63-Long.numberOfLeadingZeros(mean);
   for(int k=Math.max(0,estimate-2);k<=Math.min(24,estimate+1);k++){
    boolean rice2=k>14;
    long c=24L*order+6+(rice2?5:4)+(1L+k)*(n-order);
    for(int i=order;i<n&&c<cost;i++)c+=tmp[i]>>>k;
    if(c<cost){cost=c;bestOrder=order;kBest=k;System.arraycopy(tmp,order,best,order,n-order);}
   }
  }
  if(bestOrder<0){
   bits.write(2,8);
   for(int i=0;i<n;i++)bits.write(pcm[i],24);
   return;
  }
  bits.write((8+bestOrder)<<1,8);
  for(int i=0;i<bestOrder;i++)bits.write(pcm[i],24);
  boolean rice2=kBest>14;
  bits.write(rice2?1:0,2);bits.write(0,4);bits.write(kBest,rice2?5:4);
  for(int i=bestOrder;i<n;i++){bits.unary(best[i]>>>kBest);bits.write(best[i],kBest);}
 }
}
