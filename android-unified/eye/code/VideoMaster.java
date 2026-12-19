package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.CancellationSignal;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;

/** Technical tools for one video; project editing belongs to the Montage panel. */
final class VideoMaster extends LinearLayout {
 static final int PICK=151;
 final Home home;
 final TextView label;
 final ArrayList<Button> tools=new ArrayList<>();
 Uri input,output;
 Film.Meta meta;
 long comparisonRawStart;
 int generation;
 AlertDialog playback;
 CancellationSignal checking;

 VideoMaster(Home h){
  super(h);home=h;setOrientation(VERTICAL);
  label=caption("Выбери исходник для просмотра или технической обработки.");
  button("Выбрать исходник",Home.MAIN_ACTION,this::pick,false);
  button("Открыть последнее готовое видео",Home.CARD,home::play,false);
  button("Проверить фрагмент",Home.CARD,this::fragment,true);
  button("Размыть область",Home.CARD,this::blur,true);
  button("Цвет по таймкодам",Home.CARD,this::color,true);
  button("Сдвинуть видео относительно звука",Home.CARD,this::sync,true);
  button("Сравнить до и после",Home.CARD,this::compare,true);
  button("Экспорт Мастер HQ",Home.CARD,this::hq,true);
  button("Анализ технических дефектов",Home.CARD,this::diagnose,true);
  refresh();
 }
 TextView caption(String s){
  TextView t=new TextView(home);t.setText(s);t.setTextColor(Home.SUBTLE);t.setTextSize(14);
  t.setPadding(0,px(6),0,px(12));addView(t);return t;
 }
 void button(String t,int c,Runnable run,boolean needsInput){
  Button b=Home.button(home,t,c,run);
  LayoutParams lp=new LayoutParams(-1,-2);lp.bottomMargin=px(8);addView(b,lp);
  if(needsInput)tools.add(b);
 }
 void refresh(){
  for(Button b:tools){b.setEnabled(meta!=null);b.setAlpha(meta==null?.55f:1f);}
 }
 int px(int d){return Home.px(home,d);}
 boolean valid(){return !home.isDestroyed()&&!home.isFinishing();}
 void pick(){
  if(home.film.busy){home.msg("Дождись завершения текущего задания.");return;}
  Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
   .setType("video/*").putExtra(Intent.EXTRA_LOCAL_ONLY,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
  try{home.startActivityForResult(i,PICK);}catch(ActivityNotFoundException e){home.msg("Системный выбор файла недоступен.");}
 }
 void open(Uri uri){
  if(uri==null||!"content".equals(uri.getScheme()))return;
  releasePreview();
  int request=++generation;
  label.setText("Читаю исходник…");
  input=null;output=null;meta=null;refresh();
  new Thread(()->{
   try{
    Film.Meta got=new Film.Meta(home,uri);
    home.runOnUiThread(()->{
     if(!valid()||request!=generation)return;
     input=uri;meta=got;label.setText(got.toString());refresh();
    });
   }catch(Exception e){home.runOnUiThread(()->{if(valid()&&request==generation)label.setText("Этот файл не удалось открыть. Выбери другое локальное видео.");});}
  },"eye-master-open").start();
 }
 void releasePreview(){
  if(playback!=null){playback.dismiss();playback=null;}
 }
 LinearLayout fields(){
  LinearLayout box=new LinearLayout(home);box.setOrientation(VERTICAL);
  box.setPadding(px(22),px(6),px(22),px(10));box.setFocusableInTouchMode(true);return box;
 }
 void note(LinearLayout box,String s){
  TextView t=new TextView(home);t.setText(s);t.setTextSize(14);t.setPadding(0,px(3),0,px(6));box.addView(t);
 }
 EditText seconds(LinearLayout box,String title,String value,boolean signed){
  note(box,title);
  EditText e=new EditText(home);e.setSingleLine(true);e.setContentDescription(title);
  e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL|
   (signed?android.text.InputType.TYPE_NUMBER_FLAG_SIGNED:0));
  e.setText(value);box.addView(e);return e;
 }
 interface Apply{boolean run();}
 void form(String title,LinearLayout content,String action,Apply onOk){
  TextView error=new TextView(home);error.setTextColor(0xffdf765f);error.setPadding(0,px(6),0,0);content.addView(error);
  ScrollView scroll=new ScrollView(home);scroll.setFillViewport(false);scroll.addView(content);
  AlertDialog d=new AlertDialog.Builder(home).setTitle(title).setView(scroll).setNegativeButton("Отмена",null).setPositiveButton(action,null).create();
  d.show();
  if(d.getWindow()!=null)d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
  content.requestFocus();
  d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   try{if(onOk.run())d.dismiss();}catch(IllegalArgumentException ex){error.setText(ex.getMessage());}
  });
 }
 void fragment(){
  if(meta==null)return;
  LinearLayout box=fields();note(box,"Просмотр без экспорта. Можно выбрать весь ролик или короткий отрезок.");
  EditText a=seconds(box,"От, с","0",false),b=seconds(box,"До, с",MasterPolicy.seconds(Math.min(meta.ms,10000)),false);
  form("Проверить фрагмент",box,"Смотреть",()->{
   MasterPolicy.Window w=MasterPolicy.range(meta.ms,a.getText().toString(),b.getText().toString());
   play("Проверка фрагмента",input,null,w.start(),w.end(),0);
   return true;
  });
 }
 void color(){
  if(meta==null)return;
  LinearLayout box=fields();note(box,"Коррекция действует только в выбранном интервале. Размер кадра не изменится.");
  EditText a=seconds(box,"От, с","0",false),b=seconds(box,"До, с",MasterPolicy.seconds(meta.ms),false);
  RadioGroup options=new RadioGroup(home);
  String[] names={"Светлее","Контрастнее","Теплее"};
  for(int j=0;j<names.length;j++){
   RadioButton item=new RadioButton(home);item.setId(200+j);item.setText(names[j]);item.setMinHeight(px(48));options.addView(item);
  }
  options.check(200);box.addView(options);
  form("Цвет по таймкодам",box,"Экспорт копии",()->render(null,MasterPolicy.range(meta.ms,a.getText().toString(),b.getText().toString()),options.getCheckedRadioButtonId()-199,0,false));
 }
 void sync(){
  if(meta==null)return;
  if(!meta.audio){home.msg("В исходнике нет звуковой дорожки.");return;}
  LinearLayout box=fields();
  note(box,"Плюс задерживает видео, минус сдвигает его раньше. На краях останется только общая часть видео и звука. Исходник не меняется.");
  EditText value=seconds(box,"Сдвиг видео, от −2 до +2 с","0,100",true);
  form("Сдвиг видео",box,"Экспорт копии",()->{
   long shift=MasterPolicy.parse(value.getText().toString());MasterPolicy.sync(meta.ms,shift);
   return render(null,null,0,shift,false);
  });
 }
 void hq(){
  if(meta==null)return;
  int bitrate=MasterPolicy.hqBitrate(meta.w,meta.h,meta.bitrate);
  new AlertDialog.Builder(home).setTitle("Мастер HQ")
   .setMessage("H.264 / AAC, без увеличения разрешения. Целевой битрейт "+(bitrate/1_000_000)+" Мбит/с. Копия может занять больше места. Качество исходника не восстанавливается.")
   .setNegativeButton("Отмена",null).setPositiveButton("Экспорт копии",(d,v)->render(null,null,0,0,true)).show();
 }
 void blur(){
  if(meta==null)return;
  int request=generation;Uri selected=input;long middle=meta.ms/2;
  home.msg("Готовлю кадр для выбора области…");
  new Thread(()->{
   Bitmap bitmap=null;
   try(MediaMetadataRetriever r=new MediaMetadataRetriever()){
    r.setDataSource(home,selected);
    bitmap=r.getScaledFrameAtTime(middle*1000L,MediaMetadataRetriever.OPTION_CLOSEST,640,640);
    if(bitmap!=null&&bitmap.getConfig()==Bitmap.Config.HARDWARE){
     Bitmap soft=bitmap.copy(Bitmap.Config.ARGB_8888,false);bitmap.recycle();bitmap=soft;
    }
   }catch(Exception|OutOfMemoryError ignored){}
   Bitmap frame=bitmap;
   home.runOnUiThread(()->{
    if(!valid()||request!=generation||!"video-master".equals(home.activePanel)){if(frame!=null)frame.recycle();return;}
    if(frame==null){home.msg("Не удалось получить кадр для выбора области.");return;}
    LinearLayout box=fields();
    note(box,"Проведи пальцем по кадру, выделяя область. Размытие применяется там же во всём видео без обрезки.");
    RegionView view=new RegionView(frame);box.addView(view,new LayoutParams(-1,px(280)));
    form("Выбор области размытия",box,"Экспорт копии",()->render(view.area(),null,0,0,false));
   });
  },"eye-master-region").start();
 }
 boolean render(MasterPolicy.Region area,MasterPolicy.Window timed,int look,long shift,boolean hq){
  if(meta==null)return false;
  final int request=generation;
  long offset=shift<0?-shift:0;
  return home.film.exportMaster(input,meta,area,timed,look,shift,hq,result->{
   if(request!=generation)return;
   output=result;comparisonRawStart=offset;
  });
 }
 void compare(){
  if(meta==null)return;
  if(output==null){home.msg("Сначала сохрани копию в Video Master.");return;}
  play("До и после · переключай источник",input,output,comparisonRawStart,meta.ms,comparisonRawStart);
 }
 void play(String title,Uri before,Uri after,long from,long until,long rawOffset){
  releasePreview();
  LinearLayout box=fields();VideoView player=new VideoView(home);
  box.addView(player,new LayoutParams(-1,px(260)));
  TextView status=new TextView(home);box.addView(status);
  SeekBar bar=new SeekBar(home);bar.setContentDescription("Позиция видео");box.addView(bar);
  Button toggle=Home.button(home,"Пауза / Продолжить",Home.CARD,()->{if(player.isPlaying())player.pause();else player.start();});box.addView(toggle);
  final long[] bounds={from,until};
  final boolean[] comparison={false};
  final long[] desired={from};
  final boolean[] seeking={false};
  android.os.Handler h=new android.os.Handler(android.os.Looper.getMainLooper());
  final Runnable update=new Runnable(){
   public void run(){
    int now=player.getCurrentPosition();
    if(now>=bounds[1]){player.pause();player.seekTo((int)bounds[0]);now=(int)bounds[0];}
    if(!seeking[0])bar.setProgress(Math.max(0,now-(int)bounds[0]));
    status.setText(MasterPolicy.seconds(Math.max(0,now-bounds[0]))+" / "+MasterPolicy.seconds(bounds[1]-bounds[0])+" с");
    h.postDelayed(this,200);
   }
  };
  bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar s,int p,boolean user){if(user&&seeking[0])player.seekTo((int)bounds[0]+p);}
   public void onStartTrackingTouch(SeekBar s){seeking[0]=true;}
   public void onStopTrackingTouch(SeekBar s){player.seekTo((int)bounds[0]+s.getProgress());seeking[0]=false;}
  });
  player.setOnPreparedListener(mp->{
   if(comparison[0])bounds[1]=Math.min(player.getDuration(),until-from);
   bar.setMax((int)Math.max(1,bounds[1]-bounds[0]));
   player.seekTo((int)Math.min(desired[0],Math.max(bounds[0],bounds[1]-50)));player.start();
  });
  player.setOnErrorListener((mp,a,b)->{status.setText("Телефон не смог воспроизвести это видео.");return true;});
  if(after!=null){
   Button swap=new Button(home);
   swap.setText("Сейчас: До · показать После");
   swap.setOnClickListener(v->{
    int pos=player.getCurrentPosition();comparison[0]=!comparison[0];
    if(comparison[0]){
     bounds[0]=0;bounds[1]=until-from;desired[0]=Math.max(0,pos-rawOffset);
    }else{
     bounds[0]=from;bounds[1]=until;desired[0]=Math.max(from,pos+rawOffset);
    }
    player.setVideoURI(comparison[0]?after:before);
    swap.setText(comparison[0]?"Сейчас: После · показать До":"Сейчас: До · показать После");
   });box.addView(swap);
  }
  AlertDialog d=new AlertDialog.Builder(home).setTitle(title).setView(box).setNegativeButton("Закрыть",null).create();
  d.setOnDismissListener(dialog->{h.removeCallbacks(update);player.stopPlayback();if(playback==d)playback=null;});
  playback=d;d.show();player.setVideoURI(before);h.post(update);
 }
 void diagnose(){
  if(meta==null)return;
  if(checking!=null)checking.cancel();
  CancellationSignal token=new CancellationSignal();checking=token;
  Uri original=input;Film.Meta data=meta;int request=generation;
  home.msg("Проверяю дорожки и выборку кадров…");
  new Thread(()->{
   Film.Review report=home.film.review(original,data,data.ms,token);
   home.runOnUiThread(()->{
    if(checking==token)checking=null;
    if(!valid()||token.isCanceled()||request!=generation||!"video-master".equals(home.activePanel))return;
    home.recordTask("Технический анализ Video Master");
    home.msg("Анализ завершён · проверено "+report.frames()+"/7 кадров.");
    new AlertDialog.Builder(home).setTitle("Технические параметры").setMessage(report.description()).setPositiveButton("Закрыть",null).show();
   });
  },"eye-master-diagnosis").start();
 }
 private final class RegionView extends View {
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
  final Bitmap frame;
  final RectF rect=new RectF();
  float ax,ay,bx=.19f,by=.12f;
  RegionView(Bitmap bitmap){super(home);frame=bitmap;setContentDescription("Кадр. Проведи по нему для выбора прямоугольника.");setClickable(true);}
  @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
   float s=Math.min((float)w/frame.getWidth(),(float)h/frame.getHeight());
   float rw=s*frame.getWidth(),rh=s*frame.getHeight();
   rect.set((w-rw)/2,(h-rh)/2,(w+rw)/2,(h+rh)/2);
  }
  @Override protected void onDraw(Canvas c){
   p.setColor(0xff081623);p.setStyle(Paint.Style.FILL);c.drawRect(0,0,getWidth(),getHeight(),p);
   c.drawBitmap(frame,null,rect,p);
   RectF selection=new RectF(rect.left+Math.min(ax,bx)*rect.width(),rect.top+Math.min(ay,by)*rect.height(),rect.left+Math.max(ax,bx)*rect.width(),rect.top+Math.max(ay,by)*rect.height());
   p.setColor(0x555ce6cf);c.drawRect(selection,p);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(px(2));p.setColor(0xff5ce6cf);c.drawRect(selection,p);p.setStyle(Paint.Style.FILL);
  }
  float fraction(float value,float base,float range){return Math.max(0f,Math.min(1f,(value-base)/Math.max(1f,range)));}
  @Override public boolean onTouchEvent(MotionEvent e){
   float x=fraction(e.getX(),rect.left,rect.width()),y=fraction(e.getY(),rect.top,rect.height());
   switch(e.getActionMasked()){
    case MotionEvent.ACTION_DOWN:{getParent().requestDisallowInterceptTouchEvent(true);ax=bx=x;ay=by=y;invalidate();return true;}
    case MotionEvent.ACTION_MOVE:
    case MotionEvent.ACTION_UP:{
     bx=x;by=y;if(e.getActionMasked()==MotionEvent.ACTION_UP){getParent().requestDisallowInterceptTouchEvent(false);performClick();}
     invalidate();return true;
    }
    case MotionEvent.ACTION_CANCEL:{getParent().requestDisallowInterceptTouchEvent(false);return true;}
    default:return true;
   }
  }
  @Override public boolean performClick(){return super.performClick();}
  MasterPolicy.Region area(){return new MasterPolicy.Region(Math.min(ax,bx),Math.min(ay,by),Math.max(ax,bx),Math.max(ay,by));}
  @Override protected void onDetachedFromWindow(){if(!frame.isRecycled())frame.recycle();super.onDetachedFromWindow();}
 }
}
