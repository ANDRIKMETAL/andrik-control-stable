package com.andrikmetal.eyelocal;

import androidx.media3.common.C;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.common.audio.BaseAudioProcessor;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;

/** Attenuates decoded audio without changing the PCM format or timestamps. */
@androidx.media3.common.util.UnstableApi
final class MontageGain extends BaseAudioProcessor {
 private final float gain;
 private MontageGain(int percent){gain=Math.max(0,Math.min(100,percent))*.01f;}
 static List<AudioProcessor> processors(int percent){
  return percent>=100?List.of():List.of(new MontageGain(percent));
 }
 @Override protected AudioFormat onConfigure(AudioFormat in)throws UnhandledAudioFormatException{
  if(in.encoding!=C.ENCODING_PCM_16BIT&&in.encoding!=C.ENCODING_PCM_FLOAT)
   throw new UnhandledAudioFormatException(in);
  return in;
 }
 @Override public void queueInput(ByteBuffer input){
  ByteBuffer out=replaceOutputBuffer(input.remaining()).order(ByteOrder.nativeOrder());
  ByteOrder prior=input.order();
  input.order(ByteOrder.nativeOrder());
  if(inputAudioFormat.encoding==C.ENCODING_PCM_FLOAT)
   while(input.remaining()>=Float.BYTES)out.putFloat(input.getFloat()*gain);
  else while(input.remaining()>=Short.BYTES)out.putShort((short)Math.round(input.getShort()*gain));
  input.position(input.limit());input.order(prior);
  out.flip();
 }
}
