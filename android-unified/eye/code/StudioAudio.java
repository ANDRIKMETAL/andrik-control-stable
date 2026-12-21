package com.andrikmetal.eyelocal;

import android.content.Context;
import android.net.Uri;
import androidx.media3.common.MediaItem;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.transformer.EditedMediaItem;
import androidx.media3.transformer.EditedMediaItemSequence;
import androidx.media3.transformer.Effects;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

@UnstableApi
final class StudioAudio {
 record Cue(Uri uri,long startMs,long endMs,long offsetMs,int gain,int fadeInMs,int fadeOutMs){
  Cue(Uri uri,long startMs,long endMs,long offsetMs,int gain){this(uri,startMs,endMs,offsetMs,gain,0,0);}
  Cue{
   if(uri==null||!"content".equals(uri.getScheme())||startMs<0||endMs-startMs<StudioAudioPolicy.MIN_EFFECT_MS
     ||offsetMs<0||offsetMs>MontagePolicy.MAX_MS)throw new IllegalArgumentException("Проверь настройки звукового эффекта.");
   gain=TimelineMixPolicy.percent(gain);
   fadeInMs=StudioAudioPolicy.fadeMs(fadeInMs);fadeOutMs=StudioAudioPolicy.fadeMs(fadeOutMs);
  }
 }
 record Settings(int fadeInMs,int fadeOutMs,Cue effect){
  static final Settings DEFAULT=new Settings(0,0,null);
  Settings{fadeInMs=StudioAudioPolicy.fadeMs(fadeInMs);fadeOutMs=StudioAudioPolicy.fadeMs(fadeOutMs);}
  boolean fades(){return fadeInMs!=0||fadeOutMs!=0;}
 }
 record EffectInput(Cue cue,AudioMetadata audio,long endMs){}
 static EffectInput inspect(Context context,Cue cue,long totalMs)throws IOException{
  if(cue==null)return null;
  final AudioMetadata audio;
  try{audio=AudioMetadata.read(context,cue.uri());}
  catch(Exception e){throw new IOException("Не удалось прочитать звуковой эффект. Выбери файл заново.");}
  if(audio.audioTracks()!=1||!audio.sample()||audio.rate()<8_000||audio.rate()>96_000||audio.channels()<1||audio.channels()>2)
   throw new IOException("Выбери читаемый моно- или стереофайл для звукового эффекта.");
  return new EffectInput(cue,audio,StudioAudioPolicy.effectEnd(cue.startMs(),cue.endMs(),cue.offsetMs(),totalMs,audio.lengthUs()));
 }
 static EditedMediaItemSequence music(Uri uri,long sourceUs,long totalMs,long delayMs,int gain,Settings settings,Uri silence){
  return music(uri,sourceUs,totalMs,delayMs,gain,settings,silence,null);
 }
 static EditedMediaItemSequence music(Uri uri,long sourceUs,long totalMs,long delayMs,int gain,Settings settings,Uri silence,AtomicLong previewSeekMs){
  if(delayMs!=0&&!settings.fades())return TimelineAudio.delayed(uri,sourceUs,totalMs,delayMs,gain,silence);
  var builder=new EditedMediaItemSequence.Builder();
  leading(builder,delayMs,silence);
  long offsetUs=0,wholeUs=(totalMs-delayMs)*1000;
  for(long length:TimelineDragPolicy.musicPieces(totalMs,delayMs,sourceUs)){
   List<AudioProcessor> processors=settings.fades()
     ?List.of(new StudioFade(offsetUs,wholeUs,settings.fadeInMs(),settings.fadeOutMs(),gain,delayMs,previewSeekMs))
     :MontageGain.processors(gain);
   builder.addItem(item(uri,sourceUs,0,length==sourceUs?0:length/1000,processors));
   offsetUs+=length;
  }
  return builder.build();
 }
 static EditedMediaItemSequence effect(EffectInput input,int gain,Uri silence){
  return effect(input,gain,silence,null);
 }
 static EditedMediaItemSequence effect(EffectInput input,int gain,Uri silence,AtomicLong clock){
  Cue cue=input.cue();
  var builder=new EditedMediaItemSequence.Builder();
  leading(builder,cue.offsetMs(),silence);
  long renderedUs=(input.endMs()-cue.startMs())*1000;
  List<AudioProcessor> audio=cue.fadeInMs()>0||cue.fadeOutMs()>0
   ?List.of(new StudioFade(0,renderedUs,cue.fadeInMs(),cue.fadeOutMs(),gain,cue.offsetMs(),clock)):MontageGain.processors(gain);
  builder.addItem(item(cue.uri(),input.audio().lengthUs(),cue.startMs(),input.endMs(),audio));
  return builder.build();
 }
 private static void leading(EditedMediaItemSequence.Builder builder,long ms,Uri silence){
  if(ms<=0)return;
  if(silence==null)builder.addGap(ms*1000);
  else builder.addItem(new EditedMediaItem.Builder(MediaItem.fromUri(silence)).setRemoveVideo(true).setDurationUs(ms*1000).build());
 }
 private static EditedMediaItem item(Uri source,long sourceUs,long fromMs,long toMs,List<AudioProcessor> processors){
  MediaItem.Builder media=new MediaItem.Builder().setUri(source);
  if(fromMs!=0||toMs!=0){
   var clip=new MediaItem.ClippingConfiguration.Builder().setStartPositionMs(fromMs);
   if(toMs!=0)clip.setEndPositionMs(toMs);
   media.setClippingConfiguration(clip.build());
  }
  return new EditedMediaItem.Builder(media.build()).setDurationUs(sourceUs).setRemoveVideo(true)
   .setEffects(new Effects(processors,List.of())).build();
 }
}
