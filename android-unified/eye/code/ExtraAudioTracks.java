package com.andrikmetal.eyelocal;

import android.content.Context;
import android.net.Uri;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.transformer.EditedMediaItemSequence;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** At most two independent, non-looping SAF audio lanes, in addition to the project's music and effect. */
@UnstableApi
final class ExtraAudioTracks {
 static final int CAP=2;
 private static final int VERSION=1, MAX_JSON=16_384, MAX_URI=2_048;
 private static final long MAX_SOURCE_MS=Long.MAX_VALUE/1000;
 private ExtraAudioTracks(){}

 record Track(Uri source,long sourceMs,long offsetMs,int gain,List<AudioCutTrack.Span> cuts,int fadeInMs,int fadeOutMs){
  Track(Uri source,long sourceMs,long offsetMs,int gain,List<AudioCutTrack.Span> cuts){this(source,sourceMs,offsetMs,gain,cuts,0,0);}
  Track{
   if(source==null||!"content".equals(source.getScheme())||source.getAuthority()==null||source.getAuthority().isEmpty()
     ||source.toString().length()>MAX_URI||sourceMs<AudioCutTrack.MIN_MS||sourceMs>MAX_SOURCE_MS
     ||offsetMs<0||offsetMs>=MontagePolicy.MAX_MS)
    throw invalid();
   gain=TimelineMixPolicy.percent(gain);
   fadeInMs=StudioAudioPolicy.fadeMs(fadeInMs);
   fadeOutMs=StudioAudioPolicy.fadeMs(fadeOutMs);
   cuts=AudioCutTrack.validate(cuts,sourceMs);
   if(cuts.isEmpty())throw invalid();
  }
  static Track fromFile(Uri source,long sourceMs){return new Track(source,sourceMs,0,100,AudioCutTrack.single(sourceMs));}
  Track withCuts(List<AudioCutTrack.Span> next){return new Track(source,sourceMs,offsetMs,gain,next,fadeInMs,fadeOutMs);}
  Track withGain(int value){return new Track(source,sourceMs,offsetMs,value,cuts,fadeInMs,fadeOutMs);}
  /** The project edit can be clipped at render time without changing retained source/placement metadata. */
  Track withOffset(long value){return new Track(source,sourceMs,value,gain,cuts,fadeInMs,fadeOutMs);}
  Track withFades(int inMs,int outMs){return new Track(source,sourceMs,offsetMs,gain,cuts,inMs,outMs);}
  long endMs(){return offsetMs+AudioCutTrack.duration(cuts);}
  boolean audible(long totalMs){return gain>0&&offsetMs<totalMs;}
 }
 record Input(Track track,AudioMetadata audio){}
 record Levels(StudioAudioPolicy.Mix base,List<Integer> gains){
  Levels{gains=List.copyOf(gains);}
 }

 static List<Track> validate(List<Track> tracks){
  if(tracks==null||tracks.size()>CAP||tracks.stream().anyMatch(t->t==null))throw invalid();
  return List.copyOf(tracks);
 }
 static String encode(List<Track> tracks){
  List<Track> checked=validate(tracks);
  if(checked.isEmpty())return "";
  try{
   JSONArray rows=new JSONArray();
   for(Track t:checked){
    JSONObject row=new JSONObject().put("source",t.source().toString()).put("sourceMs",t.sourceMs())
     .put("offsetMs",t.offsetMs()).put("gain",t.gain()).put("cuts",AudioCutTrack.encode(t.cuts()));
    if(t.fadeInMs()!=0)row.put("fadeInMs",t.fadeInMs());
    if(t.fadeOutMs()!=0)row.put("fadeOutMs",t.fadeOutMs());
    rows.put(row);
   }
   String encoded=new JSONObject().put("v",VERSION).put("tracks",rows).toString();
   if(encoded.length()>MAX_JSON)throw invalid();
   return encoded;
  }catch(JSONException bad){throw invalid();}
 }
 static List<Track> decode(String value){
  if(value==null||value.isEmpty())return List.of();
  if(value.length()>MAX_JSON)throw invalid();
  try{
   JSONObject root=new JSONObject(value);JSONArray rows=root.getJSONArray("tracks");
   if(root.getInt("v")!=VERSION||rows.length()>CAP)throw invalid();
   ArrayList<Track> out=new ArrayList<>(rows.length());
   for(int i=0;i<rows.length();i++){
    JSONObject row=rows.getJSONObject(i);
    out.add(new Track(Uri.parse(row.getString("source")),row.getLong("sourceMs"),row.getLong("offsetMs"),
      row.getInt("gain"),AudioCutTrack.decode(row.getString("cuts")),row.optInt("fadeInMs",0),row.optInt("fadeOutMs",0)));
   }
   return List.copyOf(out);
  }catch(JSONException bad){throw invalid();}
 }

