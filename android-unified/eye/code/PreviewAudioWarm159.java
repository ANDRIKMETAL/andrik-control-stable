package com.andrikmetal.eyelocal;
import android.content.Context;
import android.net.Uri;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.function.BooleanSupplier;
/** Warm only accepted source clips. No UI, no draft mutation. On-demand prep shares the same synchronized cache. */
final class PreviewAudioWarm159 {
 private static final ExecutorService queue=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"andrik-preview-audio-cache");t.setDaemon(true);return t;});
 static void enqueue(Context app,Uri uri,long duration,long end,BooleanSupplier stop){
  queue.execute(()->{try{if(stop.getAsBoolean())return;var id=PreviewAudioCache.identity(app,uri,duration);PreviewAudioCache.prepare(app,id,0,end,stop,p->{},(u,a,b,f,s,pr)->ClipAudioExtract.decodeInto(app,u,a,b,f,s,pr));}catch(Exception|LinkageError ignored){/* playback retries its own source */}});
 }
}
