package com.andrikmetal.eyelocal;
import android.content.Context;
import android.net.Uri;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.concurrent.CancellationException;

final class MontagePunchScan {
 static MontagePunch.Analysis scan(Context context,Uri uri,int track,long length,List<MontagePunch.Range> ranges,MontagePunch.Settings settings,BooleanSupplier stop,IntConsumer progress)throws Exception{
  return scan(context,uri,track,length,ranges,settings,stop,progress,false);
 }
 static MontagePunch.Analysis scan(Context context,Uri uri,int track,long length,List<MontagePunch.Range> ranges,MontagePunch.Settings settings,BooleanSupplier stop,IntConsumer progress,boolean video)throws Exception{
  TreeMap<Long,Integer> found=new TreeMap<>();
  long total=ranges.stream().mapToLong(r->r.to()-r.from()).sum(),done=0;
  if(total<=0||total>(video?1_200_000:600_000))throw new IOException("Проверь длительность музыкальной дорожки.");
  AtomicInteger lastProgress=new AtomicInteger(-1);
  for(var range:ranges){
   for(long from=range.from();from<range.to();){
    if(stop.getAsBoolean())throw new CancellationException();
    long to=Math.min(range.to(),from+175_000),start=Math.max(0,from-750),end=Math.min(length,to+750);
    var detector=new ShortsPunch.Detector(start,end-start,600_000);
    final long completed=done,begin=from,finish=to;
    var result=AudioMarkerPcm.scan(context,uri,start,end,stop,(at,window)->{
     detector.add(at,window);
     int percent=(int)((completed+Math.max(0,Math.min(finish-begin,at-begin)))*100/total);
     if(percent>lastProgress.getAndSet(percent))progress.accept(percent);
     return !stop.getAsBoolean();
    });
    if(stop.getAsBoolean()||result.reason()==AudioMarkerPcm.Stop.CANCELED)throw new CancellationException();
    if(result.reason()!=AudioMarkerPcm.Stop.COMPLETE&&result.reason()!=AudioMarkerPcm.Stop.END_OF_SOURCE)
     throw new IOException("Не удалось полностью проанализировать музыку.");
    if(!video&&result.reason()==AudioMarkerPcm.Stop.END_OF_SOURCE&&result.analyzedToMs()+500<to)throw new IOException("Музыка закончилась раньше выбранного участка.");
    if(result.windows()==0&&end-start>=1000&&(!video||result.reason()!=AudioMarkerPcm.Stop.END_OF_SOURCE))throw new IOException("Не удалось прочитать PCM музыкальной дорожки.");
    for(var h:detector.finish(true)){
     long ms=start+h.ms();
     if(ms>=from&&ms<to)found.merge(ms,Math.round(h.boost()*1000),Math::max);
    }
    done+=to-from;int pct=(int)(done*100/total);if(pct>lastProgress.getAndSet(pct))progress.accept(pct);from=to;
   }
  }
  List<MontagePunch.SourceHit> hits=new ArrayList<>();
  for(var entry:found.entrySet()){if(hits.size()>=MontagePunch.MAX_HITS)break;hits.add(new MontagePunch.SourceHit(entry.getKey(),entry.getValue()));}
  return new MontagePunch.Analysis(uri.toString(),track,length,ranges,hits,settings);
 }
}
