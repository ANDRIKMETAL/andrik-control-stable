package com.andrikmetal.eyelocal;

import java.io.*;
import java.nio.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.concurrent.CancellationException;

/** All lanes share the same 44.1 kHz stereo frame clock. Files are big-endian float pairs. */
final class StemMix {
 static final int RATE=44100, LANES=6, BLOCK=1024, BINS=256;
 static final long MAX=RATE*60L*15;
 static final String[] NAMES={"Вокал","Гитара","Ударные","Бас","Клавиши","Остальное"};
 record Levels(float[] db,boolean[] muted,int solo) {
  Levels { if(db.length!=LANES||muted.length!=LANES||solo < -1||solo>=LANES)throw new IllegalArgumentException(); db=db.clone();muted=muted.clone(); }
  double gain(int i,boolean audition){return (audition&&solo>=0?solo!=i:muted[i])?0:Math.pow(10,.05*Math.max(-24,Math.min(12,db[i])));}
 }
 static final class Reader implements Closeable {
  final long[] lengths=new long[LANES],laneEnds=new long[LANES]; final File[] base; final StemEdits.Plan plan;
  final HashMap<File,Input> sources=new HashMap<>();
  final byte[] bytes=new byte[BLOCK*8];final float[] laneBuf=new float[BLOCK*2];
  final FloatBuffer floats=ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN).asFloatBuffer();long end,position;
  private static final class Input {RandomAccessFile in;long frame=-1;Input(File f)throws IOException{in=new RandomAccessFile(f,"r");}}
  Reader(File[] files,long start)throws IOException{this(files,start,StemEdits.Plan.EMPTY);}
  Reader(File[] files,long start,StemEdits.Plan plan)throws IOException{
   this.plan=plan;this.base=files.clone();
   for(int i=0;i<LANES;i++)if(files[i]!=null){long n=files[i].length();
    if(n<=0||n%8!=0||n/8>MAX)throw new IOException("Повреждена дорожка: "+NAMES[i]);
    lengths[i]=n/8;end=Math.max(end,lengths[i]);}
   for(var p:plan.clips())if(!p.clip().available())throw new IOException("Фрагмент недоступен.");
   for(int i=0;i<LANES;i++)laneEnds[i]=plan.laneEnd(i,lengths[i]);end=plan.end(end);position=Math.min(end,Math.max(0,start));
  }
  private void add(File f,long at,int frames,float[] out,int dest,long clipOffset,long clipLength)throws IOException{
   if(frames<=0)return;Input src=sources.get(f);if(src==null){src=new Input(f);sources.put(f,src);}
   if(src.frame!=at)src.in.seek(at*8);src.in.readFully(bytes,0,frames*8);src.frame=at+frames;
   long edge=Math.min(StemEdits.EDGE,(clipLength-1)/2);
   if(clipOffset<0||edge<=0||(clipOffset>=edge&&clipOffset+frames<=clipLength-edge)){
    for(int j=0;j<frames*2;j++)out[dest*2+j]+=floats.get(j);
   }else for(int j=0;j<frames;j++){long t=clipOffset+j;float g=(float)Math.min(1,Math.min(t,clipLength-1-t)/(double)edge);
    out[(dest+j)*2]+=g*floats.get(j*2);out[(dest+j)*2+1]+=g*floats.get(j*2+1);}
  }
  private void lane(int i,int n)throws IOException{
   Arrays.fill(laneBuf,0,n*2,0);int m=(int)Math.min(n,Math.max(0,lengths[i]-position));if(m>0)add(base[i],position,m,laneBuf,0,-1,0);
   for(var p:plan.clips())if(p.lane()==i){
    long a=Math.max(position,p.at()),b=Math.min(position+n,p.at()+p.clip().length());
    if(b>a)add(p.clip().file(),p.clip().start()+a-p.at(),(int)(b-a),laneBuf,(int)(a-position),a-p.at(),p.clip().length());
   }
   for(var r:plan.regions())if(r.lane()==i){
    long a=Math.max(position,r.from()),b=Math.min(position+n,r.to());
    for(long t=a;t<b;t++){int off=(int)(t-position)*2;float e=(float)r.factor(t);// Inside a continuous take, bridge the quiet end back to the untouched gain in ~3ms.
     long edge=Math.min(StemEdits.EDGE,(r.to()-r.from()-1)/3);
     if(edge>0&&r.kind()==StemEdits.Kind.FADE_IN&&r.from()>0&&t-r.from()<edge)e+=(1-e)*(1-(t-r.from())/(float)edge);
     if(edge>0&&r.kind()==StemEdits.Kind.FADE_OUT&&r.to()<laneEnds[i]&&r.to()-1-t<edge)e+=(1-e)*(1-(r.to()-1-t)/(float)edge);
     laneBuf[off]*=e;laneBuf[off+1]*=e;}
   }
  }
  // Pre-fader float output: preserve amplitude >1 for a stem/clipboard, leaving clipping to final stereo mix.
  int readLane(float[] out,int i,long limit)throws IOException{
   int n=(int)Math.min(BLOCK,Math.min(end,limit)-position);if(n<=0)return 0;lane(i,n);
   for(int s=0;s<n*2;s++)if(!Float.isFinite(laneBuf[s]))throw new IOException("Недопустимый PCM");
   System.arraycopy(laneBuf,0,out,0,n*2);position+=n;return n;
  }
  int read(float[] out,Levels levels,boolean audition)throws IOException{
   int n=(int)Math.min(BLOCK,end-position);if(n<=0)return 0;Arrays.fill(out,0,n*2,0f);
   for(int i=0;i<LANES;i++){double gain=levels.gain(i,audition);if(gain==0||position>=laneEnds[i])continue;
    lane(i,n);for(int s=0;s<n*2;s++)out[s]+=(float)(laneBuf[s]*gain);}
   for(int s=0;s<n*2;s++){if(!Float.isFinite(out[s]))throw new IOException("Недопустимый PCM");out[s]=Math.max(-1f,Math.min(1f,out[s]));}
   position+=n;return n;
  }
  public void close(){for(Input src:sources.values())try{src.in.close();}catch(IOException ignored){}sources.clear();}
 }
 static void check(BooleanSupplier canceled){if(Thread.currentThread().isInterrupted()||canceled.getAsBoolean())throw new CancellationException();}
 static byte[] peaks(File file,BooleanSupplier canceled)throws IOException{
  long frames=file.length()/8;if(frames<=0||frames>MAX||file.length()%8!=0)throw new IOException("Повреждён файл партии");
  byte[] result=new byte[BINS];try(DataInputStream d=new DataInputStream(new BufferedInputStream(new FileInputStream(file),65536))){
   for(long f=0;f<frames;f++){if((f&4095)==0)check(canceled);float v=Math.max(Math.abs(d.readFloat()),Math.abs(d.readFloat()));
    if(!Float.isFinite(v))throw new IOException("Некорректные данные партии");
    int bin=(int)(f*BINS/frames); result[bin]=(byte)Math.max(result[bin]&255,Math.min(255,Math.round(v*255)));}}
  return result;
 }
}
