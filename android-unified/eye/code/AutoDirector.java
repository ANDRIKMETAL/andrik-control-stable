package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONException;

/** Read-only source selection and draft staging. Never starts an export. */
final class AutoDirector {
 static final int PICK=153;
 private final Home home;
 private final MontageProject project;
 private final ThreadPoolExecutor worker=new ThreadPoolExecutor(0,1,4,TimeUnit.SECONDS,
  new LinkedBlockingDeque<>(1),r->new Thread(r,"andrik-auto-director"),new ThreadPoolExecutor.DiscardOldestPolicy());
 private record Pick(int generation,Uri folder,DirectorPlan.Style style){}
 private record Source(Uri uri,Film.Meta meta){}
 private record Found(List<Source> media,DirectorPlan.Plan plan,BeatGrid.Grid grid,int inspected){}
 private Pick picker;
 private CancellationSignal scanning;
 private AlertDialog progress;
 AutoDirector(Home home,MontageProject project){this.home=home;this.project=project;}
 void choose(){
  if(!available())return;
  Uri folder=home.clipFolder();
  if(!LocalMediaScan.localFolder(folder)){
   new AlertDialog.Builder(home).setTitle("Папка исходников")
    .setMessage("Выбери папку клипов в памяти телефона. Auto Director читает только видео прямо в ней, без подпапок.")
    .setPositiveButton("Выбрать папку",(d,n)->home.chooseLatestFolder(0,false)).setNegativeButton("Отмена",null).show();
   return;
  }
  var modes=DirectorPlan.Style.values();
  String[] labels=Arrays.stream(modes).map(s->s.label).toArray(String[]::new);
  new AlertDialog.Builder(home).setTitle("Auto Director · темп монтажа")
   .setItems(labels,(d,i)->pickMusic(folder,modes[i])).setNegativeButton("Отмена",null).show();
 }
 private boolean visible(){return "montage".equals(home.activePanel)&&!home.isFinishing()&&!home.isDestroyed();}
 private boolean available(){
  if(!visible())return false;
  if(scanning!=null||project.loading()||home.film.busy||home.reading||home.modelBusy()){
   project.message("Сначала заверши текущую обработку.");return false;
  }
  return home.powerReady();
 }
 private void pickMusic(Uri folder,DirectorPlan.Style style){
  if(!available())return;
  picker=new Pick(home.generation,folder,style);
  Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
   .setType("audio/*").putExtra(Intent.EXTRA_LOCAL_ONLY,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
  try{home.startActivityForResult(i,PICK);}catch(ActivityNotFoundException|SecurityException ex){picker=null;project.message("Не удалось открыть «Файлы».");}
 }
 void picked(int result,Intent data){
  Pick p=picker;picker=null;
  if(p==null||p.generation()!=home.generation||result!=android.app.Activity.RESULT_OK||data==null||!available())return;
  Uri music=data.getData();
  if(music==null||!"content".equals(music.getScheme())||!p.folder().equals(home.clipFolder()))return;
  run(p,music);
 }
 private void run(Pick p,Uri music){
  var token=new CancellationSignal();scanning=token;
  project.releasePreview();
  progress=new AlertDialog.Builder(home).setTitle("Auto Director").setMessage("Проверяю клипы и музыкальную дорожку…")
   .setNegativeButton("Отменить",(d,i)->cancel()).create();
  progress.setOnCancelListener(d->cancel());progress.show();
  worker.execute(()->{
   Found value=null;String error=null;
   try{value=inspect(p,music,token);}
   catch(OperationCanceledException ignored){}
   catch(ArgumentState ex){error=ex.getMessage();}
   catch(Exception|OutOfMemoryError ex){error="Не удалось прочитать папку или музыкальную дорожку.";}
   Found ready=value;String failure=error;
   home.runOnUiThread(()->{
    if(scanning!=token)return;
    cancel();
    if(!visible()||!p.folder().equals(home.clipFolder()))return;
    if(ready==null){project.message(failure==null?"Подбор остановлен.":failure);return;}
    offer(p,music,ready);
   });
  });
 }
 private static final class ArgumentState extends Exception {ArgumentState(String message){super(message);}}
 private Found inspect(Pick p,Uri music,CancellationSignal token)throws Exception{
  var context=home.getApplicationContext();
  var track=AudioMetadata.read(context,music);
  if(track.audioTracks()!=1||!track.sample()||track.lengthUs()<2_000_000L)
   throw new ArgumentState("Выбери читаемый трек с одной аудиодорожкой не короче двух секунд.");
  var sorted=LocalMediaScan.scan(context,p.folder(),token).entries().stream()
   .sorted(Comparator.comparing(LocalMediaScan.Entry::name,String.CASE_INSENSITIVE_ORDER).thenComparing(e->e.uri().toString())).limit(16).collect(java.util.stream.Collectors.toUnmodifiableList());
  ArrayList<Source> valid=new ArrayList<>();
  for(var entry:sorted){
   token.throwIfCanceled();
   try{
    Film.Meta m=new Film.Meta(context,entry.uri());
    if(m.ms>=900&&m.w>=2&&m.h>=2&&m.w<=4096&&m.h<=4096)valid.add(new Source(entry.uri(),m));
   }catch(Exception ignored){}
  }
  if(valid.size()<2)throw new ArgumentState("Нужно минимум два читаемых видео в выбранной папке.");
  long audioMs=track.lengthUs()/1000;
  long budget=Math.min(audioMs,p.style().span*(long)DirectorPlan.CAP+600);
  BeatGrid.Grid grid=null;
  try{
   var audio=ClipAudioQuality.accents(context,music,budget,token::isCanceled);
   grid=BeatGrid.estimate(audio.rhythm(),audio.analyzedMs());
  }catch(Exception ignored){}
  token.throwIfCanceled();
  DirectorPlan.Plan plan=DirectorPlan.choose(valid.stream().map(s->s.meta().ms).collect(java.util.stream.Collectors.toUnmodifiableList()),audioMs,p.style(),grid);
  if(plan.pieces().size()<2)throw new ArgumentState("Не хватает материала или музыки для двух фрагментов. Выбери трек подлиннее.");
  return new Found(List.copyOf(valid),plan,grid,sorted.size());
 }
 private void offer(Pick p,Uri music,Found found){
  var plan=found.plan();
  String rhythm=plan.aligned()==0?"Пульс не использован; длительность задана стилем."
   :"Пульс ≈ "+found.grid().bpm()+" BPM; границ ближе к удару: "+plan.aligned()+".";
  new AlertDialog.Builder(home).setTitle("Черновик Auto Director")
   .setMessage(p.style().label+"\n"+plan.pieces().size()+" видео · "+MontagePolicy.seconds(plan.length())+" с\nПроверено файлов: "+found.inspected()+".\n"+rhythm+
    "\nБудут использованы начала клипов, без анализа лиц или содержания. Открытый проект не изменится.")
   .setPositiveButton("Сохранить отдельный черновик",(d,i)->save(p,music,found)).setNegativeButton("Отмена",null).show();
 }
 private void save(Pick p,Uri music,Found found){
  if(!available()||p.generation()!=home.generation||!p.folder().equals(home.clipFolder()))return;
  Bundle draft=new Bundle();draft.putString("music",music.toString());draft.putInt("selected",0);draft.putInt("count",found.plan().pieces().size());
  draft.putInt("musicGain",100);draft.putInt("originalGain",100);
  if(found.grid()!=null)draft.putString("beatGrid",found.grid().encode());
  int index=0;
  for(var piece:found.plan().pieces()){
   var source=found.media().get(piece.source());var m=source.meta();
   Bundle clip=new Bundle();clip.putString("uri",source.uri().toString());clip.putLong("duration",m.ms);
   clip.putInt("width",m.w);clip.putInt("height",m.h);clip.putBoolean("audio",m.audio);
   clip.putString("from","0");clip.putString("to",MontagePolicy.seconds(piece.length()));clip.putInt("rate",100);
   draft.putBundle("clip."+index++,clip);
  }
  try{
   // A saved draft must still be readable after Android restarts.
   home.getContentResolver().takePersistableUriPermission(music,Intent.FLAG_GRANT_READ_URI_PERMISSION);
   var entry=project.storeDirectorDraft(draft);
   new AlertDialog.Builder(home).setTitle("Черновик сохранён").setMessage(entry.name()+" · доступен в «Мои проекты».")
    .setPositiveButton("Открыть черновик",(d,i)->project.openDirectorDraft(entry.id())).setNegativeButton("Остаться",null).show();
  }catch(SecurityException ex){project.message("Android не дал постоянный доступ к треку. Выбери локальный файл через «Файлы».");}
  catch(JSONException ex){project.message(ex.getMessage()==null?"Не удалось сохранить отдельный черновик.":ex.getMessage());}
 }
 boolean analyzing(){return scanning!=null&&!scanning.isCanceled();}
 void cancel(){
  if(scanning!=null){scanning.cancel();scanning=null;}
  worker.getQueue().clear();
  if(progress!=null){var d=progress;progress=null;d.dismiss();}
 }
 void close(){picker=null;cancel();worker.shutdownNow();}
}
