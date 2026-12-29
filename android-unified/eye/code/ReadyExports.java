package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import android.provider.MediaStore;
import android.text.format.Formatter;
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

/** Read-only view of successfully published ANDRIK outputs, not the user's general gallery. */
final class ReadyExports extends LinearLayout {
 static final Uri VIDEO=MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                  AUDIO=MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
 static final String[] COL={_ID,DISPLAY_NAME,MIME_TYPE,RELATIVE_PATH,SIZE,DATE_ADDED,OWNER_PACKAGE_NAME,IS_PENDING,IS_TRASHED};
 static final String VDIR="Movies/ANDRIK Studio/", ADIR="Music/ANDRIK Studio/";
 static final String[] ADIRS={ADIR,ADIR+"MASTERING/",ADIR+"-14 LUFS/",ADIR+"-15 LUFS/",ADIR+"-16 LUFS/"};
 static final String STEMS=ADIR+"MASTERING/STEMS/", ALBUM=ADIR+"MASTERING/ALBUM/";
 private static final java.util.regex.Pattern ALBUM_RUN=java.util.regex.Pattern.compile("AM-[0-9]{8}-[0-9]{6}-[a-f0-9]{8}/");
 record Item(Uri uri,String name,String mime,String kind,long bytes,long date) {}
 static final int PAGE=20;
 private final Home h;
 private final TextView message;
 private final LinearLayout rows;
 private CancellationSignal work;
 private int shown=PAGE;
 ReadyExports(Home h){
  super(h);this.h=h;setOrientation(VERTICAL);
  addView(Home.button(h,"Обновить список",Home.CARD,this::refresh));
  message=new TextView(h);message.setTextColor(Home.SUBTLE);message.setPadding(0,Home.px(h,8),0,Home.px(h,6));addView(message);
  rows=new LinearLayout(h);rows.setOrientation(VERTICAL);addView(rows);
 }
 void leave(){if(work!=null)work.cancel();work=null;}
 void refresh(){shown=PAGE;reload();}
 void reload(){
  leave();var token=work=new CancellationSignal();int max=shown;
  message.setText("Ищу готовые файлы…");rows.removeAllViews();
  new Thread(()->{
   try{var items=read(h,max+1,token);h.runOnUiThread(()->{
    if(!active(token))return;
    render(items,max);
   });}catch(OperationCanceledException ignored){}catch(RuntimeException e){h.runOnUiThread(()->{
    if(active(token))message.setText("Не удалось прочитать список. Нажми «Обновить список».");
   });}
  },"andrik-exports").start();
 }
 private boolean active(CancellationSignal t){return work==t&&!t.isCanceled()&&"exports".equals(h.activePanel)&&!h.isFinishing()&&!h.isDestroyed();}
 private void render(List<Item> items,int max){
  rows.removeAllViews();
  message.setText(items.isEmpty()?"Пока нет готовых файлов. Здесь появятся сохранённые видео и аудио из студии.":"Новые сверху. Нажми файл, чтобы открыть его, или поделиться им.");
  int n=Math.min(items.size(),max);
  for(int i=0;i<n;i++){
   Item it=items.get(i);
   String date=it.date>0?" · "+DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(new Date(it.date*1000)):"";
   Button b=Home.button(h,it.name+"\n"+it.kind+date+" · "+Formatter.formatShortFileSize(h,it.bytes),Home.CARD,()->choices(it));b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
   var p=new LayoutParams(-1,-2);p.setMargins(0,Home.px(h,3),0,Home.px(h,3));rows.addView(b,p);
  }
  if(items.size()>max)rows.addView(Home.button(h,"Показать ещё",Home.CARD,()->{shown+=PAGE;reload();}));
 }
 private void choices(Item it){
  new AlertDialog.Builder(h).setTitle(it.name).setItems(new String[]{"Открыть","Поделиться"},(d,which)->use(it,which)).setNegativeButton("Отмена",null).show();
 }
 private void use(Item it,int action){
  leave();var token=work=new CancellationSignal();
  new Thread(()->{
   Item live=null;
   try{live=byId(h,it.uri,token);}catch(RuntimeException ignored){}
   Item current=live;
   h.runOnUiThread(()->{
    if(!active(token))return;
    if(current==null){h.msg("Файл удалён или больше недоступен.");reload();return;}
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
  StringBuilder sql=new StringBuilder(OWNER_PACKAGE_NAME+"=? AND "+IS_PENDING+"=0 AND "+IS_TRASHED+"=0 AND "+SIZE+">0 AND ("+RELATIVE_PATH+" IN (");
  var binds=new ArrayList<String>();binds.add(c.getPackageName());
  for(String p:paths){if(binds.size()>1)sql.append(",");sql.append("?");binds.add(p);}sql.append(")");
  if(!video){sql.append(" OR "+RELATIVE_PATH+"=? OR "+RELATIVE_PATH+" LIKE ?");binds.add(STEMS);binds.add(ALBUM+"%");}
  sql.append(")");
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
  if(STEMS.equals(path))return low.endsWith(".wav")?"Микшер · партия":null;
  if(path.startsWith(ALBUM)&&ALBUM_RUN.matcher(path.substring(ALBUM.length())).matches())return "Мастеринг альбома";
  for(int i=1;i<ADIRS.length;i++)if(ADIRS[i].equals(path))return i==1?"Мастеринг":"Громкость · "+path.substring(ADIR.length(),path.length()-1);
  return null;
 }
}
