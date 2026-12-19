package com.andrikmetal.eyelocal;

import android.app.Activity;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorSpace;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Bundle;
import android.os.BatteryManager;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/** Local, explicitly selected still-image conversion to a new JPEG. */
public final class JpegTool extends Activity {
 static final int PICK=48, MAX_SIDE=4096, QUALITY=92;
 static final long MAX_OUTPUT_PIXELS=8_000_000L, MAX_INPUT_PIXELS=64_000_000L, MAX_BYTES=48L*1024*1024;
 private static final int MAX_BATCH=JpegBatchPolicy.LIMIT;
 private List<Uri> inputs=List.of();
 private TextView status;
 private Button pick, convert;
 private Batch running;

 static int[] jpegSize(int w,int h) {
  if(w<=0||h<=0||w>32768||h>32768||(long)w*h>MAX_INPUT_PIXELS)throw new IllegalArgumentException("dimensions");
  double scale=Math.min(1d,Math.min((double)MAX_SIDE/Math.max(w,h),Math.sqrt((double)MAX_OUTPUT_PIXELS/((long)w*h))));
  return new int[]{Math.max(1,(int)Math.floor(w*scale)),Math.max(1,(int)Math.floor(h*scale))};
 }
 static boolean allowedSource(Uri uri){
  return uri!=null&&uri.getEncodedQuery()==null&&uri.getEncodedFragment()==null&&allowedSource(uri.getScheme(),uri.getAuthority(),uri.getPath());
 }
 static boolean allowedSource(String scheme,String authority,String path){
  if(!"content".equals(scheme)||path==null)return false;
  // MediaStore also has picker URIs with cloud-backed variants; allow only local image rows.
  if("media".equals(authority))return path.matches("/(?:external|external_primary|internal|[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4})/images/media/[0-9]+");
  // These platform document providers expose device storage, downloaded files and media rows.
  return path.startsWith("/document/")&&("com.android.providers.media.documents".equals(authority)
      ||"com.android.providers.downloads.documents".equals(authority)
      ||"com.android.externalstorage.documents".equals(authority));
 }

