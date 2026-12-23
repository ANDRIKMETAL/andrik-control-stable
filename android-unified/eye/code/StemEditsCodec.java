package com.andrikmetal.eyelocal;
import android.util.Base64;
import org.json.*;
import java.util.*;
import java.io.*;

/** Versioned, size-bounded metadata only. Never accept arbitrary stored file paths. */
final class StemEditsCodec {
 static String encode(StemEdits.Plan plan)throws IOException{
  try{JSONArray regions=new JSONArray(),clips=new JSONArray();
   for(var r:plan.regions())regions.put(new JSONArray().put(r.lane()).put(r.from()).put(r.to()).put(r.kind().name()));
   for(var p:plan.clips()){var c=p.clip();clips.put(new JSONArray().put(p.lane()).put(p.at()).put(c.file().getName()).put(c.start()).put(c.length())
     .put(Base64.encodeToString(c.peaks(),Base64.NO_WRAP)));}
   return new JSONObject().put("v",1).put("r",regions).put("c",clips).toString();
  }catch(JSONException bad){throw new IOException("Не удалось записать монтаж.",bad);}
 }
 static StemEdits.Plan decode(String value,File home){
  if(value==null||value.isEmpty())return StemEdits.Plan.EMPTY;
  try{if(value.length()>260000)return StemEdits.Plan.EMPTY;JSONObject j=new JSONObject(value);if(j.getInt("v")!=1)return StemEdits.Plan.EMPTY;
   JSONArray r=j.getJSONArray("r"),c=j.getJSONArray("c");if(r.length()+c.length()>StemEdits.CAP)return StemEdits.Plan.EMPTY;
   List<StemEdits.Region> regions=new ArrayList<>();List<StemEdits.Placed> clips=new ArrayList<>();
   for(int i=0;i<r.length();i++){JSONArray a=r.getJSONArray(i);regions.add(new StemEdits.Region(a.getInt(0),a.getLong(1),a.getLong(2),StemEdits.Kind.valueOf(a.getString(3))));}
   for(int i=0;i<c.length();i++){JSONArray a=c.getJSONArray(i);String id=a.getString(2);if(!id.matches("part-[a-zA-Z0-9-]+[.]pcm"))continue;
    var clip=new StemEdits.Clip(new File(home,id),a.getLong(3),a.getLong(4),Base64.decode(a.getString(5),Base64.DEFAULT));
    if(clip.available())clips.add(new StemEdits.Placed(a.getInt(0),a.getLong(1),clip));}
   return new StemEdits.Plan(regions,clips);
  }catch(Exception invalid){return StemEdits.Plan.EMPTY;}
 }
}
