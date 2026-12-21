package com.andrikmetal.eyelocal;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import androidx.media3.common.Effect;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.OverlaySettings;
import androidx.media3.common.VideoCompositorSettings;
import androidx.media3.common.util.Size;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.Presentation;
import androidx.media3.effect.ScaleAndRotateTransformation;
import androidx.media3.transformer.*;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.BooleanSupplier;

/** One two-input Media3 pass per overlap. Cache files are not visible to the gallery. */
@UnstableApi
final class CrossfadeRender {
 private final Context context;
 private final List<Film.Clip> clips;
 private final List<Film.Meta> metas;
 private final CrossfadeTimeline.Plan schedule;
 private final TimelineMixPolicy.Plan mix;
 private final boolean crop;
 private final int width,height;
 private final Handler appThread=new Handler(Looper.getMainLooper());
 private final BooleanSupplier safe;
 private final Consumer<String> error;
 private final Runnable done;
 private final IntConsumer progress;
 private final List<File> files=new ArrayList<>();
 private Transformer running;
 private boolean closed;
 CrossfadeRender(Context context,List<Film.Clip> clips,List<Film.Meta> metas,CrossfadeTimeline.Plan schedule,
                TimelineMixPolicy.Plan mix,boolean crop,int width,int height,BooleanSupplier safe,
                IntConsumer progress,Runnable done,Consumer<String> error){
  this.context=context;this.clips=clips;this.metas=metas;this.schedule=schedule;this.mix=mix;
  this.crop=crop;this.width=width;this.height=height;
  this.safe=safe;this.progress=progress;this.done=done;this.error=error;
 }
 void start(){next();}
 private final Runnable guard=new Runnable(){
  @Override public void run(){
   if(closed||running==null)return;
   if(!safe.getAsBoolean()){failed("Наплыв остановлен: проверь температуру телефона.");return;}
   appThread.postDelayed(this,800);
  }
 };
 private void next(){
  if(closed)return;
  if(!safe.getAsBoolean()){failed("Наплыв остановлен: проверь температуру телефона.");return;}
  if(files.size()==schedule.joins().size()){done.run();return;}
  int index=files.size();
  var join=schedule.joins().get(index);
  try{
   int a=join.outgoing(),b=join.incoming(),duration=join.durationMs();
   Film.Clip left=clips.get(a),right=clips.get(b);
   long leftFrom=left.endMs()-ClipRatePolicy.sourceOffset(duration,left.rate());
   long rightTo=right.startMs()+ClipRatePolicy.sourceOffset(duration,right.rate());
   var incoming=source(right,metas.get(b),right.startMs(),rightTo,0,
    duration,0,mix,crop,width,height,false,true);
   var outgoing=source(left,metas.get(a),leftFrom,left.endMs(),0,
    0,duration,mix,crop,width,height,false,true);
   // Media3's primary stream is drawn on top, so keep incoming pixels transparent at t=0.
   Composition composition=new Composition.Builder(new EditedMediaItemSequence.Builder(incoming).build(),
    new EditedMediaItemSequence.Builder(outgoing).build())
    .setVideoCompositorSettings(settings(width,height,duration*1000L))
    .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL).build();
   File temp=File.createTempFile("eye-crossfade-",".mp4",context.getCacheDir());
   files.add(temp);
   progress.accept(index+1);
   running=new Transformer.Builder(context).setMuxerFactory(new DefaultMuxer.Factory().setVideoDurationUs(duration*1000L)).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
    .addListener(new Transformer.Listener(){
     @Override public void onCompleted(Composition c,ExportResult r){
      if(closed)return;
      running=null;appThread.removeCallbacks(guard);
      if(r.videoFrameCount<2||Math.abs(r.durationMs-duration)>100||temp.length()==0){
       failed("Не удалось получить полный наплыв "+(a+1)+" → "+(b+1)+". Проверь исходники.");return;
      }
      appThread.post(()->{try{next();}catch(RuntimeException problem){failed("Не удалось подготовить монтаж с наплывом.");}});
     }
     @Override public void onError(Composition c,ExportResult r,ExportException e){
      if(!closed){running=null;failed("Наплыв "+(a+1)+" → "+(b+1)+" не собрался · "+e.getErrorCodeName()+". Исходники не изменены.");}
     }
    }).build();
   running.start(composition,temp.getAbsolutePath());appThread.postDelayed(guard,800);
  }catch(IOException|RuntimeException e){failed("Не удалось подготовить наплыв. Проверь исходники и свободное место.");}
 }
 private void failed(String reason){close();error.accept(reason);}
 void close(){
  if(closed)return;
  closed=true;appThread.removeCallbacks(guard);
  if(running!=null){try{running.cancel();}catch(RuntimeException ignored){}running=null;}
  for(File f:files)f.delete();
  files.clear();
 }
 static VideoCompositorSettings settings(int width,int height,long durationUs){
  return new VideoCompositorSettings(){
   @Override public Size getOutputSize(List<Size> sizes){return new Size(width,height);}
   @Override public OverlaySettings getOverlaySettings(int inputId,long timeUs){
    float alpha=inputId==0?CrossfadeTimeline.incomingAlpha(timeUs,durationUs):1f;
    return new OverlaySettings(){@Override public float getAlphaScale(){return alpha;}};
   }
  };
 }
 List<EditedMediaItem> items(boolean preview){
  if(closed||running!=null||files.size()!=schedule.joins().size())throw new IllegalStateException("Наплывы не готовы.");
  ArrayList<EditedMediaItem> result=new ArrayList<>(clips.size()+files.size());
  int index=0;
  for(int n=0;n<clips.size();n++){
   Film.Clip clip=clips.get(n);
   long from=clip.startMs()+ClipRatePolicy.sourceOffset(schedule.head(n),clip.rate());
   long to=clip.endMs()-ClipRatePolicy.sourceOffset(schedule.tail(n),clip.rate());
   result.add(source(clip,metas.get(n),from,to,schedule.starts().get(n)+schedule.head(n),0,0,mix,crop,width,height,preview,false));
   if(schedule.tail(n)>0){
    var join=schedule.joins().get(index);
    var file=files.get(index++);
    var item=new MediaItem.Builder().setUri(Uri.fromFile(file)).setMimeType(MimeTypes.VIDEO_MP4)
     .setClippingConfiguration(new MediaItem.ClippingConfiguration.Builder().setEndPositionMs(join.durationMs()).build()).build();
    result.add(new EditedMediaItem.Builder(item).setDurationUs(join.durationMs()*1000L).build());
   }
  }
  return List.copyOf(result);
 }
 static EditedMediaItem source(Film.Clip c,Film.Meta m,long from,long to,long projectStart,int fadeIn,int fadeOut,
                               TimelineMixPolicy.Plan mix,boolean crop,int width,int height,boolean preview,boolean preRender){
  var media=new MediaItem.Builder().setUri(c.uri());
  if(from!=0||to!=m.ms)media.setClippingConfiguration(new MediaItem.ClippingConfiguration.Builder()
   .setStartPositionMs(from).setEndPositionMs(to).build());
  ArrayList<Effect> filters=new ArrayList<>();
  if(c.turn()!=0)filters.add(new ScaleAndRotateTransformation.Builder().setRotationDegrees(-90f*c.turn()).build());
  SceneGradeAndroid.append(filters,c.color());
  filters.add(Presentation.createForWidthAndHeight(width,height,crop?Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP:Presentation.LAYOUT_SCALE_TO_FIT));
  filters.addAll(MontageVideoFx.effects(c.videoFx(),c.fxIntensity()));
  ClipMask.append(filters,c.mask());
  if(preRender&&!c.reframes().isEmpty())filters.add(ReframeEffect.crossfadeClip(c,from));
  boolean heard=m.audio&&!c.mute()&&mix.keepClips();
  var base=ClipRateEffects.of(c.rate(),heard,preview,mix.clip(c.gain()),filters);
  if(heard&&(fadeIn>0||fadeOut>0)){
   var audio=new ArrayList<>(base.audioProcessors);
   audio.add(new StudioFade(0,ClipRatePolicy.duration(to-from,c.rate())*1000,fadeIn,fadeOut,100,projectStart,null));
   base=new Effects(audio,base.videoEffects);
  }
  return new EditedMediaItem.Builder(media.build()).setDurationUs(m.ms*1000).setRemoveAudio(!heard).setEffects(base).build();
 }
}
