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
 private final List<ReframePolicy.Span> spans;
 private ReframeEffect(List<ReframePolicy.Span> spans){this.spans=List.copyOf(spans);}
 static Effects withTitles(List<Film.Clip> clips,List<TitleTrackPolicy.Cue> titles){
  Effects overlays=TimedTitleOverlay.effects(titles);
  if(clips.stream().noneMatch(c->!c.reframes().isEmpty()))return overlays;
  var spans=clips.stream().map(c->new ReframePolicy.Span(c.startMs(),c.endMs(),c.rate(),c.reframes())).toList();
  ArrayList<Effect> video=new ArrayList<>();
  video.add(new ReframeEffect(spans));
  video.addAll(overlays.videoEffects);
  return new Effects(overlays.audioProcessors,video);
 }
 @Override public Matrix getMatrix(long presentationTimeUs){
  ReframePolicy.Pose p=ReframePolicy.frame(spans,presentationTimeUs);
  Matrix m=new Matrix();
  m.setValues(new float[]{p.scale(),0,p.tx(),0,p.scale(),p.ty(),0,0,1});
  return m;
 }
}
