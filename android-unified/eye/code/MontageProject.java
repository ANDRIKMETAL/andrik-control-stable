package com.andrikmetal.eyelocal;

import android.content.ContentResolver;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.media.MediaMetadataRetriever;
import android.util.LruCache;
import java.util.ArrayDeque;
import java.util.HashSet;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.*;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;

final class MontageProject extends LinearLayout {
 private static final int CAP=12;
 private final Home home;
 private final ArrayList<Segment> clips=new ArrayList<>();
 private int selected=-1, fileRequest;
 private boolean importing;
 private Uri music;
 private int musicGain=100;
 private long playhead;
 private Segment playable;
 private SeekBar sourceSeek;
 private Button playToggle;
 private boolean scrubbing, previewReady, restoring;
 private final SharedPreferences draft;
 private final ArrayDeque<Bundle> undoStack=new ArrayDeque<>();
 private final LruCache<Uri,Bitmap> thumbnails=new LruCache<>(12);
 private final HashSet<Uri> loadingThumbs=new HashSet<>(), missingThumbs=new HashSet<>();
 private final TextView notice, time, musicStatus, previewClock;
 private final LinearLayout strip, edit, sourcePlayer;
 private final HorizontalScrollView stripScroll;
 private final Spinner aspect, quality, framing, transition;
 private final Button export, add, undo;
 private final LinearLayout musicVolume;
 private VideoView video;
 private final Handler timer=new Handler(Looper.getMainLooper());
 private final Runnable tick=new Runnable() {
  @Override public void run(){
   if(video==null||!isShown())return;
   if(previewReady&&playable!=null&&!scrubbing&&video.isPlaying()){
    long now=Math.max(0,video.getCurrentPosition());
    long end=previewEnd(playable);
    if(now>=end){video.pause();now=end;playToggle.setText("Воспроизвести");}
    setPlayhead(now);
   }
   timer.postDelayed(this,200);
  }
 };
 private static final class Segment {
  final Uri uri; final long duration; final int width,height; final boolean audio;
  String from="0",to; int turn,color,gain=100; boolean mute;
  Segment(Uri uri,long duration,int width,int height,boolean audio){
   this.uri=uri;this.duration=duration;this.width=width;this.height=height;this.audio=audio;
   to=MontagePolicy.seconds(Math.min(duration,600_000));
  }
  Segment copy(){
   Segment c=new Segment(uri,duration,width,height,audio);c.from=from;c.to=to;c.turn=turn;c.color=color;c.gain=gain;c.mute=mute;return c;
  }
  long begin(){return MontagePolicy.milliseconds(from);}
  long end(){long a=begin(),b=MontagePolicy.milliseconds(to);if(b>duration||b-a<350)throw new IllegalArgumentException();return b;}
 }
 MontageProject(Home home){
  super(home);this.home=home;setOrientation(VERTICAL);
  draft=home.getSharedPreferences("montage_draft",android.content.Context.MODE_PRIVATE);
  label(this,"Порядок клипов слева направо. Монтаж сохраняется новой копией, исходники не меняются.",15,Home.SUBTLE);
  add=addButton(this,"+ Добавить видео",Home.MAIN_ACTION,()->home.pickMontage(false));
  time=label(this,"",15,Home.ACCENT);time.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
  stripScroll=new HorizontalScrollView(home);stripScroll.setHorizontalScrollBarEnabled(true);
  strip=new LinearLayout(home);stripScroll.addView(strip);addView(stripScroll);
  undo=addButton(this,"↶ Отменить правку",Home.CARD,this::undo);
  sourcePlayer=new LinearLayout(home);sourcePlayer.setOrientation(VERTICAL);addView(sourcePlayer);
  previewClock=label(this,"",13,Home.SUBTLE);previewClock.setVisibility(GONE);
  edit=new LinearLayout(home);edit.setOrientation(VERTICAL);addView(edit);
  label(this,"Экспорт и звук",17,Color.WHITE).setAccessibilityHeading(true);
  aspect=choice(this,"Формат",new String[]{"Как у первого клипа","Вертикальный 9:16","Горизонтальный 16:9","Квадрат 1:1"});
  quality=choice(this,"Разрешение",new String[]{"До 1080p","До 720p"});
  framing=choice(this,"Заполнение",new String[]{"Весь кадр · с полями","Заполнить · обрезка по центру"});
  TextView reason=label(this,"Заполнение доступно для форматов 9:16, 16:9 и 1:1.",13,Home.SUBTLE);
  framing.setEnabled(false);framing.setAlpha(.62f);
  watch(aspect,i->{framing.setEnabled(i!=0);framing.setAlpha(i!=0?1f:.62f);reason.setVisibility(i==0?VISIBLE:GONE);persist();});
  transition=choice(this,"Переход между клипами",new String[]{"Обычная склейка","Затемнение между клипами"});
  row(this,"Выбрать музыку",()->home.pickMontage(true),"Убрать музыку",()->{
   if(music!=null){checkpoint();music=null;updateMusic();rebuildEdit();persist();}
  });
  musicVolume=new LinearLayout(home);musicVolume.setOrientation(VERTICAL);addView(musicVolume);
  musicStatus=label(this,"",14,Home.SUBTLE);
  export=addButton(this,"Сохранить видео в MP4",Home.MAIN_ACTION,this::export);
  notice=label(this,"",14,0xffffd6aa);notice.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
  watch(quality,i->persist());watch(framing,i->persist());watch(transition,i->persist());
  loadDraft();
  updateMusic();rebuildEdit();refresh();
 }
 int slots(){return CAP-clips.size();}
 boolean full(){return slots()==0;}
 boolean loading(){return importing;}
 void message(String text){notice.setText(text);if(!text.isEmpty())notice.post(()->{if(notice.isShown())notice.requestRectangleOnScreen(new android.graphics.Rect(0,0,notice.getWidth(),notice.getHeight()));});}
 String durationText(long ms){return MontagePolicy.seconds(ms)+" с";}
 void cancelImport(){++fileRequest;importing=false;releasePreview();message("");refresh();}
 void addFiles(List<Uri> uris,boolean soundtrack,int generation){
  if(importing||uris.isEmpty()||uris.size()>(soundtrack?1:slots()))return;
  int ticket=++fileRequest;importing=true;refresh();
  message(soundtrack?"Проверяю аудиодорожку…":"Читаю параметры видео…");
  new Thread(()->{
   ArrayList<Segment> results=new ArrayList<>();boolean validAudio=false;
   for(Uri uri:uris){
    if(!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()))continue;
    try{
     if(soundtrack){
      try(android.media.MediaMetadataRetriever mmr=new android.media.MediaMetadataRetriever()){
       mmr.setDataSource(home,uri);
       validAudio="yes".equals(mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO))
        &&Long.parseLong(mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION))>0;
      }
     }else{
      Film.Meta info=new Film.Meta(home,uri);
      if(info.ms>=350&&info.w<=4096&&info.h<=4096)results.add(new Segment(uri,info.ms,info.w,info.h,info.audio));
     }
    }catch(Exception ignored){}
   }
   boolean audio=validAudio;
   home.runOnUiThread(()->{
    if(home.isFinishing()||home.isDestroyed()||generation!=home.generation||ticket!=fileRequest)return;
    importing=false;refresh();
    if(soundtrack){
     if(!audio){message("Не удалось прочитать аудиодорожку.");return;}
     checkpoint();music=uris.get(0);retain(music);updateMusic();rebuildEdit();persist();message("");return;
    }
    if(!results.isEmpty()){
     checkpoint();for(Segment seg:results)retain(seg.uri);
     clips.addAll(results);select(clips.size()-1);persist();
     stripScroll.post(()->stripScroll.fullScroll(View.FOCUS_RIGHT));
    }
    int skipped=uris.size()-results.size();
    message(skipped==0?"":"Не добавлено видео: "+skipped+". Проверь, что файлы читаются, минимум 0,35 с и до 4096 пикселей по стороне.");
   });
  },"andrik-montage-file").start();
 }
 void refresh(){
  long total=0;boolean valid=!clips.isEmpty();
  for(Segment seg:clips){try{total+=seg.end()-seg.begin();}catch(IllegalArgumentException ex){valid=false;}}
  time.setText(clips.isEmpty()?"Добавь клип для экспорта":clips.size()+" / "+CAP+" · "+durationText(total)+(valid?"":" · проверь границы"));
  export.setEnabled(valid&&!importing&&total<=600_000);
  export.setAlpha(export.isEnabled()?1f:.55f);
  add.setEnabled(!full()&&!importing);add.setAlpha(add.isEnabled()?1f:.60f);
  if(total>600_000)time.append(" · максимум 10 мин");
  undo.setEnabled(!undoStack.isEmpty()&&!importing);undo.setAlpha(undo.isEnabled()?1f:.55f);
  strip.removeAllViews();
  long position=0;boolean known=true;
  for(int index=0;index<clips.size();index++){
   int i=index;Segment seg=clips.get(i);long len=0;try{len=seg.end()-seg.begin();}catch(IllegalArgumentException ignored){}
   String when=known?MontagePolicy.clock(position):"—";
   if(len==0)known=false;else position+=len;
   Button card=Home.button(home,"Клип "+(i+1)+" · "+when+"\n"+(len==0?"Проверь время":durationText(len)),i==selected?Home.MAIN_ACTION:Home.CARD,
    ()->select(i));
   card.setSelected(i==selected);
   card.setTag(seg.uri);
   Bitmap thumb=thumbnails.get(seg.uri);if(thumb!=null)thumbnail(card,thumb);else requestThumbnail(seg.uri);
   LayoutParams lp=new LayoutParams(px(148+(int)Math.min(84,len/500)),-2);lp.setMarginEnd(px(5));strip.addView(card,lp);
  }
 }
 void rebuildEdit(){
  releasePreview();edit.removeAllViews();
  if(selected<0||selected>=clips.size())return;
  Segment seg=clips.get(selected);
  label(edit,"Клип "+(selected+1)+" · "+durationText(seg.duration)+" · "+seg.width+"×"+seg.height,18,Color.WHITE).setAccessibilityHeading(true);
  LinearLayout times=new LinearLayout(home);
  rowField(times,"Начало, с",seg.from,v->{seg.from=v;refreshPreviewBounds();});
  rowField(times,"Конец, с",seg.to,v->{seg.to=v;refreshPreviewBounds();});
  edit.addView(times);
  addButton(edit,"Предпросмотр клипа",Home.MAIN_ACTION,()->preview(seg));
  row(edit,"Начало здесь",()->applyMark(true),"Конец здесь",()->applyMark(false));
  addButton(edit,"Разделить у указателя",Home.CARD,this::split);
  Spinner rotate=choice(edit,"Поворот",new String[]{"Без поворота","90° вправо","180°","90° влево"});
  rotate.setSelection(seg.turn);watch(rotate,i->{if(i!=seg.turn){checkpoint();seg.turn=i;persist();}});
  Spinner tint=choice(edit,"Цвет",new String[]{"Без изменений","Слегка светлее","Слегка контрастнее"});
  tint.setSelection(seg.color);watch(tint,i->{if(i!=seg.color){checkpoint();seg.color=i;persist();}});
  CheckBox muted=new CheckBox(home);muted.setText(seg.audio?"Убрать звук этого клипа":"В клипе нет звука");
  muted.setChecked(seg.mute);muted.setEnabled(seg.audio);muted.setMinHeight(px(48));edit.addView(muted);
  muted.setOnCheckedChangeListener((w,set)->{checkpoint();seg.mute=set;persist();rebuildEdit();});
  if(seg.audio&&!seg.mute&&music==null)
   volume(edit,"Громкость клипа",seg.gain,i->{checkpoint();seg.gain=i;persist();});
  row(edit,"← Раньше",()->move(-1),"Позже →",()->move(1));
  addButton(edit,"Убрать только из проекта",Home.CARD,()->{
   checkpoint();clips.remove(selected);select(Math.min(selected,clips.size()-1));persist();
  });
 }
 void move(int delta){
  int next=selected+delta;
  if(next<0||next>=clips.size())return;
  checkpoint();java.util.Collections.swap(clips,selected,next);selected=next;rebuildEdit();refresh();persist();
 }
 void updateMusic(){
  musicStatus.setText(music==null?"Звук клипов сохранится, если не выключен в настройках клипа.":"Музыка заменяет звук клипов. Длинная дорожка обрежется, короткая повторится.");
  musicVolume.removeAllViews();musicVolume.setVisibility(music==null?GONE:VISIBLE);
  if(music!=null)volume(musicVolume,"Громкость музыки",musicGain,i->{checkpoint();musicGain=i;persist();});
 }
 private void export(){
  if(home.film.busy||home.reading||home.modelBusy()){message("Сначала заверши обработку.");return;}
  ArrayList<Film.Clip> req=new ArrayList<>();
  try{for(Segment seg:clips)req.add(new Film.Clip(seg.uri,seg.begin(),seg.end(),seg.turn,seg.color,seg.mute,seg.gain));}
  catch(IllegalArgumentException ex){message("Проверь границы фрагментов.");return;}
  releasePreview();
  boolean started=home.film.exportTimeline(List.copyOf(req),music,aspect.getSelectedItemPosition(),
   quality.getSelectedItemPosition()==0?1080:720,framing.getSelectedItemPosition()==1,transition.getSelectedItemPosition()==1,musicGain);
  if(started){message("");persist();}
  else message("Экспорт не начался. Причина показана в строке состояния.");
 }
 private long previewStart(Segment seg){try{return seg.begin();}catch(IllegalArgumentException ex){return 0;}}
 private long previewEnd(Segment seg){try{return seg.end();}catch(IllegalArgumentException ex){return Math.min(seg.duration,MontagePolicy.MAX_MS);}}
 private void setPlayhead(long value){
  if(playable==null)return;
  long a=previewStart(playable),b=previewEnd(playable);
  playhead=Math.max(a,Math.min(b,value));
  if(sourceSeek!=null&&!scrubbing)sourceSeek.setProgress((int)(playhead-a));
  previewClock.setText("Позиция в клипе · "+MontagePolicy.clock(playhead)+" / "+MontagePolicy.clock(b));
 }
 private void refreshPreviewBounds(){
  if(playable==null||sourceSeek==null)return;
  long start=previewStart(playable),end=previewEnd(playable);
  sourceSeek.setMax((int)Math.max(1,end-start));setPlayhead(playhead);
 }
 private void select(int value){
  selected=value;
  playhead=validSelection()?previewStart(clips.get(selected)):0;
  rebuildEdit();refresh();persist();
 }
 private boolean validSelection(){return selected>=0&&selected<clips.size();}
 private void split(){
  if(!validSelection())return;
  if(full()){message("В проекте уже 12 клипов. Убери один, чтобы разделить другой.");return;}
  Segment a=clips.get(selected);
  try{
   if(!MontagePolicy.canSplit(a.begin(),playhead,a.end())){message("Поставь указатель внутри клипа: с каждой стороны должно остаться не меньше 0,35 с.");return;}
   checkpoint();Segment b=a.copy();a.to=MontagePolicy.seconds(playhead);b.from=a.to;clips.add(selected+1,b);
   select(selected+1);persist();message("Клип разделён. Исходник не изменён.");
  }catch(IllegalArgumentException ex){message("Сначала исправь границы клипа.");}
 }
 private void applyMark(boolean start){
  if(!validSelection()||!previewReady){message("Открой предпросмотр и передвинь указатель.");return;}
  Segment s=clips.get(selected);
  try{
   if(start?s.end()-playhead<MontagePolicy.MIN_MS:playhead-s.begin()<MontagePolicy.MIN_MS){message("Минимальная длина фрагмента — 0,35 с.");return;}
   checkpoint();if(start)s.from=MontagePolicy.seconds(playhead);else s.to=MontagePolicy.seconds(playhead);
   rebuildEdit();refresh();persist();message("");
  }catch(IllegalArgumentException ex){message("Сначала исправь границы клипа.");}
 }
 private void checkpoint(){
  if(restoring)return;
  undoStack.push(save());
  if(undoStack.size()>20)undoStack.removeLast();
  undo.setEnabled(true);undo.setAlpha(1f);
 }
 private void undo(){
  if(undoStack.isEmpty()||importing)return;
  restore(undoStack.pop());persist();message("Правка отменена.");
 }
 void releasePreview(){
  timer.removeCallbacks(tick);
  previewReady=false;scrubbing=false;
  if(video!=null){video.stopPlayback();video=null;}
  sourcePlayer.removeAllViews();playable=null;sourceSeek=null;playToggle=null;
  previewClock.setVisibility(GONE);
 }
 private void preview(Segment seg){
  releasePreview();playable=seg;
  final long begin,end;
  try{begin=seg.begin();end=seg.end();}catch(IllegalArgumentException ex){message("Сначала исправь границы клипа.");return;}
  VideoView chosen=new VideoView(home);video=chosen;
  LayoutParams lp=new LayoutParams(-1,px(210));sourcePlayer.addView(chosen,lp);
  sourceSeek=new SeekBar(home);sourceSeek.setContentDescription("Позиция в выбранном клипе");
  sourceSeek.setMinimumHeight(px(48));sourceSeek.setMax((int)(end-begin));sourcePlayer.addView(sourceSeek);
  playToggle=addButton(sourcePlayer,"Воспроизвести",Home.CARD,()->{
   if(!previewReady||video==null)return;
   if(video.isPlaying()){video.pause();playToggle.setText("Воспроизвести");}
   else{
    if(playhead>=previewEnd(seg)){setPlayhead(previewStart(seg));video.seekTo((int)Math.min(Integer.MAX_VALUE,playhead));}
    video.start();playToggle.setText("Пауза");
   }
  });
  playToggle.setEnabled(false);sourceSeek.setEnabled(false);
  sourceSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onStartTrackingTouch(SeekBar bar){scrubbing=true;if(video!=null){video.pause();playToggle.setText("Воспроизвести");}}
   public void onStopTrackingTouch(SeekBar bar){scrubbing=false;}
   public void onProgressChanged(SeekBar bar,int progress,boolean user){
    if(!user||chosen!=video||!previewReady)return;
    setPlayhead(previewStart(seg)+progress);
    chosen.seekTo((int)Math.min(Integer.MAX_VALUE,playhead));
   }
  });
  chosen.setOnPreparedListener(mp->{
   if(chosen!=video)return;
   previewReady=true;sourceSeek.setEnabled(true);playToggle.setEnabled(true);
   float gain=seg.mute||music!=null?0f:seg.gain*.01f;mp.setVolume(gain,gain);
   setPlayhead(Math.max(begin,Math.min(end,playhead)));
   chosen.seekTo((int)Math.min(Integer.MAX_VALUE,playhead));
   previewClock.setVisibility(VISIBLE);timer.post(tick);
  });
  chosen.setOnCompletionListener(mp->{if(chosen==video&&playToggle!=null)playToggle.setText("Воспроизвести");});
  chosen.setOnErrorListener((mp,what,extra)->{if(chosen==video){releasePreview();message("Не удалось открыть предпросмотр исходника.");}return true;});
  chosen.setVideoURI(seg.uri);
  chosen.post(()->{if(video==chosen)chosen.requestRectangleOnScreen(new android.graphics.Rect(0,0,chosen.getWidth(),chosen.getHeight()));});
 }
 private void thumbnail(Button button,Bitmap bitmap){
  BitmapDrawable icon=new BitmapDrawable(getResources(),bitmap);icon.setBounds(0,0,px(104),px(58));
  button.setCompoundDrawables(null,icon,null,null);button.setCompoundDrawablePadding(px(5));
 }
 private void requestThumbnail(Uri uri){
  if(loadingThumbs.contains(uri)||missingThumbs.contains(uri)||!loadingThumbs.isEmpty())return;
  loadingThumbs.add(uri);
  new Thread(()->{
   Bitmap frame=null;
   try(MediaMetadataRetriever r=new MediaMetadataRetriever()){
    r.setDataSource(home,uri);frame=r.getScaledFrameAtTime(0,MediaMetadataRetriever.OPTION_CLOSEST_SYNC,160,90);
   }catch(Exception ignored){}
   Bitmap found=frame;
   home.runOnUiThread(()->{
    loadingThumbs.remove(uri);if(home.isDestroyed())return;
    if(found!=null){
     thumbnails.put(uri,found);
     for(int i=0;i<strip.getChildCount();i++){
      View view=strip.getChildAt(i);
      if(view instanceof Button button&&uri.equals(button.getTag()))thumbnail(button,found);
     }
    }else if(missingThumbs.size()<64)missingThumbs.add(uri);
    for(Segment seg:clips){
     if(thumbnails.get(seg.uri)==null&&!missingThumbs.contains(seg.uri)){
      if(missingThumbs.size()<64)requestThumbnail(seg.uri);break;
     }
    }
   });
  },"andrik-timeline-thumbnail").start();
 }
 private void retain(Uri uri){
  try{home.getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}
  catch(SecurityException ignored){}
 }
 private void loadDraft(){
  String saved=draft.getString("project",null);
  if(saved==null)return;
  try{
   Bundle state=MontageDraft.decode(saved);
   HashSet<String> readable=new HashSet<>();
   for(android.content.UriPermission permission:home.getContentResolver().getPersistedUriPermissions())
    if(permission.isReadPermission())readable.add(permission.getUri().toString());
   int n=state.getInt("count"),kept=0;boolean skipped=false;
   for(int i=0;i<Math.min(n,CAP);i++){
    Bundle clip=state.getBundle("clip."+i);
    if(clip!=null&&readable.contains(clip.getString("uri"))){state.putBundle("clip."+kept++,clip);}
    else skipped=true;
   }
   state.putInt("count",kept);
   if(kept>0)state.putInt("selected",Math.max(0,Math.min(state.getInt("selected",-1),kept-1)));
   String soundtrack=state.getString("music");
   if(soundtrack!=null&&!readable.contains(soundtrack)){state.remove("music");skipped=true;}
   restore(state);
   if(skipped)notice.setText("Некоторые файлы черновика недоступны. Добавь их снова.");
  }catch(Exception ignored){}
 }
 private void persist(){
  if(restoring||export==null)return;
  try{draft.edit().putString("project",MontageDraft.encode(save())).apply();}
  catch(Exception ignored){}
 }
 Bundle save(){
  Bundle state=new Bundle();state.putInt("selected",selected);
  state.putInt("aspect",aspect.getSelectedItemPosition());state.putInt("quality",quality.getSelectedItemPosition());
  state.putInt("framing",framing.getSelectedItemPosition());state.putInt("transition",transition.getSelectedItemPosition());
  state.putInt("musicGain",musicGain);if(music!=null)state.putString("music",music.toString());
  state.putInt("count",clips.size());
  for(int i=0;i<clips.size();i++){
   Segment seg=clips.get(i);Bundle clip=new Bundle();
   clip.putString("uri",seg.uri.toString());clip.putLong("duration",seg.duration);
   clip.putInt("width",seg.width);clip.putInt("height",seg.height);clip.putBoolean("audio",seg.audio);
   clip.putString("from",seg.from);clip.putString("to",seg.to);clip.putInt("turn",seg.turn);clip.putInt("color",seg.color);clip.putInt("gain",seg.gain);clip.putBoolean("mute",seg.mute);
   state.putBundle("clip."+i,clip);
  }
  return state;
 }
 void restore(Bundle state){
  if(state==null)return;
  restoring=true;clips.clear();music=null;
  for(int i=0;i<Math.min(CAP,state.getInt("count"));i++){
   Bundle c=state.getBundle("clip."+i);if(c==null||c.getString("uri")==null)continue;
   Uri uri=Uri.parse(c.getString("uri"));if(!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()))continue;
   Segment seg=new Segment(uri,c.getLong("duration"),c.getInt("width"),c.getInt("height"),c.getBoolean("audio"));
   seg.from=c.getString("from","0");seg.to=c.getString("to",seg.to);seg.turn=c.getInt("turn");seg.color=c.getInt("color");seg.gain=Math.max(0,Math.min(100,c.getInt("gain",100)));seg.mute=c.getBoolean("mute");
   clips.add(seg);
  }
  selected=Math.min(state.getInt("selected",-1),clips.size()-1);
  aspect.setSelection(state.getInt("aspect"));quality.setSelection(state.getInt("quality"));
  framing.setSelection(state.getInt("framing"));transition.setSelection(state.getInt("transition"));
  musicGain=Math.max(0,Math.min(100,state.getInt("musicGain",100)));
  String savedMusic=state.getString("music");if(savedMusic!=null){Uri uri=Uri.parse(savedMusic);if(ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()))music=uri;}
  updateMusic();select(selected);restoring=false;
 }
 private int px(int dp){return Home.px(home,dp);}
 private TextView label(LinearLayout parent,String text,int sp,int color){
  TextView v=new TextView(home);v.setText(text);v.setTextSize(sp>=17?17:sp>=15?15:14);if(sp>=17)v.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);v.setTextColor(color);v.setPadding(0,px(8),0,px(4));parent.addView(v);return v;
 }
 private Button addButton(LinearLayout parent,String text,int color,Runnable r){
  Button b=Home.button(home,text,color,r);
  LayoutParams p=new LayoutParams(-1,-2);p.setMargins(0,px(4),0,px(4));parent.addView(b,p);return b;
 }
 private void row(LinearLayout parent,String a,Runnable ra,String b,Runnable rb){
  LinearLayout pair=new LinearLayout(home);
  LayoutParams left=new LayoutParams(0,-2,1);left.setMarginEnd(px(6));
  pair.addView(Home.button(home,a,Home.CARD,ra),left);pair.addView(Home.button(home,b,Home.CARD,rb),new LayoutParams(0,-2,1));
  parent.addView(pair);
 }
 private void rowField(LinearLayout parent,String name,String value,java.util.function.Consumer<String> onChange){
  LinearLayout col=new LinearLayout(home);col.setOrientation(VERTICAL);parent.addView(col,new LayoutParams(0,-2,1));
  TextView lab=label(col,name,14,Home.SUBTLE);
  EditText e=new EditText(home);e.setId(View.generateViewId());lab.setLabelFor(e.getId());e.setTextColor(Color.WHITE);
  e.setSingleLine(true);e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
  e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(13)});
  e.setBackground(Home.bg(home,Home.CARD));e.setTextSize(15);e.setPadding(px(12),px(8),px(12),px(8));e.setMinHeight(px(48));
  e.setText(value);col.addView(e,new LayoutParams(-1,-2));
  boolean[] marked={false};
  e.setOnFocusChangeListener((v,focus)->{if(!focus)marked[0]=false;});
  e.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence old,int start,int count,int after){}
   public void onTextChanged(CharSequence value,int start,int before,int count){
    if(!marked[0]){checkpoint();marked[0]=true;}
    onChange.accept(value.toString());refresh();persist();
   }
   public void afterTextChanged(Editable unused){}
  });
 }
 private void volume(LinearLayout parent,String name,int value,java.util.function.IntConsumer done){
  TextView info=label(parent,name+" · "+value+"%",14,Home.SUBTLE);
  SeekBar bar=new SeekBar(home);bar.setMinimumHeight(px(48));bar.setMax(100);bar.setProgress(value);
  bar.setContentDescription(name);parent.addView(bar,new LayoutParams(-1,-2));
  bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   private boolean dragging;private int saved=value;
   public void onStartTrackingTouch(SeekBar view){dragging=true;}
   public void onStopTrackingTouch(SeekBar view){dragging=false;commit(view.getProgress());}
   public void onProgressChanged(SeekBar view,int current,boolean user){info.setText(name+" · "+current+"%");if(user&&!dragging)commit(current);}
   private void commit(int current){if(saved!=current){done.accept(current);saved=current;}}
  });
 }
 private Spinner choice(LinearLayout parent,String name,String[] entries){
  TextView lab=label(parent,name,14,Home.SUBTLE);
  Spinner s=new Spinner(home,Spinner.MODE_DROPDOWN);s.setId(View.generateViewId());lab.setLabelFor(s.getId());s.setMinimumHeight(px(48));
  s.setBackground(Home.tapBg(home,Home.CARD));
  s.setPopupBackgroundDrawable(Home.bg(home,Home.PAGE));
  s.setAdapter(new ArrayAdapter<String>(home,android.R.layout.simple_spinner_item,entries){
   private TextView item(int position,boolean menu){
    TextView t=new TextView(home);t.setText(entries[position]);t.setTextColor(Color.WHITE);
    t.setTextSize(15);t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
    t.setPadding(px(14),px(10),px(14),px(10));t.setMinHeight(px(50));
    t.setGravity(android.view.Gravity.CENTER_VERTICAL|android.view.Gravity.START);
    if(!menu){
     android.graphics.drawable.Drawable arrow=Home.arrow(home);
     arrow.setAutoMirrored(false);
     t.setCompoundDrawablesRelativeWithIntrinsicBounds(null,null,arrow,null);
     t.setCompoundDrawablePadding(px(6));
    }else if(position==s.getSelectedItemPosition())t.setTextColor(Home.ACCENT);
    return t;
   }
   public View getView(int p,View old,android.view.ViewGroup group){return item(p,false);}
   public View getDropDownView(int p,View old,android.view.ViewGroup group){return item(p,true);}
  });
  LayoutParams lp=new LayoutParams(-1,-2);lp.bottomMargin=px(6);parent.addView(s,lp);return s;
 }
 private void watch(Spinner s,java.util.function.IntConsumer listener){
  s.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
   public void onItemSelected(AdapterView<?> parent,View view,int pos,long id){listener.accept(pos);}
   public void onNothingSelected(AdapterView<?> parent){}
  });
 }
}
