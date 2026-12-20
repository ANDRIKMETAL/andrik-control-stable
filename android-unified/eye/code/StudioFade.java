package com.andrikmetal.eyelocal;

import androidx.media3.common.C;
import androidx.media3.common.audio.BaseAudioProcessor;
import androidx.media3.common.util.UnstableApi;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.atomic.AtomicLong;

/** Audio-only linear envelope with integral PCM frame accounting and preserved format. */
@UnstableApi
final class StudioFade extends BaseAudioProcessor {
 private final long offsetUs,wholeUs,inUs,outUs;
 private final float gain;
 private final long delayMs;
 private final AtomicLong previewSeekMs;
 private long frames,baseUs;
 StudioFade(long offsetUs,long wholeUs,int fadeInMs,int fadeOutMs,int percent,long delayMs,AtomicLong previewSeekMs){
  this.offsetUs=offsetUs;this.wholeUs=wholeUs;this.delayMs=delayMs;this.previewSeekMs=previewSeekMs;
  inUs=Math.min(wholeUs,StudioAudioPolicy.fadeMs(fadeInMs)*1000L);
  outUs=Math.min(wholeUs,StudioAudioPolicy.fadeMs(fadeOutMs)*1000L);
  gain=TimelineMixPolicy.percent(percent)*.01f;
 }
 @Override protected AudioFormat onConfigure(AudioFormat in)throws UnhandledAudioFormatException{
  if(in.sampleRate<=0||in.channelCount<=0||
   (in.encoding!=C.ENCODING_PCM_16BIT&&in.encoding!=C.ENCODING_PCM_FLOAT))
   throw new UnhandledAudioFormatException(in);
  return in;
 }
 @Override protected void onFlush(){
  frames=0;
  baseUs=previewSeekMs==null?offsetUs:Math.max(offsetUs,(previewSeekMs.get()-delayMs)*1000);
 }
 @Override public void queueInput(ByteBuffer input){
  int channels=inputAudioFormat.channelCount;
  boolean floating=inputAudioFormat.encoding==C.ENCODING_PCM_FLOAT;
  int stride=channels*(floating?Float.BYTES:Short.BYTES);
  ByteBuffer output=replaceOutputBuffer(input.remaining()).order(ByteOrder.nativeOrder());
  ByteOrder prior=input.order();
  input.order(ByteOrder.nativeOrder());
  long count=input.remaining()/stride;
  long firstUs=baseUs+frames*1_000_000L/inputAudioFormat.sampleRate;
  long lastUs=baseUs+(frames+count-1)*1_000_000L/inputAudioFormat.sampleRate;
  if(gain==1f&&count>0&&firstUs>=inUs&&lastUs<wholeUs&&lastUs<=wholeUs-outUs&&input.remaining()%stride==0){
   frames+=count;output.put(input);input.order(prior);output.flip();return;
  }
  while(input.remaining()>=stride){
   float factor=gain*StudioAudioPolicy.ramp(baseUs+frames++*1_000_000L/inputAudioFormat.sampleRate,wholeUs,inUs,outUs);
   for(int c=0;c<channels;c++){
    if(floating)output.putFloat(input.getFloat()*factor);
    else output.putShort((short)Math.round(input.getShort()*factor));
   }
  }
  input.position(input.limit());input.order(prior);
  output.flip();
 }
}
