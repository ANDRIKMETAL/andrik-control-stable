package com.andrikmetal.eyelocal;

import android.content.ContentResolver;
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
 private final TextView notice, time, musicStatus, previewClock;
 private final LinearLayout strip, edit, sourcePlayer;
 private final HorizontalScrollView stripScroll;
 private final Spinner aspect, quality, framing, transition;
 private final Button export, add;
 private VideoView video;
 private MediaController mediaControls;
 private final Handler timer=new Handler(Looper.getMainLooper());
 private final Runnable tick=new Runnable() {
  @Override public void run(){
   if(video==null||!isShown())return;
   previewClock.setText(MontagePolicy.clock(Math.max(0,video.getCurrentPosition()))+" / "+MontagePolicy.clock(Math.max(0,video.getDuration())));
   timer.postDelayed(this,200);
  }
 };
 private static final class Segment {
  final Uri uri; final long duration; final int width,height; final boolean audio;
  String from="0",to; int turn,color; boolean mute;
  Segment(Uri uri,long duration,int width,int height,boolean audio){
   this.uri=uri;this.duration=duration;this.width=width;this.height=height;this.audio=audio;
   to=MontagePolicy.seconds(Math.min(duration,600_000));
  }
  long begin(){return MontagePolicy.milliseconds(from);}
  long end(){long a=begin(),b=MontagePolicy.milliseconds(to);if(b>duration||b-a<350)throw new IllegalArgumentException();return b;}
 }
 MontageProject(Home home){
  super(home);this.home=home;setOrientation(VERTICAL);
  label(this,"Порядок клипов слева направо. Монтаж сохраняется новой копией, исходники не меняются.",15,Home.SUBTLE);
  add=addButton(this,"+ Добавить видео",Home.MAIN_ACTION,()->home.pickMontage(false));
  time=label(this,"",15,Home.ACCENT);time.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
  stripScroll=new HorizontalScrollView(home);stripScroll.setHorizontalScrollBarEnabled(true);
  strip=new LinearLayout(home);stripScroll.addView(strip);addView(stripScroll);
  edit=new LinearLayout(home);edit.setOrientation(VERTICAL);addView(edit);
  sourcePlayer=new LinearLayout(home);sourcePlayer.setOrientation(VERTICAL);addView(sourcePlayer);
  previewClock=label(this,"",13,Home.SUBTLE);previewClock.setVisibility(GONE);
  label(this,"Экспорт и звук",17,Color.WHITE).setAccessibilityHeading(true);
  aspect=choice(this,"Формат",new String[]{"Как у первого клипа","Вертикальный 9:16","Горизонтальный 16:9"});
  quality=choice(this,"Разрешение",new String[]{"До 1080p","До 720p"});
  framing=choice(this,"Заполнение",new String[]{"Весь кадр · с полями","Заполнить · обрезка по центру"});
  TextView reason=label(this,"Чтобы изменить заполнение, выбери формат 9:16 или 16:9.",13,Home.SUBTLE);
  framing.setEnabled(false);framing.setAlpha(.62f);
  watch(aspect,i->{framing.setEnabled(i!=0);framing.setAlpha(i!=0?1f:.62f);reason.setVisibility(i==0?VISIBLE:GONE);});
  transition=choice(this,"Переход между клипами",new String[]{"Обычная склейка","Затемнение между клипами"});
  row(this,"Выбрать музыку",()->home.pickMontage(true),"Убрать музыку",()->{music=null;updateMusic();});
  musicStatus=label(this,"",14,Home.SUBTLE);
  export=addButton(this,"Сохранить видео в MP4",Home.MAIN_ACTION,this::export);
  notice=label(this,"",14,0xffffd6aa);notice.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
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
     music=uris.get(0);updateMusic();message("");return;
    }
    if(!results.isEmpty()){
     clips.addAll(results);selected=clips.size()-1;rebuildEdit();refresh();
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
  strip.removeAllViews();
  long position=0;boolean known=true;
  for(int index=0;index<clips.size();index++){
   int i=index;Segment seg=clips.get(i);long len=0;try{len=seg.end()-seg.begin();}catch(IllegalArgumentException ignored){}
   String when=known?MontagePolicy.clock(position):"—";
   if(len==0)known=false;else position+=len;
   Button card=Home.button(home,"Клип "+(i+1)+" · "+when+"\n"+(len==0?"Проверь время":durationText(len)),i==selected?Home.MAIN_ACTION:Home.CARD,
    ()->{selected=i;rebuildEdit();refresh();});
   card.setSelected(i==selected);
   LayoutParams lp=new LayoutParams(px(148+(int)Math.min(84,len/500)),-2);lp.setMarginEnd(px(5));strip.addView(card,lp);
  }
 }
 void rebuildEdit(){
  releasePreview();edit.removeAllViews();
  if(selected<0||selected>=clips.size())return;
  Segment seg=clips.get(selected);
  label(edit,"Клип "+(selected+1)+" · "+durationText(seg.duration)+" · "+seg.width+"×"+seg.height,18,Color.WHITE).setAccessibilityHeading(true);
  LinearLayout times=new LinearLayout(home);
  rowField(times,"Начало, с",seg.from,v->{seg.from=v;refresh();});
  rowField(times,"Конец, с",seg.to,v->{seg.to=v;refresh();});
  edit.addView(times);
  Spinner rotate=choice(edit,"Поворот",new String[]{"Без поворота","90° вправо","180°","90° влево"});
  rotate.setSelection(seg.turn);watch(rotate,i->seg.turn=i);
  Spinner tint=choice(edit,"Цвет",new String[]{"Без изменений","Слегка светлее","Слегка контрастнее"});
  tint.setSelection(seg.color);watch(tint,i->seg.color=i);
  CheckBox muted=new CheckBox(home);muted.setText(seg.audio?"Убрать звук этого клипа":"В клипе нет звука");
  muted.setChecked(seg.mute);muted.setEnabled(seg.audio);muted.setMinHeight(px(48));edit.addView(muted);
  muted.setOnCheckedChangeListener((w,set)->seg.mute=set);
  addButton(edit,"Просмотреть исходный клип",Home.CARD,()->preview(seg));
  row(edit,"← Раньше",()->move(-1),"Позже →",()->move(1));
  addButton(edit,"Убрать только из проекта",Home.CARD,()->{
   clips.remove(selected);selected=Math.min(selected,clips.size()-1);rebuildEdit();refresh();
  });
 }
 void move(int delta){
  int next=selected+delta;
  if(next<0||next>=clips.size())return;
  java.util.Collections.swap(clips,selected,next);selected=next;rebuildEdit();refresh();
 }
 void updateMusic(){musicStatus.setText(music==null?"Звук клипов сохранится, если не выключен в настройках клипа.":"Музыка заменит звук клипов. Длинная дорожка обрежется, короткая повторится.");}
 private void export(){
  if(home.film.busy||home.reading||home.modelBusy()){message("Сначала заверши обработку.");return;}
  ArrayList<Film.Clip> req=new ArrayList<>();
  try{for(Segment seg:clips)req.add(new Film.Clip(seg.uri,seg.begin(),seg.end(),seg.turn,seg.color,seg.mute));}
  catch(IllegalArgumentException ex){message("Проверь границы фрагментов.");return;}
  releasePreview();
  boolean started=home.film.exportTimeline(List.copyOf(req),music,aspect.getSelectedItemPosition(),
   quality.getSelectedItemPosition()==0?1080:720,framing.getSelectedItemPosition()==1,transition.getSelectedItemPosition()==1);
  if(started){message("");home.showPanel("video-master");}
  else message("Экспорт не начался. Причина показана в строке состояния.");
 }
 void releasePreview(){
  timer.removeCallbacks(tick);
  if(mediaControls!=null){mediaControls.hide();mediaControls=null;}
  if(video!=null){video.stopPlayback();sourcePlayer.removeView(video);video=null;}
  previewClock.setVisibility(GONE);
 }
 private void preview(Segment seg){
  releasePreview();
  VideoView chosen=new VideoView(home);video=chosen;
  LayoutParams lp=new LayoutParams(-1,px(210));sourcePlayer.addView(chosen,lp);
  mediaControls=new MediaController(home);
  chosen.setMediaController(mediaControls);
  chosen.setOnPreparedListener(mp->{
   if(chosen!=video)return;
   try{chosen.seekTo((int)Math.min(Integer.MAX_VALUE,seg.begin()));}catch(IllegalArgumentException ignored){}
   previewClock.setVisibility(VISIBLE);timer.post(tick);
  });
  chosen.setOnErrorListener((mp,what,extra)->{if(chosen==video){releasePreview();message("Не удалось открыть предпросмотр исходника.");}return true;});
  chosen.setVideoURI(seg.uri);chosen.start();
  chosen.post(()->{if(video==chosen)chosen.requestRectangleOnScreen(new android.graphics.Rect(0,0,chosen.getWidth(),chosen.getHeight()));});
 }
 Bundle save(){
  Bundle state=new Bundle();state.putInt("selected",selected);
  state.putInt("aspect",aspect.getSelectedItemPosition());state.putInt("quality",quality.getSelectedItemPosition());
  state.putInt("framing",framing.getSelectedItemPosition());state.putInt("transition",transition.getSelectedItemPosition());
  if(music!=null)state.putString("music",music.toString());
  state.putInt("count",clips.size());
  for(int i=0;i<clips.size();i++){
   Segment seg=clips.get(i);Bundle clip=new Bundle();
   clip.putString("uri",seg.uri.toString());clip.putLong("duration",seg.duration);
   clip.putInt("width",seg.width);clip.putInt("height",seg.height);clip.putBoolean("audio",seg.audio);
   clip.putString("from",seg.from);clip.putString("to",seg.to);clip.putInt("turn",seg.turn);clip.putInt("color",seg.color);clip.putBoolean("mute",seg.mute);
   state.putBundle("clip."+i,clip);
  }
  return state;
 }
 void restore(Bundle state){
  if(state==null)return;
  clips.clear();
  for(int i=0;i<Math.min(CAP,state.getInt("count"));i++){
   Bundle c=state.getBundle("clip."+i);if(c==null||c.getString("uri")==null)continue;
   Uri uri=Uri.parse(c.getString("uri"));if(!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()))continue;
   Segment seg=new Segment(uri,c.getLong("duration"),c.getInt("width"),c.getInt("height"),c.getBoolean("audio"));
   seg.from=c.getString("from","0");seg.to=c.getString("to",seg.to);seg.turn=c.getInt("turn");seg.color=c.getInt("color");seg.mute=c.getBoolean("mute");
   clips.add(seg);
  }
  selected=Math.min(state.getInt("selected",-1),clips.size()-1);
  aspect.setSelection(state.getInt("aspect"));quality.setSelection(state.getInt("quality"));
  framing.setSelection(state.getInt("framing"));transition.setSelection(state.getInt("transition"));
  String savedMusic=state.getString("music");if(savedMusic!=null){Uri uri=Uri.parse(savedMusic);if(ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()))music=uri;}
  updateMusic();rebuildEdit();refresh();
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
  e.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence old,int start,int count,int after){}
   public void onTextChanged(CharSequence value,int start,int before,int count){onChange.accept(value.toString());}
   public void afterTextChanged(Editable unused){}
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
