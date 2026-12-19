package com.andrikmetal.eyelocal;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import java.util.function.Consumer;

/** Local, bounded audio-only cue; always released when the editor leaves the foreground. */
final class MusicAudition {
 private final Context app;
 private final Handler timer=new Handler(Looper.getMainLooper());
 private final AudioManager audio;
 private final AudioFocusRequest focus;
 private final Consumer<String> status;
 private MediaPlayer player;
 private long end;
 private boolean ownsFocus;
 private final Runnable tick=new Runnable(){
  @Override public void run(){
   if(player==null)return;
   try{if(player.getCurrentPosition()>=end){finish("Фрагмент прослушан.");return;}timer.postDelayed(this,35);}
   catch(RuntimeException e){finish("Не удалось прослушать фрагмент.");}
  }
 };
 MusicAudition(Context context,Consumer<String> status){
  app=context.getApplicationContext();this.status=status;audio=app.getSystemService(AudioManager.class);
  focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
   .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
   .setOnAudioFocusChangeListener(change->{if(change<0&&player!=null)finish("Прослушивание остановлено.");},timer).build();
 }
 boolean active(){return player!=null;}
 void play(Uri uri,long projectMs,long delay,long projectLength,int gain){
  stop();
  if(uri==null||!"content".equals(uri.getScheme()))return;
  try{
   MediaPlayer p=new MediaPlayer();player=p;
   p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
   p.setDataSource(app,uri);
   p.setOnPreparedListener(ready->{
    if(player!=ready)return;
    try{
     long length=Math.min(Math.max(0,projectLength-delay),ready.getDuration());
     long at=MusicWavePolicy.sourceAt(projectMs,delay,length);
     MusicWavePolicy.Audition window=MusicWavePolicy.around(at,length);
     if(window==null){finish("В этой точке нет звука первого прохода дорожки.");return;}
     end=window.to();float volume=TimelineMixPolicy.percent(gain)*.01f;ready.setVolume(volume,volume);
     ready.setOnSeekCompleteListener(q->start(q,window.from(),delay));
     if(window.from()==0)start(ready,0,delay);else ready.seekTo(window.from(),MediaPlayer.SEEK_CLOSEST);
    }catch(RuntimeException problem){finish("Не удалось открыть выбранный участок музыки.");}
   });
   p.setOnErrorListener((bad,what,extra)->{if(player==bad)finish("Не удалось открыть музыку.");return true;});
   p.setOnCompletionListener(ended->{if(player==ended)finish("Фрагмент прослушан.");});
   p.prepareAsync();status.accept("Готовлю фрагмент музыки…");
   timer.postDelayed(()->{if(player==p)finish("Прослушивание остановлено по времени.");},12_000);
  }catch(Exception|LinkageError bad){finish("Не удалось открыть музыку.");}
 }
 private void start(MediaPlayer ready,long from,long delay){
  if(ready!=player)return;
  try{
   ready.setOnSeekCompleteListener(null);
   if(audio==null||audio.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){finish("Звук сейчас занят другим приложением.");return;}
   ownsFocus=true;ready.start();
   status.accept("Музыка · "+MontagePolicy.clock(from+delay)+"–"+MontagePolicy.clock(end+delay));
   timer.post(tick);
   timer.postDelayed(()->{if(player==ready)finish("Фрагмент прослушан.");},end-from+200);
  }catch(RuntimeException e){finish("Не удалось воспроизвести музыку.");}
 }
 private void finish(String message){stop();status.accept(message);}
 void stop(){
  timer.removeCallbacksAndMessages(null);MediaPlayer prior=player;player=null;
  if(prior!=null)try{prior.release();}catch(RuntimeException ignored){}
  if(audio!=null&&ownsFocus){ownsFocus=false;audio.abandonAudioFocusRequest(focus);}
 }
}
