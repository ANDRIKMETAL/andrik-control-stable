package com.andrikmetal.eyelocal;

import android.net.Uri;
import androidx.media3.common.MediaItem;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.transformer.EditedMediaItem;
import androidx.media3.transformer.EditedMediaItemSequence;
import androidx.media3.transformer.Effects;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/** Shared Media3 music lane for preview and MP4 export; source pieces are joined without timeline overlap. */
@UnstableApi
final class AudioCutComposition {
 private AudioCutComposition(){}
 static EditedMediaItemSequence music(Uri uri,long sourceUs,long projectMs,long delayMs,int gain,StudioAudio.Settings settings,
                                      List<AudioCutTrack.Span> track,Uri previewSilence,AtomicLong previewSeekMs){
  if(uri==null||!"content".equals(uri.getScheme()))throw new IllegalArgumentException("Выбери музыку через системное меню «Файлы».");
  var render=AudioCutTrack.fit(AudioCutTrack.validate(track,sourceUs/1000),projectMs,delayMs);
  if(render.isEmpty())throw new IllegalArgumentException("На монтажной дорожке нет музыки.");
  var builder=new EditedMediaItemSequence.Builder();
  if(delayMs>0){
   if(previewSilence==null)builder.addGap(delayMs*1000);
   else builder.addItem(new EditedMediaItem.Builder(MediaItem.fromUri(previewSilence)).setRemoveVideo(true)
    .setDurationUs(delayMs*1000).build());
  }
  long offsetUs=0,wholeUs=AudioCutTrack.duration(render)*1000;
  for(int i=0;i<render.size();i++){
   var span=render.get(i);
   var clip=new MediaItem.ClippingConfiguration.Builder().setStartPositionMs(span.from()).setEndPositionMs(span.to()).build();
   MediaItem item=new MediaItem.Builder().setUri(uri).setClippingConfiguration(clip).build();
   ArrayList<AudioProcessor> audio=new ArrayList<>(2);
   if(settings.fades())audio.add(new StudioFade(offsetUs,wholeUs,settings.fadeInMs(),settings.fadeOutMs(),gain,delayMs,previewSeekMs));
   else audio.addAll(MontageGain.processors(gain));
   // Short ramps suppress pops at discontinuous cuts without changing any time or overlapping pieces.
   int ramp=(int)Math.min(4,span.durationMs()/4);
   int enter=(i==0?span.from()>0:render.get(i-1).to()!=span.from())?ramp:0;
   int exit=(i+1==render.size()?span.to()<sourceUs/1000:span.to()!=render.get(i+1).from())?ramp:0;
   if(enter!=0||exit!=0)
    audio.add(new StudioFade(0,span.durationMs()*1000,enter,exit,100,delayMs+offsetUs/1000,previewSeekMs));
   builder.addItem(new EditedMediaItem.Builder(item).setDurationUs(sourceUs).setRemoveVideo(true)
    .setEffects(new Effects(audio,List.of())).build());
   offsetUs+=span.durationMs()*1000;
  }
  // CompositionPlayer 1.6.1 rejects gap items. It follows the video's tail without an added WAV.
  // Transformer receives explicit silence, so the resulting AAC track covers the edited video.
  long tailUs=(projectMs-delayMs)*1000-wholeUs;
  if(tailUs>0&&previewSeekMs==null&&previewSilence==null)builder.addGap(tailUs);
  return builder.build();
 }
}
