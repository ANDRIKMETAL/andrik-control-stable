package com.andrikmetal.eyelocal;

import android.os.Bundle;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;

final class SubtitleStorage {
 private static final String KEY="titleCues140";
 static void write(Bundle state,List<TitleTrackPolicy.Cue> cues){
  state.putInt("titleCount",cues.size());
  JSONArray rows=new JSONArray();
  for(var c:cues){
   JSONArray row=new JSONArray();
   row.put(c.text()).put(c.from()).put(c.to()).put(c.position()).put(c.motion()).put(c.speed())
      .put(c.strength()).put(c.direction()).put(c.color()).put(c.font()).put(c.look());
   rows.put(row);
  }
  if(!cues.isEmpty())state.putString(KEY,rows.toString());
  // Keep the original eight editable cues readable by earlier builds.
  for(int n=0;n<Math.min(cues.size(),TitleTrackPolicy.LYRIC_CAP);n++){
   var c=cues.get(n);Bundle row=new Bundle();
   row.putString("text",c.text());row.putInt("from",c.from());row.putInt("to",c.to());row.putInt("position",c.position());
   row.putInt("motion",c.motion());row.putInt("speed",c.speed());row.putInt("strength",c.strength());
   row.putInt("direction",c.direction());row.putInt("accentColor",c.color());state.putBundle("title."+n,row);
  }
 }
 static List<TitleTrackPolicy.Cue> read(Bundle state,long total){
  List<TitleTrackPolicy.Cue> result=List.of();
  String raw=state.getString(KEY);
  if(raw!=null){
   if(raw.length()>128_000)return result;
   try{
    JSONArray list=new JSONArray(raw);
    for(int i=0;i<Math.min(TitleTrackPolicy.CAP,list.length());i++){
     JSONArray row=list.getJSONArray(i);
     try{result=TitleTrackPolicy.edit(result,null,TitleTrackPolicy.checked(row.getString(0),row.getInt(1),row.getInt(2),
      row.getInt(3),total,row.getInt(4),row.getInt(5),row.getInt(6),row.getInt(7),row.getInt(8),row.optInt(9),row.optInt(10)));}
     catch(IllegalArgumentException ignored){}
    }
   }catch(org.json.JSONException ignored){}
   return result;
  }
  for(int n=0;n<Math.min(TitleTrackPolicy.LYRIC_CAP,state.getInt("titleCount"));n++){
   Bundle c=state.getBundle("title."+n);
   if(c==null)continue;
   try{result=TitleTrackPolicy.edit(result,null,TitleTrackPolicy.checked(c.getString("text"),c.getInt("from"),c.getInt("to"),
      c.getInt("position"),total,c.getInt("motion"),c.getInt("speed",1),c.getInt("strength",1),c.getInt("direction"),c.getInt("accentColor")));}
   catch(IllegalArgumentException ignored){}
  }
  return result;
 }
}
