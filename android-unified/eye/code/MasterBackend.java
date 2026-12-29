package com.andrikmetal.eyelocal;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Environment;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

final class MasterBackend {
 enum Format {
  WAV16(".wav","audio/wav"),WAV24(".wav","audio/wav"),WAV32(".wav","audio/wav"),FLAC(".flac","audio/flac"),MP3(".mp3","audio/mpeg");
  final String ext,mime;
  Format(String ext,String mime){this.ext=ext;this.mime=mime;}
  boolean mp3(){return this==MP3;}
 }
 record Options(MasterDsp.Settings dsp,double target,double ceiling,boolean normalize,boolean limit,
                boolean dither,Format format,int rate,int bitrate){
  Options withDsp(MasterDsp.Settings settings){
   return new Options(settings,target,ceiling,normalize,limit,dither,format,rate,bitrate);
  }
 }
 record Source(Uri uri,String name){}
 record Scan(Source source,MasterAnalysis.Result stats,String properties){}
 record Render(File file,Scan before,MasterAnalysis.Result after,Uri saved,Options applied,MasterContent.Hints hints){}
 @FunctionalInterface interface Detector {
  MasterContent.Hints detect(File pcm,MasterAnalysis.Result input,BooleanSupplier canceled)throws IOException;
 }
 interface AlbumTrack {Scan scan();Options options();}
 Render renderAlbumMaster(AlbumTrack track,String runId,BooleanSupplier canceled,Progress progress)throws Exception{
  return renderAlbumMaster(track,runId,AlbumTags163.Edit.KEEP,canceled,progress);
 }
 Render renderAlbumMaster(AlbumTrack track,String runId,AlbumTags163.Edit edit,BooleanSupplier canceled,Progress progress)throws Exception{
  if(track==null||track.scan()==null||track.scan().source()==null||track.scan().stats()==null||
     runId==null||!runId.matches("AM-[0-9]{8}-[0-9]{6}-[a-f0-9]{8}"))throw new IOException("Некорректный план альбома.");
  return run(track.scan().source(),track.options(),null,Double.NaN,true,canceled,progress,track.scan().stats(),DEST+"ALBUM/"+runId+"/",edit);
 }
 record Auto(int intensity,MasterAnalysis.Result reference,Detector detector){}
 @FunctionalInterface interface Progress {void at(String stage,double fraction);}
 private record Meta(String title,String artist,String album,String depth,String bitrate,long millis,MasterFormats.Tags tags){}
 private static final String DEST=Environment.DIRECTORY_MUSIC+"/ANDRIK Studio/MASTERING/";
 private static final String TEMP_FAMILY="m-";
 private static final String TEMP_PREFIX=TEMP_FAMILY+"work-";
 private static final Semaphore JOBS=new Semaphore(1,true);
 private static final long FREE=72L*1024*1024;
 private final Context app;
 private final File cache,log;
 MasterBackend(Context c){
  app=c.getApplicationContext();
  cache=new File(app.getCacheDir(),"mastering");
  cache.mkdirs();
  log=new File(app.getFilesDir(),"mastering-log.tsv");
 }
 Source source(Uri uri)throws IOException{
  if(uri==null||!"content".equals(uri.getScheme()))throw new IOException("Выбери файл через «Файлы».");
  String name=null;
  try(Cursor c=app.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
   if(c!=null&&c.moveToFirst())name=c.getString(0);
  }
  return new Source(uri,name==null||Compat166.blank(name)?"Композиция":name);
 }
 List<Source> folder(Uri uri,BooleanSupplier canceled)throws IOException{
  ArrayList<Source> out=new ArrayList<>();
  for(TrackLevelBatch.Track t:TrackLevelBatch.list(app,uri,canceled)) out.add(new Source(t.uri(),t.name()));
  return List.copyOf(out);
 }
 Scan analyze(Source source,BooleanSupplier canceled,Progress progress)throws Exception{
  canceled=thermal(canceled,progress);
  lock(canceled,progress);
  try{
   Meta m=meta(source.uri());
   return scan(source,m,null,canceled,progress,"Анализ оригинала");
  }finally{JOBS.release();}
 }
 Render render(Source src,Options opts,boolean save,BooleanSupplier canceled,Progress progress)throws Exception{
  return run(src,opts,null,Double.NaN,save,canceled,progress);
 }
 Render renderAlbum(Source src,Options opts,double commonShift,boolean save,BooleanSupplier canceled,Progress progress)throws Exception{
  if(!Double.isFinite(commonShift))throw new IOException("Не рассчитано усиление альбома.");
  return run(src,opts,null,commonShift,save,canceled,progress);
 }
 Render renderAuto(Source src,Options profile,Auto auto,boolean save,BooleanSupplier canceled,Progress progress)throws Exception{
  return run(src,profile,Objects.requireNonNull(auto),Double.NaN,save,canceled,progress);
 }
 static double albumShift(List<Scan> scans,Options o){
  if(!o.normalize()||scans.isEmpty())return 0;
  double total=0,time=0;
  for(Scan s:scans){
   double l=s.stats().lufsI(),d=s.stats().durationSeconds();
   if(Double.isFinite(l)&&d>0){total+=Math.pow(10,l/10)*d;time+=d;}
  }
  if(total<=0||time<=0)return 0;
  double gain=bound(o.target()-10*Math.log10(total/time),-30,30);
  if(o.limit()){
   double max=scans.stream().mapToDouble(x->x.stats().truePeakDbtp()).filter(Double::isFinite).max().orElse(-100);
   // One album gain; do not make a quiet song as loud as the loudest song.
   gain=Math.min(gain,o.ceiling()-max-(o.format().mp3()?.65:.15));
  }
  return gain;
 }
 private Render run(Source src,Options cfg,Auto auto,double albumGain,boolean save,BooleanSupplier canceled,Progress progress)throws Exception{
  return run(src,cfg,auto,albumGain,save,canceled,progress,null,DEST,null);
 }
 private Render run(Source src,Options cfg,Auto auto,double albumGain,boolean save,BooleanSupplier canceled,Progress progress,
                    MasterAnalysis.Result expected,String destination,AlbumTags163.Edit edit)throws Exception{
  validate(cfg);canceled=thermal(canceled,progress);lock(canceled,progress);
  File raw=null,fx=null,lev=null,encoded=null,mp3wave=null,tagged=null;
  boolean keep=false;
  try{
   sweep();
   TrackLoudness.check(canceled);
   final AlbumTags163.Data albumTags=expected==null?null:AlbumTags163.from(app,src.uri(),edit);
   Meta meta=meta(src.uri());
   raw=temp(".pcm");fx=temp(".pcm");lev=temp(".pcm");encoded=temp(cfg.format().ext);
   Scan before=scan(src,meta,raw,canceled,scale(progress,0,.26),"Декодирование и анализ оригинала");
   MasterAnalysis.Result b=before.stats();
   if(expected!=null&&(b.frames()!=expected.frames()||b.channels()!=expected.channels()||b.rate()!=expected.rate()
      ||Math.abs(b.lufsI()-expected.lufsI())>.15||Math.abs(b.truePeakDbtp()-expected.truePeakDbtp())>.25))
    throw new IOException("Источник изменился после анализа. Пересчитай альбом.");
   int nativeRate=b.rate(),channels=b.channels();
   long frames=b.frames();
   int rate=cfg.rate()==0?nativeRate:cfg.rate();
   if(cfg.format().mp3())rate=rate>=48000?48000:rate>=44100?44100:rate==32000?32000:44100;
   MasterFormats.Format PCM=cfg.format().mp3()?MasterFormats.Format.WAV24:MasterFormats.Format.valueOf(cfg.format().name());
   checkSpace(raw.length()*2+MasterFormats.estimateBytes(frames,nativeRate,rate,channels,PCM)+FREE);
   if(!Double.isFinite(b.lufsI()))throw new IOException("В файле нет измеримой громкости.");
   MasterContent.Hints hints=MasterContent.Hints.NONE;
   if(auto!=null){
    // Both the classifier and the DSP use the very same PCM. No second decoder or stale analysis.
    progress.at("ИИ · анализ музыки на телефоне",.26);
    TrackLoudness.check(canceled);
    try{hints=auto.detector().detect(raw,b,canceled);}
    catch(java.util.concurrent.CancellationException stopped){throw stopped;}
    catch(IOException|RuntimeException|LinkageError unavailable){
     progress.at("Модель недоступна · настройка по измерениям",.27);
    }
    TrackLoudness.check(canceled);
    cfg=MasterPresets.auto(cfg,b,auto.intensity(),auto.reference(),hints);
   }
   TrackLoudness.Meter processed=new TrackLoudness.Meter(nativeRate,channels);
   dsp(raw,fx,frames,channels,new MasterDsp(nativeRate,channels,cfg.dsp()),processed,canceled,scale(progress,auto==null?.26:.28,.48));
   raw.delete();raw=null;
   double ceiling=cfg.ceiling()-(cfg.format().mp3()?.65:rate!=nativeRate?.35:.12);
   double want=cfg.target(),correction=0;
   boolean album=Double.isFinite(albumGain),limited=cfg.limit();
   if(cfg.format().mp3())mp3wave=temp(".wav");
   MasterAnalysis.Result after=null;
   double finalLimit=limited?cfg.ceiling():0;
   for(int attempt=0;attempt<4;attempt++){
    TrackLoudness.check(canceled);
    double gain=album?albumGain:cfg.normalize()?MasterSignal.needed(processed,want):0;
    double requestedGain=gain+correction;
    // A very peaky track may legitimately finish below target. Do not trade its dynamics
    // for a green loudness number: limit the amount we ask the peak limiter to catch.
    if(expected!=null)requestedGain=Math.min(requestedGain,ceiling-processed.peakDb()+1.75);
    level(fx,lev,processed,requestedGain,ceiling,limited,canceled,scale(progress,.48,.66));
    progress.at(attempt==0?"Экспорт "+cfg.format():"Повторная проверка и экспорт",.69);
    if(cfg.format()==Format.MP3){
     MasterFormats.write(lev,mp3wave,nativeRate,rate,channels,frames,1,MasterFormats.Format.WAV24,false,canceled);
     TrackMp3.encode(mp3wave,encoded,cfg.bitrate(),canceled);
    }else{
     MasterFormats.write(lev,encoded,nativeRate,rate,channels,frames,1,
       MasterFormats.Format.valueOf(cfg.format().name()),cfg.dither(),canceled,meta.tags());
    }
    after=scan(new Source(Uri.fromFile(encoded),encoded.getName()),meta,null,canceled,
                  scale(progress,.76,.9),"Контроль готового файла").stats();
    verify(after,b,rate,cfg.format());
    double peak=after.truePeakDbtp();
    if(peak>finalLimit||after.clippedSamples()>0){
     if(!limited)throw new IOException("Пики выше 0 dBTP. Уменьши уровень или включи лимитер.");
     ceiling-=Math.max(.25,peak-finalLimit+.2);
     if(album||!cfg.normalize())correction-=Math.max(0,peak-finalLimit+.15);
     if(attempt==3)throw new IOException("Готовый файл не прошёл контроль пиков.");
     continue;
    }
    if(!album&&cfg.normalize()&&attempt<2&&Math.abs(after.lufsI()-cfg.target())>.32){
     double delta=bound(cfg.target()-after.lufsI(),-2,2);
     if(delta>0&&peak>finalLimit-.22)break;
     want=bound(want+delta,-30,-4);
     continue;
    }
    break;
   }
   if(after==null||!encoded.isFile())throw new IOException("Экспорт не завершён.");
   if(albumTags!=null&&!albumTags.empty()){
    progress.at("Записываю теги и обложку в копию",.91);
    tagged=temp(cfg.format().ext);AlbumTags163.write(encoded,tagged,cfg.format(),albumTags,canceled);
    encoded.delete();encoded=tagged;tagged=null;
   }else if(expected==null&&cfg.format()==Format.MP3&&(meta.title()!=null||meta.artist()!=null||meta.album()!=null)){
    tagged=temp(".mp3"); id3(encoded,tagged,meta,canceled);
    encoded.delete();encoded=tagged;tagged=null;
   }
   TrackLoudness.check(canceled);
   Uri saved=null;
   if(save){
    progress.at("Сохранение отдельной копии",.94);
    final MasterAnalysis.Result[] checked={after};
    final BooleanSupplier checkCancel=canceled;final Format checkFormat=cfg.format();final int checkRate=rate;
    final double checkCeiling=cfg.ceiling();
    saved=publish(src.name(),cfg.format(),encoded,destination,canceled,expected==null?null:pending->{
     var read=scan(new Source(pending,"verified"+checkFormat.ext),meta,null,checkCancel,
         scale(progress,.95,.995),"Контроль сохранённой копии").stats();
     verify(read,b,checkRate,checkFormat);
     if(read.truePeakDbtp()>checkCeiling||read.clippedSamples()>0||Math.abs(read.lufsI()-checked[0].lufsI())>.15)
      throw new IOException("Сохранённая копия не прошла контроль громкости или пиков.");
     if(albumTags!=null&&!albumTags.empty())try(var in=app.getContentResolver().openInputStream(pending)){
      if(in==null)throw new IOException("Не удалось открыть сохранённые теги.");
      AlbumTags163.verify(in,albumTags);
     }
     checked[0]=read;
    });
    after=checked[0];
    journal(src,after,cfg.format(),null);
   }
   keep=true;
   progress.at("Готово",1);
   return new Render(encoded,before,after,saved,cfg,hints);
  }catch(Exception e){if(save)journal(src,null,cfg.format(),e);throw e;}
  finally{
   erase(raw,fx,lev,mp3wave,tagged);
   if(!keep)erase(encoded);
   JOBS.release();
  }
 }
 private Scan scan(Source source,Meta meta,File raw,BooleanSupplier canceled,Progress p,String label)throws IOException{
  p.at(label,0);
  MasterAnalysis[] meter=new MasterAnalysis[1];
  long[] f={0};
  TrackLevelDecoder.FrameSink accept=(rate,ch,l,r)->{
   if(meter[0]==null)meter[0]=new MasterAnalysis(rate,ch);
   meter[0].add(l,r);
   if((++f[0]&32767)==0){
    double t=meta.millis()>0?Math.min(.99,1000.0*f[0]/(rate*meta.millis())):-1;
    p.at(label,t);
   }
  };
  String depth=meta.depth();
  boolean wavDirect=false;
  if(source.name().toLowerCase(Locale.ROOT).endsWith(".wav")){
   try(InputStream input=app.getContentResolver().openInputStream(source.uri());
       DataOutputStream pcm=raw==null?null:output(raw)){
    if(input==null)throw new IOException("Не удалось открыть WAV.");
    MasterWav.Info info=MasterWav.read(input,(r,ch,l,v)->{
     accept.add(r,ch,l,v);
     if(pcm!=null){pcm.writeFloat(l);if(ch==2)pcm.writeFloat(v);}
    },canceled);
    depth=Integer.toString(info.bits());wavDirect=true;
   }catch(MasterWav.Unsupported e){if(f[0]!=0)throw e;}
  }
  if(!wavDirect)TrackLevelDecoder.capture(app,source.uri(),raw==null?null:new BudgetOutput(raw),accept,canceled);
  if(meter[0]==null)throw new IOException("Аудиодорожка пуста.");
  MasterAnalysis.Result stats=meter[0].finish();
  p.at(label,1);
  String properties=stats.rate()+" Гц · "+(stats.channels()==2?"стерео":"моно")+
    (depth!=null?" · "+depth+" бит":"")+
    (meta.bitrate()!=null?" · "+meta.bitrate()+" кбит/с":"");
  return new Scan(source,stats,properties);
 }
 private void dsp(File src,File dst,long frames,int channels,MasterDsp dsp,TrackLoudness.Meter stats,BooleanSupplier canceled,Progress p)throws IOException{
  try(DataInputStream s=input(src);DataOutputStream d=output(dst)){
   MasterSignal.dsp(s,d,frames,channels,dsp,stats,canceled,p::at);
  }
 }
 private void level(File src,File dst,TrackLoudness.Meter m,double db,double ceiling,boolean limit,BooleanSupplier canceled,Progress p)throws IOException{
  try(DataInputStream s=input(src);DataOutputStream d=output(dst)){
   MasterSignal.level(s,d,m,db,ceiling,limit,canceled,p::at);
  }
 }
 private static void verify(MasterAnalysis.Result y,MasterAnalysis.Result x,int rate,Format fmt)throws IOException{
  double delta=Math.abs(y.durationSeconds()-x.durationSeconds());
  if(y.channels()!=x.channels()||y.rate()!=rate||delta>(fmt.mp3()?.16:.05)||
      !Double.isFinite(y.lufsI())||!Double.isFinite(y.truePeakDbtp()))
   throw new IOException("Контроль формата, длительности или уровня не прошёл.");
 }
 private Meta meta(Uri uri){
  String t=null,a=null,al=null,bd=null,br=null;long ms=0;
  try(MediaMetadataRetriever m=new MediaMetadataRetriever()){
   m.setDataSource(app,uri);
   t=tag(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE));
   a=tag(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST));
   al=tag(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM));
   if(android.os.Build.VERSION.SDK_INT>=31)bd=m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE);
   String b=m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE);
   if(b!=null)br=Long.toString(Math.round(Long.parseLong(b)/1000d));
   String d=m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
   if(d!=null)ms=Long.parseLong(d);
  }catch(Exception ignored){}
  return new Meta(t,a,al,bd,br,ms,new MasterFormats.Tags(t,a,al));
 }
 private static String tag(String s){return s==null||Compat166.blank(s)?null:s.substring(0,Math.min(300,s.length()));}
 @FunctionalInterface interface Readback {void verify(Uri uri)throws IOException;}
 private Uri publish(String name,Format f,File file,String destination,BooleanSupplier canceled,Readback readback)throws IOException{
  ContentResolver cr=app.getContentResolver();
  ContentValues v=new ContentValues();
  v.put(MediaStore.Audio.Media.DISPLAY_NAME,stem(name)+" · MASTER"+f.ext);
  v.put(MediaStore.Audio.Media.MIME_TYPE,f.mime);v.put(MediaStore.Audio.Media.RELATIVE_PATH,destination);
  v.put(MediaStore.Audio.Media.IS_PENDING,1);
  Uri u=cr.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),v);
  if(u==null)throw new IOException("Не удалось создать файл в Music/ANDRIK Studio/MASTERING.");
  boolean ok=false;
  try{
   try(InputStream in=new FileInputStream(file);OutputStream out=cr.openOutputStream(u,"w")){
    if(out==null)throw new IOException("Не удалось открыть хранилище.");
    copy(in,out,canceled);
   }
   try(android.os.ParcelFileDescriptor placed=cr.openFileDescriptor(u,"r")){
    if(placed==null||(placed.getStatSize()>=0&&placed.getStatSize()!=file.length()))
     throw new IOException("Размер сохранённого файла не совпадает.");
   }
   TrackLoudness.check(canceled);
   if(readback!=null){readback.verify(u);TrackLoudness.check(canceled);}
   v.clear();v.put(MediaStore.Audio.Media.IS_PENDING,0);
   if(cr.update(u,v,null,null)!=1)throw new IOException("Не удалось опубликовать готовую копию.");
   ok=true;return u;
  }finally{if(!ok)try{cr.delete(u,null,null);}catch(RuntimeException ignored){}}
 }
 private static String stem(String s){
  int dot=s.lastIndexOf('.');if(dot>0)s=s.substring(0,dot);
  s=Compat166.strip(s.replaceAll("[/\\\\:*?\"<>|\\p{Cntrl}]","_"));
  if(s.isEmpty()||s.equals(".")||s.equals(".."))s="Композиция";
  return s.substring(0,s.offsetByCodePoints(0,Math.min(56,s.codePointCount(0,s.length()))));
 }
 private void id3(File src,File dst,Meta m,BooleanSupplier canceled)throws IOException{
  ByteArrayOutputStream data=new ByteArrayOutputStream();
  try(DataOutputStream tag=new DataOutputStream(data)){id3text(tag,"TIT2",m.title());id3text(tag,"TPE1",m.artist());id3text(tag,"TALB",m.album());}
  try(DataOutputStream out=output(dst);InputStream in=new FileInputStream(src)){
   out.writeBytes("ID3");out.write(new byte[]{3,0,0});int n=data.size();
   for(int i=21;i>=0;i-=7)out.write((n>>>i)&127);
   data.writeTo(out);copy(in,out,canceled);
  }
 }
 private static void id3text(DataOutputStream out,String id,String value)throws IOException{
  if(value==null)return;
  byte[] body=value.getBytes(StandardCharsets.UTF_16);
  out.writeBytes(id);out.writeInt(body.length+1);out.writeShort(0);out.write(1);out.write(body);
 }
 private static void copy(InputStream in,OutputStream out,BooleanSupplier canceled)throws IOException{
  byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){TrackLoudness.check(canceled);out.write(b,0,n);}
 }
 private void journal(Source src,MasterAnalysis.Result after,Format f,Exception error){
  try{
   if(log.length()>300_000){File prev=new File(log.getParentFile(),"mastering-previous.tsv");prev.delete();log.renameTo(prev);}
   try(Writer w=new OutputStreamWriter(new FileOutputStream(log,true),StandardCharsets.UTF_8)){
    String outcome=after==null?(error instanceof java.util.concurrent.CancellationException?"отмена":"ошибка"):
      String.format(Locale.ROOT,"%.2f LUFS\t%.2f dBTP",after.lufsI(),after.truePeakDbtp());
    w.write(System.currentTimeMillis()+"\t"+stem(src.name())+"\t"+f+"\t"+outcome+"\n");
   }
  }catch(IOException ignored){}
 }
 String journalText(){
  if(!log.isFile())return "Экспортов пока нет.";
  try(RandomAccessFile r=new RandomAccessFile(log,"r")){
   int n=(int)Math.min(r.length(),16000);byte[] b=new byte[n];r.seek(r.length()-n);r.readFully(b);
   return new String(b,StandardCharsets.UTF_8);
  }catch(IOException e){return "Не удалось открыть журнал.";}
 }
 private void sweep(){
  File[] files=cache.listFiles();
  if(files!=null)for(File f:files)if(f.getName().startsWith(TEMP_FAMILY)&&f.lastModified()+86400_000L<System.currentTimeMillis())f.delete();
 }
 private void checkSpace(long bytes)throws IOException{
  if(cache.getUsableSpace()<bytes)throw new IOException("Недостаточно места для временных аудиофайлов.");
 }
 private File temp(String ext)throws IOException{checkSpace(FREE);return createTemp(cache,ext);}
 static File createTemp(File directory,String ext)throws IOException{return File.createTempFile(TEMP_PREFIX,ext,directory);}
 private static void erase(File... f){for(File x:f)if(x!=null)x.delete();}
 private static DataInputStream input(File f)throws IOException{return new DataInputStream(new BufferedInputStream(new FileInputStream(f),65536));}
 private DataOutputStream output(File f)throws IOException{return new DataOutputStream(new BufferedOutputStream(new BudgetOutput(f),65536));}
 private final class BudgetOutput extends FileOutputStream {
  long next=4L*1024*1024;
  BudgetOutput(File f)throws IOException{super(f);}
  @Override public void write(byte[] b,int off,int n)throws IOException{next-=n;if(next<=0){checkSpace(FREE);next=4L*1024*1024;}super.write(b,off,n);}
 }
 /** Yield processing on severe phone temperature; never touches device-wide settings. */
 private BooleanSupplier thermal(BooleanSupplier cancel,Progress p){
  PowerManager pm=app.getSystemService(PowerManager.class);
  if(pm==null)return cancel;
  return new BooleanSupplier(){
   long next;
   public boolean getAsBoolean(){
    if(cancel.getAsBoolean()||Thread.currentThread().isInterrupted())return true;
    long now=SystemClock.elapsedRealtime();
    if(now<next)return false;
    next=now+1200;
    boolean paused=false;
    try{
     while(pm.getCurrentThermalStatus()>=PowerManager.THERMAL_STATUS_SEVERE){
      if(cancel.getAsBoolean()||Thread.currentThread().isInterrupted())return true;
      if(!paused){p.at("Телефон нагрелся. Обработка продолжится после охлаждения.",-1);paused=true;}
      SystemClock.sleep(450);
     }
    }catch(RuntimeException ignored){}
    return cancel.getAsBoolean()||Thread.currentThread().isInterrupted();
   }
  };
 }
 private static void lock(BooleanSupplier cancel,Progress progress)throws InterruptedException{
  while(!JOBS.tryAcquire(120,TimeUnit.MILLISECONDS)){TrackLoudness.check(cancel);progress.at("В очереди", -1);}
 }
 private static Progress scale(Progress p,double low,double high){return (s,f)->p.at(s,f<0?-1:low+(high-low)*Math.min(1,f));}
 private static double bound(double x,double low,double high){return Math.max(low,Math.min(high,x));}
 private static void validate(Options o)throws IOException{
  if(o==null||o.dsp()==null||o.format()==null||!Double.isFinite(o.target())||o.target()<-30||o.target()>-4||
     !Double.isFinite(o.ceiling())||o.ceiling()<-6||o.ceiling()>0||
     !(o.rate()==0||o.rate()==44100||o.rate()==48000||o.rate()==96000)||
     !(o.bitrate()==128||o.bitrate()==192||o.bitrate()==256||o.bitrate()==320))
   throw new IOException("Проверь настройки формата, целевого уровня и потолка.");
 }
}
