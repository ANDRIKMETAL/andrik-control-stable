package com.andrikmetal.eyelocal;

import android.content.Context;
import android.net.Uri;
import android.graphics.Matrix;
import androidx.media3.common.util.Size;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.MatrixTransformation;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;
import java.io.IOException;

/** Placed AFTER portrait composition: the punch is applied to the already framed shot. */
@UnstableApi
final class ShortsPunchFrame implements MatrixTransformation {
 private final List<ShortsPunch.Hit> hits;
 private final Matrix matrix=new Matrix();
 private long firstUs=Long.MIN_VALUE;
 ShortsPunchFrame(List<ShortsPunch.Hit> hits){this.hits=List.copyOf(hits);}
 @Override public Size configure(int w,int h){firstUs=Long.MIN_VALUE;return new Size(w,h);}
 @Override public Matrix getMatrix(long ptsUs){
  if(firstUs==Long.MIN_VALUE)firstUs=ptsUs;
  float zoom=ShortsPunch.zoom(hits,(ptsUs-firstUs)/1000d);
  matrix.setScale(zoom,zoom);return matrix;
 }
 static List<ShortsPunch.Hit> analyze(Context c,Uri uri,long from,long to,BooleanSupplier stop)throws Exception{
  var detector=new ShortsPunch.Detector(from,to-from);
  if(stop.getAsBoolean())throw new CancellationException();
  var result=AudioMarkerPcm.scan(c,uri,from,to,stop,(at,window)->{
   detector.add(at,window);return !stop.getAsBoolean();
  });
  if(stop.getAsBoolean()||result.reason()==AudioMarkerPcm.Stop.CANCELED)throw new CancellationException();
  if(result.reason()!=AudioMarkerPcm.Stop.COMPLETE&&result.reason()!=AudioMarkerPcm.Stop.END_OF_SOURCE)
   throw new IOException("Не удалось полностью проверить музыкальные акценты.");
  return detector.finish();
 }
}
