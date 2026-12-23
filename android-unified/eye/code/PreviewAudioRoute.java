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
 record Plan(List<Piece> clips,List<Piece> music){
  Plan{clips=List.copyOf(clips);music=List.copyOf(music);}
  boolean active(){return !clips.isEmpty()||!music.isEmpty();}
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
 static Piece at(List<Piece> parts,long ms){for(var p:parts)if(ms>=p.start&&ms<p.end)return p;return null;}
 private final Lane original,music;
 PreviewAudioRoute(Context context,Plan plan,Consumer<String> error){
  original=new Lane(context,plan.clips,error);music=new Lane(context,plan.music,error);
 }
 void sync(long at,boolean playing,boolean force){original.sync(at,playing,force);music.sync(at,playing,force);}
 void close(){original.close();music.close();}
 private static final class Lane {
  final Context context;final List<Piece> parts;final Consumer<String> error;
  MediaPlayer player;Uri uri;Piece piece;
  long position,lastSeek,seekTarget;boolean playing,prepared,seeking,closed,failed;
  int speed=100,gain=-1;
  Lane(Context context,List<Piece> parts,Consumer<String> error){this.context=context;this.parts=parts;this.error=error;}
  void sync(long project,boolean play,boolean force){
   if(closed||failed)return;position=project;playing=play;
   Piece next=at(parts,project);boolean changed=!java.util.Objects.equals(piece,next);piece=next;
   if(next==null){pause();return;}
   if(player==null||!next.uri.equals(uri)){open(next.uri);return;}
   if(!prepared)return;
   try{
    if(gain!=next.gain){gain=next.gain;player.setVolume(gain/100f,gain/100f);}
    if(!play)pause();
    if(seeking)return;
    long target=next.sourceAt(project);
    if(force||changed||play&&Math.abs(player.getCurrentPosition()-target)>140&&SystemClock.elapsedRealtime()-lastSeek>650){
     seek(target);return;
    }
    if(play&&!player.isPlaying())start();
   }catch(RuntimeException problem){fail();}
  }
  private void open(Uri source){
   release();uri=source;gain=-1;speed=100;
   try{
    MediaPlayer p=new MediaPlayer();player=p;
    p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
    p.setOnErrorListener((mp,what,extra)->{if(player==mp)fail();return true;});
    p.setOnPreparedListener(mp->{
     if(closed||player!=mp)return;
     try{
      var tracks=mp.getTrackInfo();for(int n=0;n<tracks.length;n++)if(tracks[n].getTrackType()==MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO){
       try{mp.selectTrack(n);}catch(RuntimeException ignored){}break;
      }
      prepared=true;sync(position,playing,true);
     }catch(RuntimeException bad){fail();}
    });
    p.setOnSeekCompleteListener(mp->{
     if(closed||player!=mp)return;seeking=false;
     if(piece!=null)try{
      long desired=piece.sourceAt(position);
      if(!playing&&Math.abs(desired-seekTarget)>100){seek(desired);return;}
      if(playing)start();
     }catch(RuntimeException bad){fail();}
    });
    p.setDataSource(context,source);p.prepareAsync();
   }catch(Exception|LinkageError bad){fail();}
  }
  private void seek(long ms){
   pause();seeking=true;seekTarget=ms;lastSeek=SystemClock.elapsedRealtime();player.seekTo(ms,MediaPlayer.SEEK_CLOSEST);
  }
  private void start(){
   if(player==null||!prepared||seeking||piece==null||!playing)return;
   if(speed!=piece.speed){speed=piece.speed;player.setPlaybackParams(new PlaybackParams().setSpeed(speed/100f).setPitch(1f));}
   player.start();
  }
  private void pause(){if(prepared&&player!=null)try{if(player.isPlaying())player.pause();}catch(RuntimeException ignored){}}
  private void fail(){
   if(failed||closed)return;failed=true;release();error.accept("Звуковой выход предпросмотра не открылся. Попробуй «Отвязать» звук или открой исходник.");
  }
  private void release(){MediaPlayer old=player;player=null;prepared=false;seeking=false;if(old!=null)try{old.release();}catch(RuntimeException ignored){}}
  void close(){closed=true;release();}
 }
}
