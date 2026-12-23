package com.andrikmetal.eyelocal;
import android.os.Bundle;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONObject;
final class LinkedClipAudio {
 record Binding(String owner,String source,long from,long to,boolean wasMuted){}
 record Placement(long offset,List<AudioCutTrack.Span> cuts){}
 static Placement place(Binding b,String source,long from,long to,int rate,long offset){
  if(!b.source.equals(source)||rate!=100||from<b.from||to>b.to||to-from<AudioCutTrack.MIN_MS||offset<0||offset>=MontagePolicy.MAX_MS)return null;
  return new Placement(offset,List.of(new AudioCutTrack.Span(from-b.from,to-b.from)));
 }
 static Bundle save(Map<String,Binding> links,Set<String> independent){Bundle out=new Bundle();for(var e:links.entrySet())try{var b=e.getValue();out.putString(e.getKey(),new JSONObject().put("owner",b.owner).put("source",b.source).put("from",b.from).put("to",b.to).put("muted",b.wasMuted).toString());}catch(Exception ignored){}for(String u:independent)if(!links.containsKey(u))out.putString(u,"independent");return out;}
 static void restore(Bundle data,Map<String,Binding> links,Set<String> independent){links.clear();independent.clear();if(data==null||data.size()>3)return;for(String u:data.keySet())try{if(u==null||!u.startsWith("content://")||u.length()>2048)continue;String text=data.getString(u,"");if(text.equals("independent")){independent.add(u);continue;}var j=new JSONObject(text);var owner=j.getString("owner");var source=j.getString("source");long from=j.getLong("from"),to=j.getLong("to");if(owner.matches("[a-f0-9]{32}")&&source.startsWith("content://")&&source.length()<=2048&&from>=0&&to-from>=350&&to-from<=MontagePolicy.MAX_MS)links.put(u,new Binding(owner,source,from,to,j.optBoolean("muted",false)));}catch(Exception ignored){}}
}
