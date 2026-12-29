package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.SurfaceView;
import android.view.View;
import android.widget.*;
import androidx.media3.common.Effect;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.Presentation;
import androidx.media3.effect.ScaleAndRotateTransformation;
import androidx.media3.transformer.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/** Revision snapshot. Temporary transitions stay in the app cache and never change a draft. */
@UnstableApi
final class ProjectPreview {
 private final Home home;
 private final List<Film.Clip> clips;
 private final List<Long> marks;
 private final List<TitleTrackPolicy.Cue> titles;
 private final Uri music;
 private final int aspect,musicGain,originalGain;
 private final boolean mixOriginal;
 private final long musicDelay;
 private long effectiveDelay;
 private List<java.io.File> silence=List.of();
 private final StudioAudio.Settings studioAudio;
 private final List<AudioCutTrack.Span> musicCuts;
 private final List<ExtraAudioTracks.Track> extraTracks;
 private final MontageTransitions.Settings projectTransition;
 private long editedMusicEnd;
 private final AtomicLong audioSeekMs=new AtomicLong();
 private final BrandKit.Settings brand;
 private final StudioVisualizer.Settings visualizer;
 private final boolean crop,dip;
 private final AtomicBoolean closed=new AtomicBoolean();
 private final Handler timer=new Handler(Looper.getMainLooper());
 private final AudioManager audio;
 private final AudioFocusRequest focus;
 private final LinearLayout body;
 private final TextView label,clock;
 private final ProgressBar busy;
 private final SeekBar seek;
 private final Button toggle,zoomIn,zoomOut,prev,next;
 private final Strip strip;
 private AlertDialog dialog;
 private boolean embedded, pendingPlay, pendingSeek;
 private FrameLayout embeddedFrame;
 private TextView embeddedLabel;
 private Button embeddedToggle;
 private java.util.function.LongConsumer embeddedPosition;
 private long requestedAt;
 private long auditionStart,auditionEnd;
 private boolean audition;
 private boolean ignoreTick;
 private void status(String value){if(embedded)embeddedLabel.setText(value);else label.setText(value);}
 private LyricTiming lyrics;
 private CompositionPlayer player;
 private PreviewAudioRoute nativeAudio;
 private CompositionInfo preparedInfo;
 private int audioErrorClip=-1;
 private String lastAudioStatus="";
 private CrossfadeRender crossfadeRender;
 private Button comparison;
 private long comparisonStart;
 private List<Long> cuts=List.of();
 private long total=0;
 private int zoom=0;
 private boolean moving,releasedFocus=true;
 private ProjectPreviewPolicy.Window view;
 private final Runnable tick=new Runnable(){
  @Override public void run(){
   if(closed.get()||player==null)return;
   syncNative(false);
   if(audition&&player.getPlayWhenReady()&&position()>=Math.min(total-1,auditionEnd))pause();
   render();
   long next=nativeAudio!=null&&player.isPlaying()?nativeAudio.nextTick(position()):125;
   timer.postDelayed(this,audition?Math.min(next,40):next);
  }
 };
 ProjectPreview(Home home,List<Film.Clip> clips,Uri music,int aspect,boolean crop,boolean dip,int musicGain,long musicDelay,boolean mixOriginal,int originalGain,List<Long> marks,List<TitleTrackPolicy.Cue> titles){
  this(home,clips,music,aspect,crop,dip,musicGain,musicDelay,mixOriginal,originalGain,marks,titles,StudioAudio.Settings.DEFAULT,BrandKit.Settings.DEFAULT);
 }
 ProjectPreview(Home home,List<Film.Clip> clips,Uri music,int aspect,boolean crop,boolean dip,int musicGain,long musicDelay,boolean mixOriginal,int originalGain,List<Long> marks,List<TitleTrackPolicy.Cue> titles,StudioAudio.Settings studioAudio){
  this(home,clips,music,aspect,crop,dip,musicGain,musicDelay,mixOriginal,originalGain,marks,titles,studioAudio,BrandKit.Settings.DEFAULT);
 }
 ProjectPreview(Home home,List<Film.Clip> clips,Uri music,int aspect,boolean crop,boolean dip,int musicGain,long musicDelay,boolean mixOriginal,int originalGain,List<Long> marks,List<TitleTrackPolicy.Cue> titles,StudioAudio.Settings studioAudio,BrandKit.Settings brand){
  this(home,clips,music,aspect,crop,dip,musicGain,musicDelay,mixOriginal,originalGain,marks,titles,studioAudio,brand,StudioVisualizer.Settings.DEFAULT);
 }
 ProjectPreview(Home home,List<Film.Clip> clips,Uri music,int aspect,boolean crop,boolean dip,int musicGain,long musicDelay,boolean mixOriginal,int originalGain,List<Long> marks,List<TitleTrackPolicy.Cue> titles,StudioAudio.Settings studioAudio,BrandKit.Settings brand,StudioVisualizer.Settings visualizer){
  this(home,clips,music,aspect,crop,dip,musicGain,musicDelay,mixOriginal,originalGain,marks,titles,studioAudio,brand,visualizer,List.of(),List.of());
 }
 ProjectPreview(Home home,List<Film.Clip> clips,Uri music,int aspect,boolean crop,boolean dip,int musicGain,long musicDelay,boolean mixOriginal,int originalGain,List<Long> marks,List<TitleTrackPolicy.Cue> titles,StudioAudio.Settings studioAudio,BrandKit.Settings brand,StudioVisualizer.Settings visualizer,List<AudioCutTrack.Span> musicCuts,List<ExtraAudioTracks.Track> extraTracks){
  this(home,clips,music,aspect,crop,dip,musicGain,musicDelay,mixOriginal,originalGain,marks,titles,studioAudio,brand,visualizer,musicCuts,extraTracks,null);
 }
 ProjectPreview(Home home,List<Film.Clip> clips,Uri music,int aspect,boolean crop,boolean dip,int musicGain,long musicDelay,boolean mixOriginal,int originalGain,List<Long> marks,List<TitleTrackPolicy.Cue> titles,StudioAudio.Settings studioAudio,BrandKit.Settings brand,StudioVisualizer.Settings visualizer,List<AudioCutTrack.Span> musicCuts,List<ExtraAudioTracks.Track> extraTracks,MontageTransitions.Settings projectTransition){
  this(home,clips,music,aspect,crop,dip,musicGain,musicDelay,mixOriginal,originalGain,marks,titles,studioAudio,brand,visualizer,musicCuts,extraTracks,projectTransition,MontagePunch.Plan.NONE);
 }
 private final MontagePunch.Plan punch;
 ProjectPreview(Home home,List<Film.Clip> clips,Uri music,int aspect,boolean crop,boolean dip,int musicGain,long musicDelay,boolean mixOriginal,int originalGain,List<Long> marks,List<TitleTrackPolicy.Cue> titles,StudioAudio.Settings studioAudio,BrandKit.Settings brand,StudioVisualizer.Settings visualizer,List<AudioCutTrack.Span> musicCuts,List<ExtraAudioTracks.Track> extraTracks,MontageTransitions.Settings projectTransition,MontagePunch.Plan punch){
  this.punch=punch;this.projectTransition=projectTransition;
  this.musicCuts=List.copyOf(musicCuts);this.extraTracks=ExtraAudioTracks.validate(extraTracks);
  this.studioAudio=studioAudio;this.brand=brand;this.visualizer=visualizer;
  this.home=home;this.clips=List.copyOf(clips);this.music=music;this.aspect=aspect;
  this.crop=crop;this.dip=dip;this.musicGain=musicGain;this.musicDelay=musicDelay;this.mixOriginal=mixOriginal;this.originalGain=originalGain;this.marks=List.copyOf(marks);this.titles=List.copyOf(titles);
  audio=home.getSystemService(AudioManager.class);
  focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
   .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build())
   .setOnAudioFocusChangeListener(change->{if(change<0&&player!=null)pause();},timer).build();
  ScrollView scroll=new ScrollView(home);
  body=new LinearLayout(home);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(px(16),px(6),px(16),px(10));scroll.addView(body);
  label=text("Проверяю клипы и звук…");
  busy=new ProgressBar(home,null,android.R.attr.progressBarStyleHorizontal);
  busy.setIndeterminate(true);busy.setContentDescription("Подготовка предпросмотра");body.addView(busy,new LinearLayout.LayoutParams(-1,px(8)));
  clock=text("");
  strip=new Strip(home);body.addView(strip,new LinearLayout.LayoutParams(-1,px(69)));strip.setVisibility(View.GONE);
  seek=new SeekBar(home);seek.setContentDescription("Общая шкала времени проекта");seek.setMinimumHeight(px(48));body.addView(seek);seek.setEnabled(false);
  seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   @Override public void onStartTrackingTouch(SeekBar bar){moving=true;pause();}
   @Override public void onStopTrackingTouch(SeekBar bar){moving=false;if(view!=null)seekAt(view.start()+bar.getProgress(),false);}
   @Override public void onProgressChanged(SeekBar bar,int progress,boolean user){
    if(user&&view!=null){
     if(moving){strip.position=view.start()+progress;strip.invalidate();timeLabel(strip.position);}
     else seekAt(view.start()+progress,false);
    }
   }
  });
  LinearLayout scale=row();zoomOut=button(scale,"Масштаб −",()->zoom(-1));zoomIn=button(scale,"Масштаб +",()->zoom(1));
  LinearLayout transport=row();prev=button(transport,"‹ Склейка",()->atCut(false));next=button(transport,"Склейка ›",()->atCut(true));
  toggle=Home.button(home,"Воспроизвести проект",Home.MAIN_ACTION,this::toggle);body.addView(toggle);
  controls(false);
  dialog=new AlertDialog.Builder(home).setTitle("Предпросмотр проекта").setView(scroll).setNegativeButton("Закрыть",null).create();
  dialog.setOnDismissListener(d->release());
 }
 private int px(int dp){return Home.px(home,dp);}
 private TextView text(String value){TextView v=new TextView(home);v.setTextColor(Home.SUBTLE);v.setTextSize(14);v.setPadding(0,px(6),0,px(6));v.setText(value);body.addView(v);return v;}
 private LinearLayout row(){LinearLayout r=new LinearLayout(home);body.addView(r);return r;}
 private Button button(LinearLayout row,String name,Runnable action){
  Button b=Home.button(home,name,Home.CARD,action);LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,-2,1);
  size.setMarginEnd(px(3));row.addView(b,size);return b;
 }
 void lyricControls(LyricTiming timing){
  if(lyrics!=null)throw new IllegalStateException("Lyric panel already set");
  lyrics=timing;body.addView(timing.panel);
  timing.bind(now->{pause();seekAt(now,true);},this::position);
  dialog.setTitle("Lyric Video · разметка фраз");
 }
 void startAt(long at){comparisonStart=Math.max(0,at);}
 void comparison(String name,String other,long start,java.util.function.LongConsumer swap){
  comparisonStart=Math.max(0,start);
  dialog.setTitle(name);
  comparison=MontageUi.button(home,"Показать: "+other,false,()->swap.accept(position()));
  body.addView(comparison,2,new LinearLayout.LayoutParams(-1,-2));
  comparison.setEnabled(false);
 }
 void show(){
  dialog.show();
  inspectAsync();
 }
 void embed(FrameLayout frame,TextView status,Button play,long at,java.util.function.LongConsumer onPosition){
  embedded=true;embeddedFrame=frame;embeddedLabel=status;embeddedToggle=play;
  embeddedPosition=onPosition;requestedAt=at;pendingSeek=true;pendingPlay=true;
  status(audition?"Готовлю предпросмотр…":"Готовлю предпросмотр монтажа…");embeddedToggle.setText("Ⅱ");
  embeddedToggle.setContentDescription("Пауза");inspectAsync();
 }
 void embedAudition(FrameLayout frame,TextView status,Button play,long from,long to){
  audition=true;auditionStart=Math.max(0,from);auditionEnd=Math.max(auditionStart+1,to);
  embed(frame,status,play,auditionStart,null);
 }
 boolean playRequested(){
  return !closed.get()&&(pendingPlay||player!=null&&player.getPlayWhenReady()&&player.getPlaybackState()!=Player.STATE_ENDED);
 }
 long inlinePosition(long fallback){
  return pendingSeek?requestedAt:player!=null&&player.getPlaybackState()==Player.STATE_READY?position():fallback;
 }
 void inlineToggle(){
  if(player!=null&&(player.getPlaybackState()==Player.STATE_READY||player.getPlaybackState()==Player.STATE_ENDED||player.getPlayWhenReady()))toggle();
  else{
   pendingPlay=!pendingPlay;
   embeddedToggle.setText(pendingPlay?"Ⅱ":"▶");
   embeddedToggle.setContentDescription(pendingPlay?"Пауза":"Воспроизвести монтаж");
  }
 }
 void inlineSeek(long at){
  requestedAt=at;pendingPlay=false;
  if(player==null||view==null||player.getPlaybackState()==Player.STATE_IDLE){
   pendingSeek=true;embeddedToggle.setText("▶");embeddedToggle.setContentDescription("Воспроизвести монтаж");return;
  }
  // While the timeline is being scrubbed it owns the pointer, not the player tick.
  ignoreTick=true;pause();seekAt(at,false);ignoreTick=false;
 }
 private void inspectAsync(){
  new Thread(()->{
   try{
    CompositionInfo info=inspect();
    home.runOnUiThread(()->{if(!closed.get())prepareTransitions(info);else removeSilence(info.silence());});
   }catch(Exception|LinkageError bad){
    String error=(bad instanceof IllegalArgumentException||bad instanceof java.io.IOException)&&bad.getMessage()!=null?bad.getMessage():"Не удалось открыть клип или музыку. Проверь доступ к исходникам.";
    home.runOnUiThread(()->{if(!closed.get())fail(error);});
   }
  },"andrik-project-preview").start();
 }
 void dismiss(){if(dialog!=null)dialog.dismiss();release();}
 private record CompositionInfo(List<EditedMediaItem> video,List<EditedMediaItemSequence> audio,Effects visual,
  List<Long> cuts,int width,int height,long delay,List<java.io.File> silence,
  List<Film.Meta> metas,TimelineMixPolicy.Plan mix,CrossfadeTimeline.Plan schedule,PreviewAudioRoute.Plan nativePlan){
  Composition composition(List<EditedMediaItem> primary){
   ArrayList<EditedMediaItemSequence> sequences=new ArrayList<>(audio.size()+1);
   sequences.add(new EditedMediaItemSequence.Builder(primary).build());sequences.addAll(audio);
   return new Composition.Builder(sequences).setEffects(visual).build();
  }
 }
 private CompositionInfo inspect()throws Exception{
  Context app=home.getApplicationContext();
  List<Film.Meta> metas=new ArrayList<>();
  List<TimelinePolicy.Input> input=new ArrayList<>();
  for(Film.Clip clip:clips){
   if(closed.get()||!"content".equals(clip.uri().getScheme()))throw new java.io.IOException();
   Film.Meta m=new Film.Meta(app,clip.uri());metas.add(m);
   input.add(new TimelinePolicy.Input(m.ms,clip.startMs(),clip.endMs(),m.w,m.h,clip.turn(),clip.color(),m.audio&&!clip.mute(),clip.rate()));
  }
  long musicUs=0;AudioMetadata audioSource=null;
  if(music!=null){
   if(closed.get()||!"content".equals(music.getScheme()))throw new java.io.IOException();
   AudioMetadata a=AudioMetadata.read(app,music);
   if(a.audioTracks()!=1||!a.sample())throw new IllegalArgumentException("Выбери музыку с одной читаемой аудиодорожкой.");
   musicUs=a.lengthUs();audioSource=a;
  }
  var schedule=MontageDecor.crossfade(clips,projectTransition);
  MontageDecor.checkCrossfade(clips,schedule);
  TimelinePolicy.Plan plan=schedule.adjust(TimelinePolicy.plan(input,aspect,720,music!=null,musicUs),music!=null,musicUs);
  long delay=music==null?0:TimelineDragPolicy.offset(plan.durationMs(),musicDelay);
  if(musicCuts.isEmpty()&&delay==0&&plan.loopMusic()&&!ProjectPreviewPolicy.audioLoopAllowed(plan.durationMs(),musicUs))
   throw new IllegalArgumentException("Музыка слишком короткая для предпросмотра этого проекта. Выбери трек подлиннее.");
  int peak=0;
  for(int i=0;i<clips.size();i++)if(metas.get(i).audio&&!clips.get(i).mute())peak=Math.max(peak,clips.get(i).gain());
  StudioAudio.EffectInput effect=StudioAudio.inspect(app,studioAudio.effect(),plan.durationMs());
  List<ExtraAudioTracks.Input> extra=ExtraAudioTracks.inspect(app,extraTracks,plan.durationMs());
  ExtraAudioTracks.Levels scaled=ExtraAudioTracks.levels(StudioAudioPolicy.mix(music!=null,mixOriginal,peak,originalGain,musicGain,
   effect==null?0:effect.cue().gain()),peak,extra);
  StudioAudioPolicy.Mix levels=scaled.base();
  TimelineMixPolicy.Plan mix=levels.soundtrack();
  // Extra lanes or a music fade do not change which video owns the original sound.
  // Keep the crossfade compositor for actual overlaps, where both clips are audible.
  boolean nativeMusic=!schedule.active()&&!studioAudio.fades()&&effect==null&&extra.stream().noneMatch(x->x.track().fadeInMs()!=0||x.track().fadeOutMs()!=0);
  if(music!=null&&!musicCuts.isEmpty())AudioCutTrack.validate(musicCuts,musicUs/1000);
  var nativePlan=PreviewAudioRoute.plan(clips,metas.stream().map(m->m.audio).collect(java.util.stream.Collectors.toUnmodifiableList()),schedule,mix,
   nativeMusic?music:null,musicUs/1000,delay,musicCuts);
  if(nativeMusic)nativePlan=PreviewAudioRoute.withExtras(nativePlan,extra,scaled.gains(),plan.durationMs());
  if(!nativePlan.clips().isEmpty()){
   nativePlan=PreviewAudioCache.materialize(app,nativePlan,clips,metas.stream().map(m->m.ms).collect(java.util.stream.Collectors.toUnmodifiableList()),schedule,closed::get,
    percent->{},
    (uri,from,to,file,stop,progress)->ClipAudioExtract.decodeInto(app,uri,from,to,file,stop,progress));
  }
  boolean nativeRoute=nativePlan.active();
  ArrayList<EditedMediaItem> video=new ArrayList<>();
  for(int i=0;i<clips.size();i++){
   Film.Clip c=clips.get(i); Film.Meta m=metas.get(i);
   MediaItem.Builder item=new MediaItem.Builder().setUri(c.uri());
   if(c.startMs()!=0||c.endMs()!=m.ms)item.setClippingConfiguration(new MediaItem.ClippingConfiguration.Builder()
      .setStartPositionMs(c.startMs()).setEndPositionMs(c.endMs()).build());
   ArrayList<Effect> filters=new ArrayList<>();
   if(c.turn()!=0)filters.add(new ScaleAndRotateTransformation.Builder().setRotationDegrees(-90f*c.turn()).build());
   SceneGradeAndroid.append(filters,c.color());
   filters.add(Presentation.createForWidthAndHeight(plan.width(),plan.height(),
    aspect!=MontagePolicy.FIT_SOURCE&&crop?Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP:Presentation.LAYOUT_SCALE_TO_FIT));
   filters.addAll(MontageVideoFx.effects(c.videoFx(),c.fxIntensity()));
   ClipMask.append(filters,c.mask());
   boolean muted=nativeRoute||mix.clip(c.gain())==0||c.mute();
   video.add(new EditedMediaItem.Builder(item.build()).setDurationUs(Math.multiplyExact(m.ms,1000L)).setRemoveAudio(muted)
    .setEffects(ClipRateEffects.of(c.rate(),!muted&&m.audio,true,mix.clip(c.gain()),filters)).build());
  }
  List<EditedMediaItemSequence> sequences=new ArrayList<>();
  List<java.io.File> gaps=new ArrayList<>(2);
  try{
   if(!nativeMusic&&music!=null&&!musicCuts.isEmpty()){
    Uri gap=previewGap(app,gaps,delay,audioSource);
    sequences.add(AudioCutComposition.music(music,musicUs,plan.durationMs(),delay,mix.musicGain(),studioAudio,musicCuts,gap,audioSeekMs));
   }else if(!nativeMusic&&music!=null&&(delay>0||studioAudio.fades())){
    Uri gap=previewGap(app,gaps,delay,audioSource);
    sequences.add(StudioAudio.music(music,musicUs,plan.durationMs(),delay,mix.musicGain(),studioAudio,gap,audioSeekMs));
   }else if(!nativeMusic&&music!=null){
    MediaItem.Builder source=new MediaItem.Builder().setUri(music);
    if(plan.musicEndMs()>0)source.setClippingConfiguration(new MediaItem.ClippingConfiguration.Builder().setEndPositionMs(plan.musicEndMs()).build());
    EditedMediaItem sound=new EditedMediaItem.Builder(source.build()).setDurationUs(musicUs).setRemoveVideo(true)
     .setEffects(new Effects(MontageGain.processors(mix.musicGain()),List.of())).build();
    sequences.add(new EditedMediaItemSequence.Builder(List.of(sound)).setIsLooping(plan.loopMusic()).build());
   }
   if(effect!=null)sequences.add(StudioAudio.effect(effect,levels.effectGain(),
    previewGap(app,gaps,effect.cue().offsetMs(),effect.audio()),audioSeekMs));
   if(!nativeMusic)ExtraAudioTracks.appendPreview(app,sequences,gaps,extra,plan.durationMs(),scaled.gains(),audioSeekMs);
   Effects visual=MontageDecor.withTransitions(BrandOverlay.append(app,StudioVisualizer.withEffects(ReframeEffect.withTitles(clips,titles,schedule,punch),visualizer,plan.durationMs()),brand,plan.durationMs()),clips,projectTransition,schedule);
   return new CompositionInfo(video,sequences,visual,schedule.cuts(),
    plan.width(),plan.height(),delay,List.copyOf(gaps),metas,mix,schedule,nativePlan);
  }catch(Exception|LinkageError bad){removeSilence(gaps);throw bad;}
 }
 private static Uri previewGap(Context app,List<java.io.File> gaps,long ms,AudioMetadata format)throws java.io.IOException{
  if(ms<=0)return null;
  java.io.File gap=PreviewSilence.create(app.getCacheDir(),ms,format.rate(),format.channels());
  gaps.add(gap);
  return Uri.fromFile(gap);
 }
 private static void removeSilence(List<java.io.File> gaps){for(var f:gaps)f.delete();}
 private void prepareTransitions(CompositionInfo info){
  silence=info.silence();
  if(!info.schedule().active()){prepare(info,info.video());return;}
  if(home.film.busy||!home.powerReady()){fail("Освободи обработку и проверь состояние телефона перед предпросмотром.");return;}
  crossfadeRender=new CrossfadeRender(home,clips,info.metas(),info.schedule(),info.mix(),aspect!=MontagePolicy.FIT_SOURCE&&crop,
   info.width(),info.height(),()->!closed.get()&&!home.isFinishing()&&!home.isDestroyed()&&!home.film.tooHot(),
   n->status("Готовлю наплыв "+n+" / "+info.schedule().joins().size()),
   ()->prepare(info,crossfadeRender.items(true)),this::fail);
  crossfadeRender.start();
 }
 private void prepare(CompositionInfo info,List<EditedMediaItem> primary){
  preparedInfo=info;
  effectiveDelay=info.delay();
  cuts=info.cuts;total=cuts.get(cuts.size()-1);editedMusicEnd=musicCuts.isEmpty()?total:Math.min(total,effectiveDelay+AudioCutTrack.duration(musicCuts));view=ProjectPreviewPolicy.window(total,0,zoom);
  int screenWidth=home.getResources().getDisplayMetrics().widthPixels;
  int screenHeight=home.getResources().getDisplayMetrics().heightPixels;
  float ratio=info.width/(float)info.height;
  int w=Math.min(Math.max(px(120),screenWidth-px(96)),(int)(screenHeight*.40*ratio));
  int h=Math.max(1,Math.round(w/ratio));
  FrameLayout frame=new FrameLayout(home); frame.setBackgroundColor(0xff000000);
  SurfaceView surface=new SurfaceView(home);frame.addView(surface,new FrameLayout.LayoutParams(w,h,Gravity.CENTER));
  if(embedded){
   embeddedFrame.removeAllViews();
   embeddedFrame.addView(frame,new FrameLayout.LayoutParams(-1,-1));
   surface.setLayoutParams(new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
   frame.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,orr,ob)->{
    if(r-l<=0||b-t<=0)return;
    int width=Math.min(r-l,Math.max(1,Math.round((b-t)*ratio)));
    int height=Math.max(1,Math.round(width/ratio));
    FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)surface.getLayoutParams();
    if(lp.width!=width||lp.height!=height){lp.width=width;lp.height=height;surface.setLayoutParams(lp);}
   });
  }else body.addView(frame,2,new LinearLayout.LayoutParams(-1,h));
  try{
   home.setVolumeControlStream(AudioManager.STREAM_MUSIC);
   CompositionPlayer candidate=new CompositionPlayer.Builder(home).build();player=candidate;
   if(info.nativePlan().active()){
    nativeAudio=new PreviewAudioRoute(home,info.nativePlan(),error->{
     audioErrorClip=clipAt(pendingSeek?requestedAt:position());status(error);
    });
    nativeAudio.sync(embedded?requestedAt:comparisonStart,false,true);
   }
   candidate.addListener(new Player.Listener(){
    @Override public void onPlaybackStateChanged(int state){
     if(player!=candidate||closed.get())return;
     if(state==Player.STATE_READY){
      busy.setVisibility(View.GONE);strip.setVisibility(View.VISIBLE);controls(true);
      if(comparison!=null)comparison.setEnabled(true);
      if(comparisonStart>0){long at=comparisonStart;comparisonStart=0;seekAt(at,true);}

      if(embedded&&pendingSeek){pendingSeek=false;seekAt(requestedAt,false);}
      if(audition)status("Предпросмотр без сохранения");else audioStatus(position());
      if(embedded&&pendingPlay){pendingPlay=false;toggle();}
     }else if(state==Player.STATE_ENDED){pause();controls(true);}
     render();
    }
    @Override public void onIsPlayingChanged(boolean playing){if(player==candidate&&!closed.get()){syncNative(false);render();}}
    @Override public void onPlayerError(PlaybackException error){
     if(player==candidate&&!closed.get())fail("Предпросмотр не открылся · "+error.getErrorCodeName()+". Исходники и черновик не изменены.");
    }
   });
   candidate.setComposition(info.composition(primary));candidate.setVideoSurfaceView(surface);candidate.prepare();
   if(lyrics!=null)lyrics.analyze();
   timer.post(tick);
  }catch(RuntimeException|LinkageError bad){fail("Предпросмотр недоступен для этой склейки на телефоне. Черновик сохранён.");}
 }
 private void controls(boolean enabled){
  for(View b:new View[]{seek,toggle,prev,next,zoomIn,zoomOut})b.setEnabled(enabled);
  if(lyrics!=null)lyrics.setReady(enabled);
  if(enabled){zoomOut.setEnabled(zoom>0);zoomIn.setEnabled(zoom<4);}
 }
 private void toggle(){
  if(player==null)return;
  if(player.getPlayWhenReady()&&player.getPlaybackState()!=Player.STATE_ENDED){pause();return;}
  if(!audition&&audio!=null&&releasedFocus){
   if(audio.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){status("Звук сейчас занят. Попробуй ещё раз.");return;}
   releasedFocus=false;lastAudioStatus="";
  }
  if(audition){
   if(player.getPlaybackState()==Player.STATE_ENDED||position()>=Math.min(total-1,auditionEnd)||position()<auditionStart)
    seekAt(auditionStart,false);
  }else if(player.getPlaybackState()==Player.STATE_ENDED)seekAt(0,true);
  player.play();syncNative(false);render();
 }
 private void pause(){
  if(player!=null)player.pause();
  syncNative(false);audioBack();
  if(player!=null)render();
 }
 private void syncNative(boolean force){
  if(nativeAudio==null||player==null||pendingSeek||comparisonStart>0)return;
  nativeAudio.sync(position(),player.isPlaying(),force);
 }
 private int clipAt(long pos){
  int i=0;
  while(i+1<clips.size()&&i+1<cuts.size()&&pos>=cuts.get(i+1))i++;
  return i;
 }
 private void audioStatus(long pos){
  if(preparedInfo==null||audition)return;
  int index=clipAt(pos);
  if(index==audioErrorClip)return;
  audioErrorClip=-1;
  var clip=clips.get(index);
  boolean hasAudio=preparedInfo.metas().get(index).audio;
  boolean original=hasAudio&&!clip.mute()&&preparedInfo.mix().clip(clip.gain())>0;
  boolean external=music!=null&&preparedInfo.mix().musicGain()>0&&pos>=effectiveDelay&&pos<editedMusicEnd;
  for(var track:extraTracks)if(track.gain()>0&&pos>=track.offsetMs()&&pos<track.endMs())external=true;
  var cue=studioAudio.effect();
  if(cue!=null&&cue.gain()>0&&pos>=cue.offsetMs()&&pos<cue.offsetMs()+cue.endMs()-cue.startMs())external=true;
  String detail=original?(external?"видео + микс":"звук видео"):external?"только микс":hasAudio?"звук выкл.":"без аудио";
  String text="Клип "+(index+1)+" · "+detail+(dip?" · Затемнения видны только в экспорте.":"");
  if(!lastAudioStatus.equals(text)){lastAudioStatus=text;status(text);}
 }
 private void audioBack(){if(audio!=null&&!releasedFocus){releasedFocus=true;audio.abandonAudioFocusRequest(focus);}}
 private void seekAt(long position,boolean center){
  if(player==null||view==null)return;
  long at=Math.max(0,Math.min(total-1,position));
  if(center)view=ProjectPreviewPolicy.window(total,at,zoom);
  audioErrorClip=-1;lastAudioStatus="";
  audioSeekMs.set(at);if(nativeAudio!=null)nativeAudio.sync(at,false,true);player.seekTo(at);renderAt(at);
 }
 private void atCut(boolean forward){
  if(player==null||cuts.isEmpty())return;
  pause();seekAt(ProjectPreviewPolicy.nearbyCut(cuts,position(),forward),true);
 }
 private void zoom(int by){
  if(player==null||view==null)return;
  zoom=Math.max(0,Math.min(4,zoom+by));view=ProjectPreviewPolicy.window(total,position(),zoom);
  controls(true);render();
 }
 private long position(){return Math.max(0,Math.min(total,player==null?0:player.getCurrentPosition()));}
 private void render(){
  if(player==null||view==null)return;
  long pos=position();
  if(!moving&&(pos<view.start()||pos>view.end()))view=ProjectPreviewPolicy.window(total,pos,zoom);
  if(!moving)renderAt(pos);
  boolean playing=pendingPlay||player.getPlayWhenReady()&&player.getPlaybackState()!=Player.STATE_ENDED;
  if(embedded){
   String value=playing?"Ⅱ":"▶";
   if(!value.contentEquals(embeddedToggle.getText())){
    embeddedToggle.setText(value);embeddedToggle.setContentDescription(playing?"Пауза":audition?"Воспроизвести образец":"Воспроизвести монтаж");
   }
  }else toggle.setText(playing?"Пауза":"Воспроизвести проект");
 }
 private void renderAt(long pos){
  if(player!=null&&player.getPlaybackState()==Player.STATE_READY&&!pendingSeek)audioStatus(pos);
  if(embedded){
   if(!ignoreTick&&embeddedPosition!=null&&player!=null&&player.getPlaybackState()==Player.STATE_READY&&player.getPlayWhenReady())
    embeddedPosition.accept(pos);
   return;
  }
  seek.setMax((int)(view.end()-view.start()));
  seek.setProgress((int)Math.max(0,Math.min(view.end()-view.start(),pos-view.start())));
  timeLabel(pos);strip.position=pos;strip.invalidate();
  if(lyrics!=null)lyrics.at(pos);
 }
 private void timeLabel(long pos){
  clock.setText(MontagePolicy.clock(pos)+" / "+MontagePolicy.clock(total)+"   ·   "+MontagePolicy.seconds(view.end()-view.start())+" с на шкале");
 }
 private void fail(String error){
  releasePlayer();failPending();busy.setVisibility(View.GONE);controls(false);status(error);
  if(embedded){embeddedToggle.setText("▶");embeddedToggle.setContentDescription("Повторить предпросмотр монтажа");}
 }
 boolean inlineFailed(){return embedded&&player==null&&!pendingSeek;}
 private void failPending(){pendingSeek=false;pendingPlay=false;}
 private void releasePlayer(){
  timer.removeCallbacks(tick);if(nativeAudio!=null){nativeAudio.close();nativeAudio=null;}audioBack();CompositionPlayer prior=player;player=null;
  preparedInfo=null;
  if(prior!=null)try{prior.release();}catch(RuntimeException ignored){}
  if(crossfadeRender!=null){crossfadeRender.close();crossfadeRender=null;}
  removeSilence(silence);silence=List.of();
 }
 private void release(){if(closed.compareAndSet(false,true)){if(lyrics!=null)lyrics.close();releasePlayer();}}
 private final class Strip extends View {
  private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  long position;
  Strip(Context context){super(context);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
  private float x(long time){return px(16)+(getWidth()-px(32))*(float)(time-view.start())/(view.end()-view.start());}
  @Override protected void onDraw(Canvas c){
   if(view==null||getWidth()<=px(32))return;
   c.save();c.clipRect(px(16),0,getWidth()-px(16),getHeight());
   p.setColor(0xff162e40);c.drawRect(px(16),px(5),getWidth()-px(16),px(24),p);
   for(int i=1;i<cuts.size();i++){
    p.setColor(i%2==0?0xff285d77:0xff276a66);c.drawRect(x(cuts.get(i-1)),px(5),x(cuts.get(i))-1,px(24),p);
   }
   if(music!=null){p.setColor(0xff4c3a74);if(effectiveDelay<view.end()&&editedMusicEnd>view.start())c.drawRect(Math.max(px(16),x(effectiveDelay)),px(27),getWidth()-px(16),px(39),p);}
   if(music==null||mixOriginal){
    p.setColor(0xff377375);c.drawRect(px(16),px(42),getWidth()-px(16),px(53),p);
   }
   p.setColor(0xfff9bf79);p.setStrokeWidth(px(2));
   for(long mark:marks)if(mark>=view.start()&&mark<=view.end())c.drawLine(x(mark),px(1),x(mark),px(13),p);
   p.setColor(0xffd5ecff);
   for(TitleTrackPolicy.Cue cue:titles){
    long a=Math.max(view.start(),cue.from()),b=Math.min(view.end(),cue.to());
    if(a<b)c.drawRect(x(a),px(57),x(b),px(65),p);
   }
   p.setColor(0xffe6ffff);c.drawLine(x(position),0,x(position),px(69),p);
   c.restore();
  }
 }
}
