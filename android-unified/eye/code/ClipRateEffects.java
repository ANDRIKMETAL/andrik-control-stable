package com.andrikmetal.eyelocal;

import androidx.media3.common.C;
import androidx.media3.common.Effect;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.common.audio.SpeedProvider;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.SpeedChangeEffect;
import androidx.media3.transformer.Effects;
import java.util.ArrayList;
import java.util.List;

/** Use Media3's paired A/V timestamp adjustment when the clip has decoded audio. */
@UnstableApi
final class ClipRateEffects {
 static Effects of(int rate,boolean heard,boolean preview,int gain,List<Effect> filters){
  ArrayList<AudioProcessor> audio=new ArrayList<>(heard?MontageGain.processors(gain):List.of());
  if(rate==100)return new Effects(audio,filters);
  ArrayList<Effect> video=new ArrayList<>(filters);
  float speed=rate*.01f;
  if(heard||preview){
   var pair=Effects.createExperimentalSpeedChangingEffect(new SpeedProvider(){
    @Override public float getSpeed(long timeUs){return speed;}
    @Override public long getNextSpeedChangeTimeUs(long timeUs){return C.TIME_UNSET;}
   });
   // In preview the primary-sequence player recognizes TimestampAdjustment and retimes its
   // source; it supplies a silent buffer when the original track is absent or not selected.
   audio.add(pair.first);video.add(0,pair.second);
  }else video.add(0,new SpeedChangeEffect(speed));
  return new Effects(audio,video);
 }
}
