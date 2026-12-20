package com.andrikmetal.eyelocal;
import androidx.media3.common.C;
import androidx.media3.common.audio.AudioProcessor;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.atomic.AtomicLong;

final class StudioFadeTest {
 public static void main(String[] args)throws Exception{
  var fade=new StudioFade(0,1_000_000,500,500,80,0,null);
  fade.configure(new AudioProcessor.AudioFormat(8000,2,C.ENCODING_PCM_16BIT));
  fade.flush();
  var a=chunk(fade,2000);
  require(a.getShort(0)==0&&a.getShort(2)==0);
  var b=chunk(fade,2000);
  require(Math.abs(b.getShort(0)-4000)<=1&&b.getShort(0)==b.getShort(2));
  var c=chunk(fade,2000);
  require(Math.abs(c.getShort(0)-8000)<=1);
  var d=chunk(fade,2000);
  require(Math.abs(d.getShort(0)-4000)<=1&&d.getShort(d.limit()-2)<10);
  var seek=new AtomicLong(1000);
  var preview=new StudioFade(0,2_000_000,1000,1000,100,500,seek);
  preview.configure(new AudioProcessor.AudioFormat(8000,2,C.ENCODING_PCM_16BIT));preview.flush();
  require(chunk(preview,1).getShort(0)==5000);
  seek.set(2000);preview.flush();require(chunk(preview,1).getShort(0)==5000);
  var laterLoop=new StudioFade(1_000_000,2_000_000,1000,1000,100,0,null);
  laterLoop.configure(new AudioProcessor.AudioFormat(8000,1,C.ENCODING_PCM_FLOAT));laterLoop.flush();
  ByteBuffer pcm=ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder()).putFloat(.5f);pcm.flip();
  laterLoop.queueInput(pcm);
  require(Math.abs(laterLoop.getOutput().order(ByteOrder.nativeOrder()).getFloat()-.5f)<.00001f);
  System.out.println("StudioFadeTest passed");
 }
 private static ByteBuffer chunk(StudioFade p,int frames){
  ByteBuffer b=ByteBuffer.allocateDirect(4*frames).order(ByteOrder.nativeOrder());
  for(int i=0;i<frames;i++)b.putShort((short)10000).putShort((short)10000);
  b.flip();p.queueInput(b);return p.getOutput().order(ByteOrder.nativeOrder());
 }
 private static void require(boolean ok){if(!ok)throw new AssertionError();}
}
