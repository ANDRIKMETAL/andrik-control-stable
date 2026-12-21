package com.andrikmetal.eyelocal;

import android.os.Bundle;
import androidx.media3.common.Effect;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.transformer.Effects;
import java.util.ArrayList;
import java.util.List;

/** Shared non-destructive clip looks and cuts for project preview, comparisons and MP4 export. */
@UnstableApi
final class MontageDecor {
 private MontageDecor(){}
 static MontageTransitions.Settings readBase(Bundle state){
  return read(state,"transition130",state.getInt("transition")==1
   ?new MontageTransitions.Settings(1,360,100):MontageTransitions.Settings.DEFAULT);
 }
 static MontageTransitions.Settings read(Bundle state,String key,MontageTransitions.Settings fallback){
  String raw=state.getString(key);
  if(raw==null||raw.length()>36)return fallback;
  String[] parts=raw.split(":",-1);
  if(parts.length!=3)return fallback;
  try{
   int style=Integer.parseInt(parts[0]),ms=Integer.parseInt(parts[1]),strength=Integer.parseInt(parts[2]);
   if(style<0||style>=MontageTransitions.labels().length||ms<MontageTransitions.MIN_DURATION_MS||ms>MontageTransitions.MAX_DURATION_MS||strength<0||strength>100)return fallback;
   return new MontageTransitions.Settings(style,ms,strength);
  }catch(IllegalArgumentException bad){return fallback;}
 }
 static void write(Bundle state,String key,MontageTransitions.Settings setting){
  if(setting==null){state.remove(key);return;}
  state.putString(key,setting.style()+":"+setting.durationMs()+":"+setting.strength());
 }
 static MontageEdgeMotion.Settings readEdge(Bundle clip){
  String raw=clip.getString("edge131");
  if(raw==null||raw.length()>36)return MontageEdgeMotion.Settings.NONE;
  try{
   String[] fields=raw.split(":",-1);
   if(fields.length!=4)return MontageEdgeMotion.Settings.NONE;
   return new MontageEdgeMotion.Settings(Integer.parseInt(fields[0]),Integer.parseInt(fields[1]),
    Integer.parseInt(fields[2]),Integer.parseInt(fields[3]));
  }catch(IllegalArgumentException ex){return MontageEdgeMotion.Settings.NONE;}
 }
 static void writeEdge(Bundle clip,MontageEdgeMotion.Settings edge){
  if(edge!=null&&edge.active())clip.putString("edge131",edge.inStyle()+":"+edge.inMs()+":"+edge.outStyle()+":"+edge.outMs());
 }
 static MontageTransitions.Settings at(Film.Clip clip,MontageTransitions.Settings project){
  return clip.incoming()==null?project:clip.incoming();
 }
 static List<MontageTransitions.Settings> joins(List<Film.Clip> clips,MontageTransitions.Settings project){
  if(clips.size()<2||project==null)return List.of();
  ArrayList<MontageTransitions.Settings> list=new ArrayList<>(clips.size()-1);
  for(int n=1;n<clips.size();n++)list.add(at(clips.get(n),project));
  return List.copyOf(list);
 }
 static Effects withTransitions(Effects base,List<Film.Clip> clips,MontageTransitions.Settings project){
  var joins=joins(clips,project);
  boolean activeJoins=joins.stream().anyMatch(MontageTransitions.Settings::enabled);
  boolean activeEdges=clips.stream().anyMatch(c->c.edgeMotion().active());
  if(!activeJoins&&!activeEdges)return base;
  List<Long> lengths=clips.stream().map(c->ClipRatePolicy.duration(c.endMs()-c.startMs(),c.rate())).toList();
  // Apply to the picture before titles, animated overlays and the brand mark.
  Effects edge=activeEdges?EdgeMotionAndroid.append(Effects.EMPTY,lengths,clips.stream().map(Film.Clip::edgeMotion).toList()):Effects.EMPTY;
  Effects bridge=activeJoins?TransitionAndroid.append(edge,lengths,joins):edge;
  ArrayList<Effect> all=new ArrayList<>(bridge.videoEffects);
  all.addAll(base.videoEffects);
  return new Effects(base.audioProcessors,all);
 }
}
