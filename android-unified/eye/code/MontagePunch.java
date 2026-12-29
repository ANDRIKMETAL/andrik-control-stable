package com.andrikmetal.eyelocal;

import android.os.Bundle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;

/** Source-time transients are retained independently of the timeline and manually authored zooms. */
final class MontagePunch {
 static final int[] GAPS={180,350,650,1200,2000};
 static final int MAX_HITS=5000;
 record Settings(int strength,int gapIndex,int release){
  Settings{if(strength<5||strength>45||gapIndex<0||gapIndex>=GAPS.length||release<100||release>800)throw new IllegalArgumentException();}
  int gap(){return GAPS[gapIndex];}
  int duration(){return Math.min(release,gap()-20);}
 }
 static final Settings DEFAULT=new Settings(22,2,350);
 record Piece(long from,long to,long at){}
 record Range(long from,long to){}
 record SourceHit(long ms,int score){}
 record Analysis(String uri,int track,long length,List<Range> ranges,List<SourceHit> hits,Settings settings){
  Analysis {ranges=List.copyOf(ranges);hits=List.copyOf(hits);}
  Analysis withSettings(Settings value){return new Analysis(uri,track,length,ranges,hits,value);}
 }
 record Plan(List<Long> hits,Settings settings){
  Plan{hits=List.copyOf(hits);}
  static final Plan NONE=new Plan(List.of(),DEFAULT);
  float zoom(double ms){
   if(hits.isEmpty())return 1f;
   int lo=0,hi=hits.size()-1;
   while(lo<=hi){int mid=(lo+hi)>>>1;if(hits.get(mid)<=ms)lo=mid+1;else hi=mid-1;}
   if(hi<0)return 1f;
   double t=ms-hits.get(hi),dur=settings.duration();
   if(t>=dur)return 1f;
   // Quick attack, eased return. No movement between actual detected attacks.
   double envelope=t<30?t/30:Math.pow(1-(t-30)/(dur-30),2);
   return 1f+(float)(settings.strength()/100d*envelope);
  }
  ReframePolicy.Pose pose(ReframePolicy.Pose base,double ms){
   float factor=zoom(ms);
   return new ReframePolicy.Pose(base.scale()*factor,base.tx()*factor,base.ty()*factor);
  }
 }
 static List<Piece> pieces(long total,long offset,long sourceMs,List<AudioCutTrack.Span> cuts,boolean loop){
  if(total<=0||total>600_000||offset<0||offset>=total||sourceMs<=0)return List.of();
  List<Piece> out=new ArrayList<>();long at=offset;
  if(cuts.isEmpty()){
   while(at<total&&out.size()<256){long used=Math.min(sourceMs,total-at);out.add(new Piece(0,used,at));at+=used;if(!loop)break;}
  }else for(var cut:cuts){if(at>=total)break;long used=Math.min(cut.durationMs(),total-at);out.add(new Piece(cut.from(),cut.from()+used,at));at+=used;}
  return List.copyOf(out);
 }
 static List<Range> coverage(List<Piece> pieces){
  var sorted=pieces.stream().map(p->new Range(p.from,p.to)).sorted(Comparator.comparingLong(Range::from)).collect(java.util.stream.Collectors.toUnmodifiableList());
  ArrayList<Range> result=new ArrayList<>();
  for(var r:sorted){
   if(result.isEmpty()||r.from>result.get(result.size()-1).to)result.add(r);
   else{var last=result.remove(result.size()-1);result.add(new Range(last.from,Math.max(last.to,r.to)));}
  }
  return List.copyOf(result);
 }
 static boolean covers(Analysis analysis,List<Piece> pieces){
  for(var p:pieces)if(analysis.ranges.stream().noneMatch(r->r.from<=p.from&&r.to>=p.to))return false;
  return true;
 }
 record Candidate(long ms,int score){}
 static Plan place(Analysis a,List<Piece> pieces){
  if(a==null||!covers(a,pieces))return Plan.NONE;
  ArrayList<Candidate> all=new ArrayList<>();
  for(var p:pieces)for(var hit:a.hits)if(hit.ms>=p.from&&hit.ms<p.to)all.add(new Candidate(p.at+hit.ms-p.from,hit.score));
  return select(all,a.settings);
 }
 static Plan select(List<Candidate> all,Settings settings){
  all=new ArrayList<>(all);
  all.sort(Comparator.comparingInt(Candidate::score).reversed().thenComparingLong(Candidate::ms));
  var selected=new java.util.TreeSet<Long>();
  for(var h:all){
   Long low=selected.floor(h.ms),high=selected.ceiling(h.ms);
   if((low==null||h.ms-low>=settings.gap())&&(high==null||high-h.ms>=settings.gap()))selected.add(h.ms);
  }
  return new Plan(List.copyOf(selected),settings);
 }
 static Bundle save(Analysis a){
  Bundle b=new Bundle();b.putString("uri",a.uri);b.putInt("track",a.track);b.putString("length",Long.toString(a.length));
  b.putInt("strength",a.settings.strength);b.putInt("gap",a.settings.gapIndex);b.putInt("release",a.settings.release);
  StringBuilder ranges=new StringBuilder(),hits=new StringBuilder();
  for(var r:a.ranges)ranges.append(r.from).append(':').append(r.to).append(';');
  for(var h:a.hits)hits.append(h.ms).append(':').append(h.score).append(';');
  b.putString("ranges",ranges.toString());b.putString("hits",hits.toString());return b;
 }
 static Analysis restore(Bundle b){
  if(b==null)return null;
  try{
   String uri=b.getString("uri",""),rs=b.getString("ranges",""),hs=b.getString("hits","");
   int track=b.getInt("track",-1);long len=Long.parseLong(b.getString("length","0"));
   if(!uri.startsWith("content://")||uri.length()>2048||track<0||track>2||len<=0||rs.length()>2048||hs.length()>100000)return null;
   List<Range> ranges=new ArrayList<>();List<SourceHit> hits=new ArrayList<>();
   for(String row:rs.split(";")){var p=row.split(":");long from=Long.parseLong(p[0]),to=Long.parseLong(p[1]);if(from<0||to<=from||to>len||ranges.size()>=24)return null;ranges.add(new Range(from,to));}
   if(!hs.isEmpty())for(String row:hs.split(";")){var p=row.split(":");long ms=Long.parseLong(p[0]);int score=Integer.parseInt(p[1]);if(ms<0||ms>=len||score<0||score>1000||hits.size()>=MAX_HITS)return null;hits.add(new SourceHit(ms,score));}
   return new Analysis(uri,track,len,ranges,hits,new Settings(b.getInt("strength"),b.getInt("gap"),b.getInt("release")));
  }catch(RuntimeException invalid){return null;}
 }
}
