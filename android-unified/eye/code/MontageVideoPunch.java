package com.andrikmetal.eyelocal;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.concurrent.CancellationException;

/** Analyse embedded audio directly, without detaching it or changing the mix.
 * Source ranges are reusable after cuts, moves, repeats, rate edits and overlaps. */
final class MontageVideoPunch {
 record Piece(String uri,long length,long from,long to,long at,int rate){}
 record Source(String uri,long length){}
 record Analysis(List<MontagePunch.Analysis> sources,MontagePunch.Settings settings){
  Analysis {sources=List.copyOf(sources);}
  Analysis withSettings(MontagePunch.Settings next){return new Analysis(sources,next);}
 }
 static List<Piece> pieces(List<MontageProject.Segment> clips,CrossfadeTimeline.Plan clock){
  if(clock.starts().size()!=clips.size()||clock.totalMs()>600_000)return List.of();
  List<Piece> out=new ArrayList<>();
  for(int n=0;n<clips.size();n++){
   var clip=clips.get(n);
   if(clip.audio)out.add(new Piece(clip.uri.toString(),clip.duration,clip.begin(),clip.end(),clock.starts().get(n),clip.rate));
  }
  return List.copyOf(out);
 }
 static MontagePunch.Analysis source(Analysis a,Piece p){
  if(a==null)return null;
  for(var item:a.sources)if(item.uri().equals(p.uri)&&item.length()==p.length)return item;
  return null;
 }
 static boolean covers(Analysis a,List<Piece> pieces){
  if(a==null)return false;
  for(var p:pieces){
   var src=source(a,p);
   if(src==null||!MontagePunch.covers(src,List.of(new MontagePunch.Piece(p.from,p.to,p.at))))return false;
  }
  return true;
 }
 static MontagePunch.Plan place(Analysis a,List<Piece> pieces){
  if(!covers(a,pieces))return MontagePunch.Plan.NONE;
  List<MontagePunch.Candidate> hits=new ArrayList<>();
  for(var p:pieces){
   var src=source(a,p);
   for(var hit:src.hits())if(hit.ms()>=p.from&&hit.ms()<p.to){
    long ms=p.at+ClipRatePolicy.duration(hit.ms()-p.from,p.rate);
    if(ms<p.at+ClipRatePolicy.duration(p.to-p.from,p.rate))hits.add(new MontagePunch.Candidate(ms,hit.score()));
   }
  }
  return MontagePunch.select(hits,a.settings);
 }
 static Analysis scan(Context context,List<Piece> pieces,MontagePunch.Settings settings,BooleanSupplier stop,IntConsumer progress)throws Exception{
  var groups=new LinkedHashMap<Source,List<MontagePunch.Piece>>();
  for(var p:pieces)groups.computeIfAbsent(new Source(p.uri,p.length),k->new ArrayList<>()).add(new MontagePunch.Piece(p.from,p.to,p.at));
  long total=0;
  for(var g:groups.values())for(var r:MontagePunch.coverage(g))total+=r.to()-r.from();
  if(total<=0||total>1_200_000)throw new IllegalArgumentException("Проверь длительность видеоклипов.");
  long done=0;List<MontagePunch.Analysis> sources=new ArrayList<>();
  final long overall=total;
  for(var entry:groups.entrySet()){
   if(stop.getAsBoolean())throw new CancellationException();
   var key=entry.getKey();var ranges=MontagePunch.coverage(entry.getValue());
   long span=ranges.stream().mapToLong(r->r.to()-r.from()).sum();
   long completed=done;
   sources.add(MontagePunchScan.scan(context,Uri.parse(key.uri),0,key.length,ranges,settings,stop,
    p->progress.accept((int)((completed+span*p/100)*100/overall)),true));
   done+=span;
  }
  return new Analysis(sources,settings);
 }
 // Store flat strings, because the legacy project format permits one nested Bundle level.
 static Bundle save(Analysis a){
  var b=new Bundle();b.putInt("count",a.sources.size());
  b.putInt("strength",a.settings.strength());b.putInt("gap",a.settings.gapIndex());b.putInt("release",a.settings.release());
  for(int n=0;n<a.sources.size();n++){
   try{b.putString("source."+n,MontageDraft.encode(MontagePunch.save(a.sources.get(n))));}
   catch(org.json.JSONException impossible){throw new IllegalStateException(impossible);}
  }
  return b;
 }
 static Analysis restore(Bundle b){
  if(b==null)return null;
  try{
   int count=b.getInt("count");if(count<1||count>12)return null;
   List<MontagePunch.Analysis> sources=new ArrayList<>();
   for(int n=0;n<count;n++){
    var s=MontagePunch.restore(MontageDraft.decode(b.getString("source."+n,"")));
    if(s==null)return null;sources.add(s);
   }
   return new Analysis(sources,new MontagePunch.Settings(b.getInt("strength"),b.getInt("gap"),b.getInt("release")));
  }catch(Exception invalid){return null;}
 }
}
