package com.andrikmetal.eyelocal;
import androidx.media3.common.C;
import androidx.media3.common.audio.AudioProcessor;
import java.nio.*;
class MixPcmTest{
 public static void main(String[] args)throws Exception{
  var plan=TimelineMixPolicy.plan(true,true,100,100,100);
  short[] a={32767,16384,-32768,-25000};
  short[] b={32767,-10000,-32768,25000};
  short[] x=apply(plan.clip(100),a),y=apply(plan.musicGain(),b);
  for(int i=0;i<a.length;i++){int mix=x[i]+y[i];if(mix<Short.MIN_VALUE||mix>Short.MAX_VALUE||Math.abs(mix-(a[i]+b[i])*.48)>1)throw new AssertionError();}
  System.out.println("MONTAGE PCM GAIN PASS");
 }
 static short[] apply(int gain,short[] data)throws Exception{
  AudioProcessor p=MontageGain.processors(gain).get(0);
  p.configure(new AudioProcessor.AudioFormat(48000,1,C.ENCODING_PCM_16BIT));p.flush();
  ByteBuffer in=ByteBuffer.allocateDirect(data.length*2).order(ByteOrder.nativeOrder());
  for(short n:data)in.putShort(n);in.flip();p.queueInput(in);
  ByteBuffer out=p.getOutput().order(ByteOrder.nativeOrder());short[] actual=new short[data.length];
  for(int i=0;i<actual.length;i++)actual[i]=out.getShort();return actual;
 }
}
