package com.andrikmetal.eyelocal;
import androidx.media3.common.C;
import androidx.media3.common.audio.*;
import androidx.media3.effect.SpeedChangeEffect;
import java.nio.*;
class ClipRatePcmTest{
 public static void main(String[] args)throws Exception{
  for(int rate:new int[]{50,75,125,150,200}){
   float speed=rate*.01f;
   long expected=ClipRatePolicy.duration(4000,rate);
   long video=new SpeedChangeEffect(speed).getDurationAfterEffectApplied(4_000_000)/1000;
   if(Math.abs(video-expected)>1)throw new AssertionError("video "+rate+": "+video);
   SpeedChangingAudioProcessor p=new SpeedChangingAudioProcessor(new SpeedProvider(){
    public float getSpeed(long t){return speed;}
    public long getNextSpeedChangeTimeUs(long t){return C.TIME_UNSET;}
   });
   p.configure(new AudioProcessor.AudioFormat(48000,1,C.ENCODING_PCM_16BIT));p.flush();
   long bytes=0;
   for(int start=0;start<192000;start+=960){
    ByteBuffer b=ByteBuffer.allocateDirect(1920).order(ByteOrder.nativeOrder());
    for(int i=0;i<960;i++)b.putShort((short)(12000*Math.sin((start+i)*2*Math.PI*440/48000)));
    b.flip();p.queueInput(b);ByteBuffer result=p.getOutput();bytes+=result.remaining();result.position(result.limit());
   }
   p.queueEndOfStream();
   for(int i=0;i<128&&!p.isEnded();i++){ByteBuffer result=p.getOutput();bytes+=result.remaining();result.position(result.limit());}
   long actual=bytes*1000/(48000*2);
   if(!p.isEnded()||Math.abs(actual-expected)>45)throw new AssertionError("audio "+rate+": "+actual+" vs "+expected);
   System.out.println(rate+"%: audio "+actual+" ms, video "+video+" ms");
  }
 }
}