 /** Background-worker preflight. Muted/out-of-project tracks remain editable but do not enter the mix. */
 static List<Input> inspect(Context context,List<Track> tracks,long totalMs)throws IOException{
  checkProject(totalMs);
  List<Track> checked=validate(tracks);
  ArrayList<Input> out=new ArrayList<>(checked.size());
  for(int n=0;n<checked.size();n++){
   Track t=checked.get(n);
   if(!t.audible(totalMs))continue;
   try{
    AudioMetadata m=AudioMetadata.read(context,t.source());
    if(m.audioTracks()!=1||!m.sample()||m.lengthUs()/1000<AudioCutTrack.MIN_MS
      ||m.rate()<8000||m.rate()>96000||m.channels()<1||m.channels()>2)throw invalid();
    AudioCutTrack.validate(t.cuts(),m.lengthUs()/1000);
    if(AudioCutTrack.fit(t.cuts(),totalMs,t.offsetMs()).isEmpty())throw invalid();
    out.add(new Input(t,m));
   }catch(Exception e){
    throw new IOException("Не удалось прочитать дополнительную аудиодорожку "+(n+1)+
     ". Нужен доступный моно- или стереофайл; проверь границы фрагментов.",e);
   }
  }
  return List.copyOf(out);
 }

 /** Conservative fixed mix: even if every active lane peaks together, requested gains sum to at most 98%. */
 static Levels levels(StudioAudioPolicy.Mix base,int peak,List<Input> extras){
  if(extras.size()>CAP)throw invalid();
  if(extras.isEmpty())return new Levels(base,List.of());
  var previous=base.soundtrack();
  int oldDenom=Math.max(1,previous.denominator());
  int original=previous.keepClips()?(TimelineMixPolicy.percent(peak)*previous.clipMaster()+oldDenom-1)/oldDenom:0;
  int total=original+previous.musicGain()+base.effectGain();
  for(Input lane:extras)total+=lane.track().gain();
  ArrayList<Integer> gains=new ArrayList<>(extras.size());
  if(total<=98){
   for(Input lane:extras)gains.add(lane.track().gain());
   return new Levels(base,gains);
  }
  int denom=(int)Math.min(Integer.MAX_VALUE,(oldDenom*(long)total+97)/98);
  var plan=new TimelineMixPolicy.Plan(previous.keepClips(),previous.clipMaster(),previous.musicGain()*98/total,denom);
  for(Input lane:extras)gains.add(lane.track().gain()*98/total);
  return new Levels(new StudioAudioPolicy.Mix(plan,base.effectGain()*98/total),gains);
 }
 static void appendExport(List<EditedMediaItemSequence> into,List<Input> extras,long totalMs,List<Integer> gains){
  checkMix(extras,totalMs,gains);
  ArrayList<EditedMediaItemSequence> built=new ArrayList<>(extras.size());
  for(int i=0;i<extras.size();i++)if(gains.get(i)>0)built.add(sequence(extras.get(i),totalMs,gains.get(i),null,null));
  into.addAll(built);
 }
 static void appendPreview(Context app,List<EditedMediaItemSequence> into,List<File> gaps,List<Input> extras,
                           long totalMs,List<Integer> gains,AtomicLong seek)throws IOException{
  checkMix(extras,totalMs,gains);
  AtomicLong previewClock=seek==null?new AtomicLong(-1):seek;
  ArrayList<File> created=new ArrayList<>(extras.size());
  ArrayList<EditedMediaItemSequence> built=new ArrayList<>(extras.size());
  try{
   for(int i=0;i<extras.size();i++){
    int gain=gains.get(i);
    if(gain<=0)continue;
    Input lane=extras.get(i);long delay=lane.track().offsetMs();Uri gap=null;
    if(delay>0){
     File wav=PreviewSilence.create(app.getCacheDir(),delay,lane.audio().rate(),lane.audio().channels());
     created.add(wav);gap=Uri.fromFile(wav);
    }
    built.add(sequence(lane,totalMs,gain,gap,previewClock));
   }
  }catch(IOException|RuntimeException|LinkageError bad){
   for(File f:created)f.delete();
   throw bad;
  }
  into.addAll(built);gaps.addAll(created);
 }
 private static EditedMediaItemSequence sequence(Input lane,long totalMs,int gain,Uri gap,AtomicLong seek){
  Track track=lane.track();
  var settings=new StudioAudio.Settings(track.fadeInMs(),track.fadeOutMs(),null);
  return AudioCutComposition.music(track.source(),lane.audio().lengthUs(),totalMs,track.offsetMs(),gain,
   settings,track.cuts(),gap,seek);
 }
 private static void checkProject(long totalMs){
  if(totalMs<=0||totalMs>MontagePolicy.MAX_MS)throw invalid();
 }
 private static void checkMix(List<Input> extras,long totalMs,List<Integer> gains){
  checkProject(totalMs);
  if(extras.size()>CAP||extras.size()!=gains.size())throw invalid();
  for(int i=0;i<extras.size();i++)if(!extras.get(i).track().audible(totalMs)||gains.get(i)<0||gains.get(i)>100)throw invalid();
 }
 private static IllegalArgumentException invalid(){return new IllegalArgumentException("Проверь настройки дополнительных аудиодорожек.");}
}
