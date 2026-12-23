package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.media.MediaMetadataRetriever;
import android.util.LruCache;
import java.util.ArrayDeque;
import java.util.HashSet;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.*;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;

final class MontageProject extends LinearLayout {
 private static final int CAP=12;
 private final Home home;
 private final ArrayList<Segment> clips=new ArrayList<>();
 private int selected=-1;
 private volatile int fileRequest;
 private boolean importing;
 private record RelinkTarget(Segment segment,String project,int generation,int ticket){}
 private RelinkTarget relinkTarget;
 private final java.util.concurrent.atomic.AtomicBoolean relinkReading=new java.util.concurrent.atomic.AtomicBoolean();
 private Runnable relinkTimeout;
 private final java.util.Set<Uri> unavailableSources=new HashSet<>();
 private android.os.CancellationSignal sourceProbe;
 private final Runnable probeTimeout=()->{if(sourceProbe!=null)sourceProbe.cancel();};
 private java.util.concurrent.atomic.AtomicBoolean reverseCancel;
 private AlertDialog colorAnalysis;
 private Uri music;
 private MontagePunch.Analysis punch;
 private MontageVideoPunch.Analysis videoPunch;
 private MontagePunch.Plan punchCache=MontagePunch.Plan.NONE;
 private int musicGain=100,originalGain=100;
 private boolean mixOriginal;
 private long musicDelay,musicSourceMs;
 private List<AudioCutTrack.Span> musicCuts=List.of();
 private List<Long> audioMarks=List.of();
 private java.util.Map<String,List<PartMarkerBank.Mark>> partBank=java.util.Map.of();
 private java.util.concurrent.atomic.AtomicBoolean partScan;
 private AlertDialog partProgress;
 private final java.util.Map<String,List<Long>> rhythmBank=new java.util.LinkedHashMap<>();
 private List<ExtraAudioTracks.Track> extraTracks=List.of();
 private AudioCutLane audioLane;
 private ProjectPreview inlinePreview;
 // A listening choice for the transport only. Never written to the draft or export.
 private boolean monitorVideo;
 private final java.util.Map<String,LinkedClipAudio.Binding> linkedAudio=new java.util.LinkedHashMap<>();
 private final java.util.Set<String> independentAudio=new java.util.HashSet<>();
 private Segment posterSegment, displayedPoster, pinchClip;
 private long pinchAt;
 private ReframePolicy.Key pinchOld;
 private long posterTime=-1;
 private int posterRequest;
 private boolean posterWorking;
 private final java.util.Set<Uri> failedWaves=new HashSet<>();
 private final LruCache<Uri,ClipAudioQuality.TimelineSignal> laneWaves=new LruCache<>(6);
 private final Runnable posterLater=this::buildPoster;
 private final Runnable wavesLater=this::loadNextWave;
 private int audioTrack=0,audioPiece=0;
 private long audioCursor=0;
 private int audioReadTicket;
 private boolean audioCursorActive;
 private Uri requestedTimelineMusic;
 private int timelineMusicTicket;
 private java.util.concurrent.atomic.AtomicBoolean laneWaveCancel;
 private int laneWaveTrack=-1;
 private boolean shiftingMusic;
 private final AudioShiftBar musicShift;
 private final TextView musicShiftClock;
 private boolean synchronizingTrimFields;
 private record VideoDrag(MontageProject editor,Segment clip){}
 private List<Long> accents=List.of(), displayedAccents=List.of();
 private long selectedAccent=-1, accentCoverage=0;
 private java.util.concurrent.atomic.AtomicBoolean accentCancel;
 private final LinearLayout accentStrip;
 private final TextView accentStatus;
 private final Button accentScan,accentAdd,accentRemove,waveScan,auditionButton,beatScan;
 private final LinearLayout beatTools;
 private final TextView beatInfo;
 private BeatGrid.Grid beatGrid;
 private final MusicWaveView waveView;
 private final TextView auditionLabel;
 private final MusicAudition audition;
 private MusicWavePolicy.Envelope waveform;
 private long wavePoint=-1;
 private final ProgressBar accentProgress;
 private final HorizontalScrollView accentScroll;
 private long playhead;
 private Segment playable;
 private SeekBar sourceSeek;
 private Button playToggle;
 private boolean scrubbing, previewReady, restoring;
 private MontageLibrary library;
 private boolean durableReady;
 private final HashSet<String> readable=new HashSet<>(), sessionReadable=new HashSet<>();
 private final HashSet<Uri> folderGrants=new HashSet<>();
 private static final String STORE_NAME="montage_draft";
 private record History(Bundle state,long cursor,boolean active,long sourceAt,boolean original){}
 private final ArrayDeque<History> undoStack=new ArrayDeque<>(), redoStack=new ArrayDeque<>();
 private final LruCache<Uri,Bitmap> thumbnails=new LruCache<>(12);
 private final HashSet<Uri> loadingThumbs=new HashSet<>(), missingThumbs=new HashSet<>();
 private final TextView notice, time, musicStatus, previewClock, projectName;
 private final LinearLayout strip,sourcePlayer;
 private final MontageClipPanel edit;
 private final MontageHeader header;
 private final MontageTimelinePanel timeline;
 private final MontageMediaPanel mediaPanel;
 final AutoDirector director;
 final CreativeStudio studio;
 final StudioPhotos photos;
 static final int PICK_BRAND=155,PICK_SOUND=156;
 private String studioPickerId;
 private int studioPickerGeneration;
 private java.util.function.Consumer<Uri> brandPickerResult;
 private BrandKit.Settings brand=BrandKit.Settings.DEFAULT;
 private StudioAudio.Settings studioAudio=StudioAudio.Settings.DEFAULT;
 private StudioVisualizer.Settings visualizer=StudioVisualizer.Settings.DEFAULT;
 private final TextView studioAudioInfo;

 private final MontageAudioPanel audioPanel;
 private final MontageTitlesPanel titlesPanel;
 private final MontageExportPanel exportPanel;
 private final MontageUi.Dock dock;
 private final View[] panes;
 private int activeTab;
 private boolean clipToolsOpen;
 private boolean unsaved;
 private final Runnable saveLater=this::flushPending;
 private FastProbe checkedFast,pendingFast;
 private boolean fastCompatible;
 private int fastTicket;
 private record FastProbe(Uri uri,long start,long end,int quality){}
 private final HorizontalScrollView stripScroll;
 private final Spinner aspect, quality, framing;
 private final Button transition;
 private MontageTransitions.Settings defaultTransition=MontageTransitions.Settings.DEFAULT;
 private final Button export, fastExport, add, undo, redo, projects,previewProject;
 private final Button exportBitrate, exportFps;
 private final TextView exportEstimate;
 private int bitrateLevel, fpsChoice;
 private List<TitleTrackPolicy.Cue> titles=List.of();
 private ProjectPreview wholePreview;
 private MontageEffectGallery effectGallery;
 private final LinearLayout musicVolume;
 private final Button mixMode;
 private final TextView mixLevels;
 private VideoView video;
 private android.media.MediaPlayer sourceMediaPlayer;
 private final Handler timer=new Handler(Looper.getMainLooper());
 private final Runnable tick=new Runnable() {
  @Override public void run(){
   if(video==null||!isShown())return;
   if(previewReady&&playable!=null&&!scrubbing&&video.isPlaying()){
    long now=Math.max(0,video.getCurrentPosition());
    long end=previewEnd(playable);
    if(now>=end){video.pause();now=end;playToggle.setText("Воспроизвести");}
    setPlayhead(now);
   }
   timer.postDelayed(this,65);
  }
 };
 static final class Segment {
  final Uri uri; final long duration; final int width,height; final boolean audio;
  String vpsName;
  String clipId=java.util.UUID.randomUUID().toString().replace("-", "");
  Uri detached;
  boolean mutedByDetach;
  String sceneName="",sceneNote=""; boolean sceneLocked;
  List<ReframePolicy.Key> reframes=List.of();
  String from="0",to; int turn,color,gain=100,rate=100; boolean mute;
  int videoFx=0,fxIntensity=2;
  MontageTransitions.Settings incoming;
  MontageEdgeMotion.Settings edgeMotion=MontageEdgeMotion.Settings.NONE;
  ClipMask.Settings mask=ClipMask.Settings.NONE;
  Segment(Uri uri,long duration,int width,int height,boolean audio){
   this.uri=uri;this.duration=duration;this.width=width;this.height=height;this.audio=audio;
   to=MontagePolicy.seconds(Math.min(duration,600_000));
  }
  Segment copy(){
   Segment c=new Segment(uri,duration,width,height,audio);c.detached=detached;c.mutedByDetach=mutedByDetach;
   c.vpsName=vpsName;c.from=from;c.to=to;c.turn=turn;c.color=color;c.gain=gain;c.rate=rate;c.mute=mute;c.reframes=reframes;c.sceneName=sceneName;c.sceneNote=sceneNote;c.sceneLocked=sceneLocked;c.videoFx=videoFx;c.fxIntensity=fxIntensity;c.incoming=incoming;c.edgeMotion=edgeMotion;c.mask=mask;return c;
  }
  long begin(){return MontagePolicy.milliseconds(from);}
  long end(){long a=begin(),b=MontagePolicy.milliseconds(to);if(b>duration||!ClipRatePolicy.valid(b-a,rate))throw new IllegalArgumentException();return b;}
  long timelineLength(){return ClipRatePolicy.duration(end()-begin(),rate);}
  Film.Clip filmClip(){return filmClip(false);}
  Film.Clip filmClip(boolean original){return new Film.Clip(uri,begin(),end(),turn,color,!original&&mute,original?100:gain,rate,reframes,videoFx,fxIntensity,incoming,edgeMotion,mask);}
 }
 MontageProject(Home home){
  super(home);this.home=home;setOrientation(VERTICAL);setBackgroundColor(MontageUi.WORKSPACE);
  int outer=px(8);setPadding(outer,px(6),outer,px(18));
  header=new MontageHeader(home,this::openSelectedSource,this::toggleInline,this::undo,this::redo,()->tab(4,true));
  header.videoSound.setOnClickListener(v->monitor(true));
  header.projectMix.setOnClickListener(v->monitor(false));
  projectName=header.name;previewClock=header.clock;sourcePlayer=header.player;
  previewProject=header.project;undo=header.undo;redo=header.redo;
  timeline=new MontageTimelinePanel(home,()->home.pickMontage(false),home::pickQuickMp4,this::showTransitions,()->tab(1,false),this::removeSelected);addView(timeline);
  time=timeline.summary;stripScroll=timeline.scroll;strip=timeline.strip;
  audioLane=new AudioCutLane(home,new AudioCutLane.Actions(){
   @Override public void seek(long ms){seekTimeline(ms);}
   @Override public void splitVideo(long ms){splitVideoOnTimeline(ms);}
   @Override public void moveVideo(int from,int to){moveVideoWithinRow(from,to);}
   @Override public void dragStarted(){releasePreview();}
   @Override public void autoMarks(int track){openTimelineAutoMarks(track);}
   @Override public void openJoin(int incoming){if(incoming>0&&incoming<clips.size()&&studioIdle()){
    closeInline();editTransition(clips.get(incoming),true);
   }}
   @Override public void openVideo(int index){if(index>=0&&index<clips.size()&&!loading()&&!home.film.busy){
    MontageProject.this.select(index,true);
    tab(1,false);refreshKeyButton();
   }}
   @Override public void addAudio(int lane){home.pickTimelineAudio(lane);}
   @Override public void splitAtMarkers(){splitAtAudioMarks();}
   @Override public void removeMarker(){removeAudioMark();}
   @Override public void findParts(int track){findPartsOnTrack(track);}
   @Override public void openPartMarker(AudioCutLane.PartMarker mark){showPartMarker(mark);}
   @Override public void fadeTrack(int track){editTrackFades(track);}
   @Override public void select(int track,int index){clipToolsOpen=false;refreshClipTools();audioTrack=track;audioPiece=index;refreshAudioLane();}
   @Override public void move(int track,int from,int to){editAudio(track,from,pieces->AudioCutTrack.move(pieces,from,to),to);}
   @Override public void split(int track,long ms){splitAudio(track,ms);}
   @Override public void addMarker(long ms){addAudioMark(ms);}
   @Override public void trim(int track,int index){trimAudio(track,index);}
   @Override public void delete(int track,int index){deleteAudio(track,index);}
   @Override public void join(int track,int index){editAudio(track,index,pieces->AudioCutTrack.join(pieces,index),index);}
   @Override public void scanWave(int track){scanLaneWave(track);}
   @Override public void openTitles(int index){
    var visible=titles.stream().filter(c->c.from()<projectLength()).toList();
    editTitle(index>=0&&index<visible.size()?visible.get(index):null);
   }
   @Override public void openEffects(int index){showEffectTools();}
  });
  timeline.attachLane(audioLane);
  notice=label(this,"",14,0xffffd6aa);notice.setVisibility(GONE);notice.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);

