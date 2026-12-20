package com.andrikmetal.eyelocal;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.LinearLayout;
import android.widget.Spinner;
import androidx.media3.common.Effect;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.OverlaySettings;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.MatrixTransformation;
import androidx.media3.effect.BitmapOverlay;
import androidx.media3.effect.OverlayEffect;
import androidx.media3.effect.StaticOverlaySettings;
import androidx.media3.effect.Presentation;
import androidx.media3.transformer.Composition;
import androidx.media3.transformer.EditedMediaItem;
import androidx.media3.transformer.Effects;
import androidx.media3.transformer.ExportException;
import androidx.media3.transformer.ExportResult;
import androidx.media3.transformer.Transformer;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Import photographs as ordinary project clips. Runs only after an Android picker selection. */
@UnstableApi
final class StudioPhotos {
 static final int PICK=158;
 private static final long FREE_FLOOR=128L*1024*1024, RETAINED_MAX=256L*1024*1024;
 private static final long TIMEOUT_MS=100_000;
 private static final int MAX_RETAINED=120;
 private final Home home;
 private final MontageProject project;
 private final Handler ui=new Handler(Looper.getMainLooper());
 private final ExecutorService decode=Executors.newSingleThreadExecutor();
 private Choice request;
 private Job active;
 private static final class Job {
  final Choice choice;
  final List<Uri> photos;
  final ArrayList<Uri> successful=new ArrayList<>();
  final ArrayList<File> committed=new ArrayList<>();
  final File directory;
  volatile boolean cancelled;
  int index, failed;
  Transformer transform;
  AlertDialog progress;
  Runnable timeout;
  File jpeg, partial;
  Bitmap front;
  Job(Choice choice,List<Uri> photos,File directory){this.choice=choice;this.photos=photos;this.directory=directory;}
 }
 private record Choice(int generation,int seconds,int motion,boolean collage){}
 private record Ready(File jpeg,StudioPhotoPolicy.Size dimensions,Bitmap front){}
 StudioPhotos(Home home,MontageProject project){this.home=home;this.project=project;}
 boolean busy(){return active!=null;}
 void choose(){
  if(!mayStart())return;
  var choices=new String[]{"Статичный кадр","Плавное приближение","Плавное отдаление","Двухслойное движение · 2D"};
  LinearLayout box=MontageUi.column(home);box.setPadding(Home.px(home,16),Home.px(home,8),Home.px(home,16),0);
  MontageUi.label(box,"Фотографии станут редактируемыми клипами. Создаю копии внутри студии, исходники не меняются.",14,MontageUi.SUB);
  Spinner layout=project.choice(box,"Вид",new String[]{"Отдельные фотоклипы","Коллаж 16:9 · один клип"});
  MontageUi.label(box,"Коллаж: 2–4 фото, заполняют плитки с обрезкой по центру. Двухслойное движение имитирует параллакс, не определяет глубину.",14,MontageUi.SUB);
  Spinner duration=project.choice(box,"Длительность одного клипа",new String[]{"2 с","4 с","6 с","10 с"});
  duration.setSelection(1);
  Spinner motion=project.choice(box,"Движение кадра",choices);
  layout.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
   @Override public void onNothingSelected(android.widget.AdapterView<?> v){}
   @Override public void onItemSelected(android.widget.AdapterView<?> v,android.view.View item,int position,long id){
    if(position==1&&motion.getSelectedItemPosition()==0)motion.setSelection(1);
   }
  });
  new AlertDialog.Builder(home).setTitle("Добавить фото").setView(box).setNegativeButton("Отмена",null)
   .setPositiveButton("Выбрать фотографии",(d,n)->pick(new Choice(home.generation,
    StudioPhotoPolicy.DURATIONS_SECONDS[duration.getSelectedItemPosition()],motion.getSelectedItemPosition(),
    layout.getSelectedItemPosition()==1))).show();
 }
 private boolean alive(){return !home.isFinishing()&&!home.isDestroyed();}
 private boolean mayStart(){
  if(!alive()||!"montage".equals(home.activePanel))return false;
  if(active!=null||project.loading()||project.director.analyzing()||home.film.busy||home.reading||home.modelBusy()){
   project.message("Сначала заверши обработку.");return false;
  }
  if(project.slots()==0){project.message("В проекте уже 12 клипов.");return false;}
  return home.powerReady();
 }
 private void pick(Choice choice){
  if(!mayStart())return;
  request=choice;
  Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
   .setType("image/*").putExtra(Intent.EXTRA_LOCAL_ONLY,true).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,choice.collage()||project.slots()>1)
   .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
  try{home.startActivityForResult(intent,PICK);}
  catch(RuntimeException failure){request=null;project.message("Не удалось открыть «Файлы».");}
 }
 void picked(int result,Intent data){
  Choice choice=request;request=null;
  if(choice==null||result!=Activity.RESULT_OK||data==null||home.generation!=choice.generation()||!mayStart())return;
  if((data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION)==0){project.message("Нет доступа к фотографиям.");return;}
  List<Uri> input=new ArrayList<>();
  if(data.getClipData()!=null){
   int n=data.getClipData().getItemCount();
   if(!StudioPhotoPolicy.validSelection(n,project.slots(),choice.collage())){selectionProblem(choice);return;}
   for(int i=0;i<n;i++)input.add(data.getClipData().getItemAt(i).getUri());
  }else if(data.getData()!=null)input.add(data.getData());
  if(!StudioPhotoPolicy.validSelection(input.size(),project.slots(),choice.collage())){selectionProblem(choice);return;}
  if(input.stream().anyMatch(uri->uri==null||!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()))){
   project.message("Выбери локальные фотографии через «Файлы».");return;
  }
  int outputCount=choice.collage()?1:input.size();
  if(!StudioPhotoPolicy.fitsTimeline(length(),outputCount,choice.seconds())){
   project.message("С фото проект станет длиннее 10 минут. Уменьши длительность или число фотографий.");return;
  }
  File directory=StudioPhotoProvider.root(home.getApplicationContext());
  if(!directory.isDirectory()&&!directory.mkdirs()){project.message("Не удалось открыть хранилище фото.");return;}
  File[] files=directory.listFiles();
  long sum=0;int count=0;
  if(files==null){project.message("Не удалось проверить место для фото.");return;}
  for(File f:files){
   if(f.getName().matches("[a-f0-9]{32}\\.part")&&f.lastModified()+86_400_000L<System.currentTimeMillis())remove(f);
   else if(f.isFile()){sum+=f.length();count++;}
  }
  if(directory.getUsableSpace()<FREE_FLOOR||count+outputCount>MAX_RETAINED||sum>=RETAINED_MAX){
   project.message("Лимит локальных копий фото или мало места. Новые файлы не созданы.");return;
  }
  project.releasePreview();
  Job job=new Job(choice,List.copyOf(input),directory);
  active=job;
  job.progress=new AlertDialog.Builder(home).setTitle("Импорт фотографий").setMessage("Подготавливаю фото…")
   .setNegativeButton("Отменить",(dialog,n)->cancel()).create();
  job.progress.setOnCancelListener(d->cancel());job.progress.show();
  next(job);
 }
 private void selectionProblem(Choice choice){
  project.message(choice.collage()?"Для коллажа выбери от 2 до 4 фотографий.":"Выбери до "+Math.min(StudioPhotoPolicy.MAX_AVAILABLE_COUNT,project.slots())+" фото.");
 }
 private void next(Job job){
  if(!valid(job)){if(active==job)cancel();return;}
  if(job.index>=job.photos.size()){
   active=null;dismiss(job);
   List<Uri> out=List.copyOf(job.successful);
   if(out.isEmpty()){project.message(job.choice.collage()?"Не удалось собрать коллаж. Проверь каждое фото или выбери JPEG/PNG.":"Не удалось подготовить ни одной фотографии. Попробуй JPEG или PNG.");return;}
   if(out.size()>project.slots()||!StudioPhotoPolicy.fitsTimeline(length(),out.size(),job.choice.seconds())||project.loading()||home.film.busy){
    for(File f:job.committed)remove(f);
    project.message("Состав проекта изменился. Выбери фотографии снова.");return;
   }
   project.addFiles(out,false,home.generation);
   if(job.failed>0)home.msg("Подготовлено "+out.size()+" из "+job.photos.size()+" фото.");
   return;
  }
  Uri photo=job.choice.collage()?null:job.photos.get(job.index++);
  if(job.choice.collage())job.index=job.photos.size(); // Exactly one encoder job for the whole grid.
  job.progress.setMessage(job.choice.collage()?"Собираю один коллаж из "+job.photos.size()+" фото…":
   "Подготавливаю фото "+job.index+" из "+job.photos.size()+"…");
  job.timeout=()->{if(active==job){cancel();project.message("Импорт фото остановлен: превышено время обработки.");}};
  ui.postDelayed(job.timeout,TIMEOUT_MS);
  decode.execute(()->{
   Ready ready=null;
   try{ready=job.choice.collage()?prepareCollage(job):prepare(job,photo);}
   catch(IOException|RuntimeException|OutOfMemoryError ignored){}
   Ready answer=ready;
   ui.post(()->{
    if(!valid(job)){if(answer!=null)dispose(answer);if(active==job)cancel();return;}
    if(answer==null){failed(job);return;}
    encode(job,answer);
   });
  });
 }
 private Ready prepare(Job job,Uri source)throws IOException{
  check(job);
  var app=home.getApplicationContext();
  File jpeg=File.createTempFile("photo-", ".jpg",app.getCacheDir());
  Bitmap decoded=null,opaque=null,front=null;
  boolean keep=false;
  try{
   decoded=decode(source);
   check(job);
   // ImageDecoder applies EXIF orientation. Matte alpha on black and strip source metadata.
   var input=StudioPhotoPolicy.dimensions(decoded.getWidth(),decoded.getHeight());
   var size=new StudioPhotoPolicy.Size(Math.max(128,input.width()),Math.max(128,input.height()));
   opaque=Bitmap.createBitmap(size.width(),size.height(),Bitmap.Config.ARGB_8888);
   Canvas canvas=new Canvas(opaque);canvas.drawColor(Color.BLACK);
   int x=(size.width()-input.width())/2,y=(size.height()-input.height())/2;
   canvas.drawBitmap(decoded,null,new android.graphics.Rect(x,y,x+input.width(),y+input.height()),null);
   writeJpeg(opaque,jpeg);
   if(job.choice.motion()==3)front=frame(opaque);
   check(job);keep=true;
   return new Ready(jpeg,size,front);
  }finally{
   if(decoded!=null)decoded.recycle();
   if(opaque!=null)opaque.recycle();
   if(!keep){remove(jpeg);release(front);}
  }
 }
 private Bitmap decode(Uri source)throws IOException{
  return ImageDecoder.decodeBitmap(ImageDecoder.createSource(home.getApplicationContext().getContentResolver(),source),(decoder,info,ignored)->{
   var s=StudioPhotoPolicy.dimensions(info.getSize().getWidth(),info.getSize().getHeight());
   decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);decoder.setTargetSize(s.width(),s.height());
  });
 }
 private static void writeJpeg(Bitmap photo,File jpeg)throws IOException{
  try(FileOutputStream file=new FileOutputStream(jpeg)){
   if(!photo.compress(Bitmap.CompressFormat.JPEG,93,file))throw new IOException("Unable to normalize photo");
  }
 }
 private Ready prepareCollage(Job job)throws IOException{
  check(job);
  var tiles=StudioPhotoPolicy.tiles(job.photos.size());
  var size=new StudioPhotoPolicy.Size(StudioPhotoPolicy.COLLAGE_WIDTH,StudioPhotoPolicy.COLLAGE_HEIGHT);
  File jpeg=File.createTempFile("photo-grid-", ".jpg",home.getApplicationContext().getCacheDir());
  Bitmap panel=null,front=null;
  boolean keep=false;
  try{
   panel=Bitmap.createBitmap(size.width(),size.height(),Bitmap.Config.ARGB_8888);
   Canvas canvas=new Canvas(panel);canvas.drawColor(0xff081620);
   Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
   for(int i=0;i<tiles.length;i++){
    check(job);
    Bitmap photo=decode(job.photos.get(i));
    try{
     check(job);
     var t=tiles[i];
     RectF target=new RectF(t.left(),t.top(),t.right(),t.bottom());
     var old=canvas.save();
     try{
      Path round=new Path();round.addRoundRect(target,9f,9f,Path.Direction.CW);
      canvas.clipPath(round);
      // Tile order is the picker's order; fill without stretching.
      float scale=Math.max(target.width()/photo.getWidth(),target.height()/photo.getHeight());
      float halfW=.5f*photo.getWidth()*scale,halfH=.5f*photo.getHeight()*scale;
      canvas.drawBitmap(photo,null,new RectF(target.centerX()-halfW,target.centerY()-halfH,
       target.centerX()+halfW,target.centerY()+halfH),ink);
     }finally{canvas.restoreToCount(old);}
    }finally{photo.recycle();}
   }
   ink.setColor(0xff65dace);canvas.drawRoundRect(568,703,712,707,2,2,ink);
   writeJpeg(panel,jpeg);
   if(job.choice.motion()==3)front=frame(panel);
   check(job);keep=true;
   return new Ready(jpeg,size,front);
  }finally{release(panel);if(!keep){remove(jpeg);release(front);}}
 }
 private static Bitmap frame(Bitmap photo){
  int w=photo.getWidth(),h=photo.getHeight(),line=Math.max(2,Math.min(w,h)/90);
  Bitmap out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
  Canvas canvas=new Canvas(out);float radius=Math.max(8,Math.min(w,h)/23f);
  Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);ink.setColor(0xff72dfd2);
  canvas.drawRoundRect(0,0,w,h,radius,radius,ink);
  RectF inner=new RectF(line,line,w-line,h-line);
  Path clip=new Path();clip.addRoundRect(inner,radius-line,radius-line,Path.Direction.CW);
  canvas.clipPath(clip);canvas.drawBitmap(photo,null,inner,ink);return out;
 }
 private void encode(Job job,Ready ready){
  job.jpeg=ready.jpeg();job.front=ready.front();
  String id=UUID.randomUUID().toString().replace("-","");
  job.partial=new File(job.directory,id+".part");
  long endUs=job.choice.seconds()*1_000_000L;
  long endMs=job.choice.seconds()*1000L;
  MediaItem item=new MediaItem.Builder().setUri(Uri.fromFile(job.jpeg)).setMimeType(MimeTypes.IMAGE_JPEG).setImageDurationMs(endMs).build();
  List<Effect> filters=new ArrayList<>();
  if(job.choice.motion()==3){
   filters.add(new PhotoRear(endUs));
   filters.add(new OverlayEffect(List.of(new PhotoFront(job.front,endUs))));
  }else if(job.choice.motion()>0)filters.add(new PhotoPush(endUs,job.choice.motion()==1));
  filters.add(Presentation.createForWidthAndHeight(ready.dimensions().width(),ready.dimensions().height(),Presentation.LAYOUT_SCALE_TO_FIT));
  EditedMediaItem input=new EditedMediaItem.Builder(item).setDurationUs(endUs)
   .setFrameRate(StudioPhotoPolicy.FPS).setEffects(new Effects(List.of(),filters)).build();
  try{
   job.transform=new Transformer.Builder(home.getApplicationContext()).setVideoMimeType(MimeTypes.VIDEO_H264)
    .addListener(new Transformer.Listener(){
     @Override public void onCompleted(Composition c,ExportResult r){
      if(!valid(job)){if(active==job)cancel();return;}
      File finalClip=new File(job.directory,id+".mp4");
      if(job.partial.length()<=0||!room(job.directory)||!job.partial.renameTo(finalClip)){failed(job);return;}
      job.transform=null;
      job.committed.add(finalClip);job.successful.add(StudioPhotoProvider.uri(home,id+".mp4"));
      clearFrame(job);next(job);
     }
     @Override public void onError(Composition c,ExportResult r,ExportException failure){
      if(valid(job))failed(job);else if(active==job)cancel();
     }
    }).build();
   job.transform.start(input,job.partial.getAbsolutePath());
  }catch(RuntimeException|OutOfMemoryError failure){failed(job);}
 }
 private static boolean room(File root){
  File[] files=root.listFiles();
  if(files==null||files.length>MAX_RETAINED||root.getUsableSpace()<FREE_FLOOR)return false;
  long size=0;
  for(File f:files){size+=f.length();if(size>RETAINED_MAX)return false;}
  return true;
 }
 private static final class PhotoPush implements MatrixTransformation{
  private final long endUs;
  private final boolean inward;
  private final Matrix matrix=new Matrix();
  PhotoPush(long endUs,boolean inward){this.endUs=endUs;this.inward=inward;}
  @Override public Matrix getMatrix(long timeUs){
   float zoom=StudioPhotoPolicy.zoom(timeUs,endUs,inward);matrix.setScale(zoom,zoom);return matrix;
  }
 }
 private static final class PhotoRear implements MatrixTransformation{
  private final long endUs;
  private final Matrix matrix=new Matrix();
  PhotoRear(long endUs){this.endUs=endUs;}
  @Override public Matrix getMatrix(long timeUs){
   var p=StudioPhotoPolicy.layers(timeUs,endUs);
   matrix.setValues(new float[]{p.rearScale(),0f,p.rearX(),0f,p.rearScale(),0f,0f,0f,1f});
   return matrix;
  }
 }
 private static final class PhotoFront extends BitmapOverlay{
  private final Bitmap texture;
  private final long endUs;
  PhotoFront(Bitmap texture,long endUs){this.texture=texture;this.endUs=endUs;}
  @Override public Bitmap getBitmap(long timeUs){return texture;}
  @Override public OverlaySettings getOverlaySettings(long timeUs){
   var p=StudioPhotoPolicy.layers(timeUs,endUs);
   return new StaticOverlaySettings.Builder().setBackgroundFrameAnchor(p.frontX(),p.frontY())
    .setScale(p.frontScale(),p.frontScale()).build();
  }
 }
 private long length(){
  var draft=project.save();long total=0;
  try{
   for(int i=0;i<draft.getInt("count");i++){
    var clip=draft.getBundle("clip."+i);
    if(clip==null)return -1;
    long start=MontagePolicy.milliseconds(clip.getString("from")),end=MontagePolicy.milliseconds(clip.getString("to"));
    total+=ClipRatePolicy.duration(end-start,clip.getInt("rate",100));
   }
   return total;
  }catch(IllegalArgumentException ex){return -1;}
 }
 private boolean valid(Job job){return active==job&&!job.cancelled&&alive()&&"montage".equals(home.activePanel)&&home.generation==job.choice.generation();}
 private static void check(Job job)throws IOException{if(job.cancelled||Thread.currentThread().isInterrupted())throw new IOException("Cancelled");}
 private static void release(Bitmap b){if(b!=null&&!b.isRecycled())b.recycle();}
 private static void dispose(Ready ready){remove(ready.jpeg());release(ready.front());}
 private static void remove(File file){if(file!=null)file.delete();}
 private void failed(Job job){job.failed++;stopCodec(job);clearFrame(job);next(job);}
 private static void stopCodec(Job job){
  Transformer t=job.transform;job.transform=null;
  if(t!=null)try{t.cancel();}catch(RuntimeException ignored){}
 }
 private void clearFrame(Job job){
  if(job.timeout!=null){ui.removeCallbacks(job.timeout);job.timeout=null;}
  remove(job.jpeg);job.jpeg=null;remove(job.partial);job.partial=null;release(job.front);job.front=null;
 }
 private static void dismiss(Job job){if(job.progress!=null){job.progress.dismiss();job.progress=null;}}
 void cancel(){
  request=null;Job job=active;active=null;
  if(job==null)return;
  job.cancelled=true;
  stopCodec(job);
  clearFrame(job);
  for(File f:job.committed)remove(f);
  dismiss(job);
 }
 void close(){cancel();decode.shutdownNow();}
}
