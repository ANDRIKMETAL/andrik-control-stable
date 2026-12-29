package com.andrikmetal.eyelocal;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.net.Uri;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Ordinary montage playback routes audible sound through Android's native player,
 * not CompositionPlayer's generated silence/audio track selector. Video effects stay
 * on the visual compositor; export continues using the normal rendering graph. */
final class PreviewAudioRoute {
 record Piece(Uri uri,long start,long end,long sourceStart,int speed,int gain){
  long sourceAt(long position){return sourceStart+ClipRatePolicy.sourceOffset(Math.max(0,Math.min(end-1,position)-start),speed);}
 }
 record Plan(List<Piece> clips,List<Piece> music,List<Piece> videoSources,List<List<Piece>> extras){
  Plan(List<Piece> clips,List<Piece> music){this(clips,music,List.of(),List.of());}
  Plan(List<Piece> clips,List<Piece> music,List<Piece> sources){this(clips,music,sources,List.of());}
  Plan{clips=List.copyOf(clips);music=List.copyOf(music);videoSources=List.copyOf(videoSources);extras=extras.stream().map(List::copyOf).collect(java.util.stream.Collectors.toUnmodifiableList());}
  boolean active(){return !clips.isEmpty()||!music.isEmpty()||extras.stream().anyMatch(x->!x.isEmpty());}
 }
 static Plan plan(List<Film.Clip> clips,List<Boolean> hasAudio,CrossfadeTimeline.Plan schedule,
                  TimelineMixPolicy.Plan mix,Uri music,long musicMs,long delay,List<AudioCutTrack.Span> cuts){
  if(schedule.active()||clips.size()!=hasAudio.size())return new Plan(List.of(),List.of());
  List<Piece> originals=new ArrayList<>(),sound=new ArrayList<>();
  for(int n=0;n<clips.size();n++){
   Film.Clip clip=clips.get(n);int gain=mix.clip(clip.gain());
   if(hasAudio.get(n)&&!clip.mute()&&gain>0){
    long at=schedule.starts().get(n),end=at+schedule.lengths().get(n);
    originals.add(new Piece(clip.uri(),at,end,clip.startMs(),clip.rate(),gain));
   }
  }
  if(music!=null&&mix.musicGain()>0){
   for(var p:MontagePunch.pieces(schedule.totalMs(),delay,musicMs,cuts,cuts.isEmpty()))
    sound.add(new Piece(music,p.at(),p.at()+p.to()-p.from(),p.from(),100,mix.musicGain()));
  }
  return new Plan(originals,sound);
 }
 static Plan withExtras(Plan base,List<ExtraAudioTracks.Input> tracks,List<Integer> gains,long total){
  List<List<Piece>> lanes=new ArrayList<>();
  for(int n=0;n<tracks.size();n++){
   var track=tracks.get(n).track();var pieces=new ArrayList<Piece>();int gain=gains.get(n);
   if(gain>0)for(var p:MontagePunch.pieces(total,track.offsetMs(),track.sourceMs(),track.cuts(),false))pieces.add(new Piece(track.source(),p.at(),p.at()+p.to()-p.from(),p.from(),100,gain));
   lanes.add(pieces);
  }
  return new Plan(base.clips,base.music,base.videoSources,lanes);
 }
 static Piece at(List<Piece> parts,long ms){for(var p:parts)if(ms>=p.start&&ms<p.end)return p;return null;}
 private Lane original,standby;
 private final Lane music;private final List<Lane> extras;
 PreviewAudioRoute(Context context,Plan plan,Consumer<String> error){
  original=new Lane(context,plan.clips,plan.videoSources,error);
  music=new Lane(context,plan.music,List.of(),error);extras=plan.extras.stream().map(p->new Lane(context,p,List.of(),error)).collect(java.util.stream.Collectors.toUnmodifiableList());
 }
 void sync(long at,boolean playing,boolean force){
  if(original.closed)return;
  Piece current=at(original.parts,at);
  boolean handoff=standby!=null&&standby.piece==current;
  if(handoff){
   // Stop the previous clip before allowing the prepared one to play.
   original.close();original=standby;original.warming=false;standby=null;
  }
  original.sync(at,playing,force||handoff);music.sync(at,playing,force);for(var lane:extras)lane.sync(at,playing,force);
  // Pre-open one local PCM file shortly before a cut. Never open a second
  // video decoder for preloading, or start a player while still on the old clip.
  Piece next=null;
  if(playing&&!original.sources.isEmpty())for(Piece p:original.parts)if(p.start>at){
   if(p.start-at<=550&&(current==null||!p.uri.equals(current.uri))
       &&StudioPhotoProvider.isPreviewAudio(original.context,p.uri))next=p;
   break;
  }
  if(standby!=null&&standby.piece!=next){standby.close();standby=null;}
  if(next!=null&&standby==null){
   standby=new Lane(original.context,original.parts,original.sources,original.error);
   standby.warming=true;standby.sync(next.start,false,true);
  }
 }
 long nextTick(long at){long next=Math.min(original.nextTick(at),music.nextTick(at));for(var lane:extras)next=Math.min(next,lane.nextTick(at));return Math.max(10,next);}
 void close(){original.close();music.close();for(var lane:extras)lane.close();if(standby!=null){standby.close();standby=null;}}
 private static final class Lane {
  final Context context;final List<Piece> parts,sources;final Consumer<String> error;
  MediaPlayer player;
  // piece is the edit on the timeline. source may be its PCM copy or the same video's original stream.
  Piece piece,source;
  long position,opened,lastSeek,seekTarget;
  boolean playing,prepared,seeking,queued,closed,failed,completed,warming;
  int speed=100,gain=-1;
  Lane(Context context,List<Piece> parts,List<Piece> sources,Consumer<String> error){
   this.context=context;this.parts=parts;this.sources=sources;this.error=error;
  }
  long nextTick(long now){
   for(var p:parts)if(now<p.end)return Math.min(75,(now<p.start?p.start:p.end)-now);
   return 75;
  }
  void sync(long project,boolean play,boolean force){
   if(closed)return;
   position=project;playing=play;
   Piece next=at(parts,project);
   boolean changed=piece!=next;
   if(changed||force&&failed){
    // A previous asynchronous seek must never resume on a different cut, even
    // when both cuts point into the same cached file.
    if(player!=null&&(next==null||seeking||!next.uri.equals(source.uri)))release();
    failed=false;completed=false;piece=next;source=next;
   }
   if(next==null||failed)return;
   if(player==null){open();return;}
   if(!prepared){if(SystemClock.elapsedRealtime()-opened>6000)fail();return;}
   try{
    if(gain!=source.gain){gain=source.gain;player.setVolume(gain/100f,gain/100f);}
    if(!play)pause();
    if(force)completed=false;
    if(completed)return;
    if(seeking){
     queued|=force;
     if(SystemClock.elapsedRealtime()-lastSeek>1200){
      if(Math.abs(player.getCurrentPosition()-seekTarget)>90){fail();return;}
      seekDone(player);
     }
     return;
    }
    long target=source.sourceAt(project);
    long drift=Math.abs(player.getCurrentPosition()-target);
    // Prepared local WAVs already start at zero. Several Android players never
    // send a completion callback for a redundant seek to the current position.
    if((force||changed)&&drift>12||play&&drift>110&&SystemClock.elapsedRealtime()-lastSeek>550){
     seek(target);return;
    }
    if(play&&(!player.isPlaying()||speed!=source.speed))start();
   }catch(RuntimeException problem){fail();}
  }
  private void open(){
   release();opened=SystemClock.elapsedRealtime();gain=-1;speed=100;
   try{
    MediaPlayer p=new MediaPlayer();player=p;
    p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
    p.setOnErrorListener((mp,what,extra)->{if(player==mp)fail();return true;});
    p.setOnPreparedListener(mp->{
     if(closed||player!=mp)return;
     // A private WAV has exactly one audio stream. Let Android open it without
     // selecting a track in Prepared state, which fails on some vendor players.
     prepared=true;sync(position,playing,true);
    });
    p.setOnSeekCompleteListener(this::seekDone);
    p.setOnCompletionListener(mp->{if(player==mp&&!seeking)completed=true;});
    p.setDataSource(context,source.uri);p.prepareAsync();
   }catch(Exception|LinkageError bad){fail();}
  }
  private void seek(long ms){
   pause();seeking=true;queued=false;seekTarget=ms;lastSeek=SystemClock.elapsedRealtime();
   player.seekTo(ms,MediaPlayer.SEEK_CLOSEST);
  }
  private void seekDone(MediaPlayer mp){
   if(closed||player!=mp||!seeking||source==null)return;
   seeking=false;
   try{
    long target=source.sourceAt(position);
    if((queued||!playing)&&Math.abs(target-seekTarget)>12){seek(target);return;}
    queued=false;
    if(playing)start();
   }catch(RuntimeException bad){fail();}
  }
  private void start(){
   if(player==null||!prepared||seeking||source==null||!playing)return;
   if(speed!=source.speed){speed=source.speed;player.setPlaybackParams(new PlaybackParams().setSpeed(speed/100f).setPitch(1f));}
   player.start();
  }
  private void pause(){if(prepared&&player!=null&&player.isPlaying())player.pause();}
  private void fail(){
   if(failed||closed)return;
   release();
   Piece direct=at(sources,position);
   if(warming){failed=true;return;}
   if(direct!=null&&direct.start==piece.start&&direct.end==piece.end&&!direct.uri.equals(source.uri)){
    source=direct;open();return;
   }
   // Scope failure to this piece. Other clips and independent music keep working.
   failed=true;
   error.accept(sources.isEmpty()?"Не открылся звук дорожки":"Ошибка звука клипа");
  }
  private void release(){
   MediaPlayer old=player;player=null;prepared=false;seeking=false;queued=false;completed=false;
   if(old!=null)try{old.release();}catch(RuntimeException ignored){}
  }
  void close(){closed=true;release();}
 }
}
