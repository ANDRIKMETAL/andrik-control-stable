package com.andrikmetal.eyelocal;

import android.content.Context;
import android.net.Uri;
import android.os.PowerManager;
import android.os.SystemClock;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

/** Human-directed, non-destructive on-device scan of the selected soundtrack. */
final class PartMarkerAnalysis {
 private static final long HARD_MS=120_000L,MIN_WINDOW_MS=950;
 record Result(List<PartMarkerBank.Mark> marks,boolean partial,int windows){}
 private PartMarkerAnalysis(){}
 static Result scan(Context app,Uri source,List<PartMarkerBank.Range> ranges,BooleanSupplier canceled,IntConsumer progress)throws Exception{
  if(ranges.isEmpty())return new Result(List.of(),false,0);
  long total=ranges.stream().mapToLong(r->r.to()-r.from()).sum();
  if(total<=0||total>MontagePolicy.MAX_MS)throw new IOException("Сократи анализ до видимой десятиминутной дорожки.");
  PowerManager power=app.getSystemService(PowerManager.class);
  long began=SystemClock.elapsedRealtime();
  BooleanSupplier stop=()->canceled.getAsBoolean()||SystemClock.elapsedRealtime()-began>HARD_MS||
   power!=null&&power.getCurrentThermalStatus()>=PowerManager.THERMAL_STATUS_SEVERE;
  int[] last={-1};
  long done=0;int windows=0;boolean partial=false;
  ArrayList<PartMarkerBank.Mark> out=new ArrayList<>();
  AudioMarkerGrowl growl=new AudioMarkerGrowl();
  try(var model=YamnetClassifier.open(app)){
   for(var region:ranges){
    if(region.to()-region.from()<MIN_WINDOW_MS){done+=region.to()-region.from();continue;}
    if(stop.getAsBoolean()){partial=true;break;}
    var detector=new AudioMarkerPolicy.Detector(region.from(),region.to());
    long pos=region.from();
    while(pos<region.to()){
     if(stop.getAsBoolean()){partial=true;break;}
     long end=Math.min(region.to(),pos+AudioMarkerPcm.MAX_SCAN_MS),prior=done;
     if(end-pos<MIN_WINDOW_MS)break;
     var state=AudioMarkerPcm.scan(app,source,pos,end,stop,(at,window)->{
      if(stop.getAsBoolean())return false;
      var score=model.classify(window);
      float rough=growl.score(window,score.roughVoice(),score.vocals(),score.speech());
      detector.accept(at,score.drums(),score.guitar(),score.vocals(),score.speech(),0,rough);
      int pct=(int)Math.min(99,100L*(prior+Math.max(0,at-region.from()))/total);
      if(pct/5>last[0]){last[0]=pct/5;progress.accept(pct);}
      return !stop.getAsBoolean();
     });
     windows+=state.windows();
     if(state.reason()!=AudioMarkerPcm.Stop.COMPLETE&&state.reason()!=AudioMarkerPcm.Stop.END_OF_SOURCE){
      partial=true;break;
     }
     pos=end;
    }
    for(var mark:detector.finish()){
     int kind=switch(mark.type()){
      case DRUMS -> PartMarkerBank.DRUMS;
      case GUITAR -> PartMarkerBank.GUITAR;
      case VOCALS -> PartMarkerBank.VOCALS;
      case GROWL -> PartMarkerBank.GROWL;
     };
     out.add(new PartMarkerBank.Mark(kind,mark.sourceMs(),mark.confidence()));
    }
    if(partial)break;
    done+=region.to()-region.from();
   }
  }
  if(!partial)progress.accept(100);
  if(out.size()>400){
   out.sort(java.util.Comparator.comparingInt(PartMarkerBank.Mark::confidence).reversed());
   out.subList(400,out.size()).clear();
  }
  return new Result(PartMarkerBank.normalize(out),partial,windows);
 }
}
