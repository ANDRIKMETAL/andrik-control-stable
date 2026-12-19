package com.andrikmetal.eyelocal;

import androidx.media3.common.C;
import androidx.media3.common.audio.AudioProcessor;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public final class MontageGainTest {
 public static void main(String[] args)throws Exception{
  if(!MontageGain.processors(100).isEmpty())throw new AssertionError("100% should bypass gain");
  AudioProcessor gain=MontageGain.processors(50).get(0);
  var format=new AudioProcessor.AudioFormat(48_000,1,C.ENCODING_PCM_16BIT);
  if(!gain.configure(format).equals(format))throw new AssertionError("Audio format was changed");
  gain.flush();
  ByteBuffer input=ByteBuffer.allocateDirect(6).order(ByteOrder.nativeOrder());
  input.putShort((short)30000);input.putShort((short)-32768);input.putShort((short)0);input.flip();
  gain.queueInput(input);
  ByteBuffer out=gain.getOutput().order(ByteOrder.nativeOrder());
  if(out.getShort()!=15000||out.getShort()!=-16384||out.getShort()!=0||out.hasRemaining()||input.hasRemaining())
   throw new AssertionError("PCM attenuation is incorrect");
  System.out.println("MONTAGE PCM GAIN PASS");
 }
}
