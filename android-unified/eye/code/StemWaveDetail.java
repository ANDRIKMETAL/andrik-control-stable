package com.andrikmetal.eyelocal;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

/** Actual max absolute stereo sample over 20 ms windows. Coarse existing previews can display
 * immediately while a worker computes this finer envelope once per immutable PCM file. */
final class StemWaveDetail {
 static final int FRAMES=882; // exactly 20 ms at 44.1 kHz
 private static final long MAX=44100L*900;
 private static final int MAGIC=0x41574431;
 private static final String SUFFIX=".wave20";
 private StemWaveDetail(){}
 private static void check(BooleanSupplier cancel){if(Thread.currentThread().isInterrupted()||cancel.getAsBoolean())throw new CancellationException();}
 static byte[] get(File pcm,BooleanSupplier cancel)throws IOException{
  check(cancel);
  if(pcm==null||!pcm.isFile())throw new IOException("Партия недоступна.");
  long length=pcm.length(),stamp=pcm.lastModified();
  if(length<=0||length%8!=0||length/8>MAX)throw new IOException("Повреждена дорожка.");
  int bins=(int)((length/8+FRAMES-1)/FRAMES);File sidecar=new File(pcm.getParentFile(),pcm.getName()+SUFFIX);
  try(DataInputStream d=new DataInputStream(new BufferedInputStream(new FileInputStream(sidecar)))){
   if(d.readInt()==MAGIC&&d.readLong()==length&&d.readLong()==stamp&&d.readInt()==bins){
    byte[] saved=new byte[bins];d.readFully(saved);if(d.read()==-1){check(cancel);return saved;}}
  }catch(IOException ignored){/* Missing or damaged detail cache: compute from actual PCM. */}
  byte[] result=new byte[bins],buffer=new byte[FRAMES*8];FloatBuffer floats=ByteBuffer.wrap(buffer).order(ByteOrder.BIG_ENDIAN).asFloatBuffer();
  long remain=length;
  try(DataInputStream d=new DataInputStream(new BufferedInputStream(new FileInputStream(pcm),65536))){
   for(int i=0;i<bins;i++){
    if((i&31)==0)check(cancel);int n=(int)Math.min(buffer.length,remain);d.readFully(buffer,0,n);remain-=n;
    float peak=0;for(int k=0;k<n/4;k++){float v=floats.get(k);if(!Float.isFinite(v))throw new IOException("Повреждена партия.");peak=Math.max(peak,Math.abs(v));}
    result[i]=(byte)Math.min(255,Math.round(peak*255));
   }
  }
  check(cancel);if(!pcm.isFile()||pcm.length()!=length||pcm.lastModified()!=stamp)throw new IOException("Дорожка изменилась.");
  File tmp=null;
  try{
   tmp=File.createTempFile("wave-detail-",".tmp",pcm.getParentFile());
   try(DataOutputStream d=new DataOutputStream(new FileOutputStream(tmp))){d.writeInt(MAGIC);d.writeLong(length);d.writeLong(stamp);d.writeInt(bins);d.write(result);}
   check(cancel);if(pcm.isFile()&&pcm.length()==length&&pcm.lastModified()==stamp){
    try{Files.move(tmp.toPath(),sidecar.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
    catch(AtomicMoveNotSupportedException fallback){Files.move(tmp.toPath(),sidecar.toPath(),StandardCopyOption.REPLACE_EXISTING);}
   }
  }catch(IOException ignored){/* Detail remains usable in memory if cache storage is unavailable. */}
  finally{if(tmp!=null)tmp.delete();}
  return result;
 }
 static void prune(File home){File[] files=home.listFiles();if(files==null)return;long old=System.currentTimeMillis()-86_400_000L;
  for(File f:files){String n=f.getName();if(n.startsWith("part-")&&n.endsWith(".pcm"+SUFFIX)){
   File pcm=new File(home,n.substring(0,n.length()-SUFFIX.length()));if(!pcm.isFile())f.delete();
  }else if(n.startsWith("wave-detail-")&&n.endsWith(".tmp")&&f.lastModified()<old)f.delete();}
 }
}
