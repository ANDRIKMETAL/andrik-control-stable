package com.andrikmetal.eyelocal;

import ai.onnxruntime.*;
import java.io.*;
import java.nio.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/** Local four-source SCNet inference; stereo 44.1 kHz PCM, bounded overlap buffers.
 * Other retains model residual so neutral faders reproduce the resampled input. */
final class ScnetSeparator {
 static final int RATE=44100,N=4096,HOP=1024,F=N/2+1,T=476,PLANE=F*T;
 static final int SEG=485100,STEP=SEG/2,STEP_FAST=SEG*3/4,PADDED=(T-1)*HOP;
 static final long MODEL_SIZE=12900277;
 static final String MODEL_SHA="98228931494151762a1c4ab1ec7899a894b1f81fd4a509921a9d2f9bacc50845";
 static final String URL="https://huggingface.co/audiojs/scnet/resolve/e71bcdb42bce1d62b7fae25ba90fcbcf90f73f46/scnet.int8.onnx";
 static final String[] SOURCES={"drums","bass","other","vocals"};
 @FunctionalInterface interface Progress {void report(int done,int total)throws IOException;}
 @FunctionalInterface interface Guard {void check()throws IOException;}
 private ScnetSeparator(){}
 static void check(BooleanSupplier cancel){if(cancel.getAsBoolean()||Thread.currentThread().isInterrupted())throw new CancellationException();}
 static boolean validModel(File f,BooleanSupplier cancel)throws IOException{
  if(!f.isFile()||f.length()!=MODEL_SIZE)return false;
  try(InputStream in=new BufferedInputStream(new FileInputStream(f))){
   MessageDigest d=MessageDigest.getInstance("SHA-256");byte[] b=new byte[65536];int n;
   while((n=in.read(b))!=-1){check(cancel);d.update(b,0,n);}
   StringBuilder hex=new StringBuilder();for(byte v:d.digest())hex.append(String.format(Locale.ROOT,"%02x",v&255));
   return MODEL_SHA.equals(hex.toString());
  }catch(NoSuchAlgorithmException e){throw new IOException(e);}
 }
 private static final class Fft{
  final double[] re=new double[N],im=new double[N],cos=new double[N/2],sin=new double[N/2];final int[] rev=new int[N];
  Fft(){for(int i=0;i<N;i++)rev[i]=Integer.reverse(i)>>>20;for(int i=0;i<N/2;i++){double a=2*Math.PI*i/N;cos[i]=Math.cos(a);sin[i]=Math.sin(a);}}
  void transform(boolean inverse){
   for(int i=0;i<N;i++){int j=rev[i];if(j>i){double r=re[i],q=im[i];re[i]=re[j];im[i]=im[j];re[j]=r;im[j]=q;}}
   for(int size=2;size<=N;size*=2){int half=size/2,stride=N/size;
    for(int s=0;s<N;s+=size)for(int j=0;j<half;j++){
     int a=s+j,b=a+half,k=j*stride;double c=cos[k],d=(inverse?1:-1)*sin[k],tr=c*re[b]-d*im[b],ti=c*im[b]+d*re[b],r=re[a],q=im[a];
     re[a]=r+tr;im[a]=q+ti;re[b]=r-tr;im[b]=q-ti;
    }
   }
   if(inverse)for(int i=0;i<N;i++){re[i]/=N;im[i]/=N;}
  }
 }
 static int reflect(int i,int len){
  if(len<=1)return 0;int period=2*(len-1),k=Math.floorMod(i,period);return k<len?k:period-k;
 }
 private static float sample(float[] x,int len,int pos,int channel,double mean,double std){
  int i=pos>=0&&pos<PADDED?pos:reflect(pos,PADDED);if(i>=SEG)return 0;
  if(i>=len){if(len<=STEP)return 0;i=reflect(i,len);}
  return (float)((x[2*i+channel]-mean)/std);
 }
 // The exact same FFT and model are used; independent channels/stems can run concurrently.
 static int workerCount(int cores){return Math.max(1,Math.min(4,(cores+1)/2));}
 private static final int[] INFERRED={0,1,3}; // "other" is the same residual as in 148.
 @FunctionalInterface interface Job {void run()throws Exception;}
 private static void parallel(ExecutorService pool,Job... jobs)throws Exception{
  if(pool==null){for(Job job:jobs)job.run();return;}
  List<Callable<Void>> calls=new ArrayList<>(jobs.length);
  for(Job job:jobs)calls.add(()->{job.run();return null;});
  try{for(Future<Void> f:pool.invokeAll(calls))f.get();}
  catch(InterruptedException e){Thread.currentThread().interrupt();throw new CancellationException();}
  catch(ExecutionException e){Throwable cause=e.getCause();
   if(cause instanceof Exception ex)throw ex;if(cause instanceof Error error)throw error;
   throw new IOException("Ошибка обработки партии.",cause);}
 }
 private static void endPool(ExecutorService pool){
  if(pool==null)return;pool.shutdownNow();boolean interrupted=false;
  for(;;)try{if(pool.awaitTermination(1,TimeUnit.SECONDS))break;}
   catch(InterruptedException ignored){interrupted=true;}
  if(interrupted)Thread.currentThread().interrupt();
 }
 static void spectrum(float[] x,int len,double mean,double std,FloatBuffer spec,BooleanSupplier cancel){
  spectrumChannel(x,len,mean,std,spec,cancel,0,new Fft());
  spectrumChannel(x,len,mean,std,spec,cancel,1,new Fft());
 }
 private static void spectrumChannel(float[] x,int len,double mean,double std,FloatBuffer spec,BooleanSupplier cancel,int c,Fft fft){
  for(int t=0;t<T;t++){
   if((t&15)==0)check(cancel);Arrays.fill(fft.im,0);int p=t*HOP-N/2;
   for(int i=0;i<N;i++)fft.re[i]=sample(x,len,p+i,c,mean,std);fft.transform(false);
   for(int f=0;f<F;f++){int k=f*T+t;spec.put((2*c)*PLANE+k,(float)(fft.re[f]/64));spec.put((2*c+1)*PLANE+k,(float)(fft.im[f]/64));}
  }
 }
 private static int[] overlap(){
  int[] overlap=new int[SEG];
  for(int t=0;t<T;t++){int p=t*HOP-N/2;for(int i=Math.max(0,-p);i<Math.min(N,SEG-p);i++)overlap[p+i]++;}
  return overlap;
 }
 static void inverse(FloatBuffer spec,int stem,float[] out,double std,BooleanSupplier cancel)throws IOException{
  inverse(spec,stem,out,std,cancel,new Fft(),overlap());
 }
 private static void inverse(FloatBuffer spec,int stem,float[] out,double std,BooleanSupplier cancel,Fft fft,int[] overlap)throws IOException{
  Arrays.fill(out,0);
  for(int c=0;c<2;c++)for(int t=0;t<T;t++){
   if((t&15)==0)check(cancel);int b=2*(stem*2+c)*PLANE;
   for(int f=0;f<F;f++){int k=f*T+t;double a=spec.get(b+k)*64,d=spec.get(b+PLANE+k)*64;if(!Double.isFinite(a)||!Double.isFinite(d))throw new IOException("Некорректный результат модели.");fft.re[f]=a;fft.im[f]=d;}
   fft.im[0]=fft.im[N/2]=0;for(int f=1;f<N/2;f++){fft.re[N-f]=fft.re[f];fft.im[N-f]=-fft.im[f];}
   fft.transform(true);int p=t*HOP-N/2;
   for(int i=Math.max(0,-p);i<Math.min(N,SEG-p);i++)out[2*(p+i)+c]+=(float)(fft.re[i]*std/overlap[p+i]);
  }
 }
 private record Norm(double mean,double std){}
 private static Norm norm(File f,long frames,BooleanSupplier cancel)throws IOException{
  double sum=0,sq=0,stereo=0;
  try(DataInputStream d=new DataInputStream(new BufferedInputStream(new FileInputStream(f),65536))){
   for(long i=0;i<frames;i++){if((i&32767)==0)check(cancel);float l=d.readFloat(),r=d.readFloat();if(!Float.isFinite(l)||!Float.isFinite(r))throw new IOException("Повреждён исходный PCM.");
    double m=(l+r)*.5;sum+=m;sq+=m*m;stereo+=((double)l*l+(double)r*r)*.5;
   }
  }
  double mean=sum/frames,variance=Math.max(0,(sq-sum*mean)/Math.max(1,frames-1)),rms=Math.sqrt(stereo/frames),std=Math.sqrt(variance);
  if(rms<1e-8)throw new IOException("В песне нет слышимого сигнала.");if(std<rms*.05){mean=0;std=rms;}
  return new Norm(mean,std+1e-8);
 }
 private static void run(OrtSession session,OnnxTensor x,OnnxTensor y,BooleanSupplier cancel)throws Exception{
  try(OrtSession.RunOptions opts=new OrtSession.RunOptions()){
   AtomicBoolean finished=new AtomicBoolean();Thread watch=new Thread(()->{
    while(!finished.get()){if(cancel.getAsBoolean()){try{opts.setTerminate(true);}catch(Exception ignored){}break;}try{Thread.sleep(120);}catch(InterruptedException e){break;}}
   },"SCNet-cancel");watch.setDaemon(true);watch.start();
   try(OrtSession.Result ignored=session.run(Map.of("mix_spec",x),Set.of(),Map.of("stems_spec",y),opts)){check(cancel);}
   catch(OrtException e){check(cancel);throw e;}
   finally{finished.set(true);watch.interrupt();try{watch.join();}catch(InterruptedException e){Thread.currentThread().interrupt();throw new CancellationException();}}
  }
 }
 private static FloatBuffer buffer(int n){return ByteBuffer.allocateDirect(n*4).order(ByteOrder.nativeOrder()).asFloatBuffer();}
 static int chunkCount(long frames,boolean fast){int step=fast?STEP_FAST:STEP;return frames<=SEG?1:1+(int)((frames-SEG+step-1)/step);}
 static void separate(File model,File input,long frames,File[] files,BooleanSupplier cancel,Guard guard,Progress progress)throws Exception{
  separate(model,input,frames,files,cancel,guard,progress,true);
 }
 static void separate(File model,File input,long frames,File[] files,BooleanSupplier cancel,Guard guard,Progress progress,boolean fast)throws Exception{
  final int step=fast?STEP_FAST:STEP,cross=SEG-step;
  if(frames<1||frames>RATE*1200L||input.length()!=frames*8||files.length!=4)throw new IOException("Несовместимый звуковой файл.");
  Set<String> paths=new HashSet<>();paths.add(input.getCanonicalPath());paths.add(model.getCanonicalPath());
  for(File f:files)if(!paths.add(f.getCanonicalPath()))throw new IOException("Файлы дорожек должны быть отдельными.");
  if(!validModel(model,cancel))throw new IOException("Контрольная сумма модели SCNet не совпала.");
  guard.check();Norm norm=norm(input,frames,cancel);
  OrtEnvironment env=OrtEnvironment.getEnvironment();FloatBuffer inputSpec=buffer(4*PLANE),outputSpec=buffer(16*PLANE);
  float[] mix=new float[SEG*2];float[][] stems=new float[4][],tail=new float[4][];
  Fft[] forward={new Fft(),new Fft()},backward=new Fft[4];int[] overlap=overlap();
  for(int s:INFERRED){stems[s]=new float[SEG*2];tail[s]=new float[cross*2];backward[s]=new Fft();}
  byte[] bytes=new byte[SEG*8];ByteBuffer[] packed=new ByteBuffer[4];
  for(int i=0;i<packed.length;i++)packed[i]=ByteBuffer.allocate(65536).order(ByteOrder.BIG_ENDIAN);
  int total=chunkCount(frames,fast);
  DataOutputStream[] dst=new DataOutputStream[4];boolean ok=false;
  int threads=workerCount(Runtime.getRuntime().availableProcessors());
  ExecutorService pool=threads>1?Executors.newFixedThreadPool(Math.min(3,threads),r->{Thread t=new Thread(r,"SCNet-FFT");t.setDaemon(true);return t;}):null;
  try(OrtSession.SessionOptions options=new OrtSession.SessionOptions();RandomAccessFile src=new RandomAccessFile(input,"r")){
   options.setIntraOpNumThreads(threads);options.setInterOpNumThreads(1);
   options.setCPUArenaAllocator(false);options.setMemoryPatternOptimization(false);
   // FFT and NN use the same CPU budget in separate stages rather than competing.
   options.addConfigEntry("session.intra_op.allow_spinning","0");
   try(OrtSession session=env.createSession(model.getAbsolutePath(),options);
       OnnxTensor x=OnnxTensor.createTensor(env,inputSpec,new long[]{1,4,F,T});
       OnnxTensor y=OnnxTensor.createTensor(env,outputSpec,new long[]{1,16,F,T})){
    for(int k=0;k<4;k++)dst[k]=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(files[k]),65536));
    long written=0;
    for(int chunk=0;chunk<total;chunk++){
     check(cancel);guard.check();long start=(long)chunk*step;int len=(int)Math.min(SEG,frames-start);boolean last=chunk==total-1;
     src.seek(start*8);src.readFully(bytes,0,len*8);ByteBuffer.wrap(bytes,0,len*8).order(ByteOrder.BIG_ENDIAN).asFloatBuffer().get(mix,0,len*2);
     parallel(pool,()->spectrumChannel(mix,len,norm.mean,norm.std,inputSpec.duplicate(),cancel,0,forward[0]),
                   ()->spectrumChannel(mix,len,norm.mean,norm.std,inputSpec.duplicate(),cancel,1,forward[1]));
     run(session,x,y,cancel);
     // No inverse FFT of model output 2: the existing mix-preserving residual is used instead.
     parallel(pool,()->inverse(outputSpec.duplicate(),0,stems[0],norm.std,cancel,backward[0],overlap),
                   ()->inverse(outputSpec.duplicate(),1,stems[1],norm.std,cancel,backward[1],overlap),
                   ()->inverse(outputSpec.duplicate(),3,stems[3],norm.std,cancel,backward[3],overlap));
     int n=last?len:step;
     for(int i=0;i<n;i++){if((i&8191)==0)check(cancel);double w=chunk>0&&i<cross?(i+1.)/(cross+1.):1;
      for(int c=0;c<2;c++){
       int p=2*i+c;float d=blend(stems[0][p],tail[0][p%tail[0].length],w),b=blend(stems[1][p],tail[1][p%tail[1].length],w),v=blend(stems[3][p],tail[3][p%tail[3].length],w);
       float other=mix[p]-d-b-v;
       if(!Float.isFinite(d)||!Float.isFinite(b)||!Float.isFinite(v)||!Float.isFinite(other))throw new IOException("Не удалось восстановить результат SCNet.");
       packed[0].putFloat(d);packed[1].putFloat(b);packed[2].putFloat(other);packed[3].putFloat(v);
      }
      if(!packed[0].hasRemaining())flush(dst,packed);
     }
     flush(dst,packed);
     if(!last)for(int s:INFERRED)System.arraycopy(stems[s],step*2,tail[s],0,cross*2);
     written+=n;progress.report(chunk+1,total);
    }
    if(written!=frames)throw new IOException("Длина дорожек не совпадает.");
   }
   for(DataOutputStream d:dst)d.close();Arrays.fill(dst,null);check(cancel);
   for(File f:files)if(f.length()!=frames*8)throw new IOException("Неполная дорожка.");
   ok=true;
  }finally{endPool(pool);for(DataOutputStream d:dst)if(d!=null)try{d.close();}catch(IOException ignored){}if(!ok)for(File f:files)f.delete();}
 }
 private static void flush(DataOutputStream[] dst,ByteBuffer[] packed)throws IOException{
  for(int i=0;i<4;i++){ByteBuffer p=packed[i];int size=p.position();if(size>0){dst[i].write(p.array(),0,size);p.clear();}}
 }
 private static float blend(float current,float previous,double w){return (float)(w*current+(1-w)*previous);}
}
