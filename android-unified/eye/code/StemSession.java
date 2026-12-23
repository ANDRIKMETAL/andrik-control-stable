package com.andrikmetal.eyelocal;

import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.util.Base64;
import java.io.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

final class StemSession {
 static final int[] AUTO={2,3,5,0};
 static int[] spleeterSlots(int stems){
  return switch(stems){
   case 2->new int[]{0,5};       // vocal, accompaniment
   case 5->new int[]{2,3,5,0,4}; // drums, bass, other, vocal, piano
   default->throw new IllegalArgumentException("Spleeter: выбери 2 или 5 партий.");
  };
 }
 record Lane(File file,String name,byte[] peaks,float db,boolean mute) {}
 interface Status {void set(String text);}
 static final ReentrantLock JOB=new ReentrantLock();
 final Context context;final SharedPreferences prefs;final File home;final StemLibrary library;
 StemSession(Context c){context=c.getApplicationContext();prefs=c.getSharedPreferences("studioStemMixer147",0);
  home=new File(c.getFilesDir(),"studio-parts");home.mkdirs();library=new StemLibrary(c.getSharedPreferences("studioStemLibrary150",0),home);}
 Lane[] load(){Lane[] out=new Lane[StemMix.LANES];for(int i=0;i<out.length;i++){
  String id=prefs.getString("f"+i,"");File file=id.matches("part-[a-zA-Z0-9-]+[.]pcm")?new File(home,id):null;
  if(file!=null&&(!file.isFile()||file.length()==0||file.length()%8!=0))file=null;
  byte[] peaks=null;try{peaks=Base64.decode(prefs.getString("p"+i,""),Base64.DEFAULT);}catch(IllegalArgumentException ignored){}
  out[i]=new Lane(file,prefs.getString("n"+i,""),peaks!=null&&peaks.length==StemMix.BINS?peaks:new byte[StemMix.BINS],
   Math.max(-24,Math.min(12,prefs.getFloat("g"+i,0))),prefs.getBoolean("m"+i,false));}
  return out;
 }
 private File fresh(){return new File(home,"part-"+UUID.randomUUID()+".pcm");}
 private File temp(String ext)throws IOException{return File.createTempFile("mix-",ext,context.getCacheDir());}
 private void space(long extra)throws IOException{if(home.getUsableSpace()<extra+64L*1024*1024)throw new IOException("Недостаточно места для временных аудиоданных.");}
 static String title(Context c,Uri uri){try{return new MasterBackend(c).source(uri).name();}catch(Exception ignored){return "Аудио";}}
 static boolean has(Lane[] lanes){for(Lane l:lanes)if(l.file!=null)return true;return false;}
 static long duration(Lane[] lanes){long n=0;for(Lane l:lanes)if(l.file!=null)n=Math.max(n,l.file.length()/8);return n;}
 static File[] paths(Lane[] lanes){File[] files=new File[lanes.length];for(int i=0;i<files.length;i++)files[i]=lanes[i].file;return files;}
 private final Deque<StemEdits.Plan> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
 private volatile StemEdits.Clip clipboardHold;
 private String cachedText=null;private StemEdits.Plan cachedPlan=StemEdits.Plan.EMPTY;
 synchronized StemEdits.Plan edits(){String text=prefs.getString("timeline_edits","");
  if(!Objects.equals(cachedText,text)){cachedPlan=StemEditsCodec.decode(text,home);cachedText=text;}return cachedPlan;
 }
 long editedDuration(Lane[] lanes){return edits().end(duration(lanes));}
 long laneDuration(int i,Lane[] lanes){return edits().laneEnd(i,lanes[i].file==null?0:lanes[i].file.length()/8);}
 private void storePlan(StemEdits.Plan plan)throws IOException{
  String text=StemEditsCodec.encode(plan);var old=library.get(activeKey());
  if(old!=null)library.put(new StemLibrary.Entry(old.key(),old.title(),System.currentTimeMillis(),old.base(),load(),plan));
  if(!prefs.edit().putString("timeline_edits",text).commit()){
   if(old!=null)library.put(old);throw new IOException("Не удалось сохранить монтаж.");}
  cachedText=text;cachedPlan=plan;
 }
 private synchronized void change(StemEdits.Plan before,StemEdits.Plan after)throws IOException{
  if(after.equals(before))return;storePlan(after);undo.addLast(before);if(undo.size()>24)undo.removeFirst();redo.clear();
 }
 synchronized boolean canUndoEdit(){return !undo.isEmpty();}
 synchronized boolean canRedoEdit(){return !redo.isEmpty();}
 synchronized boolean undoEdit()throws IOException{return history(undo,redo);}
 synchronized boolean redoEdit()throws IOException{return history(redo,undo);}
 private boolean history(Deque<StemEdits.Plan> a,Deque<StemEdits.Plan>b)throws IOException{
  if(a.isEmpty())return false;var p=edits();storePlan(a.peekLast());a.removeLast();b.addLast(p);return true;
 }
 private synchronized void clearHistory(){undo.clear();redo.clear();}
 private synchronized Set<File> workingRefs(){var refs=edits().refs();for(var p:undo)refs.addAll(p.refs());for(var p:redo)refs.addAll(p.refs());
  if(clipboardHold!=null)refs.add(clipboardHold.file());return refs;}
 synchronized void addRegion(int lane,long from,long to,StemEdits.Kind kind)throws IOException{
  var r=new StemEdits.Region(lane,from,to,kind);var l=load();if(to>laneDuration(lane,l))throw new IOException("Выделение выходит за конец дорожки.");
  var p=edits();change(p,p.region(r));
 }
 synchronized void pasteClip(int lane,long at,StemEdits.Clip clip)throws IOException{
  if(clip==null||!home.equals(clip.file().getParentFile())||!clip.file().getName().matches("part-[a-zA-Z0-9-]+[.]pcm")||!clip.available())
   throw new IOException("Исходный фрагмент недоступен.");
  var p=edits();change(p,p.paste(new StemEdits.Placed(lane,at,clip)));
 }
 StemEdits.Clip copyClip(int lane,long from,long to,BooleanSupplier cancel,Status st)throws IOException{
  StemEdits.lane(lane);StemEdits.range(from,to);var lanes=load();var plan=edits();if(to>laneDuration(lane,lanes))throw new IOException("Выделение выходит за конец дорожки.");
  long len=to-from;File base=lanes[lane].file();boolean simple=base!=null&&to<=base.length()/8&&
    plan.regions().stream().noneMatch(r->r.lane()==lane&&r.from()<to&&r.to()>from)&&
    plan.clips().stream().noneMatch(p->p.lane()==lane&&p.at()<to&&p.at()+p.clip().length()>from);
  // Raw selections remain zero-copy. Freeze a composite fragment exactly once; repeated paste reuses its PCM.
  File rendered=simple?null:fresh();boolean keep=false;byte[] peaks=new byte[StemMix.BINS];
  if(!simple)space(len*8);st.set("Копирую выделение…");
  try(var reader=new StemMix.Reader(paths(lanes),from,plan);
      var dest=simple?null:new DataOutputStream(new BufferedOutputStream(new FileOutputStream(rendered),65536))){
   float[] b=new float[StemMix.BLOCK*2];long read=0;int n;while((n=reader.readLane(b,lane,to))>0){StemMix.check(cancel);
    for(int i=0;i<n;i++){float l=b[i*2],r=b[i*2+1];int ix=(int)((read+i)*peaks.length/len);
     peaks[ix]=(byte)Math.max(peaks[ix]&255,Math.min(255,Math.round(255*Math.max(Math.abs(l),Math.abs(r)))));
     if(dest!=null){dest.writeFloat(l);dest.writeFloat(r);}}read+=n;}
   if(read!=len)throw new IOException("Фрагмент прочитан не полностью.");if(dest!=null)dest.flush();StemMix.check(cancel);
   var c=new StemEdits.Clip(simple?base:rendered,simple?from:0,len,peaks);clipboardHold=c;keep=true;return c;
  }finally{if(!keep&&rendered!=null)rendered.delete();}
 }
 void importAt(int lane,long at,Uri uri,BooleanSupplier cancel,Status st)throws Exception{
  StemEdits.lane(lane);File f=fresh();boolean keep=false;try{long n=convert(uri,f,cancel,st);
   var placed=new StemEdits.Clip(f,0,n,StemMix.peaks(f,cancel));StemMix.check(cancel);pasteClip(lane,at,placed);keep=true;
  }finally{if(!keep)discard(f);}
 }
 void setGain(int i,float v){prefs.edit().putFloat("g"+i,v).apply();}
 void setMute(int i,boolean v){prefs.edit().putBoolean("m"+i,v).apply();}
 void remove(int i)throws IOException{replace(new int[]{i},new File[]{null},new byte[][]{null},new String[]{""},false);}
 private void replace(int[] slots,File[] files,byte[][] peaks,String[] names,boolean clear)throws IOException{
  Lane[] old=load();SharedPreferences.Editor ed=prefs.edit();if(clear)ed.clear();
  for(int j=0;j<slots.length;j++){int i=slots[j];
   ed.putString("f"+i,files[j]==null?"":files[j].getName()).putString("n"+i,names[j])
     .putString("p"+i,peaks[j]==null?"":Base64.encodeToString(peaks[j],Base64.NO_WRAP))
     .putFloat("g"+i,0).putBoolean("m"+i,false);}
  var plan=clear?StemEdits.Plan.EMPTY:edits();for(int i:slots)plan=plan.withoutLane(i);
  ed.putString("timeline_edits",StemEditsCodec.encode(plan));
  if(!ed.commit())throw new IOException("Не удалось сохранить микшер.");clearHistory();
  if(clear){for(Lane l:old)discard(l.file());}else for(int i:slots)discard(old[i].file());
 }
 void sweep(){File[] stored=home.listFiles();if(stored==null)return;Set<File> used=new HashSet<>(Arrays.asList(paths(load())));used.addAll(library.refs());used.addAll(workingRefs());
  long cutoff=System.currentTimeMillis()-TimeUnit.DAYS.toMillis(1);
  for(File f:stored)if(f.getName().matches("part-[a-zA-Z0-9-]+[.]pcm")&&!used.contains(f)&&f.lastModified()<cutoff)f.delete();StemWaveDetail.prune(home);
 }
 private long convert(Uri source,File dst,BooleanSupplier cancel,Status st)throws Exception{
  space(8L*1024*1024);File decoded=temp(".raw");boolean ok=false;long[] count={0};
  try{
   st.set("Читаю аудио…");int rate,ch;long n;
   TrackLevelDecoder.FrameSink guard=(r,c,l,h)->{if(++count[0]>(long)r*900)throw new IOException("Предел сеанса: 15 минут.");
    if((count[0]&65535)==0)space(4L*1024*1024);};
   // Use original PCM precision for WAV (including 24-bit / Float32); fallback for compressed containers.
   MasterWav.Info info=null;
   try(InputStream s=context.getContentResolver().openInputStream(source);
       DataOutputStream d=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(decoded),65536))){
    if(s==null)throw new IOException("Файл не открылся");
    info=MasterWav.read(s,(r,c,l,h)->{guard.add(r,c,l,h);d.writeFloat(l);if(c==2)d.writeFloat(h);},cancel);
   }catch(MasterWav.Unsupported e){count[0]=0;}
   if(info==null){
    TrackLoudness.Meter m=TrackLevelDecoder.capture(context,source,new FileOutputStream(decoded),guard,cancel);
    rate=m.rate;ch=m.channels;n=m.frames;
   }else{rate=info.rate();ch=info.channels();n=info.frames();}
   long frames=MasterFormats.frameCount(n,rate,StemMix.RATE);
   if(frames>StemMix.MAX||frames<=0)throw new IOException("Предел сеанса: 15 минут.");space(frames*8);
   st.set("Готовлю стереодорожку 44,1 кГц…");
   try(DataInputStream d=new DataInputStream(new BufferedInputStream(new FileInputStream(decoded),65536));
       DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(dst),65536))){
    MasterFormats.Pcm p=new MasterFormats.Pcm(d,n,ch,rate,StemMix.RATE);
    for(long f=0;f<frames;f++){if((f&4095)==0)StemMix.check(cancel);p.next();
     out.writeFloat((float)p.result[0]);out.writeFloat((float)p.result[ch==1?0:1]);}}
   ok=true;return frames;
  }finally{decoded.delete();if(!ok)dst.delete();}
 }
 void loadLane(int lane,Uri source,BooleanSupplier cancel,Status st)throws Exception{
  File target=fresh();boolean keep=false;
  try{convert(source,target,cancel,st);byte[] peaks=StemMix.peaks(target,cancel);StemMix.check(cancel);
   replace(new int[]{lane},new File[]{target},new byte[][]{peaks},new String[]{title(context,source)},false);keep=true;
  }finally{if(!keep)target.delete();}
 }
 private void health(long minMiB)throws IOException{
  android.app.ActivityManager am=context.getSystemService(android.app.ActivityManager.class);
  if(am!=null){android.app.ActivityManager.MemoryInfo info=new android.app.ActivityManager.MemoryInfo();am.getMemoryInfo(info);
   if(info.lowMemory||info.availMem<minMiB*1024L*1024)throw new IOException("Мало свободной ОЗУ. Закрой другие приложения и повтори.");}
  PowerManager pm=context.getSystemService(PowerManager.class);
  if(pm!=null&&pm.getCurrentThermalStatus()>=PowerManager.THERMAL_STATUS_SEVERE)throw new IOException("Телефон нагрелся. Дай ему остыть и повтори.");
 }
 private String activeKey(){return prefs.getString("source_key","");}
 int activeSpleeterStems(){return StemLibrary.spleeterStems(activeKey());}
 boolean hasAutomaticMix(){return StemLibrary.validKey(activeKey())||legacyCandidate(load());}
 private String fingerprint(Uri source,BooleanSupplier cancel)throws Exception{
  try(InputStream in=context.getContentResolver().openInputStream(source)){return StemLibrary.fingerprint(in,cancel);}
 }
 private String spleeterFingerprint(Uri source,int stems,BooleanSupplier cancel)throws Exception{
  try(InputStream in=context.getContentResolver().openInputStream(source)){return StemLibrary.spleeterFingerprint(in,stems,cancel);}
 }
 private void discard(File file){
  if(file==null)return;for(Lane l:load())if(file.equals(l.file()))return;
  if(!workingRefs().contains(file)&&!library.refs().contains(file))file.delete();
 }
 private void saveWorking()throws IOException{
  StemLibrary.Entry e=library.get(activeKey());if(e==null)return;
  library.put(new StemLibrary.Entry(e.key(),e.title(),System.currentTimeMillis(),e.base(),load(),edits()));
 }
 List<StemLibrary.Entry> savedSongs(){
  try{ensureLegacySaved();}catch(IOException ignored){/* Current mix stays intact. */}
  return library.list();
 }
 boolean openSaved(String key)throws IOException{return openSaved(key,false);}
 private boolean openSaved(String key,boolean force)throws IOException{
  StemLibrary.Entry e=library.get(key);if(e==null)return false;
  boolean spp=StemLibrary.spleeterStems(key)!=0;
  if(!force&&key.equals(activeKey())&&(spp||has(load())||!edits().clips().isEmpty()))return true;
  if(!key.equals(activeKey()))saveWorking();e=library.get(key);if(e==null)return false;
  Lane[] old=load(),next=!force&&(spp||has(e.mix())||!e.edits().clips().isEmpty())?e.mix():e.base();
  SharedPreferences.Editor ed=prefs.edit().clear().putString("source_key",key).putString("timeline_edits",StemEditsCodec.encode(force?StemEdits.Plan.EMPTY:e.edits()));
  for(int i=0;i<next.length;i++){
   Lane l=next[i];ed.putString("f"+i,l.file()==null?"":l.file().getName()).putString("n"+i,l.name())
    .putString("p"+i,Base64.encodeToString(l.peaks(),Base64.NO_WRAP)).putFloat("g"+i,l.db()).putBoolean("m"+i,l.mute());
  }
  if(!ed.commit())throw new IOException("Не удалось открыть сохранённые партии.");clearHistory();
  for(Lane l:old)discard(l.file());
  return true;
 }
 void deleteSaved(String key)throws IOException{
  StemLibrary.Entry e=library.get(key);if(e==null)return;
  if(key.equals(activeKey())&&!prefs.edit().remove("source_key").putBoolean("legacy_archived",true).commit())throw new IOException("Не удалось обновить микшер.");
  library.remove(key);for(File f:e.edits().refs())discard(f);for(Lane[] group:new Lane[][]{e.base(),e.mix()})for(Lane l:group)discard(l.file());
 }
 /** Publish only after all stems and thumbnails are present. Keeping records before switching
  * protects both old and new PCM files if app/process stops during publication. */
 void rememberSeparated(String key,String name,File[] files,byte[][] peaks)throws IOException{
  Lane[] base=StemLibrary.empty();
  int n=StemLibrary.spleeterStems(key);
  int[] slots=n==0?AUTO:spleeterSlots(n);
  if(files==null||peaks==null||files.length!=slots.length||peaks.length!=slots.length)throw new IOException("Набор партий не совпадает с выбранным режимом.");
  for(int i=0;i<slots.length;i++)base[slots[i]]=new Lane(files[i],name,peaks[i],0,false);
  library.put(new StemLibrary.Entry(key,name,System.currentTimeMillis(),base,base));
 }
 private boolean legacyCandidate(Lane[] active){
  if(StemLibrary.validKey(activeKey())||prefs.getBoolean("legacy_archived",false))return false;Set<File> files=new HashSet<>();long bytes=-1;String previousName=active[AUTO[0]].name();
  if(previousName.isBlank())return false;
  for(int i:AUTO){Lane lane=active[i];if(lane.file()==null||!previousName.equals(lane.name())||!files.add(lane.file()))return false;
   if(bytes<0)bytes=lane.file().length();else if(bytes!=lane.file().length())return false;}
  return bytes>0;
 }
 /** Retain the last completed pre-150 mix even if the user chooses a DIFFERENT
  * song first. It is labelled as a previous mix until exact source verification. */
 private void ensureLegacySaved()throws IOException{
  Lane[] active=load();if(!legacyCandidate(active))return;
  Lane[] base=StemLibrary.empty();for(int i:AUTO)base[i]=active[i];
  String key=null;
  for(StemLibrary.Entry e:library.list())if(StemLibrary.legacyKey(e.key())&&Arrays.equals(paths(e.base()),paths(base))){key=e.key();break;}
  if(key==null){key=StemLibrary.newLegacyKey();library.put(new StemLibrary.Entry(key,active[AUTO[0]].name(),System.currentTimeMillis(),base,active,edits()));}
  if(!prefs.edit().putString("source_key",key).putBoolean("legacy_archived",true).commit())throw new IOException("Не удалось сохранить прежний микшер.");
 }
 /** Recognize the last 149 mix without guessing from its filename. Compare the full
  * reconstructed original (pre-faders) to the decoded selected audio. */
 static boolean matchesLegacy(File stereo,Lane[] active,BooleanSupplier cancel)throws IOException{
  long bytes=stereo.length();if(bytes<=0||bytes%8!=0)return false;DataInputStream[] ins=new DataInputStream[4];boolean signal=false;
  try(DataInputStream ref=new DataInputStream(new BufferedInputStream(new FileInputStream(stereo),65536))){
   for(int i=0;i<AUTO.length;i++){File f=active[AUTO[i]].file();if(f==null||f.length()!=bytes)return false;ins[i]=new DataInputStream(new BufferedInputStream(new FileInputStream(f),65536));}
   for(long i=0;i<bytes/4;i++){if((i&16383)==0)StemMix.check(cancel);float r=ref.readFloat();double sum=0;
    for(DataInputStream in:ins)sum+=in.readFloat();
    if(!Double.isFinite(sum)||!Float.isFinite(r)||Math.abs(sum-r)>2e-6)return false;
    signal|=Math.abs(r)>1e-5;}
   StemMix.check(cancel);return signal;
  }finally{for(DataInputStream in:ins)if(in!=null)in.close();}
 }
 /** true = reopened without SCNet; false = performed new inference. */
 boolean split(Uri source,BooleanSupplier cancel,Status st)throws Exception{
  st.set("Ищу сохранённые партии…");ensureLegacySaved();String key=fingerprint(source,cancel);StemMix.check(cancel);
  if(openSaved(key))return true;
  String name=title(context,source);saveWorking();var legacy=library.list().stream().filter(e->StemLibrary.legacyKey(e.key())).toList();
  File stereo=null;File[] out={fresh(),fresh(),fresh(),fresh()};boolean keep=false;
  try{
   long frames=0;
   if(!legacy.isEmpty()){st.set("Проверяю уже разделённую песню…");stereo=temp(".stereo");frames=convert(source,stereo,cancel,st);
    st.set("Сверяю прежние партии с исходником…");
    for(StemLibrary.Entry e:legacy)if(matchesLegacy(stereo,e.base(),cancel)){
     if(!key.equals(fingerprint(source,cancel)))throw new IOException("Исходный файл изменился. Выбери его снова.");
     library.put(new StemLibrary.Entry(key,name,System.currentTimeMillis(),e.base(),e.mix(),e.edits()));
     if(!openSaved(key))throw new IOException("Не удалось сохранить микшер.");
     library.remove(e.key());return true;
    }
   }
   health(2300);File model=ScnetModelStore.path(context.getFilesDir());space(14L*1024*1024);
   st.set("Проверяю модель SCNet…");ScnetModelStore.ensure(model,cancel,
    b->st.set("Загружаю модель · "+Math.min(100,b*100/12900277)+"%"));
   if(stereo==null){stereo=temp(".stereo");frames=convert(source,stereo,cancel,st);}
   space(frames*8*5+32L*1024*1024);
   st.set("Разделяю песню на телефоне…");
   StemProgress progress=new StemProgress(SystemClock.elapsedRealtime());
   ScnetSeparator.separate(model,stereo,frames,out,cancel,()->{health(700);space(1L*1024*1024);},
    (done,total)->st.set(progress.update(done,total,SystemClock.elapsedRealtime())));
   st.set("Рисую формы волн…");byte[][] peaks=new byte[4][];
   for(int i=0;i<4;i++)peaks[i]=StemMix.peaks(out[i],cancel);
   StemMix.check(cancel);st.set("Сохраняю готовые партии…");
   if(!key.equals(fingerprint(source,cancel)))throw new IOException("Исходный файл изменился во время обработки. Выбери его снова.");
   StemMix.check(cancel);rememberSeparated(key,name,out,peaks);keep=true;
   if(!openSaved(key,true))throw new IOException("Не удалось открыть сохранённые партии.");
   return false;
  }finally{if(stereo!=null)stereo.delete();if(!keep)for(File f:out)discard(f);}
 }
 /** True if reopened from this exact Spleeter preset. Different source bytes, engine
  * or preset always have different library entries and independent working edits. */
 boolean splitSpleeter(Uri source,int stems,BooleanSupplier cancel,Status st)throws Exception{
  return splitSpleeter(source,stems,cancel,st,false);
 }
 // Network permission applies to this invocation only; even a corrupt weight file cannot
 // turn a local-only tap into a 98 MB background download.
 boolean splitSpleeter(Uri source,int stems,BooleanSupplier cancel,Status st,boolean allowNetwork)throws Exception{
  int[] slots=spleeterSlots(stems);StemMix.check(cancel);st.set("Ищу сохранённые партии Spleeter…");
  ensureLegacySaved();
  String key=spleeterFingerprint(source,stems,cancel);
  StemMix.check(cancel);if(openSaved(key))return true;
  saveWorking();String name=title(context,source);
  File[] out=new File[slots.length];Arrays.setAll(out,i->fresh());
  File input=null;boolean keep=false;
  try{
   health(1536);StemMix.check(cancel);st.set("Проверяю модели Spleeter…");
   File[] models=SpleeterStore.ensure(context.getFilesDir(),cancel,
    b->st.set((allowNetwork?"Загрузка и проверка Spleeter · ":"Проверяю модели Spleeter · ")+Math.min(100,b*100/SpleeterStore.TOTAL)+"%"),allowNetwork);
   StemMix.check(cancel);input=temp(".stereo");long frames=convert(source,input,cancel,st);
   // convert already capped the 44.1 kHz PCM at 15 min and removed its decoder scratch.
   // The separator streams exclusively into these new private stem files.
   space(frames*8*out.length+16L*1024*1024);health(1536);
   StemProgress progress=new StemProgress(SystemClock.elapsedRealtime());
   st.set("Разделяю на телефоне · "+StemLibrary.modeLabel(key)+"…");
   SpleeterSeparator.separate(models,input,frames,out,cancel,()->{StemMix.check(cancel);health(600);space(1024*1024L);},
    (done,total)->st.set(progress.update(done,total,SystemClock.elapsedRealtime())));
   st.set("Проверяю партии и рисую формы волн…");byte[][] peaks=new byte[out.length][];
   for(int i=0;i<out.length;i++){
    StemMix.check(cancel);if(!out[i].isFile()||out[i].length()!=frames*8)throw new IOException("Spleeter не записал дорожку полностью.");
    peaks[i]=StemMix.peaks(out[i],cancel);
   }
   st.set("Проверяю исходник и сохраняю партии…");
   if(!key.equals(spleeterFingerprint(source,stems,cancel)))throw new IOException("Исходный файл изменился во время обработки. Выбери его снова.");
   StemMix.check(cancel);rememberSeparated(key,name,out,peaks);keep=true;
   if(!openSaved(key,true))throw new IOException("Не удалось открыть сохранённые партии.");
   return false;
  }finally{if(input!=null)input.delete();if(!keep)for(File f:out)discard(f);}
 }
 Uri export(Lane[] lanes,StemMix.Levels levels,int which,BooleanSupplier cancel,Status st)throws Exception{
  var plan=edits();long dur=which<0?editedDuration(lanes):laneDuration(which,lanes);
  if(dur<=0)throw new IOException("Нет звука для экспорта");space(dur*(which<0?20:16));
  boolean render=which<0||plan.affects(which);
  File raw=render?temp(".mix"):lanes[which].file,wav=null;
  try{
   if(render){try(StemMix.Reader mix=new StemMix.Reader(paths(lanes),0,plan);
      DataOutputStream d=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(raw),65536))){
     float[] f=new float[StemMix.BLOCK*2];int n;st.set("Собираю микс…");
     while((n=(which<0?mix.read(f,levels,false):mix.readLane(f,which,dur)))>0){StemMix.check(cancel);for(int i=0;i<n*2;i++)d.writeFloat(f[i]);}}}
   wav=temp(".wav");st.set("Записываю WAV…");MasterFormats.write(raw,wav,StemMix.RATE,StemMix.RATE,2,dur,1,
    which<0?MasterFormats.Format.WAV24:MasterFormats.Format.WAV32,false,cancel);
   return publish(wav,which,cancel);
  }finally{if(wav!=null)wav.delete();if(render)raw.delete();}
 }
 private Uri publish(File wav,int which,BooleanSupplier cancel)throws IOException{
  ContentResolver cr=context.getContentResolver();ContentValues cv=new ContentValues();
  cv.put(MediaStore.Audio.Media.DISPLAY_NAME,"ANDRIK-"+(which<0?"MIX":which==5&&activeSpleeterStems()==2?"Инструментал":which==4&&activeSpleeterStems()==5?"Фортепиано":StemMix.NAMES[which])+"-"+System.currentTimeMillis()+".wav");
  cv.put(MediaStore.Audio.Media.MIME_TYPE,"audio/wav");
  cv.put(MediaStore.Audio.Media.RELATIVE_PATH,Environment.DIRECTORY_MUSIC+"/ANDRIK/MASTERING/"+(which<0?"":"STEMS/"));
  cv.put(MediaStore.Audio.Media.IS_PENDING,1);
  Uri u=cr.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),cv);
  if(u==null)throw new IOException("MediaStore не создал запись.");boolean published=false;
  try{
   try(InputStream in=new FileInputStream(wav);OutputStream out=cr.openOutputStream(u,"w")){
    if(out==null)throw new IOException("Не удалось открыть новый WAV");byte[] b=new byte[65536];int n;
    while((n=in.read(b))!=-1){StemMix.check(cancel);out.write(b,0,n);}out.flush();}
   try(android.os.ParcelFileDescriptor fd=cr.openFileDescriptor(u,"r")){
    if(fd==null||fd.getStatSize()!=wav.length())throw new IOException("Неполная запись WAV");}
   StemMix.check(cancel);cv.clear();cv.put(MediaStore.Audio.Media.IS_PENDING,0);
   if(cr.update(u,cv,null,null)!=1)throw new IOException("WAV не опубликован");published=true;return u;
  }finally{if(!published)cr.delete(u,null,null);}
 }
}
