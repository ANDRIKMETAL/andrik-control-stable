package com.andrikmetal.eyelocal;

import android.net.Uri;
import android.os.Bundle;
import java.util.ArrayList;
import java.util.LinkedHashMap;

/** Changes references in a fresh draft snapshot, never the source files or old library versions. */
final class MontageRelink {
 static final int PICK=320;
 private MontageRelink(){}
 static boolean matches(Bundle c,Film.Meta meta){
  return c!=null&&c.getLong("duration")==meta.ms&&c.getInt("width")==meta.w&&c.getInt("height")==meta.h&&c.getBoolean("audio")==meta.audio;
 }
 static Bundle replace(Bundle before,Uri old,Uri replacement,Film.Meta meta){
  String was=old.toString(),now=replacement.toString();
  if(!"content".equals(replacement.getScheme())||replacement.getAuthority()==null||now.length()>2048)throw new IllegalArgumentException();
  Bundle next=before.deepCopy();
  int found=0;
  for(int i=0;i<next.getInt("count");i++){
   Bundle c=next.getBundle("clip."+i);
   if(c==null||!was.equals(c.getString("uri")))continue;
   if(!matches(c,meta))throw new IllegalArgumentException();
   c.putString("uri",now);c.remove("vpsName");found++;
  }
  if(found==0)throw new IllegalArgumentException();
  if(was.equals(now))return next; // Remaining references already point to the re-authorized document.
  if(was.equals(next.getString("music")))next.putString("music",now);
  Bundle sfx=next.getBundle("studioAudio");
  if(sfx!=null&&was.equals(sfx.getString("uri")))sfx.putString("uri",now);
  if(next.containsKey("extraAudio")){
   var tracks=new ArrayList<>(ExtraAudioTracks.decode(next.getString("extraAudio")));
   for(int i=0;i<tracks.size();i++){
    var t=tracks.get(i);
    if(old.equals(t.source()))tracks.set(i,new ExtraAudioTracks.Track(replacement,t.sourceMs(),t.offsetMs(),t.gain(),t.cuts(),t.fadeInMs(),t.fadeOutMs()));
   }
   next.putString("extraAudio",ExtraAudioTracks.encode(tracks));
  }
  Bundle hits=next.getBundle("timelineHits138");
  if(hits!=null&&hits.containsKey(was)){
   if(hits.containsKey(now)&&!java.util.Objects.equals(hits.getString(was),hits.getString(now)))throw conflict();
   hits.putString(now,hits.getString(was));hits.remove(was);
  }
  var bank=new LinkedHashMap<>(PartMarkerBank.decode(next.getString("partMarkers131")));
  if(bank.containsKey(was)){
   if(bank.containsKey(now)&&!bank.get(was).equals(bank.get(now)))throw conflict();
   bank.put(now,bank.remove(was));next.putString("partMarkers131",PartMarkerBank.encode(bank));
  }
  return next;
 }
 private static IllegalArgumentException conflict(){return new IllegalArgumentException("Этот файл уже связан с другой разметкой. Исходник не заменён.");}
}
