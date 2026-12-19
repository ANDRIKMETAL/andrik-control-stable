package com.andrikmetal.eyelocal;

import android.os.Bundle;
import java.util.Iterator;
import org.json.JSONException;
import org.json.JSONObject;

/** Private project metadata only: persist selected document URIs, never copy media. */
final class MontageDraft {
 static String encode(Bundle state)throws JSONException{return json(state).toString();}
 private static JSONObject json(Bundle state)throws JSONException{
  JSONObject o=new JSONObject();
  for(String k:state.keySet()){
   Object v=state.get(k);
   if(v instanceof Bundle b)o.put(k,json(b));
   else if(v instanceof String||v instanceof Number||v instanceof Boolean)o.put(k,v);
  }
  return o;
 }
 static Bundle decode(String source)throws JSONException{
  if(source.length()>192_000)throw new JSONException("Размер черновика");
  return bundle(new JSONObject(source),0);
 }
 private static Bundle bundle(JSONObject o,int depth)throws JSONException{
  if(depth>1||o.length()>64)throw new JSONException("Структура черновика");
  Bundle b=new Bundle();
  for(Iterator<String> it=o.keys();it.hasNext();){
   String k=it.next();Object v=o.get(k);
   if(v instanceof JSONObject j)b.putBundle(k,bundle(j,depth+1));
   else if(v instanceof String s)b.putString(k,s);
   else if(v instanceof Boolean truth)b.putBoolean(k,truth);
   else if(v instanceof Number n){
    if(k.equals("duration"))b.putLong(k,n.longValue());else b.putInt(k,n.intValue());
   }
  }
  return b;
 }
}
