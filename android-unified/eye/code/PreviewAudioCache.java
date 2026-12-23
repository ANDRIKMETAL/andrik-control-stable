package com.andrikmetal.eyelocal;

import android.content.Context;
import android.net.Uri;
import android.database.Cursor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

/** Temporary, verified PCM copies for original video sound. No lane is created, no draft is modified.
 * Cache is regenerated if Android clears it, and shared across repeated play/trim/seek. */
final class PreviewAudioCache {
 static final long TARGET_BYTES=512L*1024*1024, PROTECT_MS=15*60*1000L;
 private static final String SESSION=UUID.randomUUID().toString();
 record Identity(String uri,long size,long modified,long duration,String epoch){}
 record Cached(Uri uri,long from,long to){}
 @FunctionalInterface interface Decoder{
  void decode(Uri source,long from,long to,File file,BooleanSupplier stop,IntConsumer progress)throws Exception;
 }
 static Identity identity(Context c,Uri uri,long duration){
  long size=column(c,uri,OpenableColumns.SIZE),modified=column(c,uri,"last_modified");
  if(modified<=0)modified=column(c,uri,"date_modified");
  return new Identity(uri.toString(),size,modified,duration,modified>0&&size>0?"":SESSION);
 }
 private static long column(Context c,Uri uri,String name){
  try(Cursor row=c.getContentResolver().query(uri,new String[]{name},null,null,null)){
   if(row!=null&&row.moveToFirst()&&!row.isNull(0))return row.getLong(0);
  }catch(RuntimeException ignored){}
  return -1;
 }
 static String name(Identity id,long from,long to){
  try{
   var d=MessageDigest.getInstance("SHA-256");
   for(String part:List.of("preview-pcm-156",id.uri,Long.toString(id.size),Long.toString(id.modified),Long.toString(id.duration),id.epoch,Long.toString(from),Long.toString(to))){
    d.update(part.getBytes(StandardCharsets.UTF_8));d.update((byte)0);
   }
   byte[] hash=d.digest();StringBuilder hex=new StringBuilder();
   for(int i=0;i<16;i++)hex.append(Character.forDigit((hash[i]>>>4)&15,16)).append(Character.forDigit(hash[i]&15,16));
   return hex+".wav";
  }catch(Exception impossible){throw new IllegalStateException(impossible);}
 }
 private static boolean valid(File file,long duration){
  if(!file.isFile())return false;
  try{return Math.abs(AudioMetadata.detachedWav(file).lengthUs()/1000-duration)<=3;}
  catch(Exception ignored){return false;}
 }
 private static Cached hit(Context c,File dir,Identity id,long from,long to){
  File file=new File(dir,name(id,from,to));
  if(!valid(file,to-from))return null;
  file.setLastModified(System.currentTimeMillis());
  return new Cached(StudioPhotoProvider.previewAudioUri(c,file.getName()),from,to);
 }
 static synchronized Cached prepare(Context c,Identity id,long from,long to,BooleanSupplier stop,IntConsumer progress,Decoder decode)throws Exception{
  if(stop.getAsBoolean())throw new CancellationException();
  if(from<0||to-from<350||to>id.duration||to-from>MontagePolicy.MAX_MS)throw new IOException("Проверь границы клипа.");
  File dir=StudioPhotoProvider.previewAudioRoot(c);
  if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Не удалось создать кэш предпросмотра звука.");
  // A full cached video can also serve trimmed fragments without another decode.
  if(id.duration<=MontagePolicy.MAX_MS){
   var full=hit(c,dir,id,0,id.duration);if(full!=null){progress.accept(100);return full;}
  }
  var exact=hit(c,dir,id,from,to);if(exact!=null){progress.accept(100);return exact;}
  // Decode the entire short source when most of it is used; avoid analyzing a long file for a short fragment.
  long a=from,b=to;
  if(id.duration<=300_000&&to-from>=id.duration*3/4){a=0;b=id.duration;}
  File target=new File(dir,name(id,a,b));if(target.exists()&&!target.delete())throw new IOException("Не удалось обновить кэш звука.");
  prune(dir,System.currentTimeMillis());
  boolean finished=false;
  try{
   decode.decode(Uri.parse(id.uri),a,b,target,stop,progress);
   if(stop.getAsBoolean())throw new CancellationException();
   if(!valid(target,b-a))throw new IOException("Звук предпросмотра не прошёл проверку.");
   target.setLastModified(System.currentTimeMillis());finished=true;progress.accept(100);
   return new Cached(StudioPhotoProvider.previewAudioUri(c,target.getName()),a,b);
  }finally{if(!finished)target.delete();}
 }
 static void prune(File dir,long now){
  File[] files=dir.listFiles(f->f.isFile()&&f.getName().matches("[a-f0-9]{32}\\.wav"));
  if(files==null)return;
  long total=0;for(File f:files)total+=f.length();
  Arrays.sort(files,Comparator.comparingLong(File::lastModified));
  for(File f:files){
   if(total<=TARGET_BYTES)break;
   if(now-f.lastModified()<PROTECT_MS)continue;
   long bytes=f.length();if(f.delete())total-=bytes;
  }
 }
 static PreviewAudioRoute.Piece rebase(PreviewAudioRoute.Piece source,Cached cached){
  if(source.sourceStart()<cached.from)throw new IllegalArgumentException("Звук вне кэша.");
  return new PreviewAudioRoute.Piece(cached.uri,source.start(),source.end(),source.sourceStart()-cached.from,source.speed(),source.gain());
 }
 static PreviewAudioRoute.Plan materialize(Context c,PreviewAudioRoute.Plan plan,List<Film.Clip> clips,List<Long> durations,
   CrossfadeTimeline.Plan schedule,BooleanSupplier stop,IntConsumer progress,Decoder decode)throws Exception{
  if(plan.clips().isEmpty())return plan;
  List<PreviewAudioRoute.Piece> resolved=new ArrayList<>();int n=0,count=plan.clips().size();
  for(var piece:plan.clips()){
   if(stop.getAsBoolean())throw new CancellationException();
   int index=schedule.starts().indexOf(piece.start());
   if(index<0||index>=clips.size()||index>=durations.size())throw new IOException("Не найден источник звука.");
   var clip=clips.get(index);var id=identity(c,clip.uri(),durations.get(index));int done=n++;
   if(!piece.uri().equals(clip.uri())||piece.sourceStart()!=clip.startMs()||piece.speed()!=clip.rate()
      ||piece.end()!=piece.start()+schedule.lengths().get(index))
    throw new IOException("Изменился источник клипа. Открой предпросмотр заново.");
   Cached wav;
   try{wav=prepare(c,id,clip.startMs(),clip.endMs(),stop,p->progress.accept((done*100+p)/count),decode);}
   catch(CancellationException cancelled){throw cancelled;}
   catch(Exception|LinkageError failure){
    if(stop.getAsBoolean())throw new CancellationException();
    // Low storage or a vendor decoder error should affect this piece only.
    // Android's native player can also open the audio in the very same video.
    resolved.add(piece);progress.accept((done+1)*100/count);continue;
   }
   resolved.add(rebase(piece,wav));
  }
  return new PreviewAudioRoute.Plan(resolved,plan.music(),plan.clips(),plan.extras());
 }
}