 @Override public void onCreate(Bundle state){
  super.onCreate(state);
  android.widget.ScrollView scroll=new android.widget.ScrollView(this);
  scroll.setFillViewport(true);scroll.setBackground(new android.graphics.drawable.GradientDrawable(
   android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{0xff0a2b3d,Home.PAGE,0xff050e1a}));
  scroll.setOnApplyWindowInsetsListener((v,insets)->{
   android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());
   v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;
  });
  LinearLayout column=new LinearLayout(this);column.setOrientation(LinearLayout.VERTICAL);
  int pad=Home.px(this,16);column.setPadding(pad,pad,pad,pad);
  TextView brand=new TextView(this);brand.setText("ANDRIK / MOBILE");brand.setTextSize(12);brand.setTextColor(Home.ACCENT);
  brand.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);brand.setLetterSpacing(.10f);column.addView(brand);
  TextView title=new TextView(this);title.setText("Фото → JPG");title.setTextSize(20);title.setTextColor(android.graphics.Color.WHITE);
  title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);title.setAccessibilityHeading(true);
  title.setPadding(0,pad,0,pad);column.addView(title);
  status=new TextView(this);status.setTextSize(14);status.setTextColor(Home.SUBTLE);
  status.setBackground(Home.bg(this,Home.CARD));status.setPadding(pad,pad,pad,pad);column.addView(status);
  pick=Home.button(this,"Выбрать до 12 фото",Home.CARD,this::choose);
  convert=Home.button(this,"Создать копии JPG",Home.MAIN_ACTION,()->{if(running!=null)cancel();else begin();});
  for(Button b:new Button[]{pick,convert,Home.button(this,"Назад",Home.CARD,this::finish)}){
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=Home.px(this,8);column.addView(b,lp);
  }
  scroll.addView(column);setContentView(scroll);scroll.requestApplyInsets();
  if(state!=null){
   var restored=state.getParcelableArrayList("selected",Uri.class);
   if(restored!=null&&restored.size()<=MAX_BATCH&&restored.stream().allMatch(JpegTool::allowedSource))
    inputs=List.copyOf(new LinkedHashSet<>(restored));
  }
  selected();
 }
 @Override protected void onSaveInstanceState(Bundle out){
  super.onSaveInstanceState(out);
  if(!inputs.isEmpty()&&running==null)out.putParcelableArrayList("selected",new java.util.ArrayList<>(inputs));
 }
 private void selected(){
  status.setText(inputs.isEmpty()
   ?"Выбери от 1 до 12 локальных фото. Оригиналы останутся без изменений."
   :"Выбрано фото: "+inputs.size()+". Копии будут в Pictures/ANDRIK; метаданные исходников (включая GPS) не переносятся.");
  convert.setEnabled(!inputs.isEmpty());
 }
 private void choose(){
  try{
   Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*")
    .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true)
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
   startActivityForResult(i,PICK);
  }catch(Exception e){status.setText("Системный выбор файлов недоступен.");}
 }
 @Override protected void onActivityResult(int code,int result,Intent data){
  super.onActivityResult(code,result,data);
  if(code!=PICK||result!=RESULT_OK||data==null||running!=null)return;
  ClipData clips=data.getClipData();
  int n=clips==null?1:clips.getItemCount();
  if(!JpegBatchPolicy.validSize(n)){status.setText("Выбери не больше "+MAX_BATCH+" фотографий за раз. Предыдущий выбор не изменён.");return;}
  if((data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION)==0){status.setText("Android не разрешил чтение выбранных фото.");return;}
  var selection=new java.util.ArrayList<Uri>(n);
  for(int i=0;i<n;i++)selection.add(clips==null?data.getData():clips.getItemAt(i).getUri());
  try{inputs=JpegBatchPolicy.accept(selection,JpegTool::allowedSource);selected();}
  catch(IllegalArgumentException e){status.setText("Облачные и неизвестные источники не принимаются. Предыдущий выбор не изменён.");}
 }
 private String pauseWarning(){
  var battery=getSystemService(BatteryManager.class);
  var power=getSystemService(PowerManager.class);
  Intent status=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
  return Brain.limit(battery==null?-1:battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY),
    status==null?0:status.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,0),power==null?0:power.getCurrentThermalStatus());
 }
 private void begin(){
  if(inputs.isEmpty()||running!=null)return;
  final Batch batch=new Batch(inputs);running=batch;
  pick.setEnabled(false);convert.setText("Остановить");
  status.setText("Создаю JPG…");
  new Thread(()->{
   int saved=0, failed=0;String last="",pause="";
   for(int i=0;i<batch.sources.size();i++){
    if(batch.canceled.get())break;
    pause=pauseWarning();if(!pause.isEmpty())break;
    Job job=new Job(batch.sources.get(i));batch.current=job;
    if(batch.canceled.get()){job.state.compareAndSet(Job.RUNNING,Job.CANCELED);break;}
    final int index=i+1;
    runOnUiThread(()->{if(running==batch&&!batch.canceled.get()&&!isDestroyed()&&!isFinishing())
      status.setText("Обрабатываю "+index+" из "+batch.sources.size()+"…");});
    last=run(job);
    if(job.saved)saved++;else if(!batch.canceled.get())failed++;
    batch.current=null;
   }
   String text=batch.sources.size()==1&&!batch.canceled.get()&&pause.isEmpty()?last:
    (batch.canceled.get()?"Остановлено. ":pause.isEmpty()?"Готово. ":pause+" ")+"Сохранено в Pictures/ANDRIK: "+saved+
    (failed>0?", не удалось обработать: "+failed:"")+". Оригиналы не изменены.";
   runOnUiThread(()->{
    if(running!=batch||isDestroyed()||isFinishing())return;
    running=null;pick.setEnabled(true);convert.setEnabled(true);convert.setText("Создать копии JPG");
    status.setText(text);
   });
  },"andrik-local-jpeg-batch").start();
 }
 private static final class Batch{
  final List<Uri> sources;
  final AtomicBoolean canceled=new AtomicBoolean();
  volatile Job current;
  Batch(List<Uri> sources){this.sources=List.copyOf(sources);}
  void stop(){canceled.set(true);Job job=current;if(job!=null)job.state.compareAndSet(Job.RUNNING,Job.CANCELED);}
 }
 private void cancel(){
  if(running!=null){running.stop();convert.setEnabled(false);status.setText("Останавливаю… Готовые копии останутся.");}
 }
 @Override protected void onDestroy(){
  if(running!=null)running.stop();
  super.onDestroy();
 }
 private static final class Job {
  static final int RUNNING=0,CANCELED=1,PUBLISHING=2;
  final Uri source;
  boolean saved;
  final AtomicInteger state=new AtomicInteger(RUNNING);
  Job(Uri source){this.source=source;}
  void check()throws IOException{if(state.get()==CANCELED)throw new IOException("canceled");}
 }
 private String run(Job j){
  ContentResolver cr=getContentResolver();
  Uri pending=null;File temporary=null;Bitmap decoded=null,flattened=null;
  try{
   if(getCacheDir().getUsableSpace()<96L*1024*1024)return "Нужно хотя бы 96 МБ свободного места для временной обработки.";
   temporary=File.createTempFile("jpeg-local-",".img",getCacheDir());
   try(InputStream src=cr.openInputStream(j.source);OutputStream copy=new FileOutputStream(temporary)){
    if(src==null)throw new IOException("source");
    byte[] buffer=new byte[128*1024];long total=0;int n;
    while((n=src.read(buffer))!=-1){j.check();total+=n;if(total>MAX_BYTES)return "Файл больше 48 МБ. Выбери фото меньшего размера.";copy.write(buffer,0,n);}
    if(total==0)throw new IOException("empty");
   }
   j.check();
   decoded=ImageDecoder.decodeBitmap(ImageDecoder.createSource(temporary),(d,info,source)->{
    if(info.isAnimated())throw new IllegalArgumentException("animated");
    int[] dims=jpegSize(info.getSize().getWidth(),info.getSize().getHeight());
    d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
    d.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));
    d.setTargetSize(dims[0],dims[1]);
    d.setOnPartialImageListener(error->false);
   });
   j.check();
   int width=decoded.getWidth(),height=decoded.getHeight();
   if(width>MAX_SIDE||height>MAX_SIDE||(long)width*height>MAX_OUTPUT_PIXELS)throw new IOException("decode limits");
   Bitmap jpeg=decoded;
   if(decoded.hasAlpha()){
    flattened=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
    Canvas c=new Canvas(flattened);c.drawColor(Color.WHITE);c.drawBitmap(decoded,0,0,null);
    flattened.setHasAlpha(false);jpeg=flattened;
   }
   j.check();
   String name="ANDRIK_JPG_"+UUID.randomUUID()+".jpg";
   ContentValues entry=new ContentValues();
   entry.put(MediaStore.Images.Media.DISPLAY_NAME,name);
   entry.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");
   entry.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/ANDRIK");
   entry.put(MediaStore.Images.Media.IS_PENDING,1);
   pending=cr.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),entry);
   if(pending==null)throw new IOException("output");
   try(OutputStream out=cr.openOutputStream(pending,"w")){
    if(out==null||!jpeg.compress(Bitmap.CompressFormat.JPEG,QUALITY,out))throw new IOException("compress");
    out.flush();
   }
   BitmapFactory.Options measured=new BitmapFactory.Options();
   measured.inJustDecodeBounds=true;
   try(InputStream checked=cr.openInputStream(pending)){
    if(checked==null)throw new IOException("verify output");
    BitmapFactory.decodeStream(checked,null,measured);
   }
   if(measured.outWidth!=width||measured.outHeight!=height||!"image/jpeg".equals(measured.outMimeType))
    throw new IOException("invalid output");
   if(!j.state.compareAndSet(Job.RUNNING,Job.PUBLISHING))throw new IOException("canceled");
   ContentValues ready=new ContentValues();ready.put(MediaStore.Images.Media.IS_PENDING,0);
   if(cr.update(pending,ready,null,null)!=1)throw new IOException("publish");
   pending=null;j.saved=true;
   return "Готово: Pictures/ANDRIK/"+name+" · "+width+" × "+height+". Исходное фото не изменено.";
  }catch(IllegalArgumentException e){return "Не подходит: выбери неподвижное фото в поддерживаемом формате, не больше 64 Мп.";
  }catch(IOException|RuntimeException e){return j.state.get()==Job.CANCELED?"Остановлено. Исходное фото не изменено.":"Не удалось создать JPG. Проверь файл и свободное место.";
  }catch(OutOfMemoryError e){return "Не хватило памяти. Выбери фото меньшего размера.";
  }finally{
   if(pending!=null)try{cr.delete(pending,null,null);}catch(RuntimeException ignored){}
   if(flattened!=null)flattened.recycle();
   if(decoded!=null)decoded.recycle();
   if(temporary!=null)temporary.delete();
  }
 }
}
