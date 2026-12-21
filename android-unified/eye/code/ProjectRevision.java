package com.andrikmetal.eyelocal;

import android.net.Uri;
import android.os.Bundle;
import java.util.ArrayList;
import java.util.List;

/** Read-only view of a saved project; opening it never activates or rewrites the draft. */
record ProjectRevision(List<Film.Clip> clips,Uri music,int aspect,boolean crop,boolean dip,
 int musicGain,long musicDelay,boolean mix,int originalGain,List<Long> marks,List<TitleTrackPolicy.Cue> titles,
 StudioAudio.Settings audio,BrandKit.Settings brand,StudioVisualizer.Settings visualizer,List<AudioCutTrack.Span> musicCuts,List<ExtraAudioTracks.Track> extraTracks,MontageTransitions.Settings projectTransition) {
 static ProjectRevision read(Bundle source,boolean bypassAutoColor){
  int count=source.getInt("count");
  if(count<1||count>12)throw new IllegalArgumentException("Для предпросмотра в версии должны быть клипы.");
  var clips=new ArrayList<Film.Clip>();
  long total=0;
  for(int i=0;i<count;i++){
   Bundle c=source.getBundle("clip."+i);
   if(c==null)throw new IllegalArgumentException("В одной из версий не хватает клипа.");
   Uri uri=readUri(c.getString("uri"));
   if(uri==null)throw new IllegalArgumentException("В одной из версий не хватает источника клипа.");
   long from=MontagePolicy.milliseconds(c.getString("from")),to=MontagePolicy.milliseconds(c.getString("to"));
   int rate=ClipRatePolicy.sanitize(c.getInt("rate",100));
   if(!ClipRatePolicy.valid(to-from,rate)||to>c.getLong("duration"))throw new IllegalArgumentException("Проверь границы клипов в сохранённой версии.");
   total+=ClipRatePolicy.duration(to-from,rate);
   int color=Math.min(2,Math.max(0,c.getInt("color")));
   if(!bypassAutoColor&&SceneGrade.automatic(c.getInt("autoGrade")))color=c.getInt("autoGrade");
   clips.add(new Film.Clip(uri,from,to,Math.min(3,Math.max(0,c.getInt("turn"))),color,c.getBoolean("mute"),
    Math.min(100,Math.max(0,c.getInt("gain",100))),rate,ReframePolicy.decode(c.getString("reframe"),c.getLong("duration")),
    c.getInt("videoFx"),c.getInt("fxIntensity",2),MontageDecor.read(c,"incoming130",null),MontageDecor.readEdge(c)));
  }
  if(total>MontagePolicy.MAX_MS)throw new IllegalArgumentException("Версия длиннее 10 минут.");
  List<TitleTrackPolicy.Cue> titles=List.of();
  for(int i=0;i<Math.min(TitleTrackPolicy.CAP,source.getInt("titleCount"));i++){
   Bundle cue=source.getBundle("title."+i);
   if(cue!=null)try{
    titles=TitleTrackPolicy.edit(titles,null,TitleTrackPolicy.checked(cue.getString("text"),cue.getInt("from"),cue.getInt("to"),
     cue.getInt("position"),total,cue.getInt("motion"),cue.getInt("speed",1),cue.getInt("strength",1),cue.getInt("direction"),cue.getInt("accentColor")));
   }catch(IllegalArgumentException ignored){}
  }
  StudioAudio.Settings studio=StudioAudio.Settings.DEFAULT;
  Bundle audio=source.getBundle("studioAudio");
  if(audio!=null)try{
   Uri uri=readUri(audio.getString("uri"));
   StudioAudio.Cue cue=uri==null?null:new StudioAudio.Cue(uri,audio.getInt("start"),audio.getInt("end"),audio.getInt("offset"),audio.getInt("gain",100),audio.getInt("sfxIn"),audio.getInt("sfxOut"));
   studio=new StudioAudio.Settings(audio.getInt("in"),audio.getInt("out"),cue);
  }catch(IllegalArgumentException ignored){}
  long delay=Math.max(0,source.getInt("musicDelay"));
  List<AudioCutTrack.Span> cuts=AudioCutTrack.decode(source.getString("musicCuts"));
  return new ProjectRevision(List.copyOf(clips),readUri(source.getString("music")),Math.max(0,Math.min(3,source.getInt("aspect"))),
   source.getInt("framing")==1,source.getInt("transition")==1,clampGain(source.getInt("musicGain",100)),delay,
   source.getBoolean("mixOriginal"),clampGain(source.getInt("originalGain",100)),AccentPolicy.decode(source.getString("accents")),titles,
   studio,BrandKit.Settings.restore(source.getBundle("studioBrand")),StudioVisualizer.Settings.restore(source.getBundle("studioVisualizer")).timing(delay),cuts,ExtraAudioTracks.decode(source.getString("extraAudio")),MontageDecor.readBase(source));
 }
 private static int clampGain(int g){return Math.max(0,Math.min(100,g));}
 private static Uri readUri(String raw){
  if(raw==null)return null;Uri uri=Uri.parse(raw);return "content".equals(uri.getScheme())?uri:null;
 }
 ProjectPreview open(Home home){
  return new ProjectPreview(home,clips,music,aspect,crop,false,musicGain,musicDelay,mix,originalGain,marks,titles,audio,brand,musicCuts.isEmpty()?visualizer:visualizer.noSpectrum(),musicCuts,extraTracks,projectTransition);
 }
}
