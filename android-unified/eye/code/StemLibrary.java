package com.andrikmetal.eyelocal;

import android.content.SharedPreferences;
import android.util.Base64;
import org.json.*;
import java.io.*;
import java.util.*;
import java.security.MessageDigest;
import java.util.function.BooleanSupplier;

/** Persistent cache of private PCM files. Source bytes, not URI/name, identify the song.
 * A record references existing files; no extra copies of gigabytes of PCM are made. */
final class StemLibrary {
 private static final String PREFIX="scnet44100-v1-"+ScnetSeparator.MODEL_SHA+"-";
 // Pinned five-network Spleeter v1. The render recipe (STFT, weights, residual and preset)
 // is part of the namespace. Bump v1 when changing it; never reuse SCNet's cache.
 private static final String SP2="spleeter44100-r1-2stem-",SP5="spleeter44100-r1-5stem-";
 private static String spleeterPrefix(int stems){
  return switch(stems){case 2->SP2;case 5->SP5;default->throw new IllegalArgumentException("Spleeter: выбери 2 или 5 партий.");};
 }
 static int spleeterStems(String key){
  if(key==null)return 0;
  if(key.startsWith(SP2)&&key.substring(SP2.length()).matches("[0-9a-f]{64}"))return 2;
  if(key.startsWith(SP5)&&key.substring(SP5.length()).matches("[0-9a-f]{64}"))return 5;
  return 0;
 }
 static String modeLabel(String key){return switch(spleeterStems(key)){
  case 2->"Spleeter · 2 партии";case 5->"Spleeter · 5 партий";default->"SCNet · 4 партии";};}
 record Entry(String key,String title,long time,StemSession.Lane[] base,StemSession.Lane[] mix,StemEdits.Plan edits) {
  Entry(String key,String title,long time,StemSession.Lane[] base,StemSession.Lane[] mix){this(key,title,time,base,mix,StemEdits.Plan.EMPTY);}
  long frames(){long n=edits.end(StemSession.duration(mix));return n>0?n:StemSession.duration(base);}
  long bytes(){Set<File> files=edits.refs();for(var group:new StemSession.Lane[][]{base,mix})for(var lane:group)if(lane.file()!=null)files.add(lane.file());long n=0;for(File f:files)n+=f.length();return n;}
 }
 private final SharedPreferences prefs;private final File home;
 StemLibrary(SharedPreferences prefs,File home){this.prefs=prefs;this.home=home;}
 static String fingerprint(InputStream in,BooleanSupplier cancel)throws Exception{
  return PREFIX+songHash(in,cancel);
 }
 static String spleeterFingerprint(InputStream in,int stems,BooleanSupplier cancel)throws Exception{
  return spleeterPrefix(stems)+songHash(in,cancel);
 }
 private static String songHash(InputStream in,BooleanSupplier cancel)throws Exception{
  StemMix.check(cancel);if(in==null)throw new IOException("Исходный файл недоступен.");
  MessageDigest hash=MessageDigest.getInstance("SHA-256");byte[] b=new byte[128*1024];int n;long size=0;
  while((n=in.read(b))!=-1){StemMix.check(cancel);if(n>0){hash.update(b,0,n);size+=n;}}
  if(size==0)throw new IOException("Исходный файл пуст.");
  StringBuilder hex=new StringBuilder();for(byte v:hash.digest())hex.append(String.format(Locale.ROOT,"%02x",v&255));
  StemMix.check(cancel);return hex.toString();
 }
 static boolean legacyKey(String key){return key!=null&&key.startsWith(PREFIX)&&key.substring(PREFIX.length()).matches("legacy-[0-9a-f-]{36}");}
 static String newLegacyKey(){return PREFIX+"legacy-"+UUID.randomUUID();}
 static boolean validKey(String key){return spleeterStems(key)!=0||(key!=null&&key.startsWith(PREFIX)&&(key.substring(PREFIX.length()).matches("[0-9a-f]{64}")||legacyKey(key)));}
 static StemSession.Lane blank(){return new StemSession.Lane(null,"",new byte[StemMix.BINS],0,false);}
 static StemSession.Lane[] empty(){StemSession.Lane[] l=new StemSession.Lane[StemMix.LANES];Arrays.setAll(l,i->blank());return l;}
 private boolean validFile(File f){return f!=null&&home.equals(f.getParentFile())&&f.getName().matches("part-[a-zA-Z0-9-]+[.]pcm")&&f.isFile()&&f.length()>0&&f.length()%8==0;}
 private JSONArray lanes(StemSession.Lane[] l)throws JSONException{
  JSONArray arr=new JSONArray();
  if(l.length!=StemMix.LANES)throw new JSONException("lane count");
  for(var x:l){JSONObject j=new JSONObject();if(x.file()!=null){
    if(!validFile(x.file()))throw new JSONException("file");
    j.put("id",x.file().getName());j.put("bytes",x.file().length());j.put("name",x.name());
    j.put("peaks",Base64.encodeToString(x.peaks(),Base64.NO_WRAP));j.put("db",x.db());j.put("mute",x.mute());}
   arr.put(j);}
  return arr;
 }
 private StemSession.Lane[] read(JSONArray arr)throws JSONException{
  if(arr==null||arr.length()!=StemMix.LANES)throw new JSONException("lane count");
  var out=empty();
  for(int i=0;i<out.length;i++){
   JSONObject j=arr.getJSONObject(i);String id=j.optString("id","");
   if(!id.matches("part-[a-zA-Z0-9-]+[.]pcm"))continue;File f=new File(home,id);
   if(!validFile(f)||f.length()!=j.optLong("bytes",-1))continue;
   byte[] peak;try{peak=Base64.decode(j.optString("peaks",""),Base64.DEFAULT);}catch(IllegalArgumentException ex){peak=null;}
   if(peak==null||peak.length!=StemMix.BINS)continue;
   float db=(float)j.optDouble("db",0);if(!Float.isFinite(db))db=0;
   out[i]=new StemSession.Lane(f,j.optString("name",""),peak,Math.max(-24,Math.min(12,db)),j.optBoolean("mute",false));
  }
  return out;
 }
 private Entry raw(String key){
  if(!validKey(key))return null;
  try{String stored=prefs.getString(key,null);if(stored==null)return null;JSONObject j=new JSONObject(stored);
   return new Entry(key,j.getString("title"),j.optLong("time",0),read(j.getJSONArray("base")),read(j.getJSONArray("mix")),StemEditsCodec.decode(j.optString("edits",""),home));
  }catch(Exception invalid){return null;}
 }
 private boolean complete(Entry e){
  if(e==null)return false;long size=-1;Set<File> distinct=new HashSet<>();
  int stems=spleeterStems(e.key());
  if(e.base()==null||e.base().length!=StemMix.LANES)return false;
  int[] slots=stems==0?StemSession.AUTO:StemSession.spleeterSlots(stems);
  boolean[] included=new boolean[StemMix.LANES];
  for(int slot:slots){included[slot]=true;var lane=e.base()[slot];
   if(lane==null||lane.peaks()==null||lane.peaks().length!=StemMix.BINS)return false;
   File f=lane.file();
   if(!validFile(f)||!distinct.add(f))return false;
   if(size<0)size=f.length();else if(size!=f.length())return false;
  }
  // Manual inserts belong in the working mix, never in the raw split output.
  if(stems!=0){if(size/8>StemMix.MAX)return false;
   for(int i=0;i<included.length;i++)if(!included[i]&&e.base()[i]!=null&&e.base()[i].file()!=null)return false;
  }
  return true;
 }
 Entry get(String key){Entry e=raw(key);return complete(e)?e:null;}
 List<Entry> list(){List<Entry> es=new ArrayList<>();for(String key:prefs.getAll().keySet()){Entry e=get(key);if(e!=null)es.add(e);}
  es.sort(Comparator.comparingLong(Entry::time).reversed().thenComparing(Entry::title));return List.copyOf(es);}
 void put(Entry e)throws IOException{
  if(!validKey(e.key())||!complete(e))throw new IOException("Нельзя сохранить неполные партии.");
  try{JSONObject j=new JSONObject().put("title",e.title()).put("time",e.time()).put("base",lanes(e.base())).put("mix",lanes(e.mix())).put("edits",StemEditsCodec.encode(e.edits()));
   if(!prefs.edit().putString(e.key(),j.toString()).commit())throw new IOException("Не удалось сохранить готовые партии.");
  }catch(JSONException bad){throw new IOException("Не удалось сохранить готовые партии.",bad);}
 }
 void remove(String key)throws IOException{if(!validKey(key))return;if(!prefs.edit().remove(key).commit())throw new IOException("Не удалось удалить запись.");}
 Set<File> refs(){Set<File> files=new HashSet<>();for(String key:prefs.getAll().keySet()){Entry e=raw(key);if(e!=null){files.addAll(e.edits().refs());
   for(var group:new StemSession.Lane[][]{e.base(),e.mix()})for(var lane:group)if(lane.file()!=null)files.add(lane.file());}}
  return files;}
}
