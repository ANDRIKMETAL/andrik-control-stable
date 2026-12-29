package com.andrikmetal.eyelocal;

import android.graphics.Matrix;
import androidx.media3.common.Effect;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.MatrixTransformation;
import androidx.media3.transformer.Effects;
import java.util.ArrayList;
import java.util.List;

/** After clip sizing and retiming, before titles: scale the final canvas without moving text. */
@UnstableApi
final class ReframeEffect implements MatrixTransformation {
 private final java.util.function.LongFunction<ReframePolicy.Pose> frame;
 private ReframeEffect(java.util.function.LongFunction<ReframePolicy.Pose> frame){this.frame=frame;}
 static Effects withTitles(List<Film.Clip> clips,List<TitleTrackPolicy.Cue> titles){
  return withTitles(clips,titles,null);
 }
 static Effects withTitles(List<Film.Clip> clips,List<TitleTrackPolicy.Cue> titles,CrossfadeTimeline.Plan schedule){
  return withTitles(clips,titles,schedule,MontagePunch.Plan.NONE);
 }
 static Effects withTitles(List<Film.Clip> clips,List<TitleTrackPolicy.Cue> titles,CrossfadeTimeline.Plan schedule,MontagePunch.Plan punch){
  Effects overlays=TimedTitleOverlay.effects(titles);
  boolean manual=clips.stream().anyMatch(c->!c.reframes().isEmpty());
  if(!manual&&punch.hits().isEmpty())return overlays;
  var spans=clips.stream().map(c->new ReframePolicy.Span(c.startMs(),c.endMs(),c.rate(),c.reframes())).collect(java.util.stream.Collectors.toUnmodifiableList());
  ArrayList<Effect> video=new ArrayList<>();
  if(manual)video.add(new ReframeEffect(us->{
   if(schedule==null||!schedule.active())return ReframePolicy.frame(spans,us);
   if(schedule.inOverlap(us/1000))return ReframePolicy.IDENTITY;
   for(int i=spans.size()-1;i>=0;i--){
    long start=schedule.starts().get(i)*1000;
    if(us>=start){var span=spans.get(i);return ReframePolicy.at(span.keys(),Math.min(span.to(),span.from()+(us-start)*span.rate()/100_000.0));}
   }
   return ReframePolicy.IDENTITY;
  }));
  if(!punch.hits().isEmpty())video.add(new MontagePunchEffect(punch));
  video.addAll(overlays.videoEffects);
  return new Effects(overlays.audioProcessors,video);
 }
 static Effect crossfadeClip(Film.Clip clip,long from){
  return new ReframeEffect(us->ReframePolicy.at(clip.reframes(),Math.min(clip.endMs(),from+Math.max(0,us)*clip.rate()/100_000.0)));
 }
 @Override public Matrix getMatrix(long presentationTimeUs){
  ReframePolicy.Pose p=frame.apply(presentationTimeUs);
  Matrix m=new Matrix();
  m.setValues(new float[]{p.scale(),0,p.tx(),0,p.scale(),p.ty(),0,0,1});
  return m;
 }
}
