package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.List;

final class DirectorPlan {
 enum Style {
  HEAVY("Heavy Metal · быстро",2200), CINEMATIC("Cinematic · средне",4200), ATMOSPHERIC("Atmospheric · спокойно",6200);
  final String label;final int span;
  Style(String label,int span){this.label=label;this.span=span;}
 }
 static final int CAP=12;
 private static final long MIN=900;
 record Piece(int source,long length){}
 record Plan(List<Piece> pieces,long length,int aligned){}
 private DirectorPlan(){}
 static Plan choose(List<Long> sources,long audioMs,Style style,BeatGrid.Grid pulse){
  long limit=Math.min(Math.max(0,audioMs),Math.min(MontagePolicy.MAX_MS,style.span*(long)CAP+600));
  List<Long> points=BeatGrid.points(pulse,0,limit+1);
  ArrayList<Piece> out=new ArrayList<>();
  long at=0;int aligned=0;
  for(int n=0;n<sources.size()&&out.size()<CAP;n++){
   long available=Math.min(sources.get(n),limit-at);
   if(available<MIN)continue;
   long target=Math.min(style.span,available);
   long end=at+target;
   // Use only measured grid points, without borrowing from the next clip or padding the song.
   long nearest=-1, radius=250;
   for(long p:points){
    long dist=Math.abs(p-end);
    if(p>=at+MIN&&p<=at+available&&dist<=radius){nearest=p;radius=dist-1;}
   }
   if(nearest>=0){end=nearest;aligned++;}
   out.add(new Piece(n,end-at));at=end;
  }
  return new Plan(List.copyOf(out),at,aligned);
 }
}