  mediaPanel=new MontageMediaPanel(home,this::showProjects,()->home.pickMontage(false),()->move(-1),()->move(1),this::duplicateSegment,this::removeSelected);
  projects=mediaPanel.projects;add=mediaPanel.add;
  mediaPanel.attachMedia(stripScroll,home::pickQuickMp4);
  photos=new StudioPhotos(home,this);MontageUi.add(mediaPanel,"Добавить фотографии",false,photos::choose);
  MontageUi.label(mediaPanel,"Создание проекта",16,MontageUi.INK).setAccessibilityHeading(true);
  studio=new CreativeStudio(home,this);MontageUi.add(mediaPanel,"Создать по идее, сценарию или песне",true,studio::choose);
  director=new AutoDirector(home,this);MontageUi.add(mediaPanel,"Автомонтаж из клипов и музыки",false,director::choose);
  edit=new MontageClipPanel(home);edit.addView(header.source,0,new LayoutParams(-1,-2));
  audioPanel=new MontageAudioPanel(home,()->home.pickMontage(true),this::removeMusic,this::toggleMix,
   ()->scanAccents(true),()->scanAccents(false),()->scanAccents(false,true),()->shiftBeatGrid(-20),()->shiftBeatGrid(20),
   this::clearBeatGrid,this::pickWavePoint,this::playAudition,this::addAccent,this::removeAccent);
  MontageUi.add(audioPanel,"Автометки партий",true,()->findPartsOnTrack(audioTrack));
  MontageUi.add(audioPanel,"Подсказки для склеек",false,this::showPartList);
  MontageUi.add(audioPanel,"Добавить отдельную аудиодорожку",false,()->home.pickTimelineAudio(1));
  MontageUi.add(audioPanel,"Извлечь звук выбранного видео",false,this::detachClipAudio);
  MontageUi.add(audioPanel,"Сделать выбранный звук фоном",false,this::releaseLinkedAudio);
  studioAudioInfo=audioPanel.studioControls(()->editTrackFades(audioTrack),this::chooseEffect,this::removeEffect);
  MontageUi.add(audioPanel,"Звуковой спектр",false,this::configureVisualizer);
  MontageUi.label(mediaPanel,"Оформление",16,MontageUi.INK).setAccessibilityHeading(true);
  MontageUi.add(mediaPanel,"Анимация поверх видео",false,this::configureAtmosphere);
  MontageUi.add(mediaPanel,"Логотип и заставки · Brand Kit",false,this::showBrandKit);
  musicShift=audioPanel.shift;musicShiftClock=audioPanel.shiftClock;
  accentStatus=audioPanel.status;accentProgress=audioPanel.progress;accentScan=audioPanel.accentScan;
  waveScan=audioPanel.waveScan;beatScan=audioPanel.beatScan;beatInfo=audioPanel.beatInfo;beatTools=audioPanel.beatTools;
  waveView=audioPanel.wave;auditionButton=audioPanel.audition;auditionLabel=audioPanel.auditionLabel;
  accentScroll=audioPanel.accentScroll;accentStrip=audioPanel.accentStrip;accentAdd=audioPanel.accentAdd;accentRemove=audioPanel.accentRemove;
  mixMode=audioPanel.mixMode;musicStatus=audioPanel.musicStatus;musicVolume=audioPanel.musicVolume;mixLevels=audioPanel.mixLevels;
  audition=new MusicAudition(home,body->{
   auditionLabel.setText(body);auditionButton.setText(auditionActive()?"Остановить прослушивание":"Прослушать здесь");
  });
  musicShift.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   @Override public void onStartTrackingTouch(SeekBar bar){shiftingMusic=true;}
   @Override public void onStopTrackingTouch(SeekBar bar){shiftingMusic=false;if(musicShift.wasCanceled())refreshShift(projectLength());else shiftMusic(bar.getProgress());}
   @Override public void onProgressChanged(SeekBar bar,int progress,boolean user){
    if(user&&shiftingMusic){musicShiftClock.setText("Музыка с "+MontagePolicy.clock(progress));}
    else if(user)shiftMusic(progress);
   }
  });
  titlesPanel=new MontageTitlesPanel(home,this::editTitle,this::textDraft,()->openLyricTiming(titles,true),this::autoSubtitles,this::allSubtitleLooks);
  exportPanel=new MontageExportPanel(home,this,()->pickExportTuning(false),()->pickExportTuning(true),()->export(false),()->export(true));
  aspect=exportPanel.aspect;quality=exportPanel.quality;framing=exportPanel.framing;transition=exportPanel.transition;
  exportBitrate=exportPanel.bitrate;exportFps=exportPanel.fps;exportEstimate=exportPanel.estimate;
  export=exportPanel.save;fastExport=exportPanel.fast;
  panes=new View[]{mediaPanel,edit,audioPanel,titlesPanel,exportPanel};
  for(View pane:panes)addView(pane,new LayoutParams(-1,-2));
  dock=new MontageUi.Dock(home,n->tab(n,true),this::autoSubtitles,this::showPunch);
  header.key.setOnClickListener(v->keyAtCursor());
  header.projectFrame.setContentDescription("Предпросмотр. Разведи или сведи два пальца, чтобы изменить кадр выбранного клипа.");
  header.projectFrame.setOnTouchListener(new PreviewFraming(header.poster,new PreviewFraming.Edits(){
   public ReframePolicy.Pose begin(){return beginPreviewPinch();}
   public void preview(ReframePolicy.Key k){
    if(pinchClip!=null){header.poster.pose(ReframePolicy.pose(k.zoom(),k.x(),k.y()));header.projectStatus.setText("Масштаб клипа "+(selected+1)+": "+k.zoom()+"%");}
   }
   public void finish(ReframePolicy.Key k){finishPreviewPinch(k);}
  }));
  watch(aspect,i->{closeInline();schedulePoster();showFraming(i);persist();checkFast();});
  watch(quality,i->{schedulePoster();refreshExportTuning(projectLength());persist();checkFast();});
  watch(framing,i->{closeInline();schedulePoster();persist();});
  showFraming(0);
  loadDraft();
  updateMusic();rebuildEdit();refresh();header.saved(unsaved,durableReady);tab(0,false);
 }
 MontageUi.Dock dock(){return dock;}
 MontageHeader top(){return header;}
 /** View-only size-class change; draft, selection, transport, undo/redo and jobs stay live. */
 void onLandscapeChanged(boolean wide){header.workspaceWidth(wide);}
 private void tab(int next,boolean jump){
  activeTab=Math.max(0,Math.min(panes.length-1,next));
  clipToolsOpen=activeTab==1&&validSelection();refreshClipTools();
  for(int n=0;n<panes.length;n++)panes[n].setVisibility(n==activeTab?VISIBLE:GONE);
  dock.mark(activeTab);
  if(activeTab!=4)invalidateFast();else{
   if(monitorVideo&&!missingMixSource()){closeInline();monitorVideo=false;refreshMonitor();}
   checkFast();
  }
  if(jump){
   View target=panes[activeTab];
   post(()->target.requestRectangleOnScreen(new android.graphics.Rect(0,0,target.getWidth(),Math.min(target.getHeight(),px(390))),false));
  }
 }
 private void showFraming(int i){
  framing.setEnabled(i!=0);framing.setAlpha(i!=0?1f:.62f);exportPanel.framingReason.setVisibility(i==0?VISIBLE:GONE);
 }
 private StudioVisualizer.Settings cutVisualizer(){
  return (musicCuts.isEmpty()?visualizer:visualizer.noSpectrum()).timing(musicDelay);
 }
 private long trackOffset(int track){return track==0?musicDelay:extraTracks.get(track-1).offsetMs();}
 private long trackSourceLength(int track){return track==0?musicSourceMs:extraTracks.get(track-1).sourceMs();}
 private Uri trackSource(int track){return track==0?music:extraTracks.get(track-1).source();}
 private boolean validTrack(int track){return track>=0&&track<=extraTracks.size()&&(track!=0||music!=null);}
 private List<AudioCutTrack.Span> trackPieces(int track){
  if(!validTrack(track))return List.of();
  if(track>0)return extraTracks.get(track-1).cuts();
  if(!musicCuts.isEmpty())return musicCuts;
  long end=Math.min(musicSourceMs,projectLength()-TimelineDragPolicy.offset(projectLength(),musicDelay));
  return end<AudioCutTrack.MIN_MS?List.of():List.of(new AudioCutTrack.Span(0,end));
 }
 void showAudioLane(){
  if(clips.isEmpty()){
   timeline.post(()->timeline.requestRectangleOnScreen(new android.graphics.Rect(0,0,timeline.getWidth(),Math.min(timeline.getHeight(),px(290))),false));
   return;
  }
  refreshAudioLane();
  audioLane.post(()->audioLane.requestRectangleOnScreen(new android.graphics.Rect(0,0,audioLane.getWidth(),Math.min(audioLane.getHeight(),px(400))),false));
 }
 private void ensureTimelineMusic(){
  if(music==null||musicSourceMs!=0||!available(music)||music.equals(requestedTimelineMusic))return;
  Uri source=music;requestedTimelineMusic=source;
  int ticket=++timelineMusicTicket;String id=importProjectId();
  new Thread(()->{
   long length=0;
   try{AudioMetadata meta=AudioMetadata.read(home.getApplicationContext(),source);if(meta.audioTracks()==1&&meta.sample())length=meta.lengthUs()/1000;}
   catch(Exception ignored){}
   long result=length;
   home.runOnUiThread(()->{
    if(ticket!=timelineMusicTicket||home.isDestroyed()||!java.util.Objects.equals(id,importProjectId())||!source.equals(music))return;
    if(result>0){musicSourceMs=result;refreshAudioLane();}
   });
  },"andrik-timeline-music-info").start();
 }
 private void refreshAudioLane(){
  if(audioLane==null)return;
  if(clips.isEmpty()){audioLane.show(List.of(),List.of(List.of()),List.of(),List.of(),List.of(),0,0,0,-1,false);audioLane.extractions(0);audioLane.partMarkers(List.of());audioLane.rhythmMarkers(List.of());audioLane.zoomKeys(List.of());audioLane.videoArt(List.of(),-1,List.of());header.position(0,0);timeline.spectrum(null,-1);return;}
  long total=projectLength(),at=0;
  List<AudioCutLane.Span> videoRows=new ArrayList<>(),textRows=new ArrayList<>(),effectsRows=new ArrayList<>();
  List<List<AudioCutLane.Span>> audioRows=new ArrayList<>();
  var schedule=crossfadeClock();
  for(long length:schedule.visible()){
   int index=videoRows.size();
   String clipName=index<clips.size()?clips.get(index).sceneName:"";
   videoRows.add(new AudioCutLane.Span(at,at+length,clipName.isBlank()?"Клип "+(index+1):clipName));
   if(index<clips.size()){
    Segment clip=clips.get(index);
    if(clip.videoFx!=0)effectsRows.add(new AudioCutLane.Span(at,at+length,MontageVideoFxPolicy.name(clip.videoFx)));
    if(clip.mask.active())effectsRows.add(new AudioCutLane.Span(at,at+length,"Маска"));
   }
   at+=length;
  }
  for(var join:schedule.joins())effectsRows.add(new AudioCutLane.Span(join.startMs(),join.endMs(),"Наплыв"));
  int extractedRows=0;
  for(int track=0;track<=extraTracks.size();track++){
   boolean extracted=StudioPhotoProvider.isExtraction(home,trackSource(track));
   if(extracted)extractedRows|=1<<track;
   String name=extracted?"Извлечённый звук":track==0?"Музыка":"Аудио "+(track+1);
   List<AudioCutLane.Span> row=new ArrayList<>();
   List<AudioCutTrack.Span> pieces=trackPieces(track);
   at=!validTrack(track)?0:track==0?TimelineDragPolicy.offset(total,musicDelay):trackOffset(track);
   for(int index=0;index<pieces.size()&&at<total;index++){
    var span=pieces.get(index);long end=Math.min(total,at+span.durationMs());
    row.add(new AudioCutLane.Span(at,end,pieces.size()==1?name:"Фрагмент "+(index+1),span.from(),span.from()+end-at));at=end;
   }
   audioRows.add(row);
  }
  for(var cue:titles)if(cue.from()<total)textRows.add(new AudioCutLane.Span(cue.from(),Math.min(total,cue.to()),cue.text()));
  if(total>0&&cutVisualizer().rendering())effectsRows.add(new AudioCutLane.Span(0,total,"Анимация / спектр"));
  punchCache=punchPlan();
  if(!punchCache.hits().isEmpty())effectsRows.add(new AudioCutLane.Span(0,total,"Автоудар · "+punchCache.hits().size()));
  var effect=studioAudio.effect();
  if(effect!=null&&effect.offsetMs()<total){
   long end=Math.min(total,effect.offsetMs()+effect.endMs()-effect.startMs());
   effectsRows.add(new AudioCutLane.Span(effect.offsetMs(),end,"Звуковой эффект"));
  }
  if(audioTrack<0||audioTrack>=audioRows.size())audioTrack=0;
  if(!audioRows.get(audioTrack).isEmpty())audioPiece=Math.max(0,Math.min(audioPiece,audioRows.get(audioTrack).size()-1));
  else audioPiece=-1;
  audioCursor=Math.max(0,Math.min(total,audioCursor));header.position(audioCursor,total);
  audioLane.extractions(extractedRows);audioLane.monitorVideo(monitorVideo);
  audioLane.show(videoRows,audioRows,textRows,effectsRows,audioMarks,total,audioCursor,audioTrack,audioPiece,
   !loading()&&!home.film.busy);
  audioLane.partMarkers(placedParts());
  var rhythm=validTrack(audioTrack)?rhythmBank.getOrDefault(trackSource(audioTrack).toString(),List.of()):List.<Long>of();
  audioLane.rhythmMarkers(validTrack(audioTrack)?TimelineHits.place(rhythm,trackPieces(audioTrack),partOffset(audioTrack,total),total):List.of());
  refreshVideoArt();
  for(int track=0;track<=extraTracks.size();track++){
   var signal=validTrack(track)?laneWaves.get(trackSource(track)):null;
   audioLane.waveform(track,signal==null?null:signal.waveform());
  }
  showSpectrum(audioCursor);
  timer.removeCallbacks(wavesLater);timer.postDelayed(wavesLater,330);
 }
 private void refreshVideoArt(){
  if(audioLane==null)return;
  if(clips.isEmpty()){audioLane.show(List.of(),List.of(List.of()),List.of(),List.of(),List.of(),0,0,0,-1,false);audioLane.extractions(0);audioLane.partMarkers(List.of());audioLane.rhythmMarkers(List.of());audioLane.zoomKeys(List.of());audioLane.videoArt(List.of(),-1,List.of());header.position(0,0);timeline.spectrum(null,-1);return;}
  var clock=crossfadeClock();
  ArrayList<Bitmap> images=new ArrayList<>(clips.size());
  for(Segment clip:clips)images.add(thumbnails.get(clip.uri));
  var joins=new ArrayList<AudioCutLane.Join>();
  for(int i=1;i<clock.starts().size();i++){
   int incoming=i;long at=clock.starts().get(i);
   for(var overlap:clock.joins())if(overlap.outgoing()==i-1){at=overlap.startMs()+overlap.durationMs()/2;break;}
   var setting=clips.get(incoming).incoming;
   if(setting==null)setting=defaultTransition;
   joins.add(new AudioCutLane.Join(at,incoming,setting.enabled()));
  }
  audioLane.videoArt(images,selected,joins);
  var keyTimes=new ArrayList<AudioCutLane.ZoomKey>();
  for(int n=0;n<clock.starts().size();n++){
   Segment clip=clips.get(n);
   try{for(var k:clip.reframes)if(k.ms()>=clip.begin()&&k.ms()<=clip.end())
    keyTimes.add(new AudioCutLane.ZoomKey(clock.starts().get(n)+ClipRatePolicy.duration(k.ms()-clip.begin(),clip.rate),n));}
   catch(IllegalArgumentException ignored){}
  }
  audioLane.zoomKeys(keyTimes);
 }
 private void seekTimeline(long ms){
  audioCursor=ms;audioCursorActive=true;header.position(ms,projectLength());showSpectrum(ms);refreshKeyButton();
  if(inlinePreview!=null&&!inlinePreview.inlineFailed())inlinePreview.inlineSeek(ms);
  else schedulePoster();
 }
 private void showSpectrum(long ms){
  if(monitorVideo||!validTrack(audioTrack)){timeline.spectrum(null,-1);return;}
  var signal=laneWaves.get(trackSource(audioTrack));
  if(signal==null||signal.spectrum().rows()==0){timeline.spectrum(null,-1);return;}
  long at=ms-trackOffset(audioTrack);
  for(var piece:trackPieces(audioTrack)){
   if(at>=0&&at<piece.durationMs()){
    timeline.spectrum(signal.spectrum(),(int)((piece.from()+at)/SpectrumPolicy.STEP_MS));return;
   }
   if(at<0)break;
   at-=piece.durationMs();
  }
  timeline.spectrum(signal.spectrum(),-1);
 }
 private void posterGeometry(Segment clip){
  Segment first=clips.get(0);
  var plan=MontagePolicy.plan(1000,first.width,first.height,"0","1",aspect.getSelectedItemPosition(),
   first.turn,false,outputLimit(),framing.getSelectedItemPosition()==1);
  header.poster.geometry(plan.width(),plan.height(),clip.width,clip.height,clip.turn,plan.crop());
 }
 private ReframePolicy.Pose beginPreviewPinch(){
  if(!validSelection()||!studioIdle()||playable!=null)return null;
  Segment clip=clips.get(selected);
  if(!available(clip)||clip.sceneLocked){message(clip.sceneLocked?"Сначала разблокируй сцену.":"Исходник клипа недоступен.");return null;}
  var starts=crossfadeClock().starts();int visible=starts.size()-1;
  while(visible>0&&starts.get(visible)>audioCursor)--visible;
  long at=keyCursor(clip);
  if(visible!=selected||at<0){message("Коснись нужного фрагмента на видеодорожке, затем измени кадр двумя пальцами.");return null;}
  try{posterGeometry(clip);}catch(IllegalArgumentException ex){return null;}
  // A single key is a constant framing for the whole clip. Keep it constant
  // until the user deliberately adds another diamond for animation.
  var old=nearKey(clip,at);
  if(old==null&&clip.reframes.size()==1&&clip.reframes.get(0).ms()>=clip.begin()&&clip.reframes.get(0).ms()<=clip.end())old=clip.reframes.get(0);
  if(old==null&&clip.reframes.size()>=ReframePolicy.CAP){message("Все 8 ключевых кадров заняты. Поставь указатель на ромбик.");return null;}
  closeInline();
  // Refresh fallback now if the user pinches immediately after scrubbing to another fragment.
  buildPoster();
  pinchClip=clip;pinchOld=old;pinchAt=at;
  return old==null?ReframePolicy.at(clip.reframes,at):ReframePolicy.pose(old.zoom(),old.x(),old.y());
 }
 private void finishPreviewPinch(ReframePolicy.Key k){
  Segment clip=pinchClip;var old=pinchOld;pinchClip=null;pinchOld=null;
  if(clip==null)return;
  boolean same=canEditReframe(clip)&&studioIdle()&&!clip.sceneLocked&&keyCursor(clip)==pinchAt;
  if(k!=null&&same){
   long ms=old!=null?old.ms():pinchAt;
   var next=new ReframePolicy.Key(ms,k.zoom(),k.x(),k.y());
   var p=ReframePolicy.at(clip.reframes,ms);var q=ReframePolicy.pose(k.zoom(),k.x(),k.y());
   if(!next.equals(old)&&(Math.abs(p.scale()-q.scale())>.0001f||Math.abs(p.tx()-q.tx())>.0001f||Math.abs(p.ty()-q.ty())>.0001f)){
    var edited=ReframePolicy.edit(clip.reframes,old,next);
    checkpoint();clip.reframes=edited;refresh();persist();
   }
  }
  if(same){
   var p=ReframePolicy.at(clip.reframes,pinchAt);
   header.poster.pose(p);header.projectStatus.setText("Клип "+(selected+1)+" · масштаб "+Math.round(p.scale()*100)+"%");
  }else schedulePoster();
 }
 private void schedulePoster(){
  timer.removeCallbacks(posterLater);timer.postDelayed(posterLater,95);
 }
 private void buildPoster(){
  if(!isShown()||home.isDestroyed()||home.isFinishing()||inlinePreview!=null||playable!=null||clips.isEmpty()||home.film.busy)return;
  var schedule=crossfadeClock();var starts=schedule.starts();
  if(starts.size()!=clips.size())return;
  int i=0;
  for(int k=1;k<starts.size();k++){if(starts.get(k)>audioCursor)break;i=k;}
  Segment clip=clips.get(i);
  if(!available(clip))return;
  final long at;
  try{at=Math.max(clip.begin(),Math.min(clip.end()-1,clip.begin()+Math.round((audioCursor-starts.get(i))*clip.rate/100d)));}
  catch(IllegalArgumentException ex){return;}
  try{posterGeometry(clip);}catch(IllegalArgumentException ex){return;}
  header.poster.setSelected(i==selected&&!clip.sceneLocked);
  if(pinchClip==null)header.poster.pose(punchCache.pose(ReframePolicy.at(clip.reframes,at),audioCursor));
  // An undo checkpoint invalidates the request, not the current decoded picture.
  if(displayedPoster!=clip||header.poster.getDrawable()==null){
   header.showPoster(thumbnails.get(clip.uri));displayedPoster=clip;
  }
  if(clip==posterSegment&&Math.abs(at-posterTime)<65)return;
  if(posterWorking){if(clip!=posterSegment)++posterRequest;schedulePoster();return;}
  posterSegment=clip;posterTime=at;posterWorking=true;int ticket=++posterRequest;
  if(pinchClip==null)showMonitorStatus(i);
  var app=home.getApplicationContext();
  new Thread(()->{
   Bitmap picture=null;
   try(MediaMetadataRetriever r=new MediaMetadataRetriever()){
    r.setDataSource(app,clip.uri);
    int w=clip.width>=clip.height?480:270,h=clip.width>=clip.height?270:480;
    picture=r.getScaledFrameAtTime(at*1000,MediaMetadataRetriever.OPTION_CLOSEST,w,h);
   }catch(Exception|LinkageError ignored){}
   Bitmap found=picture;
   home.runOnUiThread(()->{
    posterWorking=false;
    if(ticket!=posterRequest||home.isDestroyed()||!isShown()||inlinePreview!=null||playable!=null)return;
    if(found!=null){header.showPoster(found);displayedPoster=clip;}
   });
  },"andrik-montage-frame").start();
 }
 private void loadNextWave(){
  if(!isShown()||home.isDestroyed()||home.isFinishing()||!studioIdle()||laneWaveCancel!=null||!home.powerReady())return;
  for(int n=0;n<=extraTracks.size();n++){
   if(!validTrack(n)||trackSourceLength(n)<=0)continue;
   Uri source=trackSource(n);
   if(laneWaves.get(source)==null&&!failedWaves.contains(source)&&available(source)){
    startLaneWave(n,false);return;
   }
  }
 }
 private List<String> partSourceKeys(){
  var keys=new ArrayList<String>();
  if(music!=null)keys.add(music.toString());
  for(var track:extraTracks)keys.add(track.source().toString());
  return keys;
 }
 private long partOffset(int track,long total){
  return track==0?TimelineDragPolicy.offset(total,musicDelay):trackOffset(track);
 }
 private List<AudioCutLane.PartMarker> placedParts(){
  long total=projectLength();
  var marks=new ArrayList<AudioCutLane.PartMarker>();
  for(int track=0;track<=extraTracks.size();track++){
   if(!validTrack(track))continue;
   List<PartMarkerBank.Mark> source=partBank.getOrDefault(trackSource(track).toString(),List.of());
   for(var item:PartMarkerBank.place(source,trackPieces(track),partOffset(track,total),total)){
    marks.add(new AudioCutLane.PartMarker(track,item.projectMs(),item.kind(),item.key()));
   }
  }
  marks.sort(java.util.Comparator.comparingLong(AudioCutLane.PartMarker::projectMs)
   .thenComparingInt(AudioCutLane.PartMarker::track).thenComparingInt(AudioCutLane.PartMarker::kind));
  return List.copyOf(marks);
 }
 private void openTimelineAutoMarks(int requested){
  if(!studioIdle()||partScan!=null)return;
  int row=validTrack(requested)?requested:music!=null?0:extraTracks.isEmpty()?-1:1;
  if(row<0){
   new AlertDialog.Builder(home).setTitle("Автометки: добавь звуковую дорожку")
    .setItems(new String[]{"Добавить аудио","Взять звук из клипа"},(d,which)->{
     if(which==0)home.pickTimelineAudio(0);else detachClipAudio();
    }).setNegativeButton("Отмена",null).show();
   return;
  }
  new AlertDialog.Builder(home).setTitle("Автометки · "+laneName(row))
   .setItems(new String[]{"Удары и акценты","Барабаны, гитара и вокал (в том числе возможный гроул)"},(d,which)->{
    if(which==0)findTimelineHits(row);else findPartsOnTrack(row);
   }).setNegativeButton("Отмена",null).show();
 }
 private List<MontagePunch.Piece> punchPieces(int track){
  if(!validTrack(track))return List.of();
  long total=projectLength(),offset=partOffset(track,total);
  List<AudioCutTrack.Span> cuts=track==0?musicCuts:extraTracks.get(track-1).cuts();
  return MontagePunch.pieces(total,offset,trackSourceLength(track),cuts,track==0&&cuts.isEmpty());
 }
 private boolean punchMatches(int track,MontagePunch.Analysis a){
  return a!=null&&validTrack(track)&&a.track()==track&&a.uri().equals(trackSource(track).toString())&&a.length()==trackSourceLength(track);
 }
 private boolean punchMuted(int track){return track==0?musicGain==0:extraTracks.get(track-1).gain()==0;}
 private List<MontageVideoPunch.Piece> videoPunchPieces(){return MontageVideoPunch.pieces(clips,crossfadeClock());}
 private boolean punchNeedsScan(){
  if(videoPunch!=null)return !MontageVideoPunch.covers(videoPunch,videoPunchPieces());
  if(punch==null||!validTrack(punch.track())||punchMuted(punch.track()))return false;
  if(!punchMatches(punch.track(),punch))return true;
  return !MontagePunch.covers(punch,punchPieces(punch.track()));
 }
 private MontagePunch.Plan punchPlan(){
  if(videoPunch!=null)return MontageVideoPunch.place(videoPunch,videoPunchPieces());
  if(punch==null||!punchMatches(punch.track(),punch)||punchMuted(punch.track()))return MontagePunch.Plan.NONE;
  return MontagePunch.place(punch,punchPieces(punch.track()));
 }
 private SeekBar punchSlider(LinearLayout box,String name,int min,int max,int value,String unit){
  TextView info=label(box,name+": "+value+unit,14,Home.SUBTLE);
  SeekBar bar=new SeekBar(home);bar.setContentDescription(name);bar.setMax(max-min);bar.setProgress(value-min);bar.setMinimumHeight(px(48));
  bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar s,int p,boolean user){info.setText(name+": "+(p+min)+unit);}
   public void onStartTrackingTouch(SeekBar s){}
   public void onStopTrackingTouch(SeekBar s){}
  });box.addView(bar,new LayoutParams(-1,-2));return bar;
 }
 private void showPunch(){showPunch(null);}
 private void showPunch(Integer requested){
  if(!studioIdle())return;
  if(clips.isEmpty()){message("Сначала добавь видеоклип.");return;}
  List<Integer> rows=new ArrayList<>();List<String> names=new ArrayList<>();
  rows.add(-1);names.add(clips.stream().anyMatch(c->c.audio)?"Звук из видео":"Звук из видео · нет аудио");
  for(int n=0;n<=extraTracks.size();n++)if(validTrack(n)){rows.add(n);names.add(laneName(n)+" · отдельная дорожка");}
  if(music==null||!extraAudioFull()){rows.add(-2);names.add("Выбрать отдельный аудиофайл…");}
  var settings=videoPunch!=null?videoPunch.settings():punch==null?MontagePunch.DEFAULT:punch.settings();
  LinearLayout box=MontageUi.column(home);box.setPadding(px(16),px(6),px(16),px(12));
  label(box,"Резкий зум на реальных акцентах выбранного звука. Тишина не вызывает зум.",14,Home.SUBTLE);
  if(punch!=null||videoPunch!=null)label(box,punchNeedsScan()?"Источник изменился: нужен повторный анализ.":"Акцентов в текущем монтаже: "+punchPlan().hits().size(),14,Home.ACCENT);
  label(box,"Источник звука",14,Home.SUBTLE);
  Spinner lane=new Spinner(home);lane.setContentDescription("Источник звука");lane.setAdapter(new ArrayAdapter<String>(home,android.R.layout.simple_spinner_dropdown_item,names));box.addView(lane);
  int selectedRow=rows.indexOf(requested!=null?requested:videoPunch!=null?-1:punch!=null?punch.track():clips.stream().anyMatch(c->c.audio)?-1:validTrack(audioTrack)?audioTrack:-2);lane.setSelection(Math.max(0,selectedRow));
  label(box,"Звук из видео читается напрямую из всех клипов со звуком, без добавления дорожки. Сам микс не меняется.",14,Home.SUBTLE);
  SeekBar strength=punchSlider(box,"Сила приближения",5,45,settings.strength(),"%");
  label(box,"Минимальный интервал между ударами",14,Home.SUBTLE);
  Spinner gap=new Spinner(home);gap.setAdapter(new ArrayAdapter<String>(home,android.R.layout.simple_spinner_dropdown_item,
   new String[]{"Очень часто · 0,18 с","Часто · 0,35 с","В ритм · 0,65 с","Редко · 1,2 с","Только отдельные акценты · 2 с"}));
  gap.setSelection(settings.gapIndex());box.addView(gap);
  SeekBar release=punchSlider(box,"Возврат к обычному кадру",100,800,settings.release()," мс");
  label(box,"На быстрых ударах возврат автоматически сокращается. Субтитры не масштабируются.",14,Home.SUBTLE);
  ScrollView scroll=new ScrollView(home);scroll.addView(box);
  AlertDialog d=new AlertDialog.Builder(home).setTitle("Автоудар").setView(scroll).setNegativeButton("Отмена",null)
   .setNeutralButton("Выключить",(dialog,w)->{if(studioIdle()&&(punch!=null||videoPunch!=null)){releasePreview();checkpoint();punch=null;videoPunch=null;refresh();persist();message("Автоудар выключен.");}})
   .setPositiveButton("Применить",null).create();
  d.show();d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   if(!studioIdle())return;int track=rows.get(lane.getSelectedItemPosition());
   var next=new MontagePunch.Settings(5+strength.getProgress(),gap.getSelectedItemPosition(),100+release.getProgress());
   if(track==-2){
    d.dismiss();home.pickPunchAudio(music!=null);return;
   }
   if(track==-1){
    var pieces=videoPunchPieces();
    if(pieces.isEmpty()){message("Нет читаемого звука видео. Выбери отдельную дорожку или видео со звуком.");return;}
    if(pieces.stream().anyMatch(p->!available(Uri.parse(p.uri())))){message("Исходный видеофайл недоступен.");return;}
    d.dismiss();
    if(MontageVideoPunch.covers(videoPunch,pieces)){
     releasePreview();checkpoint();videoPunch=videoPunch.withSettings(next);punch=null;refresh();persist();message("Автоудар · "+punchPlan().hits().size()+" акцентов.");return;
    }
    analyzeVideoPunch(pieces,next);return;
   }
   var pieces=punchPieces(track);
   if(pieces.isEmpty()||punchMuted(track)){message("Выбери звучащую дорожку в пределах видео.");return;}
   if(!available(trackSource(track))){message("Музыкальный файл недоступен.");return;}
   d.dismiss();
   if(punchMatches(track,punch)&&MontagePunch.covers(punch,pieces)){
    releasePreview();checkpoint();punch=punch.withSettings(next);videoPunch=null;refresh();persist();message("Автоудар · "+punchPlan().hits().size()+" акцентов.");return;
   }
   analyzePunch(track,pieces,next);
  });
 }
 private void analyzeVideoPunch(List<MontageVideoPunch.Piece> pieces,MontagePunch.Settings settings){
  if(!studioIdle()||!home.powerReady())return;
  releasePreview();cancelAccents();clearLaneWave();
  var token=new java.util.concurrent.atomic.AtomicBoolean();partScan=token;
  String project=importProjectId();int generation=home.generation;
  var dialog=new AlertDialog.Builder(home).setTitle("Автоудар · звук видео").setMessage("Ищу реальные ударные акценты…")
   .setNegativeButton("Остановить",(d,w)->cancelPartScan()).create();
  partProgress=dialog;dialog.setOnCancelListener(d->cancelPartScan());dialog.show();refresh();
  new Thread(()->{
   MontageVideoPunch.Analysis result=null;String error=null;
   try{result=MontageVideoPunch.scan(home.getApplicationContext(),pieces,settings,token::get,
    percent->home.runOnUiThread(()->{if(partScan==token)dialog.setMessage("Ищу акценты в видео · "+percent+"%");}));}
   catch(Exception|LinkageError failure){error=failure.getMessage();}
   var ready=result;var failure=error;
   home.runOnUiThread(()->{
    if(partScan!=token)return;
    partScan=null;partProgress=null;dialog.dismiss();
    if(token.get()||home.isDestroyed()||home.isFinishing()||generation!=home.generation||!java.util.Objects.equals(project,importProjectId())||!pieces.equals(videoPunchPieces())){refresh();return;}
    if(ready==null){refresh();message(failure==null?"Анализ звука видео не завершён.":failure);return;}
    checkpoint();videoPunch=ready;punch=null;refresh();persist();
    message(punchPlan().hits().isEmpty()?"Уверенные акценты не найдены: зум не добавлен.":"Автоудар · "+punchPlan().hits().size()+" акцентов. Нажми ▶ для предпросмотра.");
   });
  },"andrik-video-punch").start();
 }
 private void analyzePunch(int track,List<MontagePunch.Piece> pieces,MontagePunch.Settings settings){
  if(!studioIdle()||!home.powerReady())return;
  Uri source=trackSource(track);long length=trackSourceLength(track);
  var ranges=MontagePunch.coverage(pieces);
  releasePreview();cancelAccents();clearLaneWave();
  var token=new java.util.concurrent.atomic.AtomicBoolean();partScan=token;
  String project=importProjectId();int generation=home.generation;
  var dialog=new AlertDialog.Builder(home).setTitle("Автоудар · анализ музыки").setMessage("Ищу реальные ударные акценты…")
   .setNegativeButton("Остановить",(d,w)->cancelPartScan()).create();
  partProgress=dialog;dialog.setOnCancelListener(d->cancelPartScan());dialog.show();refresh();
  new Thread(()->{
   MontagePunch.Analysis result=null;String error=null;
   try{result=MontagePunchScan.scan(home.getApplicationContext(),source,track,length,ranges,settings,token::get,
    percent->home.runOnUiThread(()->{if(partScan==token)dialog.setMessage("Ищу акценты · "+percent+"%");}));}
   catch(Exception|LinkageError failure){error=failure.getMessage();}
   var ready=result;var failure=error;
   home.runOnUiThread(()->{
    if(partScan!=token)return;
    partScan=null;partProgress=null;dialog.dismiss();
    if(token.get()||home.isDestroyed()||home.isFinishing()||generation!=home.generation||!java.util.Objects.equals(project,importProjectId())||!validTrack(track)||!source.equals(trackSource(track))){refresh();return;}
    if(ready==null){refresh();message(failure==null?"Анализ музыки не завершён.":failure);return;}
    checkpoint();punch=ready;videoPunch=null;refresh();persist();message(punchPlan().hits().isEmpty()?"Уверенные акценты не найдены: зум не добавлен.":"Автоудар · "+punchPlan().hits().size()+" акцентов. Нажми ▶ для предпросмотра.");
   });
  },"andrik-montage-punch").start();
 }
 private void findTimelineHits(int track){
  if(!studioIdle()||partScan!=null||!validTrack(track)||!home.powerReady())return;
  Uri source=trackSource(track);
  if(!available(source)){message("Аудиофайл недоступен. Выбери его заново.");return;}
  List<AudioCutTrack.Span> spans=trackPieces(track);
  long limit=spans.stream().mapToLong(AudioCutTrack.Span::to).max().orElse(0);
  if(limit<=0){message("На шкале пока нет звучащих фрагментов этой дорожки.");return;}
  if(spans.stream().allMatch(span->span.from()>=MontagePolicy.MAX_MS)){
   message("Автометки ударов анализируют первые 10 минут исходной дорожки.");return;
  }
  releasePreview();cancelAccents();clearLaneWave();
  var token=new java.util.concurrent.atomic.AtomicBoolean();
  String project=importProjectId();int generation=home.generation;
  var dialog=new AlertDialog.Builder(home).setTitle("Ищу удары и акценты")
   .setMessage("Автометки появятся на шкале. Монтаж сам не изменится.")
   .setNegativeButton("Остановить",(d,i)->cancelPartScan()).create();
  partScan=token;partProgress=dialog;dialog.setOnCancelListener(d->cancelPartScan());dialog.show();refresh();
  new Thread(()->{
   ClipAudioQuality.Result checked=null;
   try{checked=ClipAudioQuality.accents(home.getApplicationContext(),source,Math.min(limit,MontagePolicy.MAX_MS),token::get);}
   catch(Exception|LinkageError ignored){}
   var found=checked;
   home.runOnUiThread(()->{
    if(partScan!=token)return;
    partScan=null;partProgress=null;dialog.dismiss();
    if(token.get()||home.isDestroyed()||home.isFinishing()||generation!=home.generation||
       !java.util.Objects.equals(project,importProjectId())||!validTrack(track)||!source.equals(trackSource(track))){refresh();return;}
    if(found==null||!found.trackPresent()){refresh();message("Не удалось прочитать аудиодорожку.");return;}
    String key=source.toString();
    var next=new ArrayList<>(found.accents());
    if(!found.complete())next.addAll(rhythmBank.getOrDefault(key,List.of()));
    var marks=AccentPolicy.ordered(next);
    if(!marks.equals(rhythmBank.getOrDefault(key,List.of()))){
     checkpoint();rhythmBank.keySet().retainAll(partSourceKeys());
     if(marks.isEmpty())rhythmBank.remove(key);else rhythmBank.put(key,marks);
     persist();
    }
    audioTrack=track;refresh();showAudioLane();
    int count=TimelineHits.place(marks,trackPieces(track),partOffset(track,projectLength()),projectLength()).size();
    message(count>0?(found.complete()?"Ударов на шкале: ":"Частичный анализ. Ударов на шкале: ")+count+".":"В видимых фрагментах уверенных ударов не найдено.");
   });
  },"andrik-timeline-hits").start();
 }
 private void findPartsOnTrack(int requestedTrack){
  if(partScan!=null)return;
  if(clips.isEmpty()){message("Сначала добавь видеоклипы на таймлайн.");return;}
  if(!studioIdle()||home.reading||!home.powerReady())return;
  int track=validTrack(requestedTrack)?requestedTrack:music!=null?0:extraTracks.isEmpty()?-1:1;
  if(track<0){message("Сначала выбери песню во вкладке «Звук».");return;}
  Uri source=trackSource(track);
  if(!available(source)){message("Аудиофайл недоступен. Выбери его заново.");return;}
  long total=projectLength();
  if(total<350||total>MontagePolicy.MAX_MS){message("Проверь длительность проекта.");return;}
  List<AudioCutTrack.Span> cuts=List.copyOf(trackPieces(track));
  long offset=partOffset(track,total);String project=importProjectId();int generation=home.generation;
  if(offset>=total){message("Эта дорожка начинается за последним видеоклипом.");return;}
  releasePreview();cancelAccents();clearLaneWave();
  var canceled=new java.util.concurrent.atomic.AtomicBoolean();
  partScan=canceled;
  var box=MontageUi.column(home);box.setPadding(px(18),px(6),px(18),px(14));
  label(box,"На телефоне, без отправки аудио в интернет. Ищу возможные вступления партий, а не отдельные стемы.",14,Home.SUBTLE);
  var bar=new ProgressBar(home,null,android.R.attr.progressBarStyleHorizontal);
  bar.setMax(100);bar.setIndeterminate(true);box.addView(bar,new LinearLayout.LayoutParams(-1,-2));
  var percent=label(box,"Открываю дорожку…",14,Home.ACCENT);
  AlertDialog progress=new AlertDialog.Builder(home).setTitle("Автометки: "+laneName(track))
   .setView(box).setNegativeButton("Остановить",(dialog,which)->cancelPartScan()).create();
  partProgress=progress;
  progress.setOnCancelListener(dialog->cancelPartScan());progress.show();
  refresh();
  new Thread(()->{
   PartMarkerAnalysis.Result ready=null;String error=null;long sourceLength=0;
   try{
    AudioMetadata m=AudioMetadata.read(home.getApplicationContext(),source);
    sourceLength=m.lengthUs()/1000;
    if(m.audioTracks()!=1||!m.sample()||sourceLength<950)throw new java.io.IOException("Нужен читаемый файл с одной звуковой дорожкой.");
    List<AudioCutTrack.Span> selected=cuts;
    if(selected.isEmpty()&&track==0){
     long end=Math.min(sourceLength,total-offset);
     if(end>=AudioCutTrack.MIN_MS)selected=List.of(new AudioCutTrack.Span(0,end));
    }
    List<PartMarkerBank.Range> ranges=PartMarkerBank.visibleSource(selected,offset,total);
    if(ranges.isEmpty())throw new java.io.IOException("На шкале нет звучащих фрагментов этой дорожки.");
    ready=PartMarkerAnalysis.scan(home.getApplicationContext(),source,ranges,canceled::get,pct->
     home.runOnUiThread(()->{
      if(partScan==canceled&&!canceled.get()){bar.setIndeterminate(false);bar.setProgress(pct);percent.setText("Размечено: "+pct+" %");}
     }));
   }catch(Exception|LinkageError failure){
    error=failure instanceof java.io.IOException&&failure.getMessage()!=null?failure.getMessage():"Не удалось запустить локальный анализ дорожки.";
   }
   PartMarkerAnalysis.Result result=ready;String problem=error;long duration=sourceLength;
   home.runOnUiThread(()->{
    if(partScan!=canceled)return;
    partScan=null;partProgress=null;progress.dismiss();
    if(home.isDestroyed()||home.isFinishing()||canceled.get()||generation!=home.generation||
       !java.util.Objects.equals(project,importProjectId())||!validTrack(track)||!source.equals(trackSource(track))){refresh();return;}
    if(result==null){refresh();message(problem);return;}
    if(track==0&&musicSourceMs==0)musicSourceMs=duration;
    var detected=new ArrayList<>(result.marks());
    if(framesMissing(result)){
     // Do not discard earlier verified suggestions when a new pass runs out of budget.
     detected.addAll(partBank.getOrDefault(source.toString(),List.of()));
    }
    var next=PartMarkerBank.replace(partBank,source.toString(),detected,partSourceKeys());
    if(!next.equals(partBank)){checkpoint();partBank=next;persist();}
    audioTrack=track;refresh();showAudioLane();
    int count=(int)placedParts().stream().filter(mark->mark.track()==track).count();
    if(result.partial()&&result.windows()==0){message("Анализ остановлен до первого результата. Предыдущие метки сохранены.");return;}
    message(count==0?(result.partial()?"В проверенном фрагменте уверенных вступлений нет.":"Уверенных вступлений не найдено. Для плотного микса попробуй ручные метки."):
     (result.partial()?"Частичный анализ: ":"Найдено подсказок: ")+count+". Нажми метку на дорожке.");
   });
  },"andrik-part-markers").start();
 }
 private static boolean framesMissing(PartMarkerAnalysis.Result result){return result.partial()||result.windows()==0;}
 void cancelPartScan(){
  if(partScan==null)return;
  partScan.set(true);partScan=null;
  AlertDialog dialog=partProgress;partProgress=null;
  if(dialog!=null)dialog.dismiss();
  if(!restoring&&!home.isFinishing()&&!home.isDestroyed())refresh();
 }
 private String laneName(int track){
  if(validTrack(track)&&StudioPhotoProvider.isExtraction(home,trackSource(track)))return "WAV "+(track+1);
  return track==0?"Музыка 1":"Звук "+(track+1);
 }
 private void showPartList(){
  if(!studioIdle())return;
  var marks=placedParts();
  if(marks.isEmpty()){message("Сначала нажми «Автометки партий» на аудиодорожке.");return;}
  String[] rows=marks.stream().map(m->MontagePolicy.clock(m.projectMs())+" · "+PartMarkerBank.title(m.kind())+
   " · "+laneName(m.track())).toArray(String[]::new);
  new AlertDialog.Builder(home).setTitle("Подсказки для смены плана").setItems(rows,(dialog,which)->{
   if(which>=0&&which<marks.size())showPartMarker(marks.get(which));
  }).setNegativeButton("Закрыть",null).show();
 }
 private void showPartMarker(AudioCutLane.PartMarker marker){
  if(!studioIdle()||!validTrack(marker.track())||!placedParts().contains(marker))return;
  String key=trackSource(marker.track()).toString();
  audioCursor=marker.projectMs();audioCursorActive=true;audioLane.position(audioCursor);
  new AlertDialog.Builder(home).setTitle(MontagePolicy.clock(marker.projectMs())+" · "+PartMarkerBank.title(marker.kind()))
   .setMessage(PartMarkerBank.cue(marker.kind())+"\n\nЭто приблизительная подсказка по миксу. Проверь момент на слух.")
   .setPositiveButton("Разрезать видео здесь",(d,w)->splitVideoAtPart(marker))
   .setNeutralButton("Убрать метку",(d,w)->{
    if(!studioIdle()||!validTrack(marker.track())||!key.equals(trackSource(marker.track()).toString())||!placedParts().contains(marker))return;
    var sourceMarks=new ArrayList<>(partBank.getOrDefault(key,List.of()));
    if(marker.key()<0||marker.key()>=sourceMarks.size())return;
    sourceMarks.remove(marker.key());
    checkpoint();partBank=PartMarkerBank.replace(partBank,key,sourceMarks,partSourceKeys());refreshAudioLane();persist();
   }).setNegativeButton("Закрыть",null).show();
 }
 private void splitVideoAtPart(AudioCutLane.PartMarker marker){
  if(!studioIdle()||!placedParts().contains(marker))return;
  splitVideoOnTimeline(marker.projectMs());
 }
 private void splitVideoOnTimeline(long projectMs){
  if(!studioIdle())return;
  if(full()){message("В проекте уже 12 клипов. Убери один, чтобы разделить другой.");return;}
  var clock=crossfadeClock();
  if(clock.inOverlap(projectMs)){message("Указатель внутри наплыва. Выбери точку до или после перекрытия.");return;}
  var pos=AccentPolicy.locate(clock.visible(),projectMs);
  if(pos==null||pos.clip()<0||pos.clip()>=clips.size()){message("Поставь указатель внутри видеофрагмента.");return;}
  var clip=clips.get(pos.clip());
  try{
   long at=clip.begin()+ClipRatePolicy.sourceOffset(pos.offset(),clip.rate);
   if(!MontagePolicy.canSplit(clip.begin(),at,clip.end())||!ClipRatePolicy.valid(at-clip.begin(),clip.rate)||
      !ClipRatePolicy.valid(clip.end()-at,clip.rate)){
    message("Сдвинь указатель дальше от края клипа.");return;
   }
   audioCursor=projectMs;audioCursorActive=true;selected=pos.clip();
   splitAt(at,"Видео разрезано. Нажми значок на стыке, чтобы выбрать переход.");
  }catch(IllegalArgumentException ex){message("Проверь границы клипа.");}
 }
 private void storeAudio(int track,List<AudioCutTrack.Span> next,int cursor){
  if(!allowIndependentEdit(track))return;
  checkpoint();releasePreview();cancelAccents();monitorVideo=false;
  if(track==0)musicCuts=List.copyOf(next);
  else {
   var list=new ArrayList<>(extraTracks);list.set(track-1,list.get(track-1).withCuts(next));extraTracks=List.copyOf(list);
  }
  audioTrack=track;audioPiece=cursor;
  updateMusic();refresh();persist();
 }
 private void editAudio(int track,int index,java.util.function.UnaryOperator<List<AudioCutTrack.Span>> change,int cursor){
  if(!studioIdle()||!validTrack(track)||!allowIndependentEdit(track))return;
  var old=trackPieces(track);
  if(index<0||index>=old.size())return;
  try{
   var next=change.apply(old);
   if(next.equals(old))return;
   AudioCutTrack.validate(next,trackSourceLength(track));
   storeAudio(track,next,cursor);
  }catch(IllegalArgumentException ex){message(ex.getMessage()==null?"Проверь границы аудиофрагмента.":ex.getMessage());}
 }
 private void splitAudio(int track,long ms){
  if(!validTrack(track))return;
  long at=track==0?TimelineDragPolicy.offset(projectLength(),musicDelay):trackOffset(track);
  var list=trackPieces(track);
  for(int i=0;i<list.size();i++){
   var piece=list.get(i);long end=at+piece.durationMs();
   if(ms>=at&&ms<end){
    int index=i;long source=piece.from()+ms-at;
    editAudio(track,index,old->AudioCutTrack.split(old,index,source),index+1);return;
   }
   at=end;
  }
  message("Поставь указатель внутри аудиофрагмента.");
 }
 private void deleteAudio(int track,int index){
  if(!validTrack(track)||!studioIdle())return;
  var pieces=trackPieces(track);
  if(index<0||index>=pieces.size())return;
  if(pieces.size()>1){editAudio(track,index,old->AudioCutTrack.delete(old,index),Math.max(0,index-1));return;}
  if(track==0){removeMusic();return;}
  checkpoint();releasePreview();monitorVideo=false;removeTrack(track);
  updateMusic();rebuildEdit();refresh();persist();
 }
 private void addAudioMark(long ms){
  if(!studioIdle()||ms<0||ms>=projectLength()||audioMarks.contains(ms))return;
  if(audioMarks.size()>=AccentPolicy.CAP){message("На шкале уже 64 метки.");return;}
  checkpoint();
  var marks=new ArrayList<>(audioMarks);marks.add(ms);audioMarks=AccentPolicy.ordered(marks);refreshAudioLane();persist();
 }
 private void removeAudioMark(){
  if(!studioIdle()||!audioMarks.contains(audioCursor)){message("Сначала поставь указатель на метку.");return;}
  checkpoint();var updated=new ArrayList<>(audioMarks);updated.remove(Long.valueOf(audioCursor));
  audioMarks=List.copyOf(updated);refreshAudioLane();persist();
 }
 private void splitAtAudioMarks(){
  int track=audioTrack;
  if(!studioIdle()||!validTrack(track)){message("Сначала выбери аудиодорожку.");return;}
  if(!allowIndependentEdit(track))return;
  var original=trackPieces(track);
  if(original.isEmpty()||audioMarks.isEmpty()){message("Поставь метки внутри выбранной дорожки.");return;}
  List<AudioCutTrack.Span> cut=original;
  long total=projectLength(),start=track==0?TimelineDragPolicy.offset(total,musicDelay):trackOffset(track);
  try{
   for(long mark:audioMarks){
    if(mark>=total)break;
    long at=start;
    for(int i=0;i<cut.size();i++){
     var span=cut.get(i);long end=at+span.durationMs();
     if(mark-at>=AudioCutTrack.MIN_MS&&end-mark>=AudioCutTrack.MIN_MS){
      cut=AudioCutTrack.split(cut,i,span.from()+mark-at);break;
     }
     at=end;
    }
   }
   if(cut.equals(original)){message("Нет меток внутри фрагментов, отступи от края минимум на 0,1 с.");return;}
   storeAudio(track,cut,Math.max(0,audioPiece));message("Разделено по меткам: "+(cut.size()-original.size())+".");
  }catch(IllegalArgumentException ex){message(ex.getMessage()==null?"Не удалось разделить по меткам.":ex.getMessage());}
 }
 private void trimAudio(int track,int index){
  if(!validTrack(track)||!studioIdle()||!allowIndependentEdit(track))return;
  var original=trackPieces(track);
  if(index<0||index>=original.size())return;
  var span=original.get(index);
  ScrollView scroll=new ScrollView(home);LinearLayout box=MontageUi.column(home);scroll.addView(box);
  box.setPadding(px(16),px(6),px(16),px(10));
  label(box,"Границы в исходном аудиофайле. Можно вернуть обрезанный звук, если он ещё есть в исходнике.",14,Home.SUBTLE);
  EditText from=titleNumber(box,"Начало, с",span.from()),to=titleNumber(box,"Конец, с",span.to());
  EditText offset=track==0?null:titleNumber(box,"Старт дорожки в проекте, с",trackOffset(track));
  EditText gain=track==0?null:sceneInput(box,"Громкость, %",Integer.toString(extraTracks.get(track-1).gain()),3,false);
  TextView error=label(box,"",14,0xffffd6aa);
  AlertDialog d=new AlertDialog.Builder(home).setTitle("Обрезать аудио").setView(scroll).setNegativeButton("Отмена",null).setPositiveButton("Применить",null).show();
  d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   if(!studioIdle()||!validTrack(track)||!original.equals(trackPieces(track))){d.dismiss();return;}
   try{
    long a=MontagePolicy.milliseconds(from.getText().toString()),b=MontagePolicy.milliseconds(to.getText().toString());
    var next=AudioCutTrack.trim(original,index,a,b,trackSourceLength(track));
    if(track==0){if(!next.equals(original))storeAudio(track,next,index);}
    else {
     long at=MontagePolicy.milliseconds(offset.getText().toString());int volume=Integer.parseInt(gain.getText().toString().strip());
     if(at>=projectLength()||volume<0||volume>100)throw new IllegalArgumentException("Проверь начало дорожки и громкость от 0 до 100%.");
     var before=extraTracks.get(track-1);var after=before.withCuts(next).withOffset(at).withGain(volume);
     if(!before.equals(after)){
      checkpoint();releasePreview();monitorVideo=false;
      var list=new ArrayList<>(extraTracks);list.set(track-1,after);extraTracks=List.copyOf(list);
      audioTrack=track;audioPiece=index;refresh();persist();
     }
    }
    d.dismiss();
   }catch(IllegalArgumentException bad){error.setText(bad.getMessage()==null?"Проверь секунды и границы.":bad.getMessage());}
  });
 }
 boolean extraAudioFull(){return extraTracks.size()>=ExtraAudioTracks.CAP;}
 void addExtraAudio(Uri source){addExtraAudio(source,false);}
 void addExtraAudio(Uri source,boolean reopenPunch){
  if(!studioIdle()||extraAudioFull())return;
  int ticket=++audioReadTicket;String project=importProjectId();
  message("Проверяю аудиофайл…");
  new Thread(()->{
   AudioMetadata checked=null;
   try{checked=AudioMetadata.read(home.getApplicationContext(),source);}catch(Exception ignored){}
   AudioMetadata meta=checked;
   home.runOnUiThread(()->{
    if(ticket!=audioReadTicket||!studioIdle()||!java.util.Objects.equals(project,importProjectId())||extraAudioFull())return;
    if(meta==null||meta.audioTracks()!=1||!meta.sample()||meta.lengthUs()/1000<350||meta.rate()<8000||meta.rate()>96000||meta.channels()<1||meta.channels()>2){
     message("Нужен читаемый аудиофайл с одной моно- или стереодорожкой.");return;
    }
    ExtraAudioTracks.Track imported;
    try{imported=ExtraAudioTracks.Track.fromFile(source,meta.lengthUs()/1000);}
    catch(IllegalArgumentException ex){message("Файл не подходит для дополнительной дорожки.");return;}
    if(!folderReadable(source))try{
     home.getContentResolver().takePersistableUriPermission(source,Intent.FLAG_GRANT_READ_URI_PERMISSION);
     readable.add(source.toString());
    }catch(SecurityException inaccessible){message("Файл нельзя открывать повторно. Сохрани аудио на телефон и выбери через «Файлы».");return;}
    checkpoint();releasePreview();clearLaneWave();monitorVideo=false;
    var next=new ArrayList<>(extraTracks);next.add(imported);extraTracks=List.copyOf(next);
    audioTrack=extraTracks.size();audioPiece=0;refresh();persist();message("");showAudioLane();if(reopenPunch)showPunch(audioTrack);
   });
  },"andrik-audio-library").start();
 }
 private void detachClipAudio(){
  if(!studioIdle()||!validSelection())return;
  Segment clip=clips.get(selected);
  if(!available(clip.uri)||clip.rate!=100){message("Выбери доступный клип со звуком и скоростью 1×.");return;}
  if(clip.detached!=null&&hasTrack(clip.detached)){message("Звук этого клипа уже извлечён. Для прослушивания нажми «Микс».");return;}
  if(music!=null&&extraAudioFull()){message("Все звуковые дорожки заняты. Освободи одну дорожку.");return;}
  final long from,to,at;
  int index=selected;
  try{
   var schedule=crossfadeClock();
   if(schedule.starts().size()!=clips.size())throw new IllegalArgumentException();
   from=clip.begin();to=clip.end();at=schedule.starts().get(index);
  }catch(IllegalArgumentException bad){message("Проверь границы клипа.");return;}
  if(!home.powerReady())return;
  releasePreview();cancelAccents();clearLaneWave();
  var token=new java.util.concurrent.atomic.AtomicBoolean();partScan=token;
  String project=importProjectId();int generation=home.generation;
  var dialog=new AlertDialog.Builder(home).setTitle("Извлечь звук из видео").setMessage("Создаю отдельную аудиодорожку WAV…")
   .setNegativeButton("Остановить",(d,w)->cancelPartScan()).create();
  partProgress=dialog;dialog.setOnCancelListener(d->cancelPartScan());dialog.show();refresh();
  new Thread(()->{
   ClipAudioExtract.Result result=null;String error=null;
   try{result=ClipAudioExtract.extract(home.getApplicationContext(),clip.uri,from,to,token::get,
    percent->home.runOnUiThread(()->{if(partScan==token)dialog.setMessage("Извлекаю звук · "+percent+"%");}));}
   catch(Exception|LinkageError failure){error=failure.getMessage();}
   var ready=result;var failure=error;
   home.runOnUiThread(()->{
    if(partScan!=token){if(ready!=null)ready.file().delete();return;}
    partScan=null;partProgress=null;dialog.dismiss();
    if(token.get()||home.isDestroyed()||home.isFinishing()||generation!=home.generation||!java.util.Objects.equals(project,importProjectId())
       ||index>=clips.size()||clips.get(index)!=clip||clip.rate!=100){
     if(ready!=null)ready.file().delete();refresh();return;
    }
    if(ready==null){refresh();message(failure==null?"Не удалось извлечь звук из видео.":failure);return;}
    try{
     if(clip.begin()!=from||clip.end()!=to||crossfadeClock().starts().get(index)!=at)throw new IllegalArgumentException();
     attachExtractedAudio(clip,at,ready);
    }catch(IllegalArgumentException bad){ready.file().delete();refresh();message("Проект изменился. Повтори извлечение звука.");}
   });
  },"andrik-detach-audio").start();
 }
 // Only commit after a complete, validated local WAV exists. No duplicate original audio.
 private void attachExtractedAudio(Segment clip,long at,ClipAudioExtract.Result extracted){
  if(music!=null&&extraAudioFull())throw new IllegalArgumentException();
  var cuts=AudioCutTrack.single(extracted.lengthMs());
  int gain=clip.gain==0?100:clip.gain;
  var extra=music==null?null:new ExtraAudioTracks.Track(extracted.uri(),extracted.lengthMs(),at,gain,cuts);
  checkpoint();releasePreview();clearLaneWave();
  if(extra==null){
   resetAccents();music=extracted.uri();musicSourceMs=extracted.lengthMs();musicDelay=at;musicCuts=cuts;
   musicGain=gain;mixOriginal=true;audioTrack=0;
  }else{
   var next=new ArrayList<>(extraTracks);next.add(extra);extraTracks=List.copyOf(next);audioTrack=extraTracks.size();
  }
  audioPiece=0;monitorVideo=false;
  linkedAudio.put(extracted.uri().toString(),new LinkedClipAudio.Binding(clip.clipId,clip.uri.toString(),clip.begin(),clip.begin()+extracted.lengthMs(),clip.mute));
  clip.detached=extracted.uri();clip.mutedByDetach=!clip.mute;clip.mute=true;
  updateMusic();rebuildEdit();refresh();persist();
  message("Звук извлечён на "+laneName(audioTrack)+". Исходный клип не изменён.");showAudioLane();
 }
 private void clearLaneWave(){
  if(laneWaveCancel!=null){laneWaveCancel.set(true);laneWaveCancel=null;}
  if(audioLane!=null&&laneWaveTrack>=0)audioLane.waveform(laneWaveTrack,(MusicWavePolicy.Envelope)null);
  laneWaveTrack=-1;
 }
 private void scanLaneWave(int track){startLaneWave(track,true);}
 private void startLaneWave(int track,boolean explicit){
  if(laneWaveCancel!=null)return;
  if(!studioIdle()||!validTrack(track)||!home.powerReady())return;
  Uri source=trackSource(track);
  if(source==null||!available(source))return;
  if(laneWaves.get(source)!=null){audioLane.waveform(track,laneWaves.get(source).waveform());showSpectrum(audioCursor);return;}
  var token=new java.util.concurrent.atomic.AtomicBoolean();laneWaveCancel=token;
  if(explicit)message("Строю волну исходной дорожки…");
  long length=trackSourceLength(track);
  new Thread(()->{
   ClipAudioQuality.TimelineSignal checked=null;
   try{checked=ClipAudioQuality.timelineSignal(home.getApplicationContext(),source,Math.min(MontagePolicy.MAX_MS,length),token::get);}
   catch(Exception|LinkageError ignored){}
   ClipAudioQuality.TimelineSignal result=checked;
   home.runOnUiThread(()->{
    if(laneWaveCancel!=token||token.get())return;
    laneWaveCancel=null;
    if(!validTrack(track)||!source.equals(trackSource(track))||home.isDestroyed())return;
    if(result==null||result.waveform()==null){
     if(failedWaves.size()<24)failedWaves.add(source);
     if(explicit)message("Не удалось построить волну.");
    }else{
     laneWaves.put(source,result);laneWaveTrack=track;audioLane.waveform(track,result.waveform());showSpectrum(audioCursor);
     if(explicit)message("");
    }
    timer.removeCallbacks(wavesLater);timer.postDelayed(wavesLater,190);
   });
  },"andrik-timeline-wave").start();
 }
 private static String transitionName(MontageTransitions.Settings t){
  String[] names=MontageTransitions.labels();
  return names[Math.max(0,Math.min(names.length-1,t.style()))];
 }
 private void showEffectTools(){
  if(!studioIdle())return;
  new AlertDialog.Builder(home).setTitle("Эффекты монтажа")
   .setItems(new String[]{"Видеоэффекты клипа","Переходы между клипами","Появление и уход клипа","Анимация поверх видео","Звуковой эффект"},(dialog,which)->{
    if(which==0){
     if(validSelection())showVideoEffects(clips.get(selected));
     else message("Добавь видео и выбери клип на таймлайне.");
    }else if(which==1)showTransitions();
    else if(which==2){
     if(validSelection())showClipMotion(clips.get(selected));else message("Выбери клип на таймлайне.");
    }else if(which==3)configureAtmosphere();
    else chooseEffect();
   }).setNegativeButton("Закрыть",null).show();
 }
 void showMask(Segment clip){
  if(!studioIdle()||!clips.contains(clip))return;
  final long at;
  final float ratio;
  final boolean crop=aspect.getSelectedItemPosition()!=MontagePolicy.FIT_SOURCE&&framing.getSelectedItemPosition()==1;
  try{
   long cursor=selected>=0&&clips.get(selected)==clip?keyCursor(clip):-1;
   at=Math.max(clip.begin(),Math.min(clip.end()-1,cursor>=0?cursor:clip.begin()));
   Segment first=clips.get(0);
   var plan=MontagePolicy.plan(1000,first.width,first.height,"0","1",aspect.getSelectedItemPosition(),first.turn,false,720,false);
   ratio=plan.width()/(float)plan.height();
  }catch(IllegalArgumentException ex){message("Не удалось открыть маску для этого клипа.");return;}
  ClipMaskDialog.show(home,clip.uri,at,clip.turn,ratio,crop,clip.mask,mask->{
   if(!studioIdle()||!clips.contains(clip)||clip.mask.equals(mask))return;
   checkpoint();releasePreview();clip.mask=mask;rebuildEdit();refresh();persist();
   message(mask.active()?"Маска применена.":"Маска снята.");
  });
 }
 void showClipMotion(Segment clip){
  if(!studioIdle()||!clips.contains(clip))return;
  releasePreview();
  var gallery=MontageEffectDialogs.edge(home,clip.edgeMotion,thumbnails.get(clip.uri),(motion,in)->{
   var sample=clip.copy();sample.edgeMotion=motion;
   long length=sample.timelineLength();
   return quickEffectSample(List.of(sample),in?0:Math.max(0,length-2200),in?Math.min(length,2200):length);
  },(motion,all)->{
   if(!studioIdle()||!clips.contains(clip))return;
   var targets=all?clips.stream().filter(s->!s.sceneLocked).toList():List.of(clip);
   if(targets.isEmpty()){message("Все сцены закреплены.");return;}
   if(targets.stream().noneMatch(s->!s.edgeMotion.equals(motion)))return;
   checkpoint();releasePreview();for(Segment s:targets)s.edgeMotion=motion;
   rebuildEdit();refresh();persist();
   message(motion.active()?"Анимация входа и выхода сохранена.":"Анимация входа и выхода убрана.");
  },()->effectGallery=null);
  openEffectGallery(gallery,clip,null);

 }
 void showVideoEffects(Segment clip){
  if(!studioIdle()||!clips.contains(clip))return;
  releasePreview();
  var gallery=MontageEffectDialogs.video(home,clip.videoFx,clip.fxIntensity,thumbnails.get(clip.uri),(mode,strength)->{
   var sample=clip.copy();sample.videoFx=mode;sample.fxIntensity=strength;
   var starts=crossfadeClock().starts();int i=clips.indexOf(clip);
   long length=sample.timelineLength(),offset=i>=0&&i<starts.size()?audioCursor-starts.get(i):0;
   long start=Math.max(0,Math.min(length-1500,offset));
   return quickEffectSample(List.of(sample),start,Math.min(length,start+2200));
  },(mode,strength,all)->{
   if(!studioIdle()||!clips.contains(clip))return;
   var targets=all?clips.stream().filter(s->!s.sceneLocked).toList():List.of(clip);
   if(targets.isEmpty()){message("Все сцены закреплены.");return;}
   if(targets.stream().noneMatch(s->s.videoFx!=mode||s.fxIntensity!=strength))return;
   checkpoint();releasePreview();
   for(Segment s:targets){s.videoFx=mode;s.fxIntensity=strength;}
   rebuildEdit();refresh();persist();
   message(mode==0?"Видеоэффект убран.":"Эффект: "+MontageVideoFxPolicy.name(mode)+(all?" · для незакреплённых клипов.":"."));
  },()->effectGallery=null);
  openEffectGallery(gallery,clip,null);

 }
 void showTransitions(){
  if(!studioIdle())return;
  String project=importProjectId();
  if(clips.size()<2){
   editTransition(null,false);return;
  }
  var targets=List.copyOf(clips);
  var names=new ArrayList<String>();names.add("По умолчанию для проекта · "+transitionName(defaultTransition));
  var lengths=crossfadeClock().starts();
  for(int n=1;n<targets.size();n++){
   long tick=n<lengths.size()?lengths.get(n):0;
   MontageTransitions.Settings custom=targets.get(n).incoming;
   final int edge=n-1;
   var clock=crossfadeClock();
   var effective=custom==null?defaultTransition:custom;
   String overlap=effective.style()!=MontageTransitions.CROSSFADE?"":clock.joins().stream().filter(j->j.outgoing()==edge)
    .map(j->" · "+MontagePolicy.seconds(j.durationMs())+" с").findFirst().orElse(" · клипы короткие");
   names.add(n+" → "+(n+1)+" · "+MontagePolicy.clock(tick)+" · "+(custom==null?"как в проекте":transitionName(custom))+overlap);
  }
  boolean custom=targets.stream().skip(1).anyMatch(s->s.incoming!=null);
  if(custom)names.add("Сбросить отдельные переходы");
  new AlertDialog.Builder(home).setTitle("Переходы между клипами").setItems(names.toArray(new String[0]),(dialog,index)->{
   if(!studioIdle()||!java.util.Objects.equals(project,importProjectId())||!targets.equals(clips))return;
   if(index==0){editTransition(null,false);return;}
   if(index<targets.size()){editTransition(targets.get(index),true);return;}
   checkpoint();releasePreview();for(Segment s:clips)s.incoming=null;
   refresh();persist();message("Для всех склеек снова используется переход проекта.");
  }).setNegativeButton("Закрыть",null).show();
 }
 private void editTransition(Segment incoming,boolean perJoin){
  String project=importProjectId();
  int index=perJoin?clips.indexOf(incoming):-1;
  if(perJoin&&index<=0)return;
  String title=perJoin?"Переход "+index+" → "+(index+1):"Переход по умолчанию";
  releasePreview();
  int sampleIndex=perJoin?index:defaultPreviewJoin();
  Segment previous=sampleIndex>0?clips.get(sampleIndex-1):null,next=sampleIndex>0?clips.get(sampleIndex):null;
  var gallery=MontageEffectDialogs.transition(home,title,perJoin?incoming.incoming:defaultTransition,perJoin,
   previous==null?null:thumbnails.get(previous.uri),next==null?null:thumbnails.get(next.uri),setting->{
    if(previous==null||next==null)return null;
    var left=previous.copy();var right=next.copy();
    left.incoming=null;right.incoming=setting==null?defaultTransition:setting;
    var pair=List.of(left,right);
    long center=left.timelineLength(),total=center+right.timelineLength();
    if(right.incoming.style()==MontageTransitions.CROSSFADE){
     var sequence=List.of(left.filmClip(),right.filmClip());
     var overlap=MontageDecor.crossfade(sequence,MontageTransitions.Settings.DEFAULT);
     MontageDecor.checkCrossfade(sequence,overlap);
     if(!overlap.active())throw new IllegalArgumentException("Для предпросмотра наплыва нужны два клипа не короче 0,67 с.");
     center=overlap.joins().get(0).startMs();
     total-=overlap.joins().get(0).durationMs();
    }
    return quickEffectSample(pair,Math.max(0,center-850),Math.min(total,center+1950));
   },setting->{
   if(!studioIdle()||!java.util.Objects.equals(project,importProjectId())||perJoin&&clips.indexOf(incoming)!=index)return;
   if(java.util.Objects.equals(setting,perJoin?incoming.incoming:defaultTransition))return;
   if(setting!=null&&setting.style()==MontageTransitions.CROSSFADE&&clips.size()>1){
    var lengths=clipLengths();
    if(lengths.size()!=clips.size()){message("Проверь границы клипов перед добавлением наплыва.");return;}
    boolean any=false;
    for(int n=1;n<clips.size();n++){
     if(perJoin?n!=index:clips.get(n).incoming!=null)continue;
     if(Math.min(lengths.get(n-1),lengths.get(n))<MontagePolicy.MIN_MS+2L*CrossfadeTimeline.MIN_MS)continue;
     any=true;
     if(clips.get(n-1).rate!=100||clips.get(n).rate!=100){message("Для наплыва выбери скорость 1× у обоих клипов.");return;}
    }
    if(!any&&perJoin){message("Для наплыва нужны два клипа не короче 0,67 с.");return;}
   }
   checkpoint();releasePreview();
   if(perJoin)incoming.incoming=setting;else defaultTransition=setting;
   refresh();persist();
   message(setting==null?"У склейки переход как в проекте.":clips.size()<2?"Переход выбран. Он появится между двумя клипами.":"Переход: "+transitionName(setting)+".");
  },()->effectGallery=null);
  openEffectGallery(gallery,previous,next);
 }
 private int defaultPreviewJoin(){
  if(clips.size()<2)return -1;
  for(int i=1;i<clips.size();i++)if(clips.get(i).incoming==null)return i;
  return 1;
 }
 private void openEffectGallery(MontageEffectGallery gallery,Segment left,Segment right){
  effectGallery=gallery;gallery.show();
  if(left==null)return;
  var app=home.getApplicationContext();
  new Thread(()->{
   var a=effectFrame(app,left,right!=null);var b=effectFrame(app,right,false);
   home.runOnUiThread(()->{if(effectGallery==gallery)gallery.thumbnails(a,b);});
  },"andrik-effect-thumbnails").start();
 }
 private static Bitmap effectFrame(android.content.Context app,Segment clip,boolean end){
  if(clip==null)return null;
  try(MediaMetadataRetriever r=new MediaMetadataRetriever()){
   long start=clip.begin(),stop=clip.end(),at=end?Math.max(start,stop-350):Math.min(stop-1,start+250);
   r.setDataSource(app,clip.uri);
   return r.getScaledFrameAtTime(at*1000,MediaMetadataRetriever.OPTION_CLOSEST,192,108);
  }catch(Exception|LinkageError unavailable){return null;}
 }
 private MontageEffectGallery.Sample quickEffectSample(List<Segment> samples,long start,long stop){
  if(!studioIdle())return null;
  var items=new ArrayList<Film.Clip>();
  for(var s:samples){
   if(!available(s))throw new IllegalArgumentException("Исходник клипа недоступен.");
   s.mute=true;items.add(s.filmClip());
  }
  var p=new ProjectPreview(home,items,null,aspect.getSelectedItemPosition(),
   framing.getSelectedItemPosition()==1,false,0,0,false,0,List.of(),List.of(),StudioAudio.Settings.DEFAULT,BrandKit.Settings.DEFAULT,
   StudioVisualizer.Settings.DEFAULT,List.of(),List.of(),MontageTransitions.Settings.DEFAULT);
  return new MontageEffectGallery.Sample(p,start,stop);

 }
 private void openSelectedSource(){
  if(validSelection()&&available(clips.get(selected))&&!loading()&&!home.film.busy)preview(clips.get(selected));
 }
 private void removeSelected(){
  if(!validSelection()||loading()||home.film.busy)return;
  checkpoint();releasePreview();Segment removed=clips.remove(selected);
  if(clips.isEmpty()){
   ++fileRequest;restore(new Bundle());persist();message("Монтажный стол очищен. Добавь новый ролик.");return;
  }
  if(removed.detached!=null&&!independentAudio.contains(removed.detached.toString())&&clips.stream().noneMatch(c->removed.detached.equals(c.detached))){int track=trackOf(removed.detached.toString());if(track>=0)removeTrack(track);}
  reconcileLinkedAudio();cleanLegacyAudio(false);
  updateMusic();select(Math.min(selected,clips.size()-1));message("");
 }
 private int trackOf(String uri){
  if(music!=null&&music.toString().equals(uri))return 0;
  for(int n=0;n<extraTracks.size();n++)if(extraTracks.get(n).source().toString().equals(uri))return n+1;
  return -1;
 }
 private Segment linkedOwner(LinkedClipAudio.Binding b){return clips.stream().filter(c->c.clipId.equals(b.owner())).findFirst().orElse(null);}
 private boolean linkedTrack(int n){return validTrack(n)&&linkedAudio.containsKey(trackSource(n).toString());}
 private boolean allowIndependentEdit(int n){if(!linkedTrack(n))return true;message("Звук привязан к клипу. Звук → Сделать выбранный звук фоном.");return false;}
 private void releaseLinkedAudio(){
  if(!studioIdle()||!validTrack(audioTrack))return;
  String uri=trackSource(audioTrack).toString();
  if(!linkedAudio.containsKey(uri)&&!StudioPhotoProvider.isExtraction(home,trackSource(audioTrack))){message("Дорожка уже независимая.");return;}
  checkpoint();releasePreview();linkedAudio.remove(uri);independentAudio.add(uri);
  for(Segment c:clips)if(c.detached!=null&&c.detached.toString().equals(uri)){c.detached=null;c.mutedByDetach=false;}
  refresh();persist();message("Дорожка стала независимой музыкой.");
 }
 private void clearCopyBinding(Segment copy,Segment owner){
  if(owner.detached==null)return;
  var old=linkedAudio.get(owner.detached.toString());
  copy.detached=null;copy.mutedByDetach=false;
  if(old!=null)copy.mute=old.wasMuted();else if(owner.mutedByDetach)copy.mute=false;
 }
 private void reconcileLinkedAudio(){
  if(linkedAudio.isEmpty())return;
  var clock=crossfadeClock();if(clock.starts().size()!=clips.size())return;
  boolean changed=false;
  for(var entry:new ArrayList<>(linkedAudio.entrySet())){
   var binding=entry.getValue();var owner=linkedOwner(binding);int track=trackOf(entry.getKey());
   if(track<0){linkedAudio.remove(entry.getKey());if(owner!=null){owner.mute=binding.wasMuted();owner.detached=null;owner.mutedByDetach=false;}changed=true;continue;}
   if(owner==null||!owner.mute){removeTrack(track);changed=true;continue;}
   try{
    var place=LinkedClipAudio.place(binding,owner.uri.toString(),owner.begin(),owner.end(),owner.rate,clock.starts().get(clips.indexOf(owner)));
    if(place==null){removeTrack(track);changed=true;continue;}
    if(track==0){if(musicDelay!=place.offset()||!musicCuts.equals(place.cuts())){musicDelay=place.offset();musicCuts=place.cuts();resetAccents();changed=true;}}
    else{var old=extraTracks.get(track-1);var next=old.withCuts(place.cuts()).withOffset(place.offset());if(!old.equals(next)){var list=new ArrayList<>(extraTracks);list.set(track-1,next);extraTracks=List.copyOf(list);changed=true;}}
   }catch(IllegalArgumentException incomplete){/* while typing an invalid trim, keep the linked edit until valid */}
  }
  if(changed){releasePreview();updateMusic();}
 }
 private void cleanLegacyAudio(boolean history){
  // Old extraction with no owner is not a permanent soundtrack. A single matching,
  // muted source may be a valid prior edit; preserve it until a new clip is added.
  var stale=new ArrayList<Integer>();
  for(int n=0;n<=extraTracks.size();n++)if(validTrack(n)){
   var source=trackSource(n);String uri=source.toString();
   if(StudioPhotoProvider.isExtraction(home,source)&&!linkedAudio.containsKey(uri)&&!independentAudio.contains(uri)
      &&clips.stream().noneMatch(c->source.equals(c.detached))){
    boolean keep=false;
    if(clips.size()==1){var c=clips.get(0);try{keep=c.audio&&c.mute&&trackOffset(n)==0&&AudioCutTrack.duration(trackPieces(n))<=c.timelineLength();}catch(IllegalArgumentException ignored){}}
    if(!keep)stale.add(n);
   }
  }
  if(stale.isEmpty())return;
  if(history)checkpoint();releasePreview();
  for(int i=stale.size()-1;i>=0;i--)removeTrack(stale.get(i));
  for(var c:clips)if(c.audio&&c.detached==null)c.mute=false;
  mixOriginal=true;updateMusic();if(history){refresh();persist();}
 }
 private boolean hasTrack(Uri uri){
  return uri!=null&&(uri.equals(music)||extraTracks.stream().anyMatch(t->uri.equals(t.source())));
 }
 private void unlinkExtraction(Uri source){
  if(source==null)return;
  var binding=linkedAudio.remove(source.toString());independentAudio.remove(source.toString());
  if(binding!=null){var owner=linkedOwner(binding);if(owner!=null&&owner.mute)owner.mute=binding.wasMuted();}
  for(Segment clip:clips)if(source.equals(clip.detached)){
   if(clip.mutedByDetach)clip.mute=false;
   clip.detached=null;clip.mutedByDetach=false;
  }
 }
 // Only remove project references. The files are still needed by undo and other drafts.
 private void removeTrack(int track){
  Uri source=trackSource(track);clearLaneWave();
  if(track==0){
   resetAccents();music=null;musicDelay=0;musicSourceMs=0;musicCuts=List.of();visualizer=visualizer.noSpectrum();
   requestedTimelineMusic=null;++timelineMusicTicket;
  }else{
   var list=new ArrayList<>(extraTracks);list.remove(track-1);extraTracks=List.copyOf(list);
  }
  if(!hasTrack(source))unlinkExtraction(source);
  if(punch!=null){
   if(punch.track()==track)punch=null;
   else if(track>0&&punch.track()>track)punch=new MontagePunch.Analysis(punch.uri(),punch.track()-1,punch.length(),punch.ranges(),punch.hits(),punch.settings());
  }
  audioTrack=0;audioPiece=0;
 }
 private void removeMusic(){
  if(music==null||loading()||home.film.busy)return;
  checkpoint();releasePreview();
  monitorVideo=StudioPhotoProvider.isExtraction(home,music)&&clips.stream().noneMatch(c->music.equals(c.detached));
  removeTrack(0);updateMusic();rebuildEdit();refresh();persist();
 }
 private void toggleMix(){
  if(music==null||importing||home.film.busy)return;
  checkpoint();monitorVideo=false;mixOriginal=!mixOriginal;updateMusic();rebuildEdit();refresh();persist();
 }
 int slots(){return CAP-clips.size();}
 boolean full(){return slots()==0;}
 boolean loading(){return importing||partScan!=null||photos!=null&&photos.busy();}
 void message(String text){notice.setText(text);notice.setVisibility(text.isEmpty()?GONE:VISIBLE);if(!text.isEmpty())notice.post(()->{if(notice.isShown())notice.requestRectangleOnScreen(new android.graphics.Rect(0,0,notice.getWidth(),notice.getHeight()));});}
 String durationText(long ms){return MontagePolicy.seconds(ms)+" с";}
 void cancelImport(){cancelReverseWork();cancelPartScan();cancelColorAnalysis();cancelAccents();++fileRequest;importing=false;releasePreview();message("");refresh();}
 String importProjectName(){return projectName.getText().toString();}
 String importProjectId(){return library==null?null:library.active().id();}
 void stopFileRequests(){relinkTarget=null;if(relinkTimeout!=null)timer.removeCallbacks(relinkTimeout);if(sourceProbe!=null)sourceProbe.cancel();timer.removeCallbacks(probeTimeout);cancelReverseWork();cancelPartScan();++fileRequest;++audioReadTicket;++timelineMusicTicket;clearLaneWave();}
 void importMp4(Uri source,int generation){
  if(!projectIdle()||home.reading||home.modelBusy()){message("Сначала заверши обработку.");return;}
  if(!durableReady){message("Черновики недоступны. Клип не импортирован.");return;}
  if(full()){message("В проекте уже 12 клипов.");return;}
  if(QuickMp4Import.source(source)==null){message("Нет доступа к MP4. Выбери его через «Импорт MP4».");return;}
  if(clipLengths().size()!=clips.size()){message("Проверь границы клипов перед импортом.");return;}
  releasePreview();
  int ticket=++fileRequest;
  long remaining=MontagePolicy.MAX_MS-rawProjectLength();
  importing=true;refresh();message("Копирую MP4 в проект…");
  new Thread(()->{
   QuickMp4Import.Copy copy=null;String error=null;
   try{copy=QuickMp4Import.stage(home.getApplicationContext(),source,()->fileRequest!=ticket,remaining);}
   catch(Exception failure){
    error=failure instanceof java.io.IOException&&failure.getMessage()!=null?failure.getMessage()
     :"Файл недоступен. Выбери MP4 заново через «Диск и файлы».";
   }
   QuickMp4Import.Copy ready=copy;String problem=error;
   home.runOnUiThread(()->{
    if(home.isFinishing()||home.isDestroyed()||generation!=home.generation||ticket!=fileRequest){
     if(ready!=null)ready.file().delete();return;
    }
    importing=false;refresh();
    if(ready==null){message(problem);return;}
    if(full()||rawProjectLength()+ready.meta().ms>MontagePolicy.MAX_MS){ready.file().delete();message("Проект достиг лимита клипов или длительности.");return;}
    Film.Meta meta=ready.meta();
    checkpoint();clips.add(new Segment(ready.uri(),meta.ms,meta.w,meta.h,meta.audio));cleanLegacyAudio(false);
    selectImported();warmImported(List.of(clips.get(clips.size()-1)),ticket);message("MP4 добавлен в монтаж. Исходник не изменён.");
    stripScroll.post(()->stripScroll.fullScroll(View.FOCUS_RIGHT));
   });
  },"andrik-import-mp4").start();
 }
 void addFiles(List<Uri> uris,boolean soundtrack,int generation){
  addFiles(uris,soundtrack,generation,null,false);
 }
 void addGalleryVideos(List<Uri> uris,int generation){addFiles(uris,false,generation,null,true);}
 void addDownloaded(VpsMediaDownload.Result file,int generation){
  addFiles(List.of(file.uri()),false,generation,file.name(),false);
 }
 void addPunchAudio(Uri source,int generation){addFiles(List.of(source),true,generation,null,false,true);}
 private void addFiles(List<Uri> uris,boolean soundtrack,int generation,String vpsName,boolean gallery){addFiles(uris,soundtrack,generation,vpsName,gallery,false);}
 private void addFiles(List<Uri> uris,boolean soundtrack,int generation,String vpsName,boolean gallery,boolean reopenPunch){
  if(importing||uris.isEmpty()||uris.size()>(soundtrack?1:slots()))return;
  releasePreview();refreshGrants();int ticket=++fileRequest;importing=true;refresh();
  message(soundtrack?"Проверяю аудиодорожку…":"Читаю параметры видео…");
  new Thread(()->{
   ArrayList<Segment> results=new ArrayList<>();long validAudioMs=0;
   for(Uri uri:uris){
    if(!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()))continue;
    try{
     if(soundtrack){
      AudioMetadata metadata=AudioMetadata.read(home.getApplicationContext(),uri);
      if(metadata.audioTracks()==1&&metadata.sample()&&metadata.lengthUs()/1000>=350)validAudioMs=metadata.lengthUs()/1000;
     }else{
      if(vpsName!=null&&!VpsMediaDownload.matchesVideo(home,uri,vpsName))continue;
      Film.Meta info=new Film.Meta(home,uri);
      if(info.ms>=350&&info.w<=4096&&info.h<=4096){
       Segment segment=new Segment(uri,info.ms,info.w,info.h,info.audio);
       segment.vpsName=vpsName;results.add(segment);
      }
     }
    }catch(Exception ignored){}
   }
   long audioMs=validAudioMs;
   home.runOnUiThread(()->{
    if(home.isFinishing()||home.isDestroyed()||generation!=home.generation||ticket!=fileRequest)return;
    importing=false;refresh();
    if(soundtrack){
     if(audioMs==0){message("Не удалось прочитать файл с одной аудиодорожкой.");return;}
     checkpoint();monitorVideo=false;
     if(!uris.get(0).equals(music)){unlinkExtraction(music);resetAccents();clearLaneWave();musicDelay=0;musicCuts=List.of();visualizer=visualizer.noSpectrum();}
     music=uris.get(0);musicSourceMs=audioMs;mixOriginal=true;if(StudioPhotoProvider.isExtraction(home,music))independentAudio.add(music.toString());retain(music);updateMusic();rebuildEdit();refresh();persist();message("");if(reopenPunch)showPunch(0);return;
    }
    int beforeGrants=results.size();
    if(gallery)results.removeIf(seg->!retainDurableVideo(seg.uri));
    int noGrant=beforeGrants-results.size();
    if(!results.isEmpty()){
     checkpoint();for(Segment seg:results)if(!gallery&&seg.vpsName==null)retain(seg.uri);
     clips.addAll(results);cleanLegacyAudio(false);selectImported();warmImported(results,ticket);
     stripScroll.post(()->stripScroll.fullScroll(View.FOCUS_RIGHT));
    }
    int skipped=uris.size()-beforeGrants;
    String reason=skipped==0?"":"Не добавлено видео: "+skipped+". Проверь, что файлы читаются, минимум 0,35 с и до 4096 пикселей по стороне.";
    if(noGrant>0)reason+=(reason.isEmpty()?"":" " )+"Для "+noGrant+" видео Галерея не сохранила доступ. Выбери их через «Файлы» или «Импорт MP4 · Диск и файлы».";
    message(reason);
   });
  },"andrik-montage-file").start();
 }
 void refresh(){
  if(!restoring)reconcileLinkedAudio();
  long raw=0;boolean valid=!clips.isEmpty();
  int missing=0;for(Segment s:clips)if(!available(s))missing++;
  boolean missingMusic=missingMixSource();
  for(Segment seg:clips){try{raw+=seg.timelineLength();}catch(IllegalArgumentException ex){valid=false;}}
  var clock=crossfadeClock();long total=valid?clock.totalMs():raw;
  time.setText(clips.isEmpty()?"Добавь клип для экспорта":clips.size()+" / "+CAP+" · "+durationText(total)+(valid?"":" · проверь границы"));
  if(clock.active())time.append(" · с наплывами");
  if(missing>0)time.append(" · недоступно: "+missing);
  if(missingMusic)time.append(" · звук микса недоступен");
  if(punchNeedsScan())time.append(" · автоудар: пересчитать");
  refreshExportTuning(valid?total:0);
  int custom=0;for(int n=1;n<clips.size();n++)if(clips.get(n).incoming!=null)custom++;
  transition.setText("Переходы · "+transitionName(defaultTransition)+(custom==0?"":" · свои: "+custom));
  export.setEnabled(valid&&missing==0&&!missingMusic&&!importing&&raw<=600_000);
  boolean canPreview=valid&&missing==0&&!loading()&&raw<=600_000;
  if(missingMusic&&canPreview)monitorVideo=true;
  previewProject.setEnabled(canPreview);previewProject.setAlpha(canPreview?1f:.55f);
  titlesPanel.show(titles,valid?total:0,importing||home.film.busy,music!=null);
  mediaPanel.selection(selected,clips.size(),importing||home.film.busy);
  if(studioAudioInfo!=null){
   var cue=studioAudio.effect();
   studioAudioInfo.setText("Музыка: вход "+MontagePolicy.seconds(studioAudio.fadeInMs())+" с, выход "+
    MontagePolicy.seconds(studioAudio.fadeOutMs())+" с. "+
    (cue==null?"Звуковой эффект не выбран.":"SFX · "+MontagePolicy.seconds(cue.endMs()-cue.startMs())+" с, с "+MontagePolicy.seconds(cue.offsetMs())+" с."));
  }
  refreshClipTools();refreshKeyButton();
  header.projectPresent(!clips.isEmpty());
  header.sourceReady(validSelection()&&available(clips.get(selected))&&!loading(),playable!=null);
  timeline.state(clips.size(),selected,loading()||home.film.busy);refreshMonitor();
  if(isShown())ensureTimelineMusic();
  refreshAudioLane();
  checkFast();
  export.setAlpha(export.isEnabled()?1f:.55f);
  add.setEnabled(!full()&&!importing);add.setAlpha(add.isEnabled()?1f:.60f);
  refreshAccents(valid?total:0);
  refreshMixLevels();
  refreshShift(valid?total:0);
  if(isShown()&&inlinePreview==null)schedulePoster();
  if(raw>600_000)time.append(" · максимум 10 мин");
  undo.setEnabled(!undoStack.isEmpty()&&!importing);undo.setAlpha(undo.isEnabled()?1f:.55f);
  redo.setEnabled(!redoStack.isEmpty()&&!importing);redo.setAlpha(redo.isEnabled()?1f:.55f);header.historyChanged();
  projects.setEnabled(library!=null&&!importing);projects.setAlpha(projects.isEnabled()?1f:.55f);
  strip.removeAllViews();
  long position=0;boolean known=true;
  for(int index=0;index<clips.size();index++){
   int i=index;Segment seg=clips.get(i);long len=0;try{len=seg.timelineLength();}catch(IllegalArgumentException ignored){}
   String when=known?MontagePolicy.clock(index<clock.starts().size()?clock.starts().get(index):position):"—";
   if(len==0)known=false;else position+=len;
   boolean present=available(seg);
   Button card=MontageUi.button(home,(seg.sceneName.isEmpty()?"Клип "+(i+1):seg.sceneName)+" · "+when+"\n"+(!present?"Файл недоступен":len==0?"Проверь время":durationText(len)+(seg.rate==100?"":" · "+ClipRatePolicy.labels()[ClipRatePolicy.index(seg.rate)])),i==selected,
    ()->select(i));
   card.setSelected(i==selected);
   card.setTag(seg.uri);
   installClipDrag(card,seg);
   if(present){Bitmap thumb=thumbnails.get(seg.uri);if(thumb!=null)thumbnail(card,thumb);else requestThumbnail(seg.uri);}
   LayoutParams lp=new LayoutParams(px(148+(int)Math.min(84,len/500)),-2);lp.setMarginEnd(px(5));strip.addView(card,lp);
  }
 }
 private void installClipDrag(Button card,Segment clip){
  card.setOnLongClickListener(view->{
   if(importing||home.film.busy||clips.size()<2)return false;
   releasePreview();
   return view.startDragAndDrop(android.content.ClipData.newPlainText("Клип",""),new View.DragShadowBuilder(view),new VideoDrag(this,clip),0);
  });
  card.setOnDragListener((target,event)->{
   if(!(event.getLocalState() instanceof VideoDrag d)||d.editor()!=this)return false;
   switch(event.getAction()){
    case android.view.DragEvent.ACTION_DRAG_STARTED:return !importing;
    case android.view.DragEvent.ACTION_DRAG_ENTERED:target.setAlpha(.65f);return true;
    case android.view.DragEvent.ACTION_DRAG_LOCATION:
     float edge=target.getLeft()+event.getX()-stripScroll.getScrollX();
     if(edge<px(30))stripScroll.scrollBy(-px(12),0);
     else if(edge>stripScroll.getWidth()-px(30))stripScroll.scrollBy(px(12),0);
     return true;
    case android.view.DragEvent.ACTION_DRAG_EXITED:
    case android.view.DragEvent.ACTION_DRAG_ENDED:target.setAlpha(1f);return true;
    case android.view.DragEvent.ACTION_DROP:
     target.setAlpha(1f);
     int from=clips.indexOf(d.clip()),to=clips.indexOf(clip);
     if(from<0||to<0||home.film.busy||importing)return false;
     int place=TimelineDragPolicy.insertion(clips.size(),from,to,event.getX()>=target.getWidth()/2f);
     if(place!=from)moveVideoWithinRow(from,place);
     return true;
    default:return true;
   }
  });
 }
 private void refreshShift(long length){
  boolean track=music!=null;
  musicShift.setVisibility(track?VISIBLE:GONE);musicShiftClock.setVisibility(track?VISIBLE:GONE);
  if(!track||shiftingMusic)return;
  boolean possible=length>=MontagePolicy.MIN_MS&&length<=MontagePolicy.MAX_MS&&!importing;
  long at=TimelineDragPolicy.offset(length,musicDelay);
  musicShift.setEnabled(possible&&length>MontagePolicy.MIN_MS);
  musicShift.setMax((int)Math.min(MontagePolicy.MAX_MS,Math.max(0,length-MontagePolicy.MIN_MS)));
  musicShift.setProgress((int)at);
  musicShiftClock.setText("Музыка с "+MontagePolicy.clock(at)+" · сдвинь фиолетовую полоску");
 }
 private void shiftMusic(long desired){
  if(music==null||importing||home.film.busy||!allowIndependentEdit(0)){refreshShift(projectLength());return;}
  long next=TimelineDragPolicy.offset(projectLength(),desired);
  if(next==musicDelay){refreshShift(projectLength());return;}
  checkpoint();cancelAccents();musicDelay=next;accentCoverage=0;releasePreview();monitorVideo=false;refresh();persist();
  if(!accents.isEmpty())message("Метки остались на своих местах. Чтобы найти акценты по сдвинутой музыке, запусти поиск заново.");
 }
 private static TimelineDragPolicy.Range trimRange(Segment clip){
  try{return new TimelineDragPolicy.Range(clip.begin(),clip.end());}catch(IllegalArgumentException ex){return null;}
 }
 void installTrim(Segment clip,LinearLayout times){
  TextView info=label(edit,"Потяни бирюзовые границы. Верхняя ручка — начало, нижняя — конец.",14,Home.SUBTLE);
  EditText[] number=new EditText[2];
  ClipTrimBar bar=new ClipTrimBar(home,clip.duration,clip.rate,new ClipTrimBar.Changes(){
   private long previousPlay, lastMove;
   @Override public boolean begin(){
    if(!validSelection()||clips.get(selected)!=clip||importing||home.film.busy)return false;
    previousPlay=playhead;lastMove=0;
    if(video!=null&&playable==clip){video.pause();if(playToggle!=null)playToggle.setText("Воспроизвести");}
    return true;
   }
   private void at(long time){
    if(video!=null&&playable==clip&&previewReady)video.seekTo((int)Math.min(Integer.MAX_VALUE,Math.min(time,clip.duration-1)));
   }
   @Override public void move(long time){
    info.setText("Граница · "+MontagePolicy.clock(time));
    long now=android.os.SystemClock.uptimeMillis();if(now-lastMove>=100){lastMove=now;at(time);}
   }
   @Override public void finish(TimelineDragPolicy.Range draft,long frame){
    info.setText(MontagePolicy.clock(draft.from())+" – "+MontagePolicy.clock(draft.to()));
    if(!validSelection()||clips.get(selected)!=clip||importing||home.film.busy||draft.equals(trimRange(clip))){at(previousPlay);return;}
    checkpoint();clip.from=MontagePolicy.seconds(draft.from());clip.to=MontagePolicy.seconds(draft.to());
    synchronizingTrimFields=true;
    try{number[0].setText(clip.from);number[1].setText(clip.to);}finally{synchronizingTrimFields=false;}
    playhead=Math.min(frame,draft.to()-1);refreshPreviewBounds();at(playhead);refresh();persist();
   }
   @Override public void cancel(){info.setText("Обрезка не изменилась.");at(previousPlay);}
  });
  bar.range(trimRange(clip));edit.addView(bar,new LayoutParams(-1,px(64)));
  if(clip.duration>8000){
   int[] mode={0};
   Button zoom=addButton(edit,"Масштаб: весь клип",Home.CARD,()->{});
   zoom.setOnClickListener(v->{mode[0]=(mode[0]+1)%3;bar.zoom(mode[0]);zoom.setText(mode[0]==0?"Масштаб: весь клип":mode[0]==1?"Масштаб: начало":"Масштаб: конец");});
  }
  if(home.getResources().getConfiguration().fontScale>=1.35f)times.setOrientation(VERTICAL);
  number[0]=rowField(times,"Начало, с",clip.from,v->{clip.from=v;bar.range(trimRange(clip));refreshPreviewBounds();});
  number[1]=rowField(times,"Конец, с",clip.to,v->{clip.to=v;bar.range(trimRange(clip));refreshPreviewBounds();});
  edit.addView(times);
 }
 void rebuildEdit(){
  releasePreview();
  Segment seg=validSelection()?clips.get(selected):null;
  edit.show(this,seg,selected,beatGrid!=null,seg!=null&&seg.audio&&!seg.mute&&(music==null||mixOriginal));
  header.sourceReady(seg!=null&&available(seg),false);
 }
 void changeRate(Segment seg,Spinner rate,int index){
  if(restoring||importing||home.film.busy||!validSelection()||clips.get(selected)!=seg)return;
  int value=ClipRatePolicy.at(index);if(value==seg.rate)return;
  var clock=crossfadeClock();
  if(value!=100&&clock.tails().size()==clips.size()&&(clock.head(selected)>0||clock.tail(selected)>0)){
   rate.setSelection(ClipRatePolicy.index(seg.rate));message("Сначала отключи наплыв у этого клипа, затем меняй скорость.");return;
  }
  long length;
  try{length=seg.end()-seg.begin();}catch(IllegalArgumentException ex){length=-1;}
  if(!ClipRatePolicy.valid(length,value)){
   rate.setSelection(ClipRatePolicy.index(seg.rate));message("Сначала обрежь клип. Длительность после смены скорости должна быть от 0,35 с до 10 минут.");return;
  }
  long next=rawProjectLength()-seg.timelineLength()+ClipRatePolicy.duration(length,value);
  if(next>MontagePolicy.MAX_MS){
   rate.setSelection(ClipRatePolicy.index(seg.rate));message("С этой скоростью проект выйдет за 10 минут. Сначала сократи клипы.");return;
  }
  checkpoint();seg.rate=value;rebuildEdit();refresh();persist();
 }
 void changeLook(Segment seg,boolean rotation,int value){
  if(restoring||importing||home.film.busy||!validSelection()||clips.get(selected)!=seg||value==(rotation?seg.turn:seg.color))return;
  checkpoint();if(rotation)seg.turn=value;else seg.color=value;persist();checkFast();
 }
 void changeMute(Segment seg,boolean value){
  if(restoring||importing||home.film.busy||!validSelection()||clips.get(selected)!=seg||seg.mute==value)return;
  checkpoint();monitorVideo=false;seg.mutedByDetach=false;seg.mute=value;persist();rebuildEdit();refresh();
 }
 void changeClipGain(Segment seg,int value){
  if(restoring||importing||home.film.busy||!validSelection()||clips.get(selected)!=seg||seg.gain==value)return;
  checkpoint();monitorVideo=false;seg.gain=value;refreshMonitor();refreshMixLevels();persist();checkFast();
 }
 void move(int delta){moveVideoWithinRow(selected,selected+delta);}
 private void moveVideoWithinRow(int from,int to){
  if(from<0||to<0||from>=clips.size()||to>=clips.size()||from==to||loading()||home.film.busy)return;
  var next=new ArrayList<>(clips);
  next.add(to,next.remove(from));
  try{
   var sequence=next.stream().map(Segment::filmClip).toList();
   MontageDecor.checkCrossfade(sequence,MontageDecor.crossfade(sequence,defaultTransition));
  }catch(IllegalArgumentException problem){
   message(problem.getMessage()==null?"Проверь границы и переходы клипов.":problem.getMessage());return;
  }
  checkpoint();releasePreview();clips.clear();clips.addAll(next);select(to,true);
  message("Клип перемещён.");
 }
 private List<Long> clipLengths(){
  ArrayList<Long> lengths=new ArrayList<>(clips.size());
  try{for(Segment clip:clips)lengths.add(clip.timelineLength());}
  catch(IllegalArgumentException ex){return List.of();}
  return lengths;
 }
 private CrossfadeTimeline.Plan crossfadeClock(){
  var lengths=clipLengths();
  ArrayList<MontageTransitions.Settings> joins=new ArrayList<>();
  for(int n=1;n<lengths.size();n++)joins.add(clips.get(n).incoming==null?defaultTransition:clips.get(n).incoming);
  return CrossfadeTimeline.plan(lengths,joins);
 }
 private long rawProjectLength(){long length=0;for(long clip:clipLengths())length+=clip;return length;}
 private long projectLength(){return crossfadeClock().totalMs();}
 private void refreshBeatGrid(long total,boolean track,boolean busy){
  beatScan.setVisibility(track?VISIBLE:GONE);
  beatScan.setText("Beat Sync · Оценить BPM");
  beatScan.setEnabled(track&&!busy&&!importing&&total>=5000&&total<=MontagePolicy.MAX_MS);
  boolean active=track&&beatGrid!=null;
  beatInfo.setVisibility(active?VISIBLE:GONE);beatTools.setVisibility(active?VISIBLE:GONE);
  if(active){
   long delay=TimelineDragPolicy.offset(total,musicDelay);
   beatInfo.setText("Пульс ≈ "+beatGrid.bpm()+" BPM · сетка по анализу до "+MontagePolicy.clock(Math.min(total,delay+beatGrid.to()))
    +" · сдвиг "+(beatGrid.nudge()>0?"+":"")+beatGrid.nudge()+" мс");
  }
 }
 private void shiftBeatGrid(int delta){
  if(beatGrid==null||importing||accentCancel!=null||home.film.busy)return;
  checkpoint();beatGrid=beatGrid.shift(delta);refresh();persist();
 }
 private void clearBeatGrid(){
  if(beatGrid==null||importing||accentCancel!=null||home.film.busy)return;
  checkpoint();beatGrid=null;rebuildEdit();refresh();persist();
 }
 void splitOnBeat(){
  if(beatGrid==null||!previewReady||!validSelection()||playable!=clips.get(selected)||home.film.busy||importing){
   message("Открой предпросмотр клипа и поставь указатель рядом с ударом.");return;
  }
  List<Long> lengths=crossfadeClock().visible();
  if(lengths.size()!=clips.size())return;
  Segment seg=clips.get(selected);
  long clipStart=0;for(int i=0;i<selected;i++)clipStart+=lengths.get(i);
  long local=ClipRatePolicy.duration(Math.max(0,playhead-seg.begin()),seg.rate);
  long total=projectLength(),delay=TimelineDragPolicy.offset(total,musicDelay);
  long hit=BeatGrid.nearest(BeatGrid.points(beatGrid,delay,total),clipStart+local,BeatGrid.SNAP_MS);
  if(hit<clipStart||hit>=clipStart+lengths.get(selected)){
   message("Нет удара в пределах 150 мс внутри этого клипа.");return;
  }
  long source=seg.begin()+ClipRatePolicy.sourceOffset(hit-clipStart,seg.rate);
  splitAt(source,"Разрез по сетке · "+MontagePolicy.clock(hit)+". Исходник не изменён.");
 }
 private void refreshAccents(long total){
  boolean track=music!=null&&available(music)&&musicCuts.isEmpty(), busy=accentCancel!=null;
  accentProgress.setVisibility(busy?VISIBLE:GONE);
  accentScan.setText(busy?"Остановить поиск":"Найти акценты");
  accentScan.setEnabled(busy||(track&&total>0&&total<=MontagePolicy.MAX_MS&&!importing));
  waveScan.setVisibility(track?VISIBLE:GONE);waveScan.setEnabled(!busy&&track&&total>0&&total<=MontagePolicy.MAX_MS&&!importing);
  refreshBeatGrid(total,track,busy);
  refreshWave(total);
  accentAdd.setEnabled(track&&validSelection()&&total>0&&total<=MontagePolicy.MAX_MS&&!busy&&!importing);
  accentRemove.setEnabled(!busy&&!importing&&selectedAccent>=0&&selectedAccent<total&&accents.contains(selectedAccent));
  accentStatus.setText(busy?"Слушаю первую часть дорожки…":
    !musicCuts.isEmpty()?"Для разрезанной дорожки используй метки на общей шкале. Автоанализ работает с исходной дорожкой.":
    !track?"Выбери музыку во вкладке «Звук».":
    total==0?"Добавь клип и проверь его границы.":
    total>MontagePolicy.MAX_MS?"Сократи проект до 10 минут.":
    accentCoverage>0?"Анализ до "+MontagePolicy.clock(Math.min(total,accentCoverage))+" · Метки не меняют монтаж.":
    "Метки на шкале проекта. Нажми метку, чтобы перейти к кадру.");
  List<Long> shown=track&&total<=MontagePolicy.MAX_MS?accents.stream().filter(t->t<total).collect(java.util.stream.Collectors.toList()):List.of();
  if(!shown.equals(displayedAccents)){
   displayedAccents=List.copyOf(shown);
   accentStrip.removeAllViews();
   for(long t:shown){
    Button marker=MontageUi.button(home,MontagePolicy.clock(t),false,()->jumpAccent(t));
    marker.setTag(t);marker.setContentDescription("Метка проекта "+MontagePolicy.clock(t));
    LayoutParams lp=new LayoutParams(-2,-2);lp.setMarginEnd(px(6));accentStrip.addView(marker,lp);
   }
  }
  for(int n=0;n<accentStrip.getChildCount();n++){
   View marker=accentStrip.getChildAt(n);boolean current=Long.valueOf(selectedAccent).equals(marker.getTag());
   marker.setSelected(current);marker.setAlpha(current?1f:.8f);
  }
  accentScroll.setVisibility(shown.isEmpty()?GONE:VISIBLE);
 }
 void cancelAccents(){
  if(accentCancel!=null){accentCancel.set(true);accentCancel=null;refreshAccents(projectLength());}
 }
 private void resetAccents(){
  cancelAccents();accents=List.of();selectedAccent=-1;accentCoverage=0;waveform=null;wavePoint=-1;beatGrid=null;
 }
 private void scanAccents(boolean replaceMarks){scanAccents(replaceMarks,false);}
 private void scanAccents(boolean replaceMarks,boolean estimateBeat){
  if(accentCancel!=null){cancelAccents();return;}
  Uri track=music;long total=projectLength();
  if(track==null||!musicCuts.isEmpty()||!available(track)||total<=0||total>MontagePolicy.MAX_MS||importing||home.film.busy){
   message("Выбери доступную музыку и дождись завершения импорта или экспорта.");return;
  }
  java.util.concurrent.atomic.AtomicBoolean token=new java.util.concurrent.atomic.AtomicBoolean();
  long delay=TimelineDragPolicy.offset(total,musicDelay);
  accentCancel=token;releasePreview();refreshAccents(total);
  new Thread(()->{
   ClipAudioQuality.Result found=null;
   try{found=ClipAudioQuality.accents(home.getApplicationContext(),track,estimateBeat?Math.min(BeatGrid.SCAN_MS,total-delay):total-delay,token::get);}
   catch(Exception|LinkageError ignored){}
   ClipAudioQuality.Result scanned=found;
   BeatGrid.Grid proposed=estimateBeat&&scanned!=null&&!token.get()?BeatGrid.estimate(scanned.rhythm(),scanned.analyzedMs()):null;
   home.runOnUiThread(()->{
    if(accentCancel!=token||token.get()||home.isDestroyed()||home.isFinishing())return;
    accentCancel=null;
    if(!track.equals(music)||scanned==null||!scanned.trackPresent()){
     refreshAccents(projectLength());accentStatus.setText("Не удалось прочитать музыку. Прежние метки сохранены.");return;
    }
    waveform=scanned.waveform();
    if(estimateBeat){
     if(proposed!=null){checkpoint();beatGrid=proposed;rebuildEdit();refresh();persist();}
     else refresh();
     accentStatus.setText(proposed==null?"Устойчивый пульс не подтверждён. Прежняя сетка и ручные метки не изменены."
       :"Построена примерная сетка. Это пульс, не такты: возможна половинная или двойная трактовка.");
     return;
    }
    if(replaceMarks){
     checkpoint();accents=AccentPolicy.ordered(scanned.accents().stream().map(t->t+delay).collect(java.util.stream.Collectors.toList()));
     selectedAccent=-1;accentCoverage=scanned.analyzedMs()+delay;
    }
    refresh();if(replaceMarks)persist();
    accentStatus.setText((!replaceMarks?"Волна построена. Метки сохранены.":accents.isEmpty()?"Явных акцентов не найдено.":"Найдено акцентов: "+accents.size()+".")+
      " Анализ до "+MontagePolicy.clock(scanned.analyzedMs()+delay)+(scanned.complete()?".":" (частично)."));
   });
  },"andrik-music-accents").start();
 }
 private boolean auditionActive(){return audition!=null&&audition.active();}
 private void pickWavePoint(long time){wavePoint=time;audition.stop();refreshWave(projectLength());}
 private void refreshWave(long total){
  boolean track=music!=null&&musicCuts.isEmpty()&&total>0&&total<=MontagePolicy.MAX_MS;
  long delay=TimelineDragPolicy.offset(total,musicDelay),at=wavePoint>=0?wavePoint:selectedAccent;
  waveView.show(track?waveform:null,delay,total,accents,track?BeatGrid.points(beatGrid,delay,total):List.of(),at);
  auditionButton.setVisibility(track?VISIBLE:GONE);
  auditionButton.setEnabled(auditionActive()||track&&at>=delay&&at<total&&accentCancel==null&&!importing);
  auditionButton.setText(auditionActive()?"Остановить прослушивание":"Прослушать здесь");
  auditionLabel.setVisibility(track?VISIBLE:GONE);
  if(!auditionActive())auditionLabel.setText(!track?"":at<0?"Нажми метку или точку на волне.":"Точка на шкале · "+MontagePolicy.clock(at));
 }
 private void playAudition(){
  if(audition.active()){audition.stop();refreshWave(projectLength());return;}
  if(music==null||!available(music)||home.film.busy||importing||accentCancel!=null)return;
  long total=projectLength(),at=wavePoint>=0?wavePoint:selectedAccent,delay=TimelineDragPolicy.offset(total,musicDelay);
  if(at<delay||at>=total)return;
  releasePreview();
  if(home.resultPlayer!=null)home.resultPlayer.hidePreview();
  audition.play(music,at,delay,total,musicGain);
 }
 private void jumpAccent(long time){
  if(importing||!accents.contains(time))return;
  AccentPolicy.Position pos=AccentPolicy.locate(crossfadeClock().visible(),time);
  if(pos==null||!available(clips.get(pos.clip()))){message("Кадр по этой метке сейчас недоступен.");return;}
  selectedAccent=time;wavePoint=time;
  audioCursor=time;select(pos.clip(),true);Segment target=clips.get(pos.clip());
  playhead=Math.min(target.end()-1,target.begin()+ClipRatePolicy.sourceOffset(pos.offset(),target.rate));
  preview(target);
 }
 private void addAccent(){
  List<Long> lengths=crossfadeClock().visible();
  if(music==null||accentCancel!=null||importing||!validSelection()||lengths.size()!=clips.size())return;
  if(!previewReady){message("Открой предпросмотр и поставь указатель на нужный кадр.");return;}
  if(accents.size()>=AccentPolicy.CAP){message("Максимум 64 метки. Убери одну, чтобы добавить другую.");return;}
  long at=0;for(int i=0;i<selected;i++)at+=lengths.get(i);
  Segment active=clips.get(selected);
  at+=Math.min(ClipRatePolicy.duration(Math.max(0,playhead-active.begin()),active.rate),lengths.get(selected)-1);
  if(at<0||at>=MontagePolicy.MAX_MS)return;
  if(!accents.contains(at)){checkpoint();ArrayList<Long> updated=new ArrayList<>(accents);updated.add(at);accents=AccentPolicy.ordered(updated);}
  selectedAccent=at;wavePoint=at;refresh();persist();
 }
 private void removeAccent(){
  if(accentCancel!=null||importing||!accents.contains(selectedAccent))return;
  checkpoint();ArrayList<Long> updated=new ArrayList<>(accents);updated.remove(Long.valueOf(selectedAccent));
  accents=List.copyOf(updated);selectedAccent=-1;refresh();persist();
 }
 private TimelineMixPolicy.Plan mixPlan(){
  int peak=0;for(Segment clip:clips)if(clip.audio&&!clip.mute)peak=Math.max(peak,clip.gain);
  return TimelineMixPolicy.plan(music!=null,mixOriginal,peak,originalGain,musicGain);
 }
 private void refreshMixLevels(){
  if(music==null||!mixOriginal){mixLevels.setVisibility(GONE);return;}
  TimelineMixPolicy.Plan mix=mixPlan();
  mixLevels.setVisibility(mix.denominator()>100?VISIBLE:GONE);
  if(mix.denominator()>100)mixLevels.setText("Обе дорожки немного приглушены: баланс сохранён, пиковый уровень ниже.");
 }
 void updateMusic(){
  mixMode.setVisibility(music==null?GONE:VISIBLE);
  mixMode.setText(mixOriginal?"Режим: музыка + звук клипов":"Режим: только музыка");
  mixMode.setContentDescription(mixOriginal?"Музыка и звук клипов. Нажми, чтобы оставить только музыку":"Только музыка. Нажми, чтобы добавить звук клипов");
  musicStatus.setText(music==null?"Слышен звук клипов, если он не выключен.":
   !available(music)?"Файл музыки недоступен. Выбери его заново или убери музыку из проекта.":
   mixOriginal?"Музыка играет поверх оригинала. Её сдвиг не меняет звук клипов.":"Музыка заменяет звук клипов.");
  refreshAccents(projectLength());
  musicVolume.removeAllViews();musicVolume.setVisibility(VISIBLE);
  if(music==null||mixOriginal)volume(musicVolume,"Общая громкость звука клипов",originalGain,i->{checkpoint();monitorVideo=false;originalGain=i;refreshMonitor();refreshMixLevels();persist();checkFast();});
  if(music!=null)volume(musicVolume,"Громкость музыки",musicGain,i->{checkpoint();monitorVideo=false;musicGain=i;refreshMonitor();refreshMixLevels();persist();});
  refreshMixLevels();
 }
 private void invalidateFast(){
  fastTicket++;checkedFast=null;fastCompatible=false;
  exportPanel.fastState(false,false);
 }
 private FastProbe fastRequest(){
  if(activeTab!=4||!"montage".equals(home.activePanel)||clips.size()!=1||!export.isEnabled()||home.film.busy)return null;
  Segment s=clips.get(0);
  try{
   var box=MontagePolicy.plan(1000,s.width,s.height,"0","1",aspect.getSelectedItemPosition(),s.turn,false,outputLimit(),false);
   if(!FastTrimPolicy.plain(aspect.getSelectedItemPosition()==MontagePolicy.FIT_SOURCE,box.width()==s.width&&box.height()==s.height,
      s.rate,s.turn,s.color,s.mute,s.gain,originalGain,music!=null||!extraTracks.isEmpty()||punchNeedsScan()||!punchPlan().hits().isEmpty()||!titles.isEmpty()||!s.reframes.isEmpty()||s.videoFx!=0||s.mask.active()||s.edgeMotion.active()||brand.enabled()||studioAudio.effect()!=null||visualizer.rendering(),bitrateLevel!=0||fpsChoice!=0))
    return null;
   long start=s.begin(),end=s.end();
   return start==0&&end==s.duration?null:new FastProbe(s.uri,start,end,outputLimit());
  }catch(IllegalArgumentException ex){return null;}
 }
 private void checkFast(){
  FastProbe probe=fastRequest();
  if(probe==null){exportPanel.fastState(false,false);return;}
  if(probe.equals(checkedFast)){exportPanel.fastState(fastCompatible,false);return;}
  exportPanel.fastState(false,true);
  // One metadata extraction at a time; a changed trim is checked after the current read.
  if(pendingFast!=null)return;
  pendingFast=probe;
  int ticket=fastTicket;
  new Thread(()->{
   boolean compatible=false;
   try{
    Film.Meta meta=new Film.Meta(home.getApplicationContext(),probe.uri());
    FastTrim.inspect(home.getApplicationContext(),probe.uri(),meta,probe.start(),probe.end());
    compatible=true;
   }catch(Exception|OutOfMemoryError ignored){}
   boolean result=compatible;
   home.runOnUiThread(()->{
    if(!probe.equals(pendingFast))return;
    pendingFast=null;
    if(home.isDestroyed()||home.isFinishing())return;
    if(fastTicket==ticket&&probe.equals(fastRequest())){checkedFast=probe;fastCompatible=result;}
    checkFast();
   });
  },"andrik-fast-trim-check").start();
 }
 void leaveMontage(){cancelReverseWork();cancelPartScan();++audioReadTicket;clearLaneWave();cancelColorAnalysis();photos.cancel();studio.cancel();director.cancel();flushPending();invalidateFast();releasePreview();}
 MontageLibrary.Entry storeCreativeDraft(Bundle state,String label)throws org.json.JSONException{
  if(library==null||!durableReady)throw new org.json.JSONException("Хранилище проектов недоступно.");
  flushPending();
  if(unsaved)throw new org.json.JSONException("Сначала сохрани текущий проект.");
  String time=new java.text.SimpleDateFormat("dd.MM HH:mm:ss",java.util.Locale.ROOT).format(new java.util.Date());
  return library.createSeparate(CreativeStoryboard.shorten(label,MontageLibrary.NAME_MAX-19)+" "+time,state);
 }
 MontageLibrary.Entry storeDirectorDraft(Bundle state)throws org.json.JSONException{
  if(library==null||!durableReady)throw new org.json.JSONException("Хранилище проектов недоступно.");
  flushPending();
  if(unsaved)throw new org.json.JSONException("Сначала сохрани текущий проект.");
  String time=new java.text.SimpleDateFormat("dd.MM HH:mm:ss",java.util.Locale.ROOT).format(new java.util.Date());
  return library.createSeparate("Auto Director "+time,state);
 }
 void openDirectorDraft(String id){
  if(!projectIdle()||!durableReady)return;
  flushPending();if(unsaved)return;
  try{library.open(id);activatedProject();}
  catch(org.json.JSONException ex){message("Не удалось открыть черновик. Он доступен в «Мои проекты».");}
  catch(Exception ex){projectError();}
 }
 private int outputLimit(){return quality.getSelectedItemPosition()==1?720:1080;}
 private String rateLabel(int level){
  if(level==0)return "Авто";
  return new String[]{"Авто","Лёгкий","Сбалансированный","Высокий"}[level]+" · "+ExportTuning.mbps(ExportTuning.videoBps(outputLimit(),level));
 }
 private static String fpsLabel(int choice){
  return choice==0?"Авто":"Примерно до "+ExportTuning.targetFps(choice)+" кадр/с";
 }
 private void refreshExportTuning(long durationMs){
  exportBitrate.setText("Видеобитрейт · "+rateLabel(bitrateLevel));
  exportFps.setText("Частота кадров · "+fpsLabel(fpsChoice));
  boolean audio=music!=null||!extraTracks.isEmpty()||clips.stream().anyMatch(clip->clip.audio&&!clip.mute);
  long bytes=ExportTuning.estimatedBytes(durationMs,ExportTuning.videoBps(outputLimit(),bitrateLevel),audio);
  exportEstimate.setText(bytes>0?"Оценка MP4: около "+ExportTuning.mb(bytes)+". Размер зависит от кодирования."
    :bitrateLevel==0?"В режиме «Авто» размер станет известен после экспорта.":"Добавь клип, чтобы увидеть оценку размера.");
 }
 private void pickExportTuning(boolean fps){
  if(importing||home.film.busy||home.isFinishing())return;
  String[] options=new String[4];
  for(int i=0;i<options.length;i++)options[i]=fps?fpsLabel(i):rateLabel(i);
  new AlertDialog.Builder(home).setTitle(fps?"Частота кадров · только понижение":"Целевой видеобитрейт")
   .setSingleChoiceItems(options,fps?fpsChoice:bitrateLevel,(dialog,index)->{
    dialog.dismiss();
    if(importing||home.film.busy||index==(fps?fpsChoice:bitrateLevel))return;
    checkpoint();
    if(fps)fpsChoice=index;else bitrateLevel=index;
    refresh();persist();
   }).setNegativeButton("Отмена",null).show();
 }
 private void export(boolean fast){
  reconcileLinkedAudio();cleanLegacyAudio(true);
  if(fast&&(!fastCompatible||checkedFast==null||!checkedFast.equals(fastRequest()))){checkFast();return;}
  if(loading()||home.film.busy||home.reading||home.modelBusy()){message("Сначала заверши обработку.");return;}
  if(clips.stream().anyMatch(s->!available(s))||music!=null&&!available(music)||extraTracks.stream().anyMatch(t->!available(t.source()))||studioAudio.effect()!=null&&!available(studioAudio.effect().uri())){
   message("В проекте есть недоступные файлы.");return;
  }
  ArrayList<Film.Clip> req=new ArrayList<>();
  try{for(Segment seg:clips)req.add(seg.filmClip());}
  catch(IllegalArgumentException ex){message("Проверь границы фрагментов.");return;}
  releasePreview();
  cancelAccents();
  if(punchNeedsScan()){message("Автоудар: дорожка изменилась. Открой «Автоудар», пересчитай или выключи эффект.");return;}
  boolean started=home.film.exportTimeline(List.copyOf(req),music,aspect.getSelectedItemPosition(),
   outputLimit(),framing.getSelectedItemPosition()==1,false,musicGain,musicDelay,mixOriginal,originalGain,titles,bitrateLevel,fpsChoice,fast,studioAudio,brand,cutVisualizer(),musicCuts,extraTracks,defaultTransition,punchPlan());
  if(started){message("");persist();}
  else message("Экспорт не начался. Причина показана в строке состояния.");
 }
 private long previewStart(Segment seg){try{return seg.begin();}catch(IllegalArgumentException ex){return 0;}}
 private long previewEnd(Segment seg){try{return seg.end();}catch(IllegalArgumentException ex){return Math.min(seg.duration,MontagePolicy.MAX_MS);}}
 private void setPlayhead(long value){
  if(playable==null)return;
  long a=previewStart(playable),b=previewEnd(playable);
  playhead=Math.max(a,Math.min(b,value));
  if(sourceSeek!=null&&!scrubbing)sourceSeek.setProgress((int)(playhead-a));
  previewClock.setText("Исходник · "+MontagePolicy.clock(playhead)+" / "+MontagePolicy.clock(b)+(playable.rate==100?"":" · "+ClipRatePolicy.labels()[ClipRatePolicy.index(playable.rate)]));
 }
 private void refreshPreviewBounds(){
  if(playable==null||sourceSeek==null)return;
  long start=previewStart(playable),end=previewEnd(playable);
  sourceSeek.setMax((int)Math.max(1,end-start));setPlayhead(playhead);
 }
 private void warmImported(List<Segment> imported,int ticket){
  var items=new ArrayList<>(imported);java.util.Collections.reverse(items);
  long budget=MontagePolicy.MAX_MS;
  for(var clip:items){if(!clip.audio)continue;long end=Math.min(clip.duration,MontagePolicy.MAX_MS);if(end<350||end>budget)continue;budget-=end;
   PreviewAudioWarm159.enqueue(home.getApplicationContext(),clip.uri,clip.duration,end,()->fileRequest!=ticket||home.isDestroyed()||home.film.tooHot());
  }
 }
 private void selectImported(){
  monitorVideo=true;
  select(clips.size()-1);
 }
 private void select(int value){select(value,false);}
 private void select(int value,boolean atPointer){
  selected=value;
  playhead=validSelection()?previewStart(clips.get(selected)):0;
  // A tap already sought the ruler. A drag edits the row under a fixed ruler.
  // Import, deletion and card selection move BOTH clocks before starting playback.
  var clock=crossfadeClock();
  if(validSelection()&&selected<clock.starts().size()){
   var clip=clips.get(selected);
   long start=clock.starts().get(selected),end=start+clock.visible().get(selected);
   if(!atPointer)audioCursor=start+clock.head(selected);
   if(audioCursor>=start&&audioCursor<end)
    playhead=Math.min(clip.end()-1,clip.begin()+ClipRatePolicy.sourceOffset(audioCursor-start,clip.rate));
   audioCursorActive=atPointer||audioCursor>0;
  }else{audioCursor=0;audioCursorActive=false;}
  rebuildEdit();refresh();persist();if(!restoring)probeSelectedSource();
  if(!atPointer&&validSelection())audioLane.post(()->audioLane.reveal(audioCursor));
 }
 private boolean validSelection(){return selected>=0&&selected<clips.size();}
 void split(){splitAt(playhead,"Клип разделён. Исходник не изменён.");}
 private void splitAt(long pointer,String success){
  if(!validSelection()||importing)return;
  if(full()){message("В проекте уже 12 клипов. Убери один, чтобы разделить другой.");return;}
  Segment a=clips.get(selected);
  try{
   if(!MontagePolicy.canSplit(a.begin(),pointer,a.end())||!ClipRatePolicy.valid(pointer-a.begin(),a.rate)||!ClipRatePolicy.valid(a.end()-pointer,a.rate)){message("Поставь указатель внутри клипа: с каждой стороны должно остаться не меньше 0,35 с.");return;}
   checkpoint();Segment b=a.copy();clearCopyBinding(b,a);b.incoming=MontageTransitions.Settings.DEFAULT;
   MontageEdgeMotion.Settings original=a.edgeMotion;
   a.edgeMotion=new MontageEdgeMotion.Settings(original.inStyle(),original.inMs(),0,0);
   b.edgeMotion=new MontageEdgeMotion.Settings(0,0,original.outStyle(),original.outMs());
   a.to=MontagePolicy.seconds(pointer);b.from=a.to;clips.add(selected+1,b);
   select(selected+1);persist();message(success);
  }catch(IllegalArgumentException ex){message("Сначала исправь границы клипа.");}
 }
 void applyMark(boolean start){
  if(!validSelection()||!previewReady){message("Открой предпросмотр и передвинь указатель.");return;}
  Segment s=clips.get(selected);
  try{
   if(!ClipRatePolicy.valid(start?s.end()-playhead:playhead-s.begin(),s.rate)){message("Минимальная длина фрагмента — 0,35 с.");return;}
   checkpoint();if(start)s.from=MontagePolicy.seconds(playhead);else s.to=MontagePolicy.seconds(playhead);
   rebuildEdit();refresh();persist();message("");
  }catch(IllegalArgumentException ex){message("Сначала исправь границы клипа.");}
 }
 private void refreshClipTools(){
  if(!clipToolsOpen||!validSelection()){dock.normal();return;}
  var s=clips.get(selected);boolean ready=!loading()&&!home.film.busy&&available(s);
  dock.contextual(()->{clipToolsOpen=false;refreshClipTools();},
   new MontageUi.Dock.Action("Удалить",MontageUi.Icon.DELETE,!loading()&&!home.film.busy,this::removeSelected),
   new MontageUi.Dock.Action(s.mute?"Вкл. звук":"Выкл. звук",s.mute?MontageUi.Icon.VOLUME:MontageUi.Icon.MUTE,ready&&s.audio,()->{
    if(canEditReframe(s))changeMute(s,!s.mute);
   }),
   new MontageUi.Dock.Action("Копия",MontageUi.Icon.COPY,ready&&!full(),this::duplicateSegment),
   sourceMissing(s)?new MontageUi.Dock.Action("Найти исходник",MontageUi.Icon.MEDIA,!loading()&&!home.film.busy,()->findSource(s)):
   new MontageUi.Dock.Action("Разделить",MontageUi.Icon.SPLIT,ready,()->splitVideoOnTimeline(audioCursor)),
   new MontageUi.Dock.Action("Громкость",MontageUi.Icon.VOLUME,ready&&s.audio,()->clipVolume(s)),
   new MontageUi.Dock.Action("Анимации",MontageUi.Icon.MOTION,ready,()->showClipMotion(s)),
   new MontageUi.Dock.Action("Эффекты",MontageUi.Icon.EFFECT,ready,()->showVideoEffects(s)),
   new MontageUi.Dock.Action("Субтитры",MontageUi.Icon.CAPTIONS,ready,this::autoSubtitles),
   new MontageUi.Dock.Action("Автоудар",MontageUi.Icon.PUNCH,ready,this::showPunch),
   new MontageUi.Dock.Action("Цвет",MontageUi.Icon.COLOR,ready,()->gradeClip(s)),
   new MontageUi.Dock.Action("Повернуть",MontageUi.Icon.ROTATE,ready,()->clipRotation(s)),
   new MontageUi.Dock.Action("Реверс",MontageUi.Icon.REVERSE,ready&&!s.sceneLocked,this::reverseSelected),
   new MontageUi.Dock.Action("Кадр и зум",MontageUi.Icon.CROP,ready,()->showReframe(s)),
   new MontageUi.Dock.Action("Маска",MontageUi.Icon.MASK,ready,()->showMask(s)),
   new MontageUi.Dock.Action("Отвязать",MontageUi.Icon.UNLINK,ready&&s.audio,this::detachClipAudio));
 }
 private void clipRotation(Segment s){
  if(!canEditReframe(s))return;
  new AlertDialog.Builder(home).setTitle("Поворот клипа")
   .setSingleChoiceItems(new String[]{"Без поворота","90° вправо","180°","90° влево"},s.turn,(d,w)->{
    if(canEditReframe(s)&&s.turn!=w){changeLook(s,true,w);rebuildEdit();refresh();}
    d.dismiss();
   }).setNegativeButton("Отмена",null).show();
 }
 private void clipVolume(Segment s){
  if(!canEditReframe(s)||!s.audio)return;
  LinearLayout box=MontageUi.column(home);box.setPadding(px(18),px(6),px(18),px(12));
  CheckBox muted=new CheckBox(home);muted.setText("Без звука");muted.setChecked(s.mute);box.addView(muted);
  SeekBar level=reframeSlider(box,"Громкость",0,100,s.gain);
  new AlertDialog.Builder(home).setTitle("Громкость выбранного клипа").setView(box)
   .setNegativeButton("Отмена",null).setPositiveButton("Применить",(d,w)->{
    if(!canEditReframe(s))return;
    if(s.mute==muted.isChecked()&&s.gain==level.getProgress())return;
    checkpoint();monitorVideo=false;if(s.mute!=muted.isChecked())s.mutedByDetach=false;
    s.mute=muted.isChecked();s.gain=level.getProgress();rebuildEdit();refresh();persist();
   }).show();
 }
 private long keyCursor(Segment clip){
  var starts=crossfadeClock().starts();if(selected>=starts.size())return -1;
  long offset=audioCursor-starts.get(selected);
  try{return offset<0||offset>clip.timelineLength()?-1:ReframePolicy.sourceAt(clip.begin(),clip.end(),clip.rate,offset);}
  catch(IllegalArgumentException ex){return -1;}
 }
 private ReframePolicy.Key nearKey(Segment clip,long at){
  if(at<0)return null;
  try{return clip.reframes.stream().filter(k->k.ms()>=clip.begin()&&k.ms()<=clip.end()&&Math.abs(k.ms()-at)<=35)
   .min(java.util.Comparator.comparingLong(k->Math.abs(k.ms()-at))).orElse(null);}
  catch(IllegalArgumentException e){return null;}
 }
 private void refreshKeyButton(){
  boolean shown=validSelection()&&!loading()&&!home.film.busy;header.key.setVisibility(shown?VISIBLE:GONE);if(!shown)return;
  Segment clip=clips.get(selected);long at=keyCursor(clip);boolean remove=nearKey(clip,at)!=null;
  String label=remove?"Удалить ключевой кадр":"Добавить ключевой кадр для зума";
  String badge=remove?"◇−":"◇+";if(!badge.contentEquals(header.key.getText()))header.key.setText(badge);header.key.setEnabled(at>=0);
  header.key.setAlpha(at>=0?1f:.52f);if(!label.equals(header.key.getContentDescription())){header.key.setContentDescription(label);header.key.setTooltipText(label);}
 }
 private void keyAtCursor(){
  if(!validSelection()||!studioIdle())return;
  Segment clip=clips.get(selected);long at=keyCursor(clip);if(at<0)return;
  var old=nearKey(clip,at);
  if(old!=null){
   checkpoint();clip.reframes=ReframePolicy.edit(clip.reframes,old,null);rebuildEdit();refresh();persist();
   message("Ключевой кадр удалён. Можно отменить.");return;
  }
  if(clip.reframes.size()>=ReframePolicy.CAP){message("Максимум 8 ключевых кадров на клип.");return;}
  editReframe(clip,null,at);
 }
 private void duplicateSegment(){
  if(!validSelection()||importing)return;
  if(full()){message("В проекте уже 12 клипов.");return;}
  checkpoint();var original=clips.get(selected);var copy=original.copy();clearCopyBinding(copy,original);clips.add(selected+1,copy);
  select(selected+1);message("Фрагмент добавлен повторно без копирования исходника.");
 }
 private void checkpoint(){
  if(restoring)return;
  closeInline();++posterRequest;posterSegment=null;schedulePoster();
  undoStack.push(history());redoStack.clear();redo.setEnabled(false);redo.setAlpha(.55f);
  if(undoStack.size()>20)undoStack.removeLast();
  undo.setEnabled(true);undo.setAlpha(1f);
 }
 private History history(){return new History(save(),audioCursor,audioCursorActive,playhead,monitorVideo);}
 private void restoreHistory(History item){
  restore(item.state);
  audioCursor=Math.min(projectLength(),item.cursor);audioCursorActive=item.active;
  playhead=item.sourceAt;monitorVideo=item.original||missingMixSource();
  refresh();persist();
 }
 private void undo(){
  if(undoStack.isEmpty()||loading()||home.film.busy)return;
  redoStack.push(history());restoreHistory(undoStack.pop());message("Правка отменена.");
 }
 private void redo(){
  if(redoStack.isEmpty()||loading()||home.film.busy)return;
  undoStack.push(history());restoreHistory(redoStack.pop());message("Правка повторена.");
 }
 void releasePreview(){
  if(effectGallery!=null)effectGallery.dismiss();
  closeProjectPreview();closeInline();
  if(audition!=null){audition.stop();auditionButton.setText("Прослушать здесь");}
  timer.removeCallbacks(tick);
  previewReady=false;scrubbing=false;
  if(video!=null){video.stopPlayback();video=null;}sourceMediaPlayer=null;
  sourcePlayer.removeAllViews();playable=null;sourceSeek=null;playToggle=null;
  previewClock.setVisibility(GONE);
  header.sourceReady(validSelection()&&available(clips.get(selected)),false);
 }
 void cancelColorAnalysis(){if(colorAnalysis!=null)colorAnalysis.dismiss();}
 void closeProjectPreview(){
  ProjectPreview opened=wholePreview;wholePreview=null;
  if(opened!=null)opened.dismiss();
 }
 private void closeInline(){
  if(inlinePreview==null)return;
  ProjectPreview opened=inlinePreview;inlinePreview=null;opened.dismiss();
  ++posterRequest;posterSegment=null;posterTime=-1;header.showPoster(null);
  previewProject.setText("▶");previewProject.setContentDescription("Воспроизвести монтаж");
  header.projectStatus.setText("Предпросмотр монтажа");schedulePoster();
 }
 private boolean missingMixSource(){
  return music!=null&&!available(music)||extraTracks.stream().anyMatch(track->!available(track.source()))
   ||studioAudio.effect()!=null&&!available(studioAudio.effect().uri());
 }
 private void showMonitorStatus(int index){
  if(inlinePreview!=null||index<0||index>=clips.size())return;
  var clip=clips.get(index);
  boolean audible=monitorVideo||!clip.mute&&mixPlan().clip(clip.gain)>0;
  String title=!clip.audio?"без аудио":!audible?"звук выкл.":monitorVideo?"звук видео":"звук в миксе";
  header.projectStatus.setText("Клип "+(index+1)+" · "+title);
 }
 private void refreshMonitor(){
  header.monitor(monitorVideo,previewProject.isEnabled()&&!home.film.busy,!missingMixSource());
  audioLane.monitorVideo(monitorVideo);showSpectrum(audioCursor);
  var clock=crossfadeClock();
  int index=0;
  while(index+1<clock.starts().size()&&audioCursor>=clock.starts().get(index+1))index++;
  if(clips.isEmpty())header.projectStatus.setText("Нет клипов");
  else showMonitorStatus(index);
 }
 private void monitor(boolean original){
  if(monitorVideo==original||loading()||home.film.busy||!previewProject.isEnabled())return;
  if(!original&&missingMixSource()){message("Восстанови доступ к аудиодорожкам микса.");return;}
  boolean resume=inlinePreview!=null&&inlinePreview.playRequested();
  if(inlinePreview!=null)audioCursor=inlinePreview.inlinePosition(audioCursor);
  releasePreview();monitorVideo=original;
  header.position(audioCursor,projectLength());audioLane.follow(audioCursor);refreshMonitor();
  if(resume)toggleInline();else schedulePoster();
 }
 private void toggleInline(){
  if(inlinePreview!=null&&!inlinePreview.inlineFailed()){inlinePreview.inlineToggle();return;}
  if(!previewProject.isEnabled()||home.film.busy||importing||home.isFinishing())return;
  ProjectPreview next=makeProjectPreview(monitorVideo);
  if(next==null)return;
  cancelAccents();releasePreview();
  if(home.resultPlayer!=null)home.resultPlayer.hidePreview();
  inlinePreview=next;posterRequest++;
  long inlineLength=projectLength();
  if(audioCursor>=inlineLength-1)audioCursor=0;
  next.embed(header.projectFrame,header.projectStatus,previewProject,audioCursor,ms->{
   if(inlinePreview!=next)return;
   audioCursor=ms;audioCursorActive=true;header.position(ms,inlineLength);audioLane.follow(ms);showSpectrum(ms);refreshKeyButton();
  });
 }
 private void openProjectPreview(){openProjectPreview(null);}
 private boolean openProjectPreview(LyricTiming lyrics){
  if(!previewProject.isEnabled()||home.film.busy||importing||home.isFinishing())return false;
  ProjectPreview next=makeProjectPreview(false);if(next==null)return false;
  cancelAccents();releasePreview();
  if(home.resultPlayer!=null)home.resultPlayer.hidePreview();
  wholePreview=next;
  if(lyrics!=null)wholePreview.lyricControls(lyrics);else if(audioCursorActive)wholePreview.startAt(audioCursor);
  wholePreview.show();return true;
 }
 private ProjectPreview makeProjectPreview(boolean original){
  reconcileLinkedAudio();cleanLegacyAudio(true);
  ArrayList<Film.Clip> sequence=new ArrayList<>();
  try{
   for(Segment seg:clips){
    if(!available(seg)){message("Не найден исходный файл клипа.");return null;}
    sequence.add(seg.filmClip(original));
   }
   if(original)return new ProjectPreview(home,sequence,null,aspect.getSelectedItemPosition(),
    framing.getSelectedItemPosition()==1,false,0,0,false,100,List.of(),titles,StudioAudio.Settings.DEFAULT,brand,
    cutVisualizer(),List.of(),List.of(),defaultTransition,punchPlan());
   if(music!=null&&!available(music)){message("Выбери музыку заново.");return null;}
   if(studioAudio.effect()!=null&&!available(studioAudio.effect().uri())){message("Выбери звуковой эффект заново.");return null;}
   if(extraTracks.stream().anyMatch(t->!available(t.source()))){message("Одна из аудиодорожек недоступна.");return null;}
  }catch(IllegalArgumentException problem){message("Проверь границы клипов.");return null;}
  // An outdated beat analysis has no hits. It must not block listening to newly added footage.
  return new ProjectPreview(home,sequence,music,aspect.getSelectedItemPosition(),
   framing.getSelectedItemPosition()==1,false,musicGain,musicDelay,mixOriginal,originalGain,audioCursorActive?audioMarks:accents,titles,studioAudio,brand,cutVisualizer(),musicCuts,extraTracks,defaultTransition,punchPlan());
 }
 private void preview(Segment seg){
  releasePreview();playable=seg;
  final long begin,end;
  try{begin=seg.begin();end=seg.end();}catch(IllegalArgumentException ex){message("Сначала исправь границы клипа.");return;}
  VideoView chosen=new VideoView(home);video=chosen;header.sourceReady(true,true);
  Button backToEdit=MontageUi.add(sourcePlayer,"К монтажу",false,this::releasePreview);
  backToEdit.setContentDescription("Закрыть просмотр исходника");
  LayoutParams lp=new LayoutParams(-1,px(Math.min(155,Math.max(76,getResources().getConfiguration().screenHeightDp/5))));sourcePlayer.addView(chosen,lp);
  sourceSeek=new SeekBar(home);sourceSeek.setContentDescription("Позиция в выбранном клипе");
  sourceSeek.setMinimumHeight(px(48));sourceSeek.setMax((int)(end-begin));sourcePlayer.addView(sourceSeek);
  playToggle=addButton(sourcePlayer,"Воспроизвести",Home.CARD,()->{
   if(!previewReady||video==null)return;
   if(video.isPlaying()){video.pause();playToggle.setText("Воспроизвести");}
   else{
    if(playhead>=previewEnd(seg)){setPlayhead(previewStart(seg));video.seekTo((int)Math.min(Integer.MAX_VALUE,playhead));}
    try{
     if(seg.rate!=100&&sourceMediaPlayer!=null)sourceMediaPlayer.setPlaybackParams(
      new android.media.PlaybackParams().setSpeed(seg.rate*.01f).setPitch(1f));
     video.start();playToggle.setText("Пауза");
    }catch(RuntimeException unsupported){video.pause();message("Предпросмотр этой скорости недоступен для этого файла.");}
   }
  });
  playToggle.setEnabled(false);sourceSeek.setEnabled(false);
  sourceSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onStartTrackingTouch(SeekBar bar){scrubbing=true;if(video!=null){video.pause();playToggle.setText("Воспроизвести");}}
   public void onStopTrackingTouch(SeekBar bar){scrubbing=false;}
   public void onProgressChanged(SeekBar bar,int progress,boolean user){
    if(!user||chosen!=video||!previewReady)return;
    setPlayhead(previewStart(seg)+progress);
    chosen.seekTo((int)Math.min(Integer.MAX_VALUE,playhead));
   }
  });
  chosen.setOnPreparedListener(mp->{
   if(chosen!=video)return;
   sourceMediaPlayer=mp;previewReady=true;sourceSeek.setEnabled(true);playToggle.setEnabled(true);
   // Opening the source is independent of every project mute and music setting.
   mp.setVolume(1f,1f);
   setPlayhead(Math.max(begin,Math.min(end,playhead)));
   chosen.seekTo((int)Math.min(Integer.MAX_VALUE,playhead));
   previewClock.setVisibility(VISIBLE);timer.post(tick);
  });
  chosen.setOnCompletionListener(mp->{if(chosen==video&&playToggle!=null)playToggle.setText("Воспроизвести");});
  chosen.setOnErrorListener((mp,what,extra)->{if(chosen==video){releasePreview();message("Не удалось открыть предпросмотр. Клип → Найти исходник: выбери тот же ролик заново.");probeSelectedSource();}return true;});
  chosen.setVideoURI(seg.uri);
  chosen.post(()->{if(video==chosen)chosen.requestRectangleOnScreen(new android.graphics.Rect(0,0,chosen.getWidth(),chosen.getHeight()));});
 }
 private void thumbnail(Button button,Bitmap bitmap){
  BitmapDrawable icon=new BitmapDrawable(getResources(),bitmap);icon.setBounds(0,0,px(104),px(58));
  button.setCompoundDrawables(null,icon,null,null);button.setCompoundDrawablePadding(px(5));
 }
 private void requestThumbnail(Uri uri){
  if(loadingThumbs.contains(uri)||missingThumbs.contains(uri)||!loadingThumbs.isEmpty())return;
  loadingThumbs.add(uri);
  new Thread(()->{
   Bitmap frame=null;
   try(MediaMetadataRetriever r=new MediaMetadataRetriever()){
    r.setDataSource(home,uri);frame=r.getScaledFrameAtTime(0,MediaMetadataRetriever.OPTION_CLOSEST_SYNC,160,90);
   }catch(Exception ignored){}
   Bitmap found=frame;
   home.runOnUiThread(()->{
    loadingThumbs.remove(uri);if(home.isDestroyed())return;
    if(found!=null){
     thumbnails.put(uri,found);refreshVideoArt();
     if(inlinePreview==null&&posterSegment!=null&&uri.equals(posterSegment.uri)&&!posterWorking)schedulePoster();
     for(int i=0;i<strip.getChildCount();i++){
      View view=strip.getChildAt(i);
      if(view instanceof Button button&&uri.equals(button.getTag()))thumbnail(button,found);
     }
    }else if(missingThumbs.size()<64)missingThumbs.add(uri);
    for(Segment seg:clips){
     if(available(seg)&&thumbnails.get(seg.uri)==null&&!missingThumbs.contains(seg.uri)){
      if(missingThumbs.size()<64)requestThumbnail(seg.uri);break;
     }
    }
   });
  },"andrik-timeline-thumbnail").start();
 }
 private boolean retainDurableVideo(Uri uri){
  if(readable.contains(uri.toString())||folderReadable(uri)||StudioPhotoProvider.contains(home,uri))return true;
  try{
   home.getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
   readable.add(uri.toString());return true;
  }catch(SecurityException ex){return false;}
 }
 private void retain(Uri uri){
  sessionReadable.add(uri.toString());
  if(folderReadable(uri))return;
  try{home.getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);readable.add(uri.toString());}
  catch(SecurityException ignored){}
 }
 private boolean folderReadable(Uri uri){
  for(Uri root:folderGrants)if(LocalMediaScan.isChild(root,uri))return true;
  return false;
 }
 private boolean available(Uri uri){return readable.contains(uri.toString())||sessionReadable.contains(uri.toString())||folderReadable(uri)||StudioPhotoProvider.contains(home,uri);}
 private boolean available(Segment item){
  return !unavailableSources.contains(item.uri)&&(item.vpsName==null?available(item.uri):VpsMediaDownload.matchesVideo(home,item.uri,item.vpsName));
 }
 boolean usesFolder(Uri root){
  if(root==null)return false;
  for(Segment seg:clips)if(LocalMediaScan.isChild(root,seg.uri))return true;
  if(LocalMediaScan.isChild(root,music)||extraTracks.stream().anyMatch(t->LocalMediaScan.isChild(root,t.source())))return true;
  if(library==null)return !durableReady;
  try{
   for(var entry:library.entries()){
    if(references(root,library.read(entry.id())))return true;
   }
   for(History item:undoStack)if(references(root,item.state))return true;
   for(History item:redoStack)if(references(root,item.state))return true;
   return false;
  }catch(Exception unsafeToRelease){return true;}
 }
 private boolean references(Uri root,Bundle state){
  for(int i=0;i<Math.min(CAP,state.getInt("count"));i++){
   Bundle item=state.getBundle("clip."+i);String href=item==null?null:item.getString("uri");
   if(href!=null&&LocalMediaScan.isChild(root,Uri.parse(href)))return true;
  }
  String track=state.getString("music");
  return track!=null&&LocalMediaScan.isChild(root,Uri.parse(track))
   ||ExtraAudioTracks.decode(state.getString("extraAudio")).stream().anyMatch(t->LocalMediaScan.isChild(root,t.source()));
 }
 private void refreshGrants(){
  readable.clear();folderGrants.clear();
  for(android.content.UriPermission permission:home.getContentResolver().getPersistedUriPermissions()){
   if(!permission.isReadPermission())continue;
   Uri uri=permission.getUri();
   readable.add(uri.toString());
   if(LocalMediaScan.localFolder(uri))folderGrants.add(uri);
  }
 }
 boolean sourceMissing(Segment seg){return !available(seg);}
 // A persisted grant can survive a move/deletion. Probe only the selected SAF
 // document on a worker; never enumerate the provider or open all timeline clips.
 private void probeSelectedSource(){
  if(!validSelection()||sourceProbe!=null||!"montage".equals(home.activePanel))return;
  Segment seg=clips.get(selected);Uri uri=seg.uri;
  if(seg.vpsName!=null||!available(uri)||StudioPhotoProvider.contains(home,uri))return;
  String id=importProjectId();var token=new android.os.CancellationSignal();
  sourceProbe=token;timer.postDelayed(probeTimeout,4000);
  new Thread(()->{
   Boolean accessible=null;
   try(var fd=home.getContentResolver().openAssetFileDescriptor(uri,"r",token)){if(fd!=null)accessible=true;}
   catch(java.io.FileNotFoundException|SecurityException ex){accessible=false;}
   catch(Exception ignored){} // Offline or cancelled provider: don't infer that the draft is broken.
   Boolean result=accessible;
   home.runOnUiThread(()->{
    if(sourceProbe!=token)return;
    sourceProbe=null;timer.removeCallbacks(probeTimeout);
    if(home.isDestroyed()||home.isFinishing()||!"montage".equals(home.activePanel))return;
    if(!java.util.Objects.equals(id,importProjectId())||!validSelection()||!clips.get(selected).uri.equals(uri)){probeSelectedSource();return;}
    if(token.isCanceled()||result==null)return;
    boolean changed=result?unavailableSources.remove(uri):unavailableSources.add(uri);
    if(changed){rebuildEdit();refresh();}
   });
  },"andrik-source-access").start();
 }
 void findSource(Segment clip){
  if(!studioIdle()||!validSelection()||clips.get(selected)!=clip)return;
  relinkTarget=new RelinkTarget(clip,importProjectId(),home.generation,++fileRequest);
  try{home.startActivityForResult(ClipSourcePicker.files(1),MontageRelink.PICK);}
  catch(android.content.ActivityNotFoundException|SecurityException ex){relinkTarget=null;message("Не удалось открыть выбор файла.");}
 }
 private boolean sameRelink(RelinkTarget target){
  return !home.isFinishing()&&!home.isDestroyed()&&target.ticket()==fileRequest&&target.generation()==home.generation&&
   java.util.Objects.equals(importProjectId(),target.project())&&validSelection()&&clips.get(selected)==target.segment();
 }
 void relinkResult(int result,Intent data){
  var target=relinkTarget;relinkTarget=null;
  if(target==null||result!=android.app.Activity.RESULT_OK||!sameRelink(target)||!studioIdle())return;
  Uri next=data==null?null:data.getData();
  if(next==null||!"content".equals(next.getScheme())||next.getAuthority()==null||next.toString().length()>2048||
    data.getClipData()!=null&&data.getClipData().getItemCount()>1||(data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION)==0){
   message("Нет доступа к видео. Выбери один исходный ролик через «Файлы».");return;
  }
  if(!relinkReading.compareAndSet(false,true)){message("Поставщик файлов ещё отвечает. Повтори попытку позднее.");return;}
  importing=true;refresh();message("Проверяю исходный ролик…");
  Runnable timeout=()->{
   if(target.ticket()!=fileRequest||home.isDestroyed())return;
   ++fileRequest;importing=false;refresh();message("Файл не ответил вовремя. Попробуй локальную копию в «Файлах».");
  };
  relinkTimeout=timeout;timer.postDelayed(timeout,12000);
  new Thread(()->{
   Film.Meta candidate=null;String name=null;
   try{
    candidate=new Film.Meta(home.getApplicationContext(),next);
    try(var cursor=home.getContentResolver().query(next,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){
     if(cursor!=null&&cursor.moveToFirst())name=cursor.getString(0);
    }catch(Exception ignored){}
   }catch(Exception ignored){}
   Film.Meta meta=candidate;String fileName=name==null?"":name.replaceAll("[\\p{Cntrl}\\p{Cf}]"," ").strip();
   relinkReading.set(false);
   home.runOnUiThread(()->{
    timer.removeCallbacks(timeout);if(relinkTimeout==timeout)relinkTimeout=null;
    if(home.isDestroyed()||target.ticket()!=fileRequest)return;
    importing=false;refresh();
    if(!sameRelink(target)||!studioIdle())return;
    var clip=target.segment();
    if(meta==null||meta.ms!=clip.duration||meta.w!=clip.width||meta.h!=clip.height||meta.audio!=clip.audio){
     message("Ролик не подходит. Нужен оригинал: "+clip.width+"×"+clip.height+", "+durationText(clip.duration)+(clip.audio?", со звуком.":", без звука."));return;
    }
    long n=clips.stream().filter(s->s.uri.equals(clip.uri)).count();message("");
    new AlertDialog.Builder(home).setTitle("Привязать этот ролик?")
     .setMessage((fileName.isEmpty()?"":"«"+fileName.substring(0,Math.min(fileName.length(),120))+"»\n\n")+"Совпали размер кадра, длительность и наличие звука. Убедись, что выбрал ту же запись. Фрагментов в этом проекте: "+n+". Обрезки и правки сохранятся.")
     .setNegativeButton("Отмена",null).setPositiveButton("Привязать",(d,w)->{
      if(!sameRelink(target)||!studioIdle())return;
      Bundle nextDraft;
      try{nextDraft=MontageRelink.replace(save(),clip.uri,next,meta);}catch(IllegalArgumentException ex){
       message(ex.getMessage()==null?"Исходник не подходит для всех фрагментов.":ex.getMessage());return;
      }
      refreshGrants(); // Revalidate prior grants. Never rely on session-only permission after restart.
      if(!retainDurableVideo(next)){message("Постоянный доступ не получен. Выбери ролик через «Файлы». Черновик не изменён.");return;}
      long previousCursor=audioCursor,previousPlayhead=playhead;boolean wasActive=audioCursorActive;
      if(sourceProbe!=null)sourceProbe.cancel();
      checkpoint();releasePreview();unavailableSources.remove(next);missingThumbs.remove(next);failedWaves.remove(next);thumbnails.remove(next);laneWaves.remove(next);
      restore(nextDraft);audioCursor=previousCursor;audioCursorActive=wasActive;playhead=previousPlayhead;refresh();persist();
      message("Исходник привязан. Фрагментов: "+n+".");
     }).show();
   });
  },"andrik-relink-video").start();
 }
 void recheckMedia(){
  unavailableSources.removeIf(uri->clips.stream().noneMatch(s->s.uri.equals(uri)));
  schedulePoster();timer.removeCallbacks(wavesLater);timer.postDelayed(wavesLater,330);
  HashSet<String> previous=new HashSet<>(readable);
  refreshGrants();
  if(!previous.equals(readable)||clips.stream().anyMatch(s->s.vpsName!=null)){rebuildEdit();refresh();}
  ensureTimelineMusic();probeSelectedSource();
 }
 private void loadDraft(){
  refreshGrants();
  var prefs=home.getSharedPreferences(STORE_NAME,android.content.Context.MODE_PRIVATE);
  try{
   library=new MontageLibrary(prefs);
   Bundle saved=library.read(library.active().id());
   if(saved!=null)restore(saved);
   durableReady=true;
   projectHeading();
  }catch(Exception e){
   durableReady=false;
   if(library!=null){
    projectHeading();
    message("Этот черновик не открылся. Открой другой через «Мои проекты». Этот не будет перезаписан.");
   }else{
    projectName.setText("Черновики недоступны");
    try{String original=prefs.getString("project",null);if(original!=null)restore(MontageDraft.decode(original));}catch(Exception ignored){}
    message("Не удалось открыть хранилище проектов. Существующие данные не перезаписаны; новые правки не сохраняются.");
   }
  }
 }
 private void projectHeading(){
  projectName.setText(library.active().name());header.saved(unsaved,durableReady);
 }
 private void persist(){
  if(restoring||export==null||!durableReady||library==null)return;
  unsaved=true;header.saved(true,true);
  timer.removeCallbacks(saveLater);
  try{library.save(save());timer.postDelayed(saveLater,650);}
  catch(Exception ignored){message("Не удалось сохранить черновик. Освободи место и повтори правку.");}
 }
 void flushPending(){
  timer.removeCallbacks(saveLater);
  if(!unsaved||restoring||!durableReady||library==null)return;
  try{library.flush(save());unsaved=false;header.saved(false,true);}
  catch(Exception ignored){header.saved(true,true);message("Не удалось сохранить черновик. Освободи место и повтори правку.");}
 }
 private boolean projectIdle(){
  if(home.film.busy||loading()){message("Сначала дождись завершения импорта или экспорта.");return false;}
  return library!=null;
 }
 private void activatedProject()throws Exception{
  // Fail closed until the newly active project has been loaded successfully.
  durableReady=false;unsaved=false;timer.removeCallbacks(saveLater);invalidateFast();
  Bundle state=library.read(library.active().id());
  if(state==null)state=new Bundle();
  refreshGrants();
  home.clearMontagePicker();
  cancelImport();
  redoStack.clear();undoStack.clear();
  restore(state);
  durableReady=true;
  projectHeading();
  if(home.resultPlayer!=null)home.resultPlayer.hidePreview();
  stripScroll.scrollTo(0,0);
  refresh();
  home.dashboard.post(()->{if("montage".equals(home.activePanel))home.dashboard.scrollTo(0,0);});
 }
 private void projectError(){
  Toast.makeText(home,"Не удалось изменить проект. Проверь имя, свободное место и лимит проектов.",Toast.LENGTH_LONG).show();
 }
 void cancelReverseWork(){if(reverseCancel!=null)reverseCancel.set(true);}
 void reverseSelected(){
  if(!validSelection()||!projectIdle())return;
  Segment before=clips.get(selected);
  if(!available(before)||before.sceneLocked||!durableReady){
   message("Открой доступный и незакреплённый клип в сохранённом проекте.");return;
  }
  long from,to;
  try{from=before.begin();to=before.end();ReverseClipPolicy.count(from,to);}
  catch(IllegalArgumentException ex){message("Проверь границы: для обратного хода нужно не меньше 0,35 секунды.");return;}
  new AlertDialog.Builder(home).setTitle("Обратный ход")
   .setMessage("Отрезок "+MontagePolicy.seconds(to-from)+" с пойдёт задом наперёд целиком. Копия до 720p без звука клипа; отдельная музыка останется на месте. Исходник не изменится. Длинный отрезок может обрабатываться долго.")
   .setNegativeButton("Отмена",null).setPositiveButton("Развернуть",(d,w)->{
    if(canEditReframe(before)&&available(before))startReverse(before,from,to);
   }).show();
 }
 private void startReverse(Segment before,long from,long to){
  releasePreview();
  int index=selected,ticket=++fileRequest,generation=home.generation;
  String project=importProjectId();
  importing=true;refresh();
  var context=home.getApplicationContext();
  var cancelled=new java.util.concurrent.atomic.AtomicBoolean();reverseCancel=cancelled;
  var bar=new ProgressBar(home,null,android.R.attr.progressBarStyleHorizontal);
  bar.setMax(100);
  var holder=MontageUi.column(home);holder.setPadding(px(24),px(16),px(24),0);holder.addView(bar);
  var dialog=new AlertDialog.Builder(home).setTitle("Готовлю обратный ход…").setView(holder)
   .setNegativeButton("Отменить",(d,w)->cancelled.set(true)).create();
  dialog.setCanceledOnTouchOutside(false);dialog.setOnCancelListener(d->cancelled.set(true));dialog.show();
  if(dialog.getWindow()!=null)dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  new Thread(()->{
   ReverseClip.Copy result=null;String problem=null;
   try{
    result=ReverseClip.render(context,before.uri,from,to,()->cancelled.get()||fileRequest!=ticket||home.film.tooHot(),
     percent->home.runOnUiThread(()->{if(dialog.isShowing())bar.setProgress(percent);}));
   }catch(Exception|OutOfMemoryError ex){
    problem=home.film.tooHot()?"Телефон перегрелся. Дай ему остыть.":ex instanceof java.io.IOException&&ex.getMessage()!=null?ex.getMessage():"Не удалось развернуть этот клип. Попробуй короткий локальный MP4.";
   }
   ReverseClip.Copy ready=result;String failure=problem;
   home.runOnUiThread(()->{
    dialog.dismiss();
    if(reverseCancel==cancelled)reverseCancel=null;
    if(ticket!=fileRequest||home.isDestroyed()||home.isFinishing()){
     if(ready!=null)ready.file().delete();return;
    }
    importing=false;refresh();
    if(cancelled.get()||generation!=home.generation||!"montage".equals(home.activePanel)
       ||!java.util.Objects.equals(project,importProjectId())||index>=clips.size()||clips.get(index)!=before){
     if(ready!=null)ready.file().delete();return;
    }
    if(ready==null){message(failure);return;}
    long usable=Math.min(to-from,ready.meta().ms);
    if(!ClipRatePolicy.valid(usable,before.rate)){
     ready.file().delete();message("Копия слишком короткая для выбранной скорости.");return;
    }
    var replacement=new Segment(ready.uri(),ready.meta().ms,ready.meta().w,ready.meta().h,false);
    replacement.to=MontagePolicy.seconds(usable);replacement.turn=before.turn;replacement.color=before.color;
    replacement.rate=before.rate;replacement.gain=before.gain;replacement.mute=true;
    replacement.sceneName=before.sceneName;replacement.sceneNote=before.sceneNote;
    replacement.reframes=ReverseClipPolicy.shiftKeys(before.reframes,from,from+usable);
    replacement.videoFx=before.videoFx;replacement.fxIntensity=before.fxIntensity;
    replacement.incoming=before.incoming;replacement.edgeMotion=before.edgeMotion;replacement.mask=before.mask;
    checkpoint();clips.set(index,replacement);select(index);persist();message("Обратный ход применён. Для возврата нажми «Отменить».");
   });
  },"andrik-reverse-clip").start();
 }
 private boolean canEditReframe(Segment seg){
  return validSelection()&&clips.get(selected)==seg&&!importing&&!home.film.busy&&!home.isFinishing();
 }
 void showReframe(Segment seg){
  if(!canEditReframe(seg))return;
  long begin,end;
  try{begin=seg.begin();end=seg.end();}catch(IllegalArgumentException ex){message("Сначала исправь границы клипа.");return;}
  if(video!=null&&video.isPlaying()){video.pause();if(playToggle!=null)playToggle.setText("Воспроизвести");}
  ScrollView scroll=new ScrollView(home);
  LinearLayout box=new LinearLayout(home);box.setOrientation(VERTICAL);box.setPadding(px(16),px(6),px(16),px(10));scroll.addView(box);
  label(box,"Задай минимум две точки для движения. Одна точка задаёт постоянный кадр. Результат смотри в предпросмотре всего проекта.",14,Home.SUBTLE);
  AlertDialog d=new AlertDialog.Builder(home).setTitle("Кадр и зум · клип "+(selected+1))
   .setView(scroll).setNegativeButton("Закрыть",null).create();
  for(ReframePolicy.Key k:seg.reframes){
   String where=k.ms()<begin||k.ms()>end?"Исходник "+MontagePolicy.clock(k.ms())+" · за обрезкой":MontagePolicy.clock(ClipRatePolicy.duration(k.ms()-begin,seg.rate));
   addButton(box,where+" · "+k.zoom()+"%\nСмещение: "+k.x()+" / "+k.y(),Home.CARD,()->{d.dismiss();editReframe(seg,k);});
  }
  if(seg.reframes.size()<ReframePolicy.CAP)
   addButton(box,"+ Добавить ключевой кадр",Home.MAIN_ACTION,()->{d.dismiss();editReframe(seg,null);});
  else label(box,"Добавлено 8 из 8 точек.",14,Home.SUBTLE);
  if(previewProject.isEnabled())
   addButton(box,"Предпросмотр всего проекта",Home.CARD,()->{d.dismiss();openProjectPreview();});
  d.show();
 }
 private SeekBar reframeSlider(LinearLayout box,String description,int min,int max,int value){
  TextView info=label(box,description+": "+value+"%",14,Home.SUBTLE);
  SeekBar bar=new SeekBar(home);bar.setId(View.generateViewId());info.setLabelFor(bar.getId());
  bar.setContentDescription(description);bar.setMax(max-min);bar.setProgress(value-min);bar.setMinimumHeight(px(48));
  bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   @Override public void onProgressChanged(SeekBar s,int progress,boolean user){info.setText(description+": "+(progress+min)+"%");}
   @Override public void onStartTrackingTouch(SeekBar s){}
   @Override public void onStopTrackingTouch(SeekBar s){}
  });
  box.addView(bar,new LayoutParams(-1,-2));return bar;
 }
 private void editReframe(Segment seg,ReframePolicy.Key old){editReframe(seg,old,-1);}
 private void editReframe(Segment seg,ReframePolicy.Key old,long fixedSource){
  if(!canEditReframe(seg))return;
  final long begin,end;
  try{begin=seg.begin();end=seg.end();}catch(IllegalArgumentException ex){return;}
  long length=seg.timelineLength();
  boolean hidden=old!=null&&(old.ms()<begin||old.ms()>end);
  long source=fixedSource>=0?fixedSource:old!=null?old.ms():Math.max(begin,Math.min(end,playhead));
  long clipMs=ClipRatePolicy.duration(Math.max(0,Math.min(end,source)-begin),seg.rate);
  if(old==null&&seg.reframes.stream().anyMatch(k->k.ms()==source)){
   clipMs=length;
   if(seg.reframes.stream().anyMatch(k->k.ms()==end)){
    clipMs=0;
    for(int n=1;n<=ReframePolicy.CAP;n++){
     long candidate=length*n/(ReframePolicy.CAP+1);
     long at=ReframePolicy.sourceAt(begin,end,seg.rate,candidate);
     if(seg.reframes.stream().noneMatch(k->k.ms()==at)){clipMs=candidate;break;}
    }
   }
  }
  final long initialMs=clipMs;
  ScrollView scroll=new ScrollView(home);
  LinearLayout box=new LinearLayout(home);box.setOrientation(VERTICAL);box.setPadding(px(18),px(6),px(18),px(12));scroll.addView(box);
  if(hidden)label(box,"Точка за обрезкой. Сохранение перенесёт её внутрь фрагмента.",14,Home.SUBTLE);
  EditText time=titleNumber(box,"Время от начала клипа, до "+MontagePolicy.seconds(length)+" с",initialMs);
  if(fixedSource>=0){
   time.setEnabled(false);
   label(box,"◇+ ставит точку у указателя. Две точки с разным масштабом дают плавное приближение или отдаление.",14,Home.SUBTLE);
  }
  var pose=ReframePolicy.at(seg.reframes,source);float room=Math.abs(pose.scale()-1);
  int initialX=room>0?Math.round(-100*pose.tx()/room):0,initialY=room>0?Math.round(100*pose.ty()/room):0;
  SeekBar scale=reframeSlider(box,"Масштаб",ReframePolicy.MIN_ZOOM,ReframePolicy.MAX_ZOOM,old!=null?old.zoom():Math.round(pose.scale()*100));
  SeekBar x=reframeSlider(box,"Горизонталь: влево − / вправо +",-100,100,old==null?initialX:old.x());
  SeekBar y=reframeSlider(box,"Вертикаль: вверх − / вниз +",-100,100,old==null?initialY:old.y());
  label(box,"100% возвращает исходный размер. Ниже 100% вокруг клипа появятся поля.",14,Home.SUBTLE);
  TextView status=label(box,"",14,0xffffd6aa);
  AlertDialog.Builder builder=new AlertDialog.Builder(home).setTitle(old==null?"Новый ключевой кадр":"Изменить ключевой кадр")
   .setView(scroll).setNegativeButton(fixedSource>=0?"Отмена":"Назад",(d,w)->{if(fixedSource<0)showReframe(seg);}).setPositiveButton("Сохранить",null);
  if(old!=null)builder.setNeutralButton("Убрать",(d,w)->{
   if(canEditReframe(seg)){checkpoint();seg.reframes=ReframePolicy.edit(seg.reframes,old,null);rebuildEdit();refresh();persist();showReframe(seg);}
  });
  AlertDialog d=builder.create();d.show();
  d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   if(!canEditReframe(seg))return;
   try{
    long local=MontagePolicy.milliseconds(time.getText().toString());
    long at=fixedSource>=0?fixedSource:old!=null&&!hidden&&local==initialMs?old.ms():ReframePolicy.sourceAt(begin,end,seg.rate,local);
    ReframePolicy.Key next=new ReframePolicy.Key(at,scale.getProgress()+ReframePolicy.MIN_ZOOM,x.getProgress()-100,y.getProgress()-100);
    if(!next.equals(old)){
     List<ReframePolicy.Key> changed=ReframePolicy.edit(seg.reframes,old,next);
     checkpoint();seg.reframes=changed;rebuildEdit();refresh();persist();
    }
    d.dismiss();if(fixedSource<0)showReframe(seg);
   }catch(IllegalArgumentException ex){status.setText(ex.getMessage()==null?"Проверь время и положение кадра.":ex.getMessage());}
  });
 }
 private EditText titleNumber(LinearLayout box,String description,long millis){
  TextView lab=label(box,description,14,Home.SUBTLE);
  EditText e=new EditText(home);e.setId(View.generateViewId());lab.setLabelFor(e.getId());
  e.setTextColor(Color.WHITE);e.setSingleLine(true);e.setText(MontagePolicy.seconds(millis));
  e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
  e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(12)});box.addView(e);return e;
 }
 void editScene(Segment current){
  if(importing||home.film.busy||!validSelection()||clips.get(selected)!=current)return;
  ScrollView scroll=new ScrollView(home);
  LinearLayout box=MontageUi.column(home);box.setPadding(px(18),px(6),px(18),px(12));scroll.addView(box);
  label(box,"Название и план видны только в проекте. Текст в видео добавляется на вкладке «Текст».",14,Home.SUBTLE);
  EditText name=sceneInput(box,"Название сцены",current.sceneName,SceneDraftPolicy.NAME_LIMIT,false);
  EditText note=sceneInput(box,"Заметка: действие, ракурс, промпт",current.sceneNote,SceneDraftPolicy.NOTE_LIMIT,true);
  CheckBox lock=new CheckBox(home);lock.setText("Защитить от массовой смены цвета");lock.setTextColor(MontageUi.INK);
  lock.setChecked(current.sceneLocked);lock.setMinHeight(px(48));box.addView(lock);
  TextView error=label(box,"",14,0xffffd6aa);
  AlertDialog dialog=new AlertDialog.Builder(home).setTitle("План сцены").setView(scroll)
   .setNegativeButton("Отмена",null).setPositiveButton("Сохранить",null).show();
  if(home.studioModel()!=null&&home.studioModel().isReady()&&!current.sceneLocked){
   final boolean[] generating={false};
   Button ai=MontageUi.button(home,"Предложить другой план сцены",false,()->{});
   box.addView(ai,box.indexOfChild(error));
   ai.setOnClickListener(v->{
    if(generating[0]){home.localModel.cancel();return;}
    if(lock.isChecked()){error.setText("Сначала отключи закрепление сцены.");return;}
    if(!studioIdle()||!home.powerReady())return;
    generating[0]=true;ai.setText("Остановить генерацию");note.setEnabled(false);
    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
    home.localModel.ask("Предложи один новый ракурс и движение камеры, двумя короткими фразами. Сцена: "+
     CreativeStoryboard.shorten(name.getText()+" / "+note.getText(),410),(ok,response)->{
      generating[0]=false;if(!dialog.isShowing()||home.isDestroyed())return;
      ai.setText("Предложить другой план сцены");note.setEnabled(true);
      dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
      if(!ok){error.setText(response);return;}
      note.setText(CreativeStoryboard.shorten(response,SceneDraftPolicy.NOTE_LIMIT));
      error.setText("Проверь заметку и сохрани нужный вариант. Само видео не меняется.");
     });
   });
   dialog.setOnDismissListener(d->{if(generating[0])home.localModel.cancel();});
  }
  dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   if(importing||home.film.busy||!validSelection()||clips.get(selected)!=current){dialog.dismiss();return;}
   try{
    String n=SceneDraftPolicy.name(name.getText().toString()),d=SceneDraftPolicy.note(note.getText().toString());
    boolean protectedScene=lock.isChecked();
    if(!n.equals(current.sceneName)||!d.equals(current.sceneNote)||protectedScene!=current.sceneLocked){
     checkpoint();current.sceneName=n;current.sceneNote=d;current.sceneLocked=protectedScene;rebuildEdit();refresh();persist();
    }
    dialog.dismiss();
   }catch(IllegalArgumentException failure){error.setText(failure.getMessage());}
  });
 }
 private static final String[] MANUAL_LOOKS={"Исходный цвет","Слегка светлее","Слегка контрастнее"};
 void gradeClip(Segment clip){
  if(!studioIdle()||!validSelection()||clips.get(selected)!=clip)return;
  String[] looks=MANUAL_LOOKS;
  if(SceneGrade.automatic(clip.color))looks=new String[]{"Исходный цвет","Слегка светлее","Слегка контрастнее","Автовыравнивание (текущее)"};
  new AlertDialog.Builder(home).setTitle("Цвет клипа").setItems(looks,(d,i)->{
   if(i<3&&studioIdle()&&validSelection()&&clips.get(selected)==clip&&i!=clip.color){
    changeLook(clip,false,i);rebuildEdit();refresh();
   }
  }).setNegativeButton("Закрыть",null).show();
 }
 String clipLook(Segment clip){return SceneGrade.automatic(clip.color)?"Автовыравнивание":MANUAL_LOOKS[clip.color];}
 void gradeScenes(){
  if(!studioIdle()||clips.isEmpty())return;
  LinearLayout fields=MontageUi.column(home);fields.setPadding(px(18),px(6),px(18),px(12));
  ScrollView scroll=new ScrollView(home);scroll.addView(fields);
  label(fields,"Автоцвет сравнит кадры всех клипов и мягко сблизит яркость, контраст и оттенок. Закреплённые сцены служат ориентиром и остаются без изменений.",14,Home.SUBTLE);
  Spinner strength=choice(fields,"Сила выравнивания",new String[]{"Мягкая · 45%","Умеренная · 70%","Полная · 100%"});strength.setSelection(1);
  AlertDialog dialog=new AlertDialog.Builder(home).setTitle("Цвет всех сцен").setView(scroll).setNegativeButton("Закрыть",null).create();
  MontageUi.add(fields,"Автовыравнивание цвета",true,()->{
   int percent=new int[]{45,70,100}[strength.getSelectedItemPosition()];
   dialog.dismiss();autoGradeScenes(percent);
  });
  if(clips.stream().anyMatch(c->SceneGrade.automatic(c.color)))
   MontageUi.add(fields,"Сравнить автоцвет в плеере",false,()->{
    dialog.dismiss();
    try{
     Bundle snapshot=save();
     comparePreview(ProjectRevision.read(snapshot,false),"Автоцвет включён",ProjectRevision.read(snapshot,true),"Автоцвет выключен",0);
    }catch(IllegalArgumentException bad){message(bad.getMessage());}
   });
  label(fields,"Один пресет для незакреплённых сцен",14,Home.SUBTLE);
  for(int look=0;look<MANUAL_LOOKS.length;look++){
   final int value=look;
   MontageUi.add(fields,MANUAL_LOOKS[look],false,()->{dialog.dismiss();applySceneLook(value);});
  }
  dialog.show();
 }
 private void applySceneLook(int look){
  if(!studioIdle())return;
  if(clips.stream().noneMatch(c->!c.sceneLocked&&c.color!=look)){message("Нет сцен, в которых изменится цвет.");return;}
  checkpoint();for(Segment c:clips)if(!c.sceneLocked)c.color=look;
  rebuildEdit();refresh();persist();message("Цвет обновлён. Закреплённые сцены не изменены.");
 }
 private void autoGradeScenes(int percent){
  if(!studioIdle()||!home.powerReady())return;
  if(clips.size()<2||clips.stream().allMatch(c->c.sceneLocked)){
   message("Для выравнивания нужны хотя бы два клипа, один из них незакреплённый.");return;
  }
  var sequence=List.copyOf(clips);var sources=new ArrayList<SceneGradeAndroid.Source>();
  boolean[] locked=new boolean[sequence.size()];
  for(int i=0;i<sequence.size();i++){
   Segment c=sequence.get(i);locked[i]=c.sceneLocked;
   try{sources.add(available(c)?new SceneGradeAndroid.Source(c.uri,c.begin(),c.end()):null);}
   catch(IllegalArgumentException ex){sources.add(null);}
  }
  int generation=home.generation;String project=library.active().id();
  var cancelled=new java.util.concurrent.atomic.AtomicBoolean();
  releasePreview();
  LinearLayout fields=MontageUi.column(home);fields.setPadding(px(20),px(4),px(20),px(10));
  TextView info=label(fields,"Читаю кадры клипов…",14,Home.SUBTLE);
  ProgressBar progress=new ProgressBar(home,null,android.R.attr.progressBarStyleHorizontal);
  progress.setMax(sequence.size());fields.addView(progress,new LinearLayout.LayoutParams(-1,px(14)));
  AlertDialog wait=new AlertDialog.Builder(home).setTitle("Автовыравнивание цвета").setView(fields)
   .setNegativeButton("Отменить",(d,i)->cancelled.set(true)).create();
  colorAnalysis=wait;
  wait.setCanceledOnTouchOutside(false);
  wait.setOnDismissListener(d->{cancelled.set(true);if(colorAnalysis==wait)colorAnalysis=null;});wait.show();
  android.content.Context app=home.getApplicationContext();
  new Thread(()->{
   android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
   var scans=new ArrayList<SceneGrade.Sample>();
   for(int i=0;i<sources.size()&&!cancelled.get();i++){
    var source=sources.get(i);scans.add(source==null?null:SceneGradeAndroid.scan(app,source,cancelled));
    int done=i+1;home.runOnUiThread(()->{
     if(!wait.isShowing()||cancelled.get())return;
     progress.setProgress(done);info.setText("Проверено сцен: "+done+" из "+sequence.size());
    });
   }
   if(cancelled.get())return;
   var result=SceneGrade.match(scans,locked,percent);
   int unreadable=(int)scans.stream().filter(java.util.Objects::isNull).count();
   home.runOnUiThread(()->{
    if(!wait.isShowing()||cancelled.get())return;
    if(home.isDestroyed()||home.isFinishing())return;
    wait.dismiss();
    if(generation!=home.generation||!studioIdle()||!project.equals(library.active().id())||!sequence.equals(clips))return;
    int changed=0,matched=0;
    for(int i=0;i<sequence.size();i++)if(result[i]>=0){
     matched++;if(sequence.get(i).color!=result[i])changed++;
    }
    if(matched==0){message("Не набралось читаемых сцен для сравнения. Цвет не изменён.");return;}
    if(changed>0){
     checkpoint();for(int i=0;i<sequence.size();i++)if(result[i]>=0)sequence.get(i).color=result[i];
     rebuildEdit();refresh();persist();
    }
    message((changed==0?"Цвет уже выровнен.":"Автоцвет изменил сцен: "+changed+".")+
     (unreadable==0?"":" Не удалось проанализировать сцен: "+unreadable+".")+
     " Результат виден в предпросмотре проекта и MP4.");
   });
  },"montage-scene-grade").start();
 }
 private EditText sceneInput(LinearLayout box,String title,String value,int limit,boolean multiline){
  label(box,title,14,Home.SUBTLE);
  EditText input=new EditText(home);input.setTextColor(Color.WHITE);input.setContentDescription(title);
  input.setInputType(InputType.TYPE_CLASS_TEXT|(multiline?InputType.TYPE_TEXT_FLAG_MULTI_LINE:0));
  input.setMaxLines(multiline?6:1);input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
  input.setText(value);box.addView(input);return input;
 }
 private void textDraft(){
  if(importing||home.film.busy||!titles.isEmpty()||projectLength()<MontagePolicy.MIN_MS)return;
  ScrollView scroll=new ScrollView(home);LinearLayout box=MontageUi.column(home);
  box.setPadding(px(18),px(6),px(18),px(12));scroll.addView(box);
  label(box,"До восьми строк. Равномерно разложу их по таймлайну. Это шаблон, не распознавание слов из музыки.",14,Home.SUBTLE);
  EditText lines=sceneInput(box,"Текст песни или сценарий по строкам","",2048,true);
  Spinner motion=choice(box,"Анимация всех титров",TitleMotion.styles());motion.setSelection(1);
  EditText description=home.studioModel()!=null&&home.studioModel().isReady()
   ?sceneInput(box,"Описание для Qwen (необязательно)","",420,true):null;
  if(description==null&&LocalInference.INCLUDED)
   label(box,"Для генерации титров по описанию сначала импортируй Qwen в разделе «ИИ-помощник».",14,Home.SUBTLE);
  TextView error=label(box,"",14,0xffffd6aa);
  AlertDialog.Builder builder=new AlertDialog.Builder(home).setTitle("Lyric Video · текст по таймлайну").setView(scroll)
   .setNegativeButton("Закрыть",null).setPositiveButton("Равномерно",null);
  if(music!=null)builder.setNeutralButton("По музыке",null);
  AlertDialog dialog=builder.show();
  if(music!=null)dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{
   if(home.modelBusy()||importing||home.film.busy||music==null||!titles.isEmpty())return;
   try{
    List<TitleTrackPolicy.Cue> seed=SceneDraftPolicy.distribute(lines.getText().toString(),projectLength(),motion.getSelectedItemPosition());
    if(openLyricTiming(seed,false))dialog.dismiss();
    else error.setText("Не удалось открыть проект. Проверь доступ к клипам и музыке.");
   }catch(IllegalArgumentException failure){error.setText(failure.getMessage());}
  });
  if(description!=null){
   final LocalInference inference=home.localModel;
   final boolean[] requested={false};
   Button ai=MontageUi.button(home,"Создать титры с ИИ",false,()->{});
   box.addView(ai,box.indexOfChild(error));
   ai.setOnClickListener(v->{
    if(requested[0]){inference.cancel();return;}
    if(importing||home.film.busy||home.reading||inference.isBusy()||!home.powerReady())return;
    String brief=description.getText().toString().strip();
    if(brief.isEmpty()){error.setText("Введи описание ролика.");return;}
    requested[0]=true;lines.setEnabled(false);description.setEnabled(false);
    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
    if(music!=null)dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(false);
    ai.setText("Остановить генерацию");error.setText("Qwen генерирует четыре титра на телефоне…");
    inference.ask("Напиши четыре коротких титра для музыкального видео по описанию ниже. Только титры, отдельными строками, без номеров, кавычек, пояснений и Markdown. До 45 символов на строку. Описание: "+brief,
     (ok,generated)->{
      requested[0]=false;
      if(!dialog.isShowing()||home.isFinishing()||home.isDestroyed())return;
      ai.setText("Создать титры с ИИ");lines.setEnabled(true);description.setEnabled(true);
      dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
      if(music!=null)dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(true);
      if(!ok){error.setText(generated);return;}
      try{
       var text=SceneDraftPolicy.modelLines(generated);
       SceneDraftPolicy.distribute(text,projectLength(),motion.getSelectedItemPosition());
       lines.setText(text);error.setText("Проверь строки перед добавлением на таймлайн.");
      }catch(IllegalArgumentException ex){error.setText(ex.getMessage());}
     });
   });
   dialog.setOnDismissListener(d->{if(requested[0])inference.cancel();});
  }
  dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   if(importing||home.film.busy||!titles.isEmpty()){dialog.dismiss();return;}
   try{
    var generated=SceneDraftPolicy.distribute(lines.getText().toString(),projectLength(),motion.getSelectedItemPosition());
    checkpoint();titles=generated;refresh();persist();dialog.dismiss();
   }catch(IllegalArgumentException failure){error.setText(failure.getMessage());}
  });
 }
 private boolean openLyricTiming(List<TitleTrackPolicy.Cue> seed,boolean keepTiming){
  if(!studioIdle()||music==null||!home.powerReady())return false;
  if(!musicCuts.isEmpty()){message("После разреза музыки выставляй время титров вручную по общей шкале.");return false;}
  Uri track=music;long total=projectLength(),delay=TimelineDragPolicy.offset(total,musicDelay);
  List<TitleTrackPolicy.Cue> original=List.copyOf(titles);
  String id=library.active().id();int generation=home.generation;
  if(delay>=total){message("Музыкальная дорожка должна начинаться до конца проекта.");return false;}
  try{
   LyricTiming timing=new LyricTiming(home,track,seed,total,delay,accents,BeatGrid.points(beatGrid,delay,total),waveform,keepTiming,cues->{
    if(!studioIdle()||generation!=home.generation||!id.equals(library.active().id())||!track.equals(music)||
      total!=projectLength()||delay!=TimelineDragPolicy.offset(total,musicDelay)||!titles.equals(original))
     throw new IllegalArgumentException("Проект изменился. Открой разметку заново.");
    if(!titles.equals(cues)){checkpoint();titles=cues;refresh();persist();}
    closeProjectPreview();message("Фразы сохранены. Открой предпросмотр проекта, чтобы увидеть титры на видео.");
   });
   return openProjectPreview(timing);
  }catch(IllegalArgumentException failure){message(failure.getMessage());return false;}
 }
 private boolean studioIdle(){
  return "montage".equals(home.activePanel)&&!home.isFinishing()&&!home.isDestroyed()
   &&!loading()&&!home.film.busy&&!director.analyzing()&&!home.modelBusy()&&library!=null&&durableReady;
 }
 private void showBrandKit(){
  if(!studioIdle())return;
  String expected=library.active().id();int generation=home.generation;
  BrandKit.show(home,brand,next->{
   if(studioIdle()&&generation==home.generation&&expected.equals(library.active().id()))updateBrand(next);
  },receive->{
   if(!studioIdle()||generation!=home.generation||!expected.equals(library.active().id()))return;
   brandPickerResult=receive;
   pickStudio(PICK_BRAND,"image/*");
  });
 }
 private void updateBrand(BrandKit.Settings next){
  if(!studioIdle()||next.equals(brand))return;
  releasePreview();checkpoint();brand=next;refresh();persist();
 }
 private void pickStudio(int request,String type){
  if(!studioIdle())return;
  android.content.Intent pick=new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT)
   .setType(type).addCategory(android.content.Intent.CATEGORY_OPENABLE)
   .putExtra(android.content.Intent.EXTRA_LOCAL_ONLY,true)
   .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION|android.content.Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
  studioPickerId=library.active().id();studioPickerGeneration=home.generation;
  try{home.startActivityForResult(pick,request);}catch(RuntimeException refused){
   studioPickerId=null;
   if(request==PICK_BRAND){var callback=brandPickerResult;brandPickerResult=null;if(callback!=null)callback.accept(null);}
   message("Не удалось открыть «Файлы».");
  }
 }
 void pickStudioResult(int request,int result,android.content.Intent picked){
  String expected=studioPickerId;int generation=studioPickerGeneration;studioPickerId=null;
  var logoResult=request==PICK_BRAND?brandPickerResult:null;
  if(request==PICK_BRAND)brandPickerResult=null;
  if(result!=android.app.Activity.RESULT_OK||picked==null||expected==null||!studioIdle()||generation!=home.generation||!expected.equals(library.active().id()))return;
  Uri uri=picked.getData();
  if(request==PICK_BRAND&&logoResult==null)return;
  if(uri==null||!"content".equals(uri.getScheme())||(picked.getFlags()&android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)==0){
   if(logoResult!=null)logoResult.accept(null);
   return;
  }
  try{home.getContentResolver().takePersistableUriPermission(uri,android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);}
  catch(SecurityException refused){if(logoResult!=null)logoResult.accept(null);message("Android не дал постоянный доступ к файлу.");return;}
  refreshGrants();
  probeStudio(uri,request,expected,generation,logoResult);
 }
 private void probeStudio(Uri uri,int request,String expected,int generation){probeStudio(uri,request,expected,generation,null);}
 private void probeStudio(Uri uri,int request,String expected,int generation,java.util.function.Consumer<Uri> logoResult){
  new Thread(()->{
   long duration=-1;boolean image=false;
   try{
    if(request==PICK_BRAND){Bitmap raw=BrandOverlay.decode(home.getApplicationContext(),uri);if(raw!=null){raw.recycle();image=true;}}
    else{var a=AudioMetadata.read(home.getApplicationContext(),uri);if(a.audioTracks()==1&&a.sample())duration=Math.min(MontagePolicy.MAX_MS,a.lengthUs()/1000);}
   }catch(Exception|OutOfMemoryError unavailable){}
   long length=duration;boolean validImage=image;
   home.runOnUiThread(()->{
    if(!studioIdle()||generation!=home.generation||!expected.equals(library.active().id()))return;
    if(request==PICK_BRAND){
     if(!validImage){if(logoResult!=null)logoResult.accept(null);message("Не удалось прочитать логотип.");return;}
     if(logoResult!=null)logoResult.accept(uri);
    }else if(length>=100)effectDialog(uri,length);
    else message("Нужен читаемый файл с одной звуковой дорожкой.");
   });
  },"andrik-studio-file-check").start();
 }
 private void chooseEffect(){
  if(!studioIdle())return;
  var cue=studioAudio.effect();
  if(cue==null){pickStudio(PICK_SOUND,"audio/*");return;}
  new AlertDialog.Builder(home).setTitle("Звуковой эффект")
   .setItems(new String[]{"Настроить выбранный","Выбрать другой"},(d,which)->{
    if(which==1)pickStudio(PICK_SOUND,"audio/*");
    else if(studioIdle())probeStudio(cue.uri(),PICK_SOUND,library.active().id(),home.generation);
   }).setNegativeButton("Отмена",null).show();
 }
 private void removeEffect(){
  if(!studioIdle()||studioAudio.effect()==null)return;
  releasePreview();checkpoint();monitorVideo=false;studioAudio=new StudioAudio.Settings(studioAudio.fadeInMs(),studioAudio.fadeOutMs(),null);refresh();persist();
 }
 private void editTrackFades(int requestedTrack){
  if(!studioIdle())return;
  int track=validTrack(requestedTrack)?requestedTrack:music!=null?0:extraTracks.isEmpty()?-1:1;
  if(track<0){message("Сначала выбери аудиофайл.");return;}
  Uri source=trackSource(track);
  int inValue=track==0?studioAudio.fadeInMs():extraTracks.get(track-1).fadeInMs();
  int outValue=track==0?studioAudio.fadeOutMs():extraTracks.get(track-1).fadeOutMs();
  LinearLayout box=MontageUi.column(home);box.setPadding(px(16),px(6),px(16),px(8));
  label(box,"Громкость плавно меняется от начала и перед концом звучания дорожки. Ноль отключает плавность.",14,Home.SUBTLE);
  EditText in=titleNumber(box,"Появление, с (до 10)",inValue),out=titleNumber(box,"Затухание, с (до 10)",outValue);
  TextView error=label(box,"",14,0xffffd6aa);
  AlertDialog d=new AlertDialog.Builder(home).setTitle("Плавность · "+laneName(track)).setView(box).setNegativeButton("Отмена",null).setPositiveButton("Применить",null).show();
  d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   if(!studioIdle()||!validTrack(track)||!source.equals(trackSource(track))){d.dismiss();return;}
   try{
    long a=MontagePolicy.milliseconds(in.getText().toString()),b=MontagePolicy.milliseconds(out.getText().toString());
    if(a>10000||b>10000)throw new IllegalArgumentException("Укажи от 0 до 10 секунд.");
    if(a!=inValue||b!=outValue){
     releasePreview();checkpoint();monitorVideo=false;
     if(track==0)studioAudio=new StudioAudio.Settings((int)a,(int)b,studioAudio.effect());
     else{
      var tracks=new ArrayList<>(extraTracks);tracks.set(track-1,tracks.get(track-1).withFades((int)a,(int)b));
      extraTracks=List.copyOf(tracks);
     }
     refresh();persist();
    }
    d.dismiss();
   }catch(IllegalArgumentException problem){error.setText(problem.getMessage()==null?"Проверь время переходов.":problem.getMessage());}
  });
 }
 private void effectDialog(Uri uri,long length){
  if(!studioIdle())return;
  var original=studioAudio.effect();
  boolean same=original!=null&&uri.equals(original.uri());
  ScrollView scroll=new ScrollView(home);LinearLayout box=MontageUi.column(home);
  box.setPadding(px(16),px(4),px(16),px(8));scroll.addView(box);
  EditText start=titleNumber(box,"В аудиофайле: начало, с",same?original.startMs():0);
  EditText end=titleNumber(box,"В аудиофайле: конец, с",same?original.endMs():Math.min(length,4000));
  EditText offset=titleNumber(box,"С какой секунды проекта",same?original.offsetMs():0);
  EditText fadeIn=titleNumber(box,"Появление, с (до 10)",same?original.fadeInMs():0);
  EditText fadeOut=titleNumber(box,"Затухание, с (до 10)",same?original.fadeOutMs():0);
  SeekBar gain=new SeekBar(home);gain.setContentDescription("Громкость звукового эффекта");gain.setMax(100);
  gain.setProgress(same?original.gain():85);box.addView(gain);
  TextView error=label(box,"",14,0xffffd6aa);
  AlertDialog d=new AlertDialog.Builder(home).setTitle("Звуковой эффект").setView(scroll).setNegativeButton("Отмена",null).setPositiveButton("Поставить на таймлайн",null).show();
  d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   if(!studioIdle())return;
   try{
    long a=MontagePolicy.milliseconds(start.getText().toString()),b=MontagePolicy.milliseconds(end.getText().toString());
    long pos=MontagePolicy.milliseconds(offset.getText().toString());
    if(b>length||pos>=projectLength())throw new IllegalArgumentException("Конец за границей аудио или начало за пределами проекта.");
    long i=MontagePolicy.milliseconds(fadeIn.getText().toString()),o=MontagePolicy.milliseconds(fadeOut.getText().toString());
    if(i>10_000||o>10_000)throw new IllegalArgumentException("Для плавности укажи от 0 до 10 секунд.");
    var cue=new StudioAudio.Cue(uri,a,b,pos,gain.getProgress(),(int)i,(int)o);
    releasePreview();checkpoint();monitorVideo=false;studioAudio=new StudioAudio.Settings(studioAudio.fadeInMs(),studioAudio.fadeOutMs(),cue);refresh();persist();d.dismiss();
   }catch(IllegalArgumentException failure){error.setText(failure.getMessage()==null?"Проверь время и длительность эффекта.":failure.getMessage());}
  });
 }
 private void configureAtmosphere(){
  if(!studioIdle())return;
  var current=visualizer.atmosphere();
  LinearLayout box=MontageUi.column(home);box.setPadding(px(16),px(6),px(16),px(8));
  label(box,"Анимация поверх видео. Появится в предпросмотре проекта и в MP4.",14,Home.SUBTLE);
  Spinner mode=choice(box,"Выбрать эффект",CreativeAtmosphereSpec.modes());mode.setSelection(current.mode());
  LinearLayout style=MontageUi.column(home);box.addView(style);
  Spinner color=choice(style,"Цвет",CreativeAtmosphereSpec.colors());color.setSelection(current.color());
  Spinner strength=choice(style,"Интенсивность",CreativeAtmosphereSpec.strengths());strength.setSelection(current.strength());
  LinearLayout movement=MontageUi.column(home);style.addView(movement);
  Spinner speed=choice(movement,"Скорость движения",TitleMotion.speedLabels());speed.setSelection(current.speed());
  Spinner direction=choice(movement,"Направление движения",new String[]{"Обычное","Обратное"});direction.setSelection(current.reverse()?1:0);
  Runnable showOptions=()->{
   int effect=mode.getSelectedItemPosition();
   style.setVisibility(effect==CreativeAtmosphereSpec.OFF?GONE:VISIBLE);
   movement.setVisibility(CreativeAtmosphereSpec.timer(effect)?GONE:VISIBLE);
  };
  watch(mode,i->showOptions.run());showOptions.run();
  ScrollView scroll=new ScrollView(home);scroll.addView(box);
  new AlertDialog.Builder(home).setTitle("Анимация проекта").setView(scroll).setNegativeButton("Отмена",null)
   .setPositiveButton("Применить",(d,i)->{
    if(!studioIdle())return;
    var selected=new CreativeAtmosphereSpec.Config(mode.getSelectedItemPosition(),color.getSelectedItemPosition(),strength.getSelectedItemPosition(),speed.getSelectedItemPosition(),direction.getSelectedItemPosition()==1);
    if(selected.equals(current))return;
    releasePreview();checkpoint();visualizer=visualizer.atmosphere(selected);refresh();persist();
   }).show();
 }
 private void configureVisualizer(){
  if(!studioIdle())return;
  if(!musicCuts.isEmpty()){message("Спектр пока строится только для неразрезанной основной музыки.");return;}
  if(music==null||!available(music)||projectLength()<MontagePolicy.MIN_MS){message("Добавь клип и музыку, чтобы построить спектр.");return;}
  String[] colors=TitleMotion.colors();
  LinearLayout box=MontageUi.column(home);box.setPadding(px(16),px(6),px(16),px(8));
  Spinner color=choice(box,"Цвет полос",colors);
  SeekBar gain=new SeekBar(home);gain.setContentDescription("Высота полос спектра");gain.setMax(100);
  gain.setProgress(visualizer.intensity());box.addView(gain);
  AlertDialog.Builder builder=new AlertDialog.Builder(home).setTitle("Звуковой спектр · 8 частот").setView(box)
   .setNegativeButton("Отмена",null).setPositiveButton("Проанализировать музыку",(d,i)->scanSpectrum(TitleMotion.color(color.getSelectedItemPosition()),gain.getProgress()));
  if(visualizer.active())builder.setNeutralButton("Убрать спектр",(d,i)->{
   if(!studioIdle())return;releasePreview();checkpoint();visualizer=visualizer.noSpectrum();refresh();persist();
  });
  builder.show();
 }
 private void scanSpectrum(int color,int gain){
  if(!studioIdle()||accentCancel!=null||music==null||!home.powerReady())return;
  var token=new java.util.concurrent.atomic.AtomicBoolean();accentCancel=token;
  Uri track=music;long span=Math.min(MontagePolicy.MAX_MS,projectLength());releasePreview();
  AlertDialog progress=new AlertDialog.Builder(home).setTitle("Анализ спектра")
   .setMessage("Читаю восемь частот из выбранной аудиодорожки.")
   .setNegativeButton("Остановить",(d,i)->cancelAccents()).create();
  progress.setOnCancelListener(d->cancelAccents());progress.show();
  new Thread(()->{
   SpectrumPolicy.Spectrum data=null;
   try{data=ClipAudioQuality.spectrum(home.getApplicationContext(),track,span,token::get);}
   catch(Exception|OutOfMemoryError ignored){}
   var found=data;
   home.runOnUiThread(()->{
    progress.dismiss();
    if(accentCancel!=token)return;
    accentCancel=null;
    if(token.get()||!studioIdle()||!track.equals(music))return;
    if(found==null||found.rows()==0){message("Не удалось измерить спектр музыки.");return;}
    checkpoint();visualizer=new StudioVisualizer.Settings(true,color,gain,musicDelay,musicDelay==0,found,visualizer.atmosphere());refresh();persist();
    message("Спектр добавлен. В предпросмотре он виден поверх видео.");
   });
  },"andrik-studio-spectrum").start();
 }
 private SubtitlePreviewView subtitlePreview(LinearLayout box){
  Segment clip=selected>=0&&selected<clips.size()?clips.get(selected):null;
  var preview=new SubtitlePreviewView(home,clip==null?null:thumbnails.get(clip.uri));
  box.addView(preview,new LinearLayout.LayoutParams(-1,px(144)));
  return preview;
 }
 private void subtitleWatch(Runnable change,Spinner... values){
  for(Spinner choice:values)choice.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
   public void onItemSelected(android.widget.AdapterView<?> p,View v,int x,long id){change.run();}
   public void onNothingSelected(android.widget.AdapterView<?> p){}
  });
  change.run();
 }
 private void allSubtitleLooks(){
  if(!studioIdle()||titles.isEmpty())return;
  var original=List.copyOf(titles);
  var sample=TitleTrackPolicy.active(titles,audioCursor*1000);
  var first=sample==null?titles.get(0):sample;
  LinearLayout box=MontageUi.column(home);box.setPadding(px(14),px(6),px(14),px(8));
  var preview=subtitlePreview(box);
  var font=choice(box,"Шрифт",SubtitleStyles.fonts());font.setSelection(first.font());
  var look=choice(box,"Стиль",SubtitleStyles.looks());look.setSelection(first.look());
  var animation=choice(box,"Анимация появления",TitleMotion.styles());animation.setSelection(first.motion());
  var color=choice(box,"Цвет акцента",TitleMotion.colors());color.setSelection(first.color());
  subtitleWatch(()->preview.update(first.text(),first.position(),animation.getSelectedItemPosition(),first.speed(),first.strength(),
   first.direction(),color.getSelectedItemPosition(),font.getSelectedItemPosition(),look.getSelectedItemPosition()),font,look,animation,color);
  ScrollView scroll=new ScrollView(home);scroll.addView(box);
  new AlertDialog.Builder(home).setTitle("Оформление всех субтитров").setView(scroll).setNegativeButton("Отмена",null)
   .setPositiveButton("Применить",(d,w)->{
    if(!studioIdle()||!titles.equals(original))return;
    List<TitleTrackPolicy.Cue> result=original.stream().map(t->TitleTrackPolicy.checked(t.text(),t.from(),t.to(),t.position(),
     MontagePolicy.MAX_MS,animation.getSelectedItemPosition(),t.speed(),t.strength(),t.direction(),color.getSelectedItemPosition(),
     font.getSelectedItemPosition(),look.getSelectedItemPosition())).toList();
    if(!result.equals(original)){checkpoint();releasePreview();titles=result;refresh();persist();}
   }).show();
 }
 private record SubtitleSource(String name,List<OfflineSubtitles.Part> parts,long start,long end){}
 private void autoSubtitles(){
  if(!studioIdle())return;
  long total=projectLength();
  if(total<MontagePolicy.MIN_MS||total>MontagePolicy.MAX_MS){message("Добавь видео, чтобы поставить субтитры.");return;}
  List<SubtitleSource> sources=new ArrayList<>();
  for(int track=0;track<=extraTracks.size();track++){
   if(!validTrack(track))continue;
   var pieces=trackPieces(track);
   long first=partOffset(track,total),at=first;
   List<OfflineSubtitles.Part> parts=new ArrayList<>();
   for(var piece:pieces){
    long used=Math.min(piece.durationMs(),total-at);
    if(used<=0)break;
    parts.add(new OfflineSubtitles.Part(trackSource(track),piece.from(),piece.from()+used,at,100));
    at+=used;
   }
   if(!parts.isEmpty())sources.add(new SubtitleSource(laneName(track),List.copyOf(parts),first,at));
  }
  var schedule=crossfadeClock();
  if(schedule.starts().size()==clips.size()){
   List<OfflineSubtitles.Part> all=new ArrayList<>();
   for(int i=0;i<clips.size();i++){
    Segment clip=clips.get(i);if(!clip.audio)continue;
    long at=schedule.starts().get(i);
    long until=i+1<clips.size()?schedule.starts().get(i+1):total;
    long end=Math.min(clip.end(),clip.begin()+(until-at)*clip.rate/100);
    if(end<=clip.begin())continue;
    var part=new OfflineSubtitles.Part(clip.uri,clip.begin(),end,at,clip.rate);
    all.add(part);
    if(i==selected)sources.add(new SubtitleSource("Звук выбранного клипа",List.of(part),at,until));
   }
   if(all.size()>1)sources.add(new SubtitleSource("Исходный звук всех клипов",List.copyOf(all),0,total));
   else if(all.size()==1&&sources.stream().noneMatch(r->r.parts.equals(all))){
    var p=all.get(0);
    sources.add(new SubtitleSource("Исходный звук видео",List.copyOf(all),p.at(),Math.min(total,p.at()+ClipRatePolicy.duration(p.to()-p.from(),p.rate()))));
   }
  }
  if(sources.isEmpty()){message("В проекте нет источника звука для распознавания.");return;}
  LinearLayout box=MontageUi.column(home);box.setPadding(px(14),px(5),px(14),px(12));
  label(box,"Распознавание речи из файла, без микрофона. Пение, гроул и громкий микс могут потребовать ручной правки.",14,Home.SUBTLE);
  Spinner line=choice(box,"Источник звука",sources.stream().map(SubtitleSource::name).toArray(String[]::new));
  Spinner lang=choice(box,"Язык",new String[]{"Русский","English"});
  new AlertDialog.Builder(home).setTitle("Автосубтитры").setView(box).setNegativeButton("Отмена",null).setPositiveButton("Распознать",(d,w)->{
   var source=sources.get(line.getSelectedItemPosition());
   var language=OfflineSubtitles.Language.values()[lang.getSelectedItemPosition()];
   if(OfflineSubtitles.ready(home,language)){runSubtitles(source,language,total);return;}
   new AlertDialog.Builder(home).setTitle("Загрузить модель: "+language.label)
    .setMessage("Один раз скачает "+(language.download/1_000_000)+" МБ у Vosk. После этого распознавание работает офлайн. Аудио никуда не отправляется.")
    .setNegativeButton("Отмена",null).setPositiveButton("Загрузить и распознать",(p,which)->runSubtitles(source,language,total)).show();
  }).show();
 }
 private void runSubtitles(SubtitleSource source,OfflineSubtitles.Language language,long total){
  if(!studioIdle()||!OfflineSubtitles.acquire()){message("Дождись завершения предыдущего распознавания.");return;}
  String project=library==null?null:library.active().id();
  List<TitleTrackPolicy.Cue> prior=List.copyOf(titles);
  releasePreview();
  var cancel=new java.util.concurrent.atomic.AtomicBoolean();
  var progress=new AlertDialog.Builder(home).setTitle("Автосубтитры · "+language.label).setMessage("Подготовка…")
   .setNegativeButton("Отмена",(d,w)->cancel.set(true)).create();
  progress.setOnCancelListener(d->cancel.set(true));progress.show();
  java.util.function.Consumer<String> status=s->home.runOnUiThread(()->{if(progress.isShowing())progress.setMessage(s);});
  new Thread(()->{
   try{
    OfflineSubtitles.setup(home.getApplicationContext(),language,cancel::get,status);
    var result=OfflineSubtitles.run(home.getApplicationContext(),language,source.parts,total,cancel::get,status);
    home.runOnUiThread(()->{
     if(progress.isShowing())progress.dismiss();
     if(cancel.get()||home.isFinishing()||home.isDestroyed()||!isShown()||library==null||
       !library.active().id().equals(project)||total!=projectLength()||!titles.equals(prior))return;
     if(result.isEmpty()){message("Разборчивая речь не найдена. Субтитры не изменены.");return;}
     boolean overlaps=prior.stream().anyMatch(t->t.from()<source.end&&t.to()>source.start);
     Runnable commit=()->{
      if(!studioIdle()||!titles.equals(prior))return;
      try{
       List<TitleTrackPolicy.Cue> merged=SubtitlePolicy.replace(prior,result,source.start,source.end);
       checkpoint();titles=merged;refresh();persist();message("Добавлено фраз: "+result.size()+". Проверь текст на вкладке «Текст».");
      }catch(IllegalArgumentException bad){message(bad.getMessage());}
     };
     if(overlaps)new AlertDialog.Builder(home).setTitle("Заменить титры в этом участке?")
      .setMessage("Найдено фраз: "+result.size()+". Титры за пределами участка останутся.")
      .setNegativeButton("Отмена",null).setPositiveButton("Заменить",(d,w)->commit.run()).show();
     else commit.run();
    });
   }catch(Exception|LinkageError failure){
    home.runOnUiThread(()->{
     if(progress.isShowing())progress.dismiss();
     if(cancel.get()||home.isFinishing()||home.isDestroyed()||!isShown())return;
     message(failure instanceof java.io.IOException&&failure.getMessage()!=null?failure.getMessage():"Не удалось распознать выбранный источник. Титры не изменены.");
    });
   }finally{OfflineSubtitles.release();}
  },"andrik-offline-subtitles").start();
 }
 private void editTitle(TitleTrackPolicy.Cue original){
  if(importing||home.film.busy||home.isFinishing())return;
  long total=projectLength();
  long start=original!=null?original.from():TitleTrackPolicy.suggestion(titles,total,MontagePolicy.MIN_MS);
  if(start<0)return;
  long end=original!=null?original.to():TitleTrackPolicy.suggestedEnd(titles,start,total);
  ScrollView scroll=new ScrollView(home);
  LinearLayout box=new LinearLayout(home);box.setOrientation(VERTICAL);box.setPadding(px(18),px(6),px(18),px(8));scroll.addView(box);
  EditText words=new EditText(home);words.setTextColor(Color.WHITE);words.setHint("Текст титра");words.setContentDescription("Текст титра");
  words.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);words.setMaxLines(3);
  words.setFilters(new InputFilter[]{new InputFilter.LengthFilter(TitleTrackPolicy.TEXT_LIMIT)});
  if(original!=null)words.setText(original.text());box.addView(words);
  SubtitlePreviewView preview=subtitlePreview(box);
  EditText from=titleNumber(box,"Показать с, секунды",start);
  EditText to=titleNumber(box,"Убрать в, секунды",end);
  Spinner place=choice(box,"Положение в кадре",TitleTrackPolicy.positions());
  place.setSelection(original==null?0:original.position());
  Spinner motion=choice(box,"Анимация",TitleMotion.styles());
  Spinner motionSpeed=choice(box,"Скорость",TitleMotion.speedLabels());
  Spinner intensity=choice(box,"Интенсивность",TitleMotion.strengthLabels());
  Spinner direction=choice(box,"Направление въезда",TitleMotion.directions());
  Spinner color=choice(box,"Цвет акцента",TitleMotion.colors());
  Spinner font=choice(box,"Шрифт",SubtitleStyles.fonts());
  Spinner look=choice(box,"Стиль",SubtitleStyles.looks());
  font.setSelection(original==null?0:original.font());
  look.setSelection(original==null?0:original.look());
  motion.setSelection(original==null?0:original.motion());
  motionSpeed.setSelection(original==null?1:original.speed());
  intensity.setSelection(original==null?1:original.strength());
  direction.setSelection(original==null?0:original.direction());
  color.setSelection(original==null?0:original.color());
  Runnable update=()->preview.update(words.getText().toString(),place.getSelectedItemPosition(),motion.getSelectedItemPosition(),
   motionSpeed.getSelectedItemPosition(),intensity.getSelectedItemPosition(),direction.getSelectedItemPosition(),
   color.getSelectedItemPosition(),font.getSelectedItemPosition(),look.getSelectedItemPosition());
  subtitleWatch(update,place,motion,motionSpeed,intensity,direction,color,font,look);
  words.addTextChangedListener(new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence s,int start,int count,int after){}
   public void onTextChanged(CharSequence s,int start,int before,int count){update.run();}
   public void afterTextChanged(android.text.Editable s){}
  });
  TextView status=label(box,"",14,0xffffd6aa);
  AlertDialog.Builder builder=new AlertDialog.Builder(home).setTitle(original==null?"Новый титр":"Редактировать титр").setView(scroll)
    .setNegativeButton("Отмена",null).setPositiveButton("Сохранить",null);
  if(original!=null)builder.setNeutralButton("Убрать",(d,w)->{
   if(importing||home.film.busy)return;
   checkpoint();titles=TitleTrackPolicy.edit(titles,original,null);refresh();persist();
  });
  AlertDialog dialog=builder.create();dialog.show();
  dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   try{
    if(importing||home.film.busy)return;
    TitleTrackPolicy.Cue next=TitleTrackPolicy.checked(words.getText().toString(),MontagePolicy.milliseconds(from.getText().toString()),
       MontagePolicy.milliseconds(to.getText().toString()),place.getSelectedItemPosition(),projectLength(),motion.getSelectedItemPosition(),motionSpeed.getSelectedItemPosition(),
       intensity.getSelectedItemPosition(),direction.getSelectedItemPosition(),color.getSelectedItemPosition(),font.getSelectedItemPosition(),look.getSelectedItemPosition());
    List<TitleTrackPolicy.Cue> changed=TitleTrackPolicy.edit(titles,original,next);
    if(!changed.equals(titles)){checkpoint();titles=changed;refresh();persist();}
    dialog.dismiss();
   }catch(IllegalArgumentException bad){status.setText(bad.getMessage()==null?"Проверь время показа и текст титра.":bad.getMessage());}
  });
 }
 private void showProjects(){
  if(!projectIdle())return;
  flushPending();
  AlertDialog d=new AlertDialog.Builder(home).setTitle("Мои проекты")
   .setPositiveButton("Новый проект",(dialog,w)->editName(null,0))
   .setNegativeButton("Закрыть",null).create();
  ScrollView scroll=new ScrollView(home);
  LinearLayout box=new LinearLayout(home);box.setOrientation(VERTICAL);box.setPadding(px(16),px(6),px(16),px(10));
  scroll.addView(box);d.setView(scroll);
  String active=library.active().id();
  for(var entry:library.entries()){
   boolean current=entry.id().equals(active);
   LinearLayout row=new LinearLayout(home);
   Button name=MontageUi.button(home,(current?"Открыт: ":"")+entry.name(),current,()->{
    if(!projectIdle())return;
    if(current){d.dismiss();return;}
    try{if(durableReady)library.flush(save());library.open(entry.id());activatedProject();d.dismiss();}
    catch(Exception failure){projectError();}
   });
   name.setGravity(android.view.Gravity.START|android.view.Gravity.CENTER_VERTICAL);
   LayoutParams nameSize=new LayoutParams(0,-2,1);nameSize.setMarginEnd(px(6));row.addView(name,nameSize);
   Button manage=MontageUi.button(home,"",false,()->{d.dismiss();projectOptions(entry);});MontageUi.icon(manage,MontageUi.Icon.MENU,true);
   manage.setContentDescription("Действия с проектом "+entry.name());row.addView(manage,new LayoutParams(px(52),-2));
   LayoutParams lp=new LayoutParams(-1,-2);lp.bottomMargin=px(6);box.addView(row,lp);
  }
  d.show();
 }
 private void projectOptions(MontageLibrary.Entry entry){
  if(!projectIdle())return;
  boolean current=entry.id().equals(library.active().id());
  String[] choices=current?new String[]{"Переименовать","Сохранить версию"}:
   new String[]{"Переименовать","Сделать копию","Сравнить с текущим","Удалить черновик"};
  new AlertDialog.Builder(home).setTitle(entry.name()).setItems(choices,(d,i)->{
   if(i==1&&current){saveVersion(entry);return;}
   if(i<2)editName(entry,i+1);
   else if(i==2){compareVersion(entry);return;}
   else new AlertDialog.Builder(home).setTitle("Удалить черновик?")
    .setMessage("«"+entry.name()+"». Удалятся только правки этого проекта. Исходники и готовые видео останутся.")
    .setNegativeButton("Отмена",null).setPositiveButton("Удалить",(dialog,w)->{
     if(!projectIdle())return;
     try{library.delete(entry.id());showProjects();}catch(Exception failure){projectError();}
    }).show();
  }).setNegativeButton("Назад",(d,w)->showProjects()).show();
 }
 private void saveVersion(MontageLibrary.Entry name){
  try{
   var version=storeCreativeDraft(save(),"Версия · "+name.name());
   message("Снимок проекта сохранён: "+version.name());showProjects();
  }catch(Exception invalid){message(invalid.getMessage()==null?"Не удалось сохранить снимок.":invalid.getMessage());}
 }
 private static String versionSummary(Bundle state){
  int count=state.getInt("count");
  long length=0;
  for(int n=0;n<count;n++){
   Bundle c=state.getBundle("clip."+n);if(c==null)continue;
   try{length+=ClipRatePolicy.duration(MontagePolicy.milliseconds(c.getString("to"))-MontagePolicy.milliseconds(c.getString("from")),c.getInt("rate",100));}
   catch(IllegalArgumentException invalid){}
  }
  return count+" клип(ов) · "+MontagePolicy.seconds(length)+" с · "+state.getInt("titleCount")+" титр(ов)"
   +" · "+(state.getString("music")==null?"без музыки":"с музыкой");
 }
 private void compareVersion(MontageLibrary.Entry past){
  if(!projectIdle())return;
  try{
   Bundle draft=library.read(past.id()), current=save();
   new AlertDialog.Builder(home).setTitle("Сравнение версий")
    .setMessage(library.active().name()+" (текущая)\n"+versionSummary(current)+"\n\n"+past.name()+"\n"+versionSummary(draft)
     +"\n\nВосстановление создаёт отдельную копию. Ни одна версия не перезаписывается.")
    .setNeutralButton("Смотреть в плеере",(d,i)->{
     try{comparePreview(ProjectRevision.read(current,false),"Текущий монтаж",ProjectRevision.read(draft,false),"Сохранённая версия",0);}
     catch(IllegalArgumentException bad){message(bad.getMessage());}
    })
    .setPositiveButton("Восстановить в копию",(d,i)->{
     if(!projectIdle())return;
     try{var restored=storeCreativeDraft(draft,"Восстановлено · "+past.name());openDirectorDraft(restored.id());}
     catch(Exception invalid){message("Не удалось восстановить отдельную копию.");}
    }).setNegativeButton("Назад",(d,i)->showProjects()).show();
  }catch(Exception invalid){projectError();}
 }
 private void comparePreview(ProjectRevision shown,String title,ProjectRevision other,String otherTitle,long at){
  if(!studioIdle())return;
  cancelAccents();releasePreview();
  if(home.resultPlayer!=null)home.resultPlayer.hidePreview();
  wholePreview=shown.open(home);
  wholePreview.comparison(title,otherTitle,at,next->comparePreview(other,otherTitle,shown,title,next));
  wholePreview.show();
 }
 private void editName(MontageLibrary.Entry entry,int action){
  if(!projectIdle())return;
  LinearLayout box=new LinearLayout(home);box.setOrientation(VERTICAL);box.setPadding(px(20),px(8),px(20),0);
  EditText input=new EditText(home);input.setSingleLine(true);input.setContentDescription("Название проекта");
  input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(MontageLibrary.NAME_MAX)});
  input.setText(action==0?"Проект "+(library.entries().size()+1):action==1?entry.name():"Копия · "+entry.name());
  input.setHint("До "+MontageLibrary.NAME_MAX+" символов");
  input.selectAll();box.addView(input,new LayoutParams(-1,-2));
  TextView error=label(box,"",14,0xffffd6aa);
  AlertDialog d=new AlertDialog.Builder(home)
   .setTitle(action==0?"Новый монтажный проект":action==1?"Переименовать проект":"Копия проекта")
   .setView(box).setNegativeButton("Отмена",(dialog,w)->showProjects()).setPositiveButton("Сохранить",null).create();
  d.show();
  d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   if(!projectIdle())return;
   String name=input.getText().toString().strip();
   if(name.isEmpty()){error.setText("Введи название.");return;}
   try{
    if(action==1){library.rename(entry.id(),name);projectHeading();}
    else{
     if(durableReady)library.flush(save());
     if(action==0)library.create(name);else library.duplicate(entry.id(),name);
     activatedProject();
    }
    d.dismiss();
   }catch(org.json.JSONException failure){
    error.setText(failure.getMessage()!=null?failure.getMessage():"Не удалось сохранить проект.");
   }catch(Exception failure){error.setText("Не удалось открыть хранилище проектов.");}
  });
 }
 Bundle save(){
  Bundle state=new Bundle();state.putInt("selected",selected);
  state.putInt("aspect",aspect.getSelectedItemPosition());state.putInt("quality",quality.getSelectedItemPosition());
  state.putInt("framing",framing.getSelectedItemPosition());state.putInt("transition",defaultTransition.style()==1?1:0);
  if(defaultTransition.enabled())MontageDecor.write(state,"transition130",defaultTransition);
  state.putInt("bitrateLevel",bitrateLevel);state.putInt("fpsChoice",fpsChoice);
  state.putInt("musicGain",musicGain);state.putInt("musicDelay",(int)musicDelay);
  state.putInt("originalGain",originalGain);state.putBoolean("mixOriginal",mixOriginal);
  if(music!=null){
   state.putString("music",music.toString());state.putString("accents",AccentPolicy.encode(accents));
   if(musicSourceMs>0)state.putString("musicSourceMs",Long.toString(musicSourceMs));
   if(!musicCuts.isEmpty())state.putString("musicCuts",AudioCutTrack.encode(musicCuts));
   state.putInt("accentCoverage",(int)accentCoverage);
   if(beatGrid!=null)state.putString("beatGrid",beatGrid.encode());
  }
  if(!extraTracks.isEmpty())state.putString("extraAudio",ExtraAudioTracks.encode(extraTracks));
  if(!audioMarks.isEmpty())state.putString("audioMarks",AccentPolicy.encode(audioMarks));
  var activeParts=PartMarkerBank.keep(partBank,partSourceKeys());
  if(!activeParts.isEmpty())state.putString("partMarkers131",PartMarkerBank.encode(activeParts));
  Bundle hitState=new Bundle();
  for(String source:partSourceKeys()){
   var points=rhythmBank.get(source);
   if(points!=null&&!points.isEmpty())hitState.putString(source,AccentPolicy.encode(points));
  }
  if(!hitState.isEmpty())state.putBundle("timelineHits138",hitState);
  if(punch!=null)state.putBundle("montagePunch153",MontagePunch.save(punch));
  if(videoPunch!=null)state.putBundle("videoPunch154",MontageVideoPunch.save(videoPunch));
  state.putBundle("studioBrand",brand.save());
  if(visualizer.rendering())state.putBundle("studioVisualizer",visualizer.save());
  if(studioAudio.fadeInMs()!=0||studioAudio.fadeOutMs()!=0||studioAudio.effect()!=null){
   Bundle sound=new Bundle();sound.putInt("in",studioAudio.fadeInMs());sound.putInt("out",studioAudio.fadeOutMs());
   if(studioAudio.effect()!=null){
    var cue=studioAudio.effect();sound.putString("uri",cue.uri().toString());
    sound.putInt("start",(int)cue.startMs());sound.putInt("end",(int)cue.endMs());
    sound.putInt("offset",(int)cue.offsetMs());sound.putInt("gain",cue.gain());
    if(cue.fadeInMs()!=0)sound.putInt("sfxIn",cue.fadeInMs());
    if(cue.fadeOutMs()!=0)sound.putInt("sfxOut",cue.fadeOutMs());
   }
   state.putBundle("studioAudio",sound);
  }
  SubtitleStorage.write(state,titles);
  if(!linkedAudio.isEmpty()||!independentAudio.isEmpty())state.putBundle("linkedAudio157",LinkedClipAudio.save(linkedAudio,independentAudio));
  state.putInt("count",clips.size());
  for(int i=0;i<clips.size();i++){
   Segment seg=clips.get(i);Bundle clip=new Bundle();
   clip.putString("uri",seg.uri.toString());if(seg.vpsName!=null)clip.putString("vpsName",seg.vpsName);clip.putLong("duration",seg.duration);
   clip.putString("clipId157",seg.clipId);
   if(seg.detached!=null){clip.putString("detached157",seg.detached.toString());clip.putBoolean("mutedByDetach157",seg.mutedByDetach);}
   if(!seg.sceneName.isEmpty())clip.putString("sceneName",seg.sceneName);
   if(!seg.sceneNote.isEmpty())clip.putString("sceneNote",seg.sceneNote);
   if(seg.sceneLocked)clip.putBoolean("sceneLocked",true);
   if(!seg.reframes.isEmpty())clip.putString("reframe",ReframePolicy.encode(seg.reframes));
   if(seg.videoFx!=0){clip.putInt("videoFx",seg.videoFx);clip.putInt("fxIntensity",seg.fxIntensity);}
   MontageDecor.write(clip,"incoming130",seg.incoming);
   MontageDecor.writeEdge(clip,seg.edgeMotion);
   ClipMask.write(clip,seg.mask);
   clip.putInt("rate",seg.rate);clip.putInt("width",seg.width);clip.putInt("height",seg.height);clip.putBoolean("audio",seg.audio);
   clip.putString("from",seg.from);clip.putString("to",seg.to);clip.putInt("turn",seg.turn);clip.putInt("color",SceneGrade.automatic(seg.color)?0:seg.color);if(SceneGrade.automatic(seg.color))clip.putInt("autoGrade",seg.color);clip.putInt("gain",seg.gain);clip.putBoolean("mute",seg.mute);
   state.putBundle("clip."+i,clip);
  }
  return state;
 }
 void restore(Bundle state){
  if(state==null)return;
  if(state.getInt("count")==0){state=new Bundle();header.showPoster(null);displayedPoster=null;}
  closeInline();++posterRequest;posterSegment=null;
  LinkedClipAudio.restore(state.getBundle("linkedAudio157"),linkedAudio,independentAudio);
  restoring=true;cancelPartScan();resetAccents();clearLaneWave();clips.clear();music=null;musicDelay=0;musicSourceMs=0;musicCuts=List.of();extraTracks=List.of();
  audioMarks=AccentPolicy.decode(state.getString("audioMarks"));partBank=PartMarkerBank.decode(state.getString("partMarkers131"));titles=List.of();
  requestedTimelineMusic=null;++timelineMusicTicket;audioCursor=0;audioCursorActive=false;monitorVideo=false;
  audioTrack=0;audioPiece=0;
  try{extraTracks=ExtraAudioTracks.decode(state.getString("extraAudio"));}catch(IllegalArgumentException ignored){}
  rhythmBank.clear();Bundle hitState=state.getBundle("timelineHits138");
  if(hitState!=null&&hitState.size()<=3)for(String key:hitState.keySet()){
   if(key==null||!key.startsWith("content://")||key.length()>2048)continue;
   var hits=AccentPolicy.decode(hitState.getString(key));if(!hits.isEmpty())rhythmBank.put(key,hits);
  }
  punch=MontagePunch.restore(state.getBundle("montagePunch153"));videoPunch=MontageVideoPunch.restore(state.getBundle("videoPunch154"));if(videoPunch!=null)punch=null;punchCache=MontagePunch.Plan.NONE;
  brand=BrandKit.Settings.restore(state.getBundle("studioBrand"));
  visualizer=StudioVisualizer.Settings.restore(state.getBundle("studioVisualizer"));
  studioAudio=StudioAudio.Settings.DEFAULT;Bundle sound=state.getBundle("studioAudio");
  if(sound!=null)try{
   String uriText=sound.getString("uri");
   StudioAudio.Cue cue=uriText==null?null:new StudioAudio.Cue(Uri.parse(uriText),sound.getInt("start"),sound.getInt("end"),sound.getInt("offset"),sound.getInt("gain",100),sound.getInt("sfxIn"),sound.getInt("sfxOut"));
   studioAudio=new StudioAudio.Settings(sound.getInt("in"),sound.getInt("out"),cue);
  }catch(IllegalArgumentException ignored){}
  defaultTransition=MontageDecor.readBase(state);
  bitrateLevel=ExportTuning.level(state.getInt("bitrateLevel"));fpsChoice=ExportTuning.fpsChoice(state.getInt("fpsChoice"));
  titles=SubtitleStorage.read(state,MontagePolicy.MAX_MS);
  for(int i=0;i<Math.min(CAP,state.getInt("count"));i++){
   Bundle c=state.getBundle("clip."+i);if(c==null||c.getString("uri")==null)continue;
   Uri uri=Uri.parse(c.getString("uri"));if(!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()))continue;
   Segment seg=new Segment(uri,c.getLong("duration"),c.getInt("width"),c.getInt("height"),c.getBoolean("audio"));
   seg.rate=ClipRatePolicy.sanitize(c.getInt("rate",100));seg.vpsName=c.getString("vpsName");seg.from=c.getString("from","0");seg.to=c.getString("to",seg.to);seg.turn=Math.max(0,Math.min(3,c.getInt("turn")));seg.color=Math.max(0,Math.min(2,c.getInt("color")));if(SceneGrade.automatic(c.getInt("autoGrade")))seg.color=c.getInt("autoGrade");seg.gain=Math.max(0,Math.min(100,c.getInt("gain",100)));seg.mute=c.getBoolean("mute");
   try{seg.sceneName=SceneDraftPolicy.name(c.getString("sceneName"));}catch(IllegalArgumentException ignored){}
   try{seg.sceneNote=SceneDraftPolicy.note(c.getString("sceneNote"));}catch(IllegalArgumentException ignored){}
   seg.sceneLocked=c.getBoolean("sceneLocked");
   seg.reframes=ReframePolicy.decode(c.getString("reframe"),seg.duration);
   seg.videoFx=MontageVideoFxPolicy.safeMode(c.getInt("videoFx"));
   seg.fxIntensity=MontageVideoFxPolicy.safeIntensity(c.getInt("fxIntensity",2));
   seg.incoming=MontageDecor.read(c,"incoming130",null);
   seg.edgeMotion=MontageDecor.readEdge(c);
   seg.mask=ClipMask.read(c);
   String id=c.getString("clipId157","");if(id.matches("[a-f0-9]{32}")&&clips.stream().noneMatch(x->id.equals(x.clipId)))seg.clipId=id;
   String detached=c.getString("detached157");
   if(detached!=null&&StudioPhotoProvider.isExtraction(home,Uri.parse(detached))){
    seg.detached=Uri.parse(detached);seg.mutedByDetach=seg.mute&&c.getBoolean("mutedByDetach157");
   }
   clips.add(seg);
  }
  selected=clips.isEmpty()?-1:Math.max(0,Math.min(state.getInt("selected",0),clips.size()-1));
  aspect.setSelection(Math.max(0,Math.min(3,state.getInt("aspect"))));quality.setSelection(Math.max(0,Math.min(1,state.getInt("quality"))));
  framing.setSelection(Math.max(0,Math.min(1,state.getInt("framing"))));
  musicGain=TimelineMixPolicy.percent(state.getInt("musicGain",100));
  originalGain=TimelineMixPolicy.percent(state.getInt("originalGain",100));mixOriginal=state.getBoolean("mixOriginal",false);
  String savedMusic=state.getString("music");if(savedMusic!=null){Uri uri=Uri.parse(savedMusic);if(ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()))music=uri;}
  if(music!=null){
   musicDelay=Math.max(0,Math.min(MontagePolicy.MAX_MS,state.getInt("musicDelay")));
   try{musicSourceMs=Math.max(0,Long.parseLong(state.getString("musicSourceMs","0")));}catch(NumberFormatException ignored){}
   try{musicCuts=AudioCutTrack.decode(state.getString("musicCuts"));}catch(IllegalArgumentException ignored){}
   accents=AccentPolicy.decode(state.getString("accents"));
   accentCoverage=Math.max(0,Math.min(MontagePolicy.MAX_MS,state.getInt("accentCoverage")));
   beatGrid=BeatGrid.decode(state.getString("beatGrid"));
  }
  for(var entry:new ArrayList<>(linkedAudio.entrySet())){
   var b=entry.getValue();var c=linkedOwner(b);if(c!=null&&hasTrack(Uri.parse(entry.getKey()))){c.detached=Uri.parse(entry.getKey());c.mutedByDetach=!b.wasMuted();}
  }
  for(var seg:clips){
   if(!hasTrack(seg.detached)){if(seg.mutedByDetach)seg.mute=false;seg.detached=null;seg.mutedByDetach=false;continue;}
   String uri=seg.detached.toString();int n=trackOf(uri);
   if(!linkedAudio.containsKey(uri)&&!independentAudio.contains(uri))try{
    if(seg.rate==100&&trackSourceLength(n)==seg.end()-seg.begin())linkedAudio.put(uri,new LinkedClipAudio.Binding(seg.clipId,seg.uri.toString(),seg.begin(),seg.end(),!seg.mutedByDetach));
   }catch(IllegalArgumentException ignored){}
  }
  // Old detached files might belong to a deleted clip. Let the user hear the video
  // first while keeping the entire existing mix available with a single tap.
  for(int n=0;n<=extraTracks.size();n++)if(validTrack(n)){
   Uri source=trackSource(n);
   if(StudioPhotoProvider.isExtraction(home,source)&&clips.stream().noneMatch(c->source.equals(c.detached)))monitorVideo=true;
  }
  updateMusic();select(selected);restoring=false;
 }
 int px(int dp){return Home.px(home,dp);}
 private TextView label(LinearLayout parent,String text,int sp,int color){
  return MontageUi.label(parent,text,sp>=17?sp:14,color==Home.SUBTLE?MontageUi.SUB:color==Home.ACCENT?MontageUi.TEAL:color);
 }
 private Button addButton(LinearLayout parent,String text,int color,Runnable r){
  return MontageUi.add(parent,text,color==Home.MAIN_ACTION,r);
 }
 void row(LinearLayout parent,String a,Runnable ra,String b,Runnable rb){
  MontageUi.pair(parent,MontageUi.button(home,a,false,ra),MontageUi.button(home,b,false,rb));
 }
 private EditText rowField(LinearLayout parent,String name,String value,java.util.function.Consumer<String> onChange){
  LinearLayout col=new LinearLayout(home);col.setOrientation(VERTICAL);parent.addView(col,parent.getOrientation()==VERTICAL?new LayoutParams(-1,-2):new LayoutParams(0,-2,1));
  TextView lab=label(col,name,14,Home.SUBTLE);
  EditText e=new EditText(home);e.setId(View.generateViewId());lab.setLabelFor(e.getId());e.setTextColor(Color.WHITE);
  e.setSingleLine(true);e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
  e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(13)});
  e.setBackground(MontageUi.bg(home,MontageUi.CARD));e.setTextSize(15);e.setPadding(px(12),px(8),px(12),px(8));e.setMinHeight(px(48));
  e.setText(value);col.addView(e,new LayoutParams(-1,-2));
  boolean[] marked={false};
  e.setOnFocusChangeListener((v,focus)->{if(!focus)marked[0]=false;});
  e.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence old,int start,int count,int after){}
   public void onTextChanged(CharSequence value,int start,int before,int count){
    if(synchronizingTrimFields)return;
    if(!marked[0]){checkpoint();marked[0]=true;}
    onChange.accept(value.toString());refresh();persist();
   }
   public void afterTextChanged(Editable unused){}
  });
  return e;
 }
 void volume(LinearLayout parent,String name,int value,java.util.function.IntConsumer done){
  TextView info=label(parent,name+" · "+value+"%",14,Home.SUBTLE);
  SeekBar bar=new SeekBar(home);bar.setMinimumHeight(px(48));bar.setMax(100);bar.setProgress(value);
  bar.setContentDescription(name);parent.addView(bar,new LayoutParams(-1,-2));
  bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   private boolean dragging;private int saved=value;
   public void onStartTrackingTouch(SeekBar view){dragging=true;}
   public void onStopTrackingTouch(SeekBar view){dragging=false;commit(view.getProgress());}
   public void onProgressChanged(SeekBar view,int current,boolean user){info.setText(name+" · "+current+"%");if(user&&!dragging)commit(current);}
   private void commit(int current){if(saved!=current){done.accept(current);saved=current;}}
  });
 }
 Spinner choice(LinearLayout parent,String name,String[] entries){
  TextView lab=label(parent,name,14,Home.SUBTLE);
  Spinner s=new Spinner(home,Spinner.MODE_DROPDOWN);s.setId(View.generateViewId());lab.setLabelFor(s.getId());s.setMinimumHeight(px(48));
  s.setBackground(MontageUi.bg(home,MontageUi.CARD));
  s.setPopupBackgroundDrawable(MontageUi.bg(home,MontageUi.PAGE));
  s.setAdapter(new ArrayAdapter<String>(home,android.R.layout.simple_spinner_item,entries){
   private TextView item(int position,boolean menu){
    TextView t=new TextView(home);t.setText(entries[position]);t.setTextColor(Color.WHITE);
    t.setTextSize(15);t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
    t.setPadding(px(14),px(10),px(14),px(10));t.setMinHeight(px(50));
    t.setGravity(android.view.Gravity.CENTER_VERTICAL|android.view.Gravity.START);
    if(!menu){
     android.graphics.drawable.Drawable arrow=Home.arrow(home);
     arrow.setAutoMirrored(false);
     t.setCompoundDrawablesRelativeWithIntrinsicBounds(null,null,arrow,null);
     t.setCompoundDrawablePadding(px(6));
    }else if(position==s.getSelectedItemPosition())t.setTextColor(MontageUi.TEAL);
    return t;
   }
   public View getView(int p,View old,android.view.ViewGroup group){return item(p,false);}
   public View getDropDownView(int p,View old,android.view.ViewGroup group){return item(p,true);}
  });
  LayoutParams lp=new LayoutParams(-1,-2);lp.bottomMargin=px(6);parent.addView(s,lp);return s;
 }
 void watch(Spinner s,java.util.function.IntConsumer listener){
  s.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
   public void onItemSelected(AdapterView<?> parent,View view,int pos,long id){listener.accept(pos);}
   public void onNothingSelected(AdapterView<?> parent){}
  });
 }
}
