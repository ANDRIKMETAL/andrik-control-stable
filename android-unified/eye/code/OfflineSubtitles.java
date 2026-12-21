package com.andrikmetal.eyelocal;

import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.net.URI;
import javax.net.ssl.HttpsURLConnection;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.zip.ZipInputStream;
import org.json.JSONArray;
import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;

/** No microphone, account or network inference. Audio and word decoding run on the phone. */
final class OfflineSubtitles {
 enum Language {
  RU("Русский","vosk-model-small-ru-0.22","961d5ff98a17f4aa6de69864d0aa71fa5bac682301d2b5d17a3f24c5c99a46d4",46236750,91289240),
  EN("English","vosk-model-small-en-us-0.15","30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498",41205931,70898967);
  final String label,name,sha;final int download,expanded;
  Language(String l,String n,String h,int d,int e){label=l;name=n;sha=h;download=d;expanded=e;}
 }
 record Part(Uri uri,long from,long to,long at,int rate){}
 private static final int RATE=16_000, STEP=16, BYTES_MS=2*STEP;
 private static final long INPUT_LIMIT_MS=1_800_000;
 private static final java.util.concurrent.atomic.AtomicBoolean BUSY=new java.util.concurrent.atomic.AtomicBoolean();
 static boolean acquire(){return BUSY.compareAndSet(false,true);}
 static void release(){BUSY.set(false);}
 private static File model(Context c,Language l){return new File(new File(c.getFilesDir(),"speech-models"),l.name);}
 static boolean ready(Context c,Language l){return new File(model(c,l),".verified").isFile();}
 static void setup(Context c,Language l,BooleanSupplier stop,Consumer<String> status)throws Exception{
  if(ready(c,l))return;
  File target=model(c,l),root=target.getParentFile();
  if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Не удалось открыть хранилище моделей.");
  if(root.getUsableSpace()<l.download+l.expanded+20_000_000L)throw new IOException("Для загрузки и распаковки модели нужно до 160 МБ свободного места.");
  File work=java.nio.file.Files.createTempDirectory(root.toPath(),"incoming-").toFile();
  try{
   var url=URI.create("https://alphacephei.com/vosk/models/"+l.name+".zip").toURL();
   HttpsURLConnection conn=(HttpsURLConnection)url.openConnection();
   conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(12_000);conn.setReadTimeout(12_000);
   MessageDigest sha=MessageDigest.getInstance("SHA-256");
   File zip=new File(work,"model.zip");
   byte[] buffer=new byte[32768];int length=0,next=0;
   try{
    if(conn.getResponseCode()!=200)throw new IOException("Сервер модели не ответил. Попробуй позже.");
    try(var input=conn.getInputStream();var out=new FileOutputStream(zip)){
     for(int n;(n=input.read(buffer))!=-1;){
      check(stop);
      length+=n;
      if(length>l.download)throw new IOException("Размер модели отличается от ожидаемого.");
      sha.update(buffer,0,n);out.write(buffer,0,n);
      if(length>=next){status.accept("Загрузка модели: "+(100L*length/l.download)+"%");next=length+250_000;}
     }
    }
   }finally{conn.disconnect();}
   if(length!=l.download||!hex(sha.digest()).equals(l.sha))
    throw new IOException("Контрольная сумма модели не совпала. Ничего не установлено.");
   status.accept("Проверяю и распаковываю модель…");
   int expanded=0;
   try(var archive=new ZipInputStream(new BufferedInputStream(new FileInputStream(zip)))){
    for(java.util.zip.ZipEntry z;(z=archive.getNextEntry())!=null;){
     check(stop);
     String path=z.getName();
     if(!path.startsWith(l.name+"/"))throw new IOException("Неожиданный файл в модели.");
     File dst=new File(work,path);
     if(!dst.getCanonicalPath().startsWith(work.getCanonicalPath()+File.separator))throw new IOException("Некорректный архив модели.");
     if(z.isDirectory())java.nio.file.Files.createDirectories(dst.toPath());
     else{
      java.nio.file.Files.createDirectories(dst.getParentFile().toPath());
      try(var out=new FileOutputStream(dst)){
       for(int n;(n=archive.read(buffer))!=-1;){
        check(stop);expanded+=n;
        if(expanded>l.expanded)throw new IOException("Размер распакованной модели больше ожидаемого.");
        out.write(buffer,0,n);
       }
      }
     }
    }
   }
   if(expanded!=l.expanded)throw new IOException("Модель распакована не полностью.");
   File source=new File(work,l.name);
   if(!new File(source,"am/final.mdl").isFile())throw new IOException("В архиве отсутствует модель.");
   java.nio.file.Files.write(new File(source,".verified").toPath(),l.sha.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
   check(stop);
   if(!source.renameTo(target))throw new IOException("Не удалось установить модель.");
  }finally{purge(work);}
 }
 static List<TitleTrackPolicy.Cue> run(Context c,Language l,List<Part> parts,long total,BooleanSupplier stop,Consumer<String> status)throws Exception{
  File current=null;Uri fileUri=null;long decodeTo=0;ArrayList<TitleTrackPolicy.Cue> out=new ArrayList<>();
  if(!ready(c,l))throw new IOException("Сначала загрузи модель языка.");
  try(Model model=new Model(model(c,l).getAbsolutePath())){
   for(int index=0;index<parts.size();index++){
    Part piece=parts.get(index);
    check(stop);
    if(!piece.uri.equals(fileUri)||piece.to>decodeTo){
     if(current!=null)current.delete();
     fileUri=piece.uri;decodeTo=piece.to;
     for(Part other:parts)if(other.uri.equals(fileUri))decodeTo=Math.max(decodeTo,other.to);
     if(decodeTo>INPUT_LIMIT_MS)throw new IOException("Поддерживаются участки первых 30 минут исходного файла.");
     if(c.getCacheDir().getUsableSpace()<decodeTo*BYTES_MS+4_000_000L)throw new IOException("Не хватает места для временного аудио.");
     current=File.createTempFile("subtitle-",".pcm",c.getCacheDir());
     status.accept("Читаю аудио из проекта…");
     decode(c,fileUri,decodeTo,current,stop);
    }
    status.accept("Распознаю фрагмент "+(index+1)+" из "+parts.size()+"…");
    try(Recognizer rec=new Recognizer(model,RATE);RandomAccessFile pcm=new RandomAccessFile(current,"r")){
     rec.setWords(true);
     long from=piece.from*BYTES_MS,to=Math.min(pcm.length(),piece.to*BYTES_MS);
     if(from>=to)continue;
     pcm.seek(from);
     byte[] bytes=new byte[6400];
     ArrayList<SubtitlePolicy.Word> words=new ArrayList<>();
     int next=-1;
     for(long pos=from;pos<to;){
      check(stop);
      int n=pcm.read(bytes,0,(int)Math.min(bytes.length,to-pos));
      if(n<0)break;
      pos+=n;
      if((n&1)!=0)throw new IOException("Повреждён временный звуковой файл.");
      if(rec.acceptWaveForm(bytes,n))readWords(rec.getResult(),words);
      int step=(int)((pos-from)*100/(to-from)/5);
      if(step!=next){next=step;status.accept("Распознаю "+(index+1)+"/"+parts.size()+": "+(step*5)+"%");}
     }
     readWords(rec.getFinalResult(),words);
     out.addAll(SubtitlePolicy.cues(words,piece.at,piece.rate,(to-from)/BYTES_MS,total));
     if(out.size()>TitleTrackPolicy.CAP)throw new IOException("Слишком много фраз. Выбери участок покороче.");
    }
   }
  }finally{if(current!=null)current.delete();}
  return List.copyOf(out);
 }
 private static void readWords(String json,ArrayList<SubtitlePolicy.Word> words)throws Exception{
  JSONArray values=new JSONObject(json).optJSONArray("result");
  if(values==null)return;
  for(int n=0;n<values.length();n++){
   JSONObject word=values.getJSONObject(n);
   double a=word.optDouble("start"),b=word.optDouble("end");
   if(Double.isFinite(a)&&Double.isFinite(b)&&a>=0&&b<=INPUT_LIMIT_MS/1000.0&&word.optDouble("conf",0)>=.35)
    words.add(new SubtitlePolicy.Word(word.getString("word"),Math.round(a*1000),Math.round(b*1000)));
  }
  if(words.size()>6000)throw new IOException("Слишком длинная расшифровка.");
 }
 private static void decode(Context c,Uri uri,long end,File pcm,BooleanSupplier stop)throws IOException{
  long until=System.nanoTime()+TimeUnit.MINUTES.toNanos(3);
  try(var out=new BufferedOutputStream(new FileOutputStream(pcm),65_536)){
   class Writer implements TrackLevelDecoder.FrameSink {
    int rate;long frame,next;float last;AudioMarkerResampler.LowPass lowPass;
    @Override public void add(int r,int channels,float left,float right)throws IOException{
     if(rate==0){rate=r;lowPass=new AudioMarkerResampler.LowPass(r);}
     if(rate!=r||r<8000||r>192000)throw new IOException("Неподдерживаемая частота аудио.");
     if(next>=end*STEP)throw new Done();
     float value=lowPass.filter(channels==1?left:(left+right)*.5f);
     while(next*rate<=frame*RATE){
      double t=(next*rate-(frame-1)*RATE)/(double)RATE;
      float v=frame==0?value:(float)(last+(value-last)*t);
      int sample=Math.round(Math.max(-1f,Math.min(.9999695f,v))*32768);
      out.write(sample&255);out.write(sample>>>8&255);next++;
      if(next>=end*STEP)throw new Done();
     }
     last=value;frame++;
    }
   }
   try{TrackLevelDecoder.capture(c,uri,null,new Writer(),()->stop.getAsBoolean()||System.nanoTime()>until);}
   catch(Done ignored){}
  }
 }
 private static class Done extends IOException{}
 private static void check(BooleanSupplier stop)throws InterruptedIOException{if(stop.getAsBoolean())throw new InterruptedIOException();}
 private static String hex(byte[] digest){
  StringBuilder out=new StringBuilder(digest.length*2);
  for(byte b:digest){out.append(Character.forDigit((b>>>4)&15,16));out.append(Character.forDigit(b&15,16));}
  return out.toString();
 }
 private static void purge(File file){
  File[] list=file.listFiles();if(list!=null)for(File child:list)purge(child);
  file.delete();
 }
}
