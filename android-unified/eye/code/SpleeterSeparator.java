package com.andrikmetal.eyelocal;

import ai.onnxruntime.*;
import java.io.*;
import java.nio.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/** Deezer Spleeter 5stems. One 512-hop inference block at a time; stereo 44.1 kHz.
 * Periodic Hann STFT. Four overlapping windows for every real sample (3072 initial zeros).
 * High bands use each time frame's mean mask; "other" keeps the synthesis residue. */
final class SpleeterSeparator {
 static final int N=4096,H=1024,T=512,F=1024,B=N/2+1,PAD=N-H,SPAN=T*H+PAD,V=2*T*F;
 static final int[] FIVE={0,1,3,4},TWO={3};
 private static final long[] SHAPE={1,2,T,F};
 private static final double[] WINDOW=new double[N];
 static {for(int j=0;j<N;j++)WINDOW[j]=.5*(1-Math.cos(2*Math.PI*j/N));}
 private SpleeterSeparator(){}
 private static final class Fft{
  final double[] re=new double[N],im=new double[N],cos=new double[N/2],sin=new double[N/2];final int[] rev=new int[N];
  Fft(){for(int i=0;i<N;i++)rev[i]=Integer.reverse(i)>>>20;for(int i=0;i<N/2;i++){double x=2*Math.PI*i/N;cos[i]=Math.cos(x);sin[i]=Math.sin(x);}}
  void fft(boolean back){for(int i=0;i<N;i++){int j=rev[i];if(j>i){double a=re[i],b=im[i];re[i]=re[j];im[i]=im[j];re[j]=a;im[j]=b;}}
   for(int len=2;len<=N;len*=2){int half=len/2,stride=N/len;for(int base=0;base<N;base+=len)for(int j=0;j<half;j++){
    int a=base+j,b=a+half,k=j*stride;double c=cos[k],d=back?sin[k]:-sin[k],tr=c*re[b]-d*im[b],ti=c*im[b]+d*re[b],r=re[a],q=im[a];
    re[a]=r+tr;im[a]=q+ti;re[b]=r-tr;im[b]=q-ti;}}
  }
 }
 interface Work {void go(int index)throws Exception;}
 private static void parallel(ExecutorService pool,int n,Work job)throws Exception{
  if(pool==null){for(int k=0;k<n;k++)job.go(k);return;}
  List<Callable<Void>> work=new ArrayList<>(n);for(int k=0;k<n;k++){final int i=k;work.add(()->{job.go(i);return null;});}
  try{for(var f:pool.invokeAll(work))f.get();}
  catch(ExecutionException e){Throwable x=e.getCause();if(x instanceof Exception ex)throw ex;if(x instanceof Error er)throw er;throw new IOException(x);}
  catch(InterruptedException e){Thread.currentThread().interrupt();throw new CancellationException();}
 }
 private static void closePool(ExecutorService pool){if(pool==null)return;pool.shutdownNow();boolean intr=false;
  for(;;)try{if(pool.awaitTermination(1,TimeUnit.SECONDS))break;}catch(InterruptedException e){intr=true;}if(intr)Thread.currentThread().interrupt();}
 static int blocks(long frames){return (int)((frames+PAD+T*H-1)/(T*H));}
 private static FloatBuffer direct(int n){return ByteBuffer.allocateDirect(n*4).order(ByteOrder.nativeOrder()).asFloatBuffer();}
 private static void run(OrtSession s,OnnxTensor x,OnnxTensor y,BooleanSupplier cancel)throws Exception{
  try(var opt=new OrtSession.RunOptions()){
   AtomicBoolean done=new AtomicBoolean();Thread watch=new Thread(()->{
    while(!done.get()){if(cancel.getAsBoolean()){try{opt.setTerminate(true);}catch(Exception ignored){}break;}
     try{Thread.sleep(100);}catch(InterruptedException ex){break;}}},"Spleeter-cancel");
   watch.setDaemon(true);watch.start();try(var res=s.run(Map.of("x",x),Set.of(),Map.of("y",y),opt)){ScnetSeparator.check(cancel);}
   catch(OrtException ex){ScnetSeparator.check(cancel);throw ex;}
   finally{done.set(true);watch.interrupt();try{watch.join();}catch(InterruptedException e){Thread.currentThread().interrupt();throw new CancellationException();}}
  }
 }
 static void separate(File[] models,File input,long frames,File[] files,BooleanSupplier cancel,ScnetSeparator.Guard health,ScnetSeparator.Progress progress)throws Exception{
  if((files.length!=2&&files.length!=5)||models.length!=5||frames<1||frames>44100L*900||input.length()!=frames*8)throw new IOException("Несовместимый звуковой файл.");
  Set<String> used=new HashSet<>();used.add(input.getCanonicalPath());for(File model:models)if(!used.add(model.getCanonicalPath()))throw new IOException("Неверный комплект модели.");
  for(File f:files)if(!used.add(f.getCanonicalPath())||f.exists())throw new IOException("Выход должен быть новым отдельным файлом.");
  ScnetSeparator.check(cancel);health.check();
  int[] ids=files.length==5?FIVE:TWO;int count=ids.length;
  int chunks=blocks(frames),ft=(int)((frames+PAD+H-1)/H);
  int threads=Math.min(4,Math.max(1,(Runtime.getRuntime().availableProcessors()+1)/2));
  ExecutorService pool=threads>1?Executors.newFixedThreadPool(threads,r->{Thread t=new Thread(r,"Spleeter-FFT");t.setDaemon(true);return t;}):null;
  byte[] bytes=new byte[SPAN*8];float[] wave=new float[SPAN*2],real=new float[2*T*B],imag=new float[2*T*B];
  float[][] logits=new float[5][V],ola=new float[count][SPAN*2];float[] means=new float[5*2*T];
  Fft[] ffts=new Fft[Math.max(2,count)];Arrays.setAll(ffts,i->new Fft());
  FloatBuffer mag=direct(V),oneOutput=direct(V);
  var env=OrtEnvironment.getEnvironment();env.setTelemetry(false);OrtSession[] sess=new OrtSession[5];OutputStream[] dst=new OutputStream[files.length];
  ByteBuffer[] pack=new ByteBuffer[files.length];for(int i=0;i<pack.length;i++)pack[i]=ByteBuffer.allocate(65536).order(ByteOrder.BIG_ENDIAN);
  boolean ok=false;
  try(var src=new RandomAccessFile(input,"r");var opt=new OrtSession.SessionOptions();
      var x=OnnxTensor.createTensor(env,mag,SHAPE);var y=OnnxTensor.createTensor(env,oneOutput,SHAPE)){
   opt.setIntraOpNumThreads(threads);opt.setInterOpNumThreads(1);
   opt.setCPUArenaAllocator(false);opt.setMemoryPatternOptimization(false);opt.addConfigEntry("session.intra_op.allow_spinning","0");
   for(int i=0;i<5;i++){ScnetSeparator.check(cancel);health.check();sess[i]=env.createSession(models[i].getAbsolutePath(),opt);}
   for(int i=0;i<files.length;i++)dst[i]=new BufferedOutputStream(new FileOutputStream(files[i]),65536);
   long written=0;
   for(int z=0;z<chunks;z++){ScnetSeparator.check(cancel);health.check();
    int tn=Math.min(T,ft-z*T);long origin=(long)z*T*H-PAD;
    long lo=Math.max(0,origin),hi=Math.min(frames,origin+SPAN);int read=(int)Math.max(0,hi-lo);Arrays.fill(wave,0);
    if(read>0){src.seek(lo*8);src.readFully(bytes,0,read*8);ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN).asFloatBuffer().get(wave,(int)(lo-origin)*2,read*2);}
    parallel(pool,2,c->{Fft w=ffts[c];FloatBuffer m=mag.duplicate();for(int t=0;t<tn;t++){if((t&15)==0)ScnetSeparator.check(cancel);
      for(int j=0;j<N;j++)w.re[j]=wave[(t*H+j)*2+c]*WINDOW[j];Arrays.fill(w.im,0);w.fft(false);
      int k=(c*T+t)*B,q=(c*T+t)*F;for(int j=0;j<B;j++){double a=w.re[j],b=w.im[j];real[k+j]=(float)a;imag[k+j]=(float)b;
       if(j<F)m.put(q+j,(float)Math.sqrt(a*a+b*b));}}
     for(int q=(c*T+tn)*F;q<(c+1)*T*F;q++)m.put(q,0);
    });
    for(int s=0;s<5;s++){ScnetSeparator.check(cancel);run(sess[s],x,y,cancel);
     FloatBuffer view=oneOutput.duplicate();view.position(0);view.get(logits[s]);progress.report(z*7+s+1,chunks*7);}
    // Stable ratio-softmax: square the original softmax masks and renormalise.
    parallel(pool,2,c->{for(int t=0;t<tn;t++){if((t&15)==0)ScnetSeparator.check(cancel);int start=(c*T+t)*F;
      float[] avg=new float[5];for(int k=start;k<start+F;k++){float max=logits[0][k];for(int s=1;s<5;s++)max=Math.max(max,logits[s][k]);
       if(!Float.isFinite(max))throw new IOException("Недопустимый результат Spleeter.");
       double sum=0;for(int s=0;s<5;s++){float e=(float)Math.exp(2.0*(logits[s][k]-max));logits[s][k]=e;sum+=e;}
       for(int s:ids){float v=(float)(logits[s][k]/sum);logits[s][k]=v;avg[s]+=v;}}
      for(int s:ids)means[(s*2+c)*T+t]=avg[s]/F;
     }});
    progress.report(z*7+6,chunks*7);
    parallel(pool,count,k->{int s=ids[k];float[] acc=ola[k];Fft w=ffts[k];
     for(int c=0;c<2;c++)for(int t=0;t<tn;t++){if((t&15)==0)ScnetSeparator.check(cancel);int k0=(c*T+t)*B,k1=(c*T+t)*F;float upper=means[(s*2+c)*T+t];
      for(int j=0;j<B;j++){float g=j<F?logits[s][k1+j]:upper;w.re[j]=real[k0+j]*g;w.im[j]=imag[k0+j]*g;}
      w.im[0]=w.im[N/2]=0;for(int j=1;j<N/2;j++){w.re[N-j]=w.re[j];w.im[N-j]=-w.im[j];}w.fft(true);
      int off=t*H*2+c;for(int j=0;j<N;j++)acc[off+j*2]+=(float)(w.re[j]*WINDOW[j]/(N*1.5));
     }});
    long stop=Math.min(frames,origin+(long)tn*H);if(lo!=written||stop<lo)throw new IOException("Ошибка разметки партий.");
    for(int i=(int)(lo-origin)*2;i<(stop-origin)*2;i++){if((i&65535)==0)ScnetSeparator.check(cancel);
     float residual=wave[i];for(int k=0;k<count;k++){float v=ola[k][i];if(!Float.isFinite(v))throw new IOException("Недопустимый звук Spleeter.");
      residual-=v;pack[files.length==2?0:ids[k]].putFloat(v);}
     if(!Float.isFinite(residual))throw new IOException("Некорректный исходный звук.");pack[files.length==2?1:2].putFloat(residual);
     if(!pack[0].hasRemaining())flush(dst,pack);}
    flush(dst,pack);written=stop;
    if(z+1<chunks)for(float[] a:ola){System.arraycopy(a,T*H*2,a,0,PAD*2);Arrays.fill(a,PAD*2,a.length,0);}
    progress.report((z+1)*7,chunks*7);
   }
   if(written!=frames)throw new IOException("Неверная длина результата.");for(int i=0;i<dst.length;i++){dst[i].close();dst[i]=null;}
   for(File f:files)if(f.length()!=frames*8)throw new IOException("Неполная партия.");ScnetSeparator.check(cancel);ok=true;
  }finally{closePool(pool);for(var s:sess)if(s!=null)try{s.close();}catch(OrtException ignored){}
   for(var out:dst)if(out!=null)try{out.close();}catch(IOException ignored){}
   if(!ok)for(File f:files)f.delete();}
 }
 private static void flush(OutputStream[] dst,ByteBuffer[] p)throws IOException{
  for(int s=0;s<p.length;s++){if(p[s].position()>0)dst[s].write(p[s].array(),0,p[s].position());p[s].clear();}
 }
}
