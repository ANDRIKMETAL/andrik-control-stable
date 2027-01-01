package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.text.format.Formatter;
import android.util.LruCache;
import android.util.Size;
import android.view.View;
import android.view.Window;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import static android.provider.MediaStore.MediaColumns.*;

/** Only successfully published ANDRIK outputs; actions never target the general gallery. */
final class ReadyExports extends LinearLayout {
 static final Uri VIDEO=MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                  AUDIO=MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
 static final String[] COL={_ID,DISPLAY_NAME,MIME_TYPE,RELATIVE_PATH,SIZE,DATE_ADDED,OWNER_PACKAGE_NAME,IS_PENDING,IS_TRASHED};
 static final String VDIR="Movies/ANDRIK/", ADIR="Music/ANDRIK/";
 static final String[] ADIRS={ADIR,ADIR+"MASTERING/",ADIR+"-14 LUFS/",ADIR+"-15 LUFS/",ADIR+"-16 LUFS/"};
 record Item(Uri uri,String name,String mime,String kind,long bytes,long date) {}
 static final int PAGE=20;
 private final Home h;
 private final TextView message;
 private final LinearLayout rows;
 private CancellationSignal work,actionWork;
 private final LruCache<Item,Bitmap> thumbnails=new LruCache<Item,Bitmap>(4*1024*1024){
  @Override protected int sizeOf(Item key,Bitmap value){return value.getAllocationByteCount();}
 };
 private record Thumb(Item item,ImageView view){}
 private int shown=PAGE;
 ReadyExports(Home h){
  super(h);this.h=h;setOrientation(VERTICAL);
  addView(Home.button(h,"Обновить список",Home.CARD,this::refresh));
  message=new TextView(h);message.setTextColor(Home.SUBTLE);message.setPadding(0,Home.px(h,8),0,Home.px(h,6));addView(message);
  rows=new LinearLayout(h);rows.setOrientation(VERTICAL);addView(rows);
 }
 void leave(){if(work!=null)work.cancel();work=null;if(actionWork!=null)actionWork.cancel();actionWork=null;}
 private CancellationSignal newAction(){if(actionWork!=null)actionWork.cancel();return actionWork=new CancellationSignal();}
 private boolean actionActive(CancellationSignal t){return actionWork==t&&!t.isCanceled()&&"exports".equals(h.activePanel)&&!h.isFinishing()&&!h.isDestroyed();}
 void refresh(){shown=PAGE;reload();}
 void reload(){
  leave();var token=work=new CancellationSignal();int max=shown;
  message.setText("Ищу готовые файлы…");rows.removeAllViews();
  new Thread(()->{
   try{var items=read(h,max+1,token);h.runOnUiThread(()->{
    if(!active(token))return;
    render(items,max,token);
   });}catch(OperationCanceledException ignored){}catch(RuntimeException e){h.runOnUiThread(()->{
    if(active(token))message.setText("Не удалось прочитать список. Нажми «Обновить список».");
   });}
  },"andrik-exports").start();
 }
 private boolean active(CancellationSignal t){return work==t&&!t.isCanceled()&&"exports".equals(h.activePanel)&&!h.isFinishing()&&!h.isDestroyed();}
 private int dp(int n){return Home.px(h,n);}
 private void render(List<Item> items,int max,CancellationSignal token){
  rows.removeAllViews();
  message.setText(items.isEmpty()?"Пока нет готовых файлов. Здесь появятся сохранённые видео и аудио из студии.":"Новые сверху. Нажми файл для действий.");
  int n=Math.min(items.size(),max);
  var pending=new ArrayList<Thumb>();
  for(int i=0;i<n;i++){
   Item it=items.get(i);
   LinearLayout card=new LinearLayout(h);card.setOrientation(HORIZONTAL);card.setGravity(Gravity.CENTER_VERTICAL);
   card.setBackground(Home.bg(h,Home.CARD));card.setPadding(dp(8),dp(6),dp(5),dp(6));
   var p=new LayoutParams(-1,-2);p.setMargins(0,dp(3),0,dp(3));rows.addView(card,p);
   ImageView thumbnail=new ImageView(h);
   thumbnail.setBackground(Home.bg(h,0xff081923));thumbnail.setScaleType(ImageView.ScaleType.FIT_CENTER);
   thumbnail.setImageDrawable(new ExportIcon(h,it.mime.startsWith("video")?0:1,Home.ACCENT));
   thumbnail.setContentDescription("Превью "+it.name);thumbnail.setOnClickListener(v->choices(it));
   thumbnail.setFilterTouchesWhenObscured(true);
   card.addView(thumbnail,new LayoutParams(dp(64),dp(56)));
   Bitmap cached=thumbnails.get(it);if(cached!=null)thumbnail.setImageBitmap(cached);else pending.add(new Thumb(it,thumbnail));
   LinearLayout info=new LinearLayout(h);info.setOrientation(VERTICAL);info.setGravity(Gravity.CENTER_VERTICAL);
   var infoParams=new LayoutParams(0,-2,1);infoParams.setMargins(dp(8),0,dp(4),0);card.addView(info,infoParams);
   Button name=Home.button(h,it.name,Home.CARD,()->choices(it));name.setBackground(null);name.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
   name.setTextSize(13);name.setMaxLines(1);name.setEllipsize(TextUtils.TruncateAt.MIDDLE);name.setMinHeight(0);name.setMinimumHeight(0);name.setMinWidth(0);name.setMinimumWidth(0);name.setPadding(0,dp(3),0,dp(3));
   info.addView(name,new LayoutParams(-1,-2));
   TextView meta=new TextView(h);meta.setTextColor(Home.SUBTLE);meta.setTextSize(11);
   String kind=it.kind.startsWith("Видео")?"Видео / Shorts":it.kind;
   String date=it.date>0?DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(new Date(it.date*1000))+" · ":"";
   meta.setText(kind+"\n"+date+Formatter.formatShortFileSize(h,it.bytes));meta.setMaxLines(3);
   meta.setContentDescription(meta.getText());meta.setOnClickListener(v->choices(it));info.addView(meta);
   ImageView trash=new ImageView(h);trash.setImageDrawable(new ExportIcon(h,2,0xffffa4b4));
   trash.setBackground(Home.tapBg(h,0xff773149));trash.setPadding(dp(10),dp(10),dp(10),dp(10));
   trash.setContentDescription("Удалить "+it.name);trash.setFocusable(true);trash.setFilterTouchesWhenObscured(true);
   trash.setOnClickListener(v->confirmDelete(it));card.addView(trash,new LayoutParams(dp(48),dp(48)));
  }
  if(items.size()>max)rows.addView(Home.button(h,"Показать ещё",Home.CARD,()->{shown+=PAGE;reload();}));
  if(!pending.isEmpty())new Thread(()->{
   for(Thumb request:pending){
    if(token.isCanceled())return;
    try{
     Bitmap frame=h.getContentResolver().loadThumbnail(request.item.uri,new Size(dp(64),dp(56)),token);
     if(frame==null||token.isCanceled())continue;
     h.runOnUiThread(()->{if(active(token)){thumbnails.put(request.item,frame);request.view.setImageBitmap(frame);}});
    }catch(OperationCanceledException e){return;}catch(java.io.IOException|RuntimeException e){/* Keep the accessible media icon. */}
   }
  },"andrik-export-thumbnails").start();
 }
 // Small vector icons; no external resources, covers, or codec work needed for placeholders.
 private static final class ExportIcon extends Drawable {
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final int type;
  ExportIcon(Context c,int type,int color){this.type=type;p.setColor(color);}
  @Override public void draw(Canvas c){
   var b=getBounds();float size=Math.min(b.width(),b.height())*(type==2?.85f:.47f);float x=b.exactCenterX(),y=b.exactCenterY();
   c.save();c.translate(x-size/2,y-size/2);c.scale(size/24,size/24);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
   if(type==2){c.drawLine(4,6,20,6,p);c.drawLine(9,3,15,3,p);c.drawRoundRect(6,6,18,21,2,2,p);c.drawLine(10,9,10,17,p);c.drawLine(14,9,14,17,p);}
   else if(type==0){p.setStyle(Paint.Style.FILL);android.graphics.Path path=new android.graphics.Path();path.moveTo(7,3);path.lineTo(21,12);path.lineTo(7,21);path.close();c.drawPath(path,p);}
   else{c.drawLine(10,5,10,18,p);c.drawLine(10,5,19,3,p);c.drawLine(19,3,19,15,p);p.setStyle(Paint.Style.FILL);c.drawOval(3,14,11,21,p);c.drawOval(12,11,20,18,p);}
   c.restore();
  }
  @Override public void setAlpha(int a){p.setAlpha(a);invalidateSelf();}
  @Override public void setColorFilter(android.graphics.ColorFilter f){p.setColorFilter(f);invalidateSelf();}
  @Override public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}
 }
 private void choices(Item it){
  AlertDialog d=new AlertDialog.Builder(h).create();
  LinearLayout box=new LinearLayout(h);box.setOrientation(VERTICAL);box.setBackground(Home.bg(h,Home.PAGE));box.setPadding(dp(16),dp(14),dp(16),dp(14));
  TextView title=new TextView(h);title.setText(it.name);title.setTextColor(Color.WHITE);title.setTextSize(15);title.setTypeface(Typeface.DEFAULT_BOLD);title.setMaxLines(3);title.setEllipsize(TextUtils.TruncateAt.MIDDLE);title.setPadding(0,0,0,dp(12));box.addView(title);
  String[] labels={"Открыть","Поделиться","На VPS"};
  for(int i=0;i<labels.length;i++){final int index=i;
   addDialogButton(box,labels[i],i==0?Home.MAIN_ACTION:Home.CARD,()->{d.dismiss();use(it,index);});
  }
  addDialogButton(box,"Отмена",Home.PAGE,d::dismiss);
  ScrollView scroll=new ScrollView(h);scroll.setBackground(Home.bg(h,Home.PAGE));scroll.addView(box);
  d.setView(scroll,0,0,0,0);d.show();
  Window w=d.getWindow();if(w!=null){w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setLayout(Math.min(h.getResources().getDisplayMetrics().widthPixels-dp(24),dp(420)),-2);}
 }
 private void addDialogButton(LinearLayout box,String title,int color,Runnable click){
  Button b=Home.button(h,title,color,click);var p=new LayoutParams(-1,-2);p.setMargins(0,dp(3),0,dp(3));box.addView(b,p);
 }
 private void confirmDelete(Item it){
  new AlertDialog.Builder(h).setTitle("Удалить готовый файл?")
   .setMessage(it.name+"\n\nФайл будет удалён с телефона. Если он используется в другом проекте, потребуется выбрать его заново.")
   .setNegativeButton("Отмена",null).setPositiveButton("Удалить",(d,which)->deleteConfirmed(it)).show();
 }
 private void deleteConfirmed(Item it){
  if(!"exports".equals(h.activePanel)||h.isDestroyed()||h.isFinishing())return;
  var token=newAction();
  new Thread(()->{
   int count=-1;
   try{count=deleteExact(h,it,token);}catch(OperationCanceledException ignored){return;}catch(RuntimeException ignored){}
   final int result=count;
   h.runOnUiThread(()->{
    if(!actionActive(token))return;
    if(result==1){thumbnails.remove(it);h.msg("Файл удалён.");}else h.msg("Файл изменился или не удалось удалить.");
    reload();
   });
  },"andrik-delete-export").start();
 }
 static int deleteExact(Context c,Item expected,CancellationSignal token){
  Item current=byId(c,expected.uri,token);
  if(!expected.equals(current))return 0;
  token.throwIfCanceled();
  // Exact MediaStore item only, validated owner, path, format and unchanged metadata; no recursive or raw-path deletion.
  return c.getContentResolver().delete(current.uri,null,null);
 }
 private void use(Item it,int action){
  var token=newAction();
  new Thread(()->{
   Item live=null;
   try{live=byId(h,it.uri,token);}catch(RuntimeException ignored){}
   Item current=live;
   h.runOnUiThread(()->{
    if(!actionActive(token))return;
    if(current==null){h.msg("Файл удалён или больше недоступен.");reload();return;}
    if(action==2){h.sendVideoResult(current.uri);return;}
    try{Intent intent=intentFor(current,action==1);h.startActivity(action==1?Intent.createChooser(intent,"Поделиться файлом"):intent);}
    catch(android.content.ActivityNotFoundException|SecurityException e){h.msg("Не удалось открыть файл в другом приложении.");}
   });
  },"andrik-open-export").start();
 }
 static Intent intentFor(Item r,boolean share){
  var i=new Intent(share?Intent.ACTION_SEND:Intent.ACTION_VIEW);
  if(share){i.setType(r.mime);i.putExtra(Intent.EXTRA_STREAM,r.uri);}else{i.setDataAndType(r.uri,r.mime);}
  i.setClipData(ClipData.newRawUri("ANDRIK",r.uri));return i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
 }
 static List<Item> read(Context c,int limit,CancellationSignal token){
  var list=new ArrayList<Item>();
  query(c,VIDEO,VIDEO,limit,list,token);query(c,AUDIO,AUDIO,limit,list,token);
  list.sort(Comparator.comparingLong(Item::date).reversed().thenComparing(a->a.uri.toString()));
  return list;
 }
 static Item byId(Context c,Uri uri,CancellationSignal token){
  if(uri==null||!"content".equals(uri.getScheme())||!"media".equals(uri.getAuthority()))return null;
  Uri col;long id;
  try{id=ContentUris.parseId(uri);col=ContentUris.removeId(uri);}catch(IllegalArgumentException ex){return null;}
  if(id<1||(!col.equals(VIDEO)&&!col.equals(AUDIO))||!ContentUris.withAppendedId(col,id).equals(uri))return null;
  var result=new ArrayList<Item>();query(c,col,uri,1,result,token);
  return result.size()==1&&uri.equals(result.get(0).uri)?result.get(0):null;
 }
 static void query(Context c,Uri col,Uri target,int limit,List<Item> out,CancellationSignal token){
  boolean video=VIDEO.equals(col);String[] paths=video?new String[]{VDIR}:ADIRS;
  StringBuilder sql=new StringBuilder(OWNER_PACKAGE_NAME+"=? AND "+IS_PENDING+"=0 AND "+IS_TRASHED+"=0 AND "+SIZE+">0 AND "+RELATIVE_PATH+" IN (");
  var binds=new ArrayList<String>();binds.add(c.getPackageName());
  for(String p:paths){if(binds.size()>1)sql.append(",");sql.append("?");binds.add(p);}sql.append(")");
  if(video)sql.append(" AND "+DISPLAY_NAME+" NOT GLOB 'ANDRIK_SELFTEST_*'");
  Bundle args=new Bundle();args.putString(ContentResolver.QUERY_ARG_SQL_SELECTION,sql.toString());
  args.putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,binds.toArray(new String[0]));
  args.putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS,new String[]{DATE_ADDED,_ID});
  args.putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION,ContentResolver.QUERY_SORT_DIRECTION_DESCENDING);
  token.throwIfCanceled();
  // Don't cap the provider before validation (e.g. unknown media in an otherwise valid folder).
  try(Cursor cur=c.getContentResolver().query(target,COL,args,token)){
   if(cur==null)throw new IllegalStateException("MediaStore unavailable");
   int valid=0;
   while(valid<limit&&cur.moveToNext()){
    token.throwIfCanceled();
    if(cur.isNull(0)||cur.isNull(4)||cur.isNull(7)||cur.isNull(8)||!c.getPackageName().equals(cur.getString(6))||cur.getInt(7)!=0||cur.getInt(8)!=0||cur.getLong(4)<=0||cur.getLong(0)<1)continue;
    String n=cur.getString(1),mime=cur.getString(2),path=cur.getString(3),kind=kind(video,n,mime,path);
    if(kind==null)continue;out.add(new Item(ContentUris.withAppendedId(col,cur.getLong(0)),n,mime,kind,cur.getLong(4),cur.getLong(5)));valid++;
   }
  }
 }
 static String kind(boolean video,String n,String mime,String path){
  if(n==null||mime==null||path==null||n.isEmpty())return null;
  String low=n.toLowerCase(Locale.ROOT);
  if(video)return VDIR.equals(path)&&"video/mp4".equals(mime)&&low.endsWith(".mp4")&&n.startsWith("ANDRIK_")&&!n.startsWith("ANDRIK_SELFTEST_")?(n.startsWith("ANDRIK_MONTAGE_")?"Монтаж":"Видео · Shorts и другие ролики"):null;
  if(ADIR.equals(path))return "audio/mp4".equals(mime)&&n.startsWith("ANDRIK_AUDIO_")&&low.endsWith(".m4a")?"Извлечённый звук":null;
  if(!("audio/mpeg".equals(mime)&&low.endsWith(".mp3")||("audio/wav".equals(mime)||"audio/x-wav".equals(mime))&&low.endsWith(".wav")||"audio/flac".equals(mime)&&low.endsWith(".flac")))return null;
  for(int i=1;i<ADIRS.length;i++)if(ADIRS[i].equals(path))return i==1?"Мастеринг":"Громкость · "+path.substring(ADIR.length(),path.length()-1);
  return null;
 }
}
