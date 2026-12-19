package com.andrikmetal.eyelocal;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

final class PreviewSilence {
 // CompositionPlayer 1.6.1 rejects gap segments. A temporary local, silent PCM file is its equivalent.
 static File create(File cache,long duration,int rate,int channels)throws IOException{
  if(duration<=0||duration>MontagePolicy.MAX_MS||rate<8000||rate>96000||channels<1||channels>2)
   throw new IOException("Сдвиг в предпросмотре поддерживается для обычной моно- или стереодорожки.");
  int samples=(int)((duration*rate+999)/1000);
  int bytes=samples*channels*2;
  ByteBuffer h=ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
  tag(h,"RIFF");h.putInt(36+bytes);tag(h,"WAVE");tag(h,"fmt ");h.putInt(16);
  h.putShort((short)1).putShort((short)channels).putInt(rate).putInt(rate*channels*2);
  h.putShort((short)(2*channels)).putShort((short)16);tag(h,"data");h.putInt(bytes);
  File f=File.createTempFile("andrik-preview-silence-", ".wav",cache);
  try(RandomAccessFile out=new RandomAccessFile(f,"rw")){
   out.write(h.array());out.setLength(44L+bytes);
  }catch(IOException|RuntimeException e){f.delete();throw e;}
  return f;
 }
 private static void tag(ByteBuffer out,String value){out.put(value.getBytes(StandardCharsets.US_ASCII));}
}
