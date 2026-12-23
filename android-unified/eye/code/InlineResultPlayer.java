package com.andrikmetal.eyelocal;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.VideoView;

/** Inline, owner-local preview of a completed export. Never starts sound automatically. */
final class InlineResultPlayer extends LinearLayout {
 private final Handler timer=new Handler(Looper.getMainLooper());
 private final FrameLayout frame;
 private final TextView label,clock,details,problem;
 private final SeekBar slider;
 private final Button offerVps,folder,work,repeat;
 private final Button toggle,notes,share;
 private Uri source,exportToShare;
 private VideoView video;
 private int position,duration;
 private boolean ready,dragging,wantPlayback,finished,sectionVisible=true;
 private final Runnable tick=new Runnable(){
  @Override public void run(){
   if(video==null||!ready||!wantPlayback||!isShown())return;
   if(!dragging)showTime(video.getCurrentPosition());
   timer.postDelayed(this,200);
  }
 };

 InlineResultPlayer(Context c){
  super(c);
  setOrientation(VERTICAL);
  int pad=Home.px(c,12);
  setPadding(pad,pad,pad,pad);
  setBackground(Home.bg(c,0xff0e263b));
  label=text(c,16,Color.WHITE);
  label.setAccessibilityHeading(true);
  addView(label,new LayoutParams(-1,-2));
  frame=new FrameLayout(c);
  frame.setBackgroundColor(0xff030a11);
  frame.setClipChildren(true);
  LayoutParams image=new LayoutParams(-1,Home.px(c,235));
  image.topMargin=Home.px(c,8);
  addView(frame,image);
  frame.setVisibility(GONE);
  clock=text(c,14,0xffbde9ff);
  clock.setGravity(Gravity.CENTER_HORIZONTAL);
  addView(clock,new LayoutParams(-1,-2));
  slider=new SeekBar(c);
  slider.setContentDescription("Перемотка готового видео");
  slider.setProgressTintList(ColorStateList.valueOf(0xff66ebdc));
  slider.setThumbTintList(ColorStateList.valueOf(0xff66ebdc));
  slider.setKeyProgressIncrement(1000);
  addView(slider,new LayoutParams(-1,Home.px(c,42)));
  slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   @Override public void onStartTrackingTouch(SeekBar s){dragging=true;}
   @Override public void onProgressChanged(SeekBar s,int value,boolean user){
    if(!user||!ready)return;
    position=PlaybackClock.bounded(value,duration);
    clock.setText(PlaybackClock.timeline(position,duration));
    if(!dragging)seek(position);
   }
   @Override public void onStopTrackingTouch(SeekBar s){
    dragging=false;
    if(ready)seek(s.getProgress());
   }
  });
  LinearLayout row=new LinearLayout(c);
  toggle=Home.button(c,"Посмотреть",0xff10433f,this::toggle);
  Button close=Home.button(c,"Свернуть",0xff192d46,this::collapse);
  row.addView(toggle,new LayoutParams(0,-2,1.2f));
  LayoutParams closeParams=new LayoutParams(0,-2,1);
  closeParams.setMarginStart(Home.px(c,8));
  row.addView(close,closeParams);
  addView(row,new LayoutParams(-1,-2));
  repeat=resultAction(c,"Повторить",()->{
   if(exportToShare!=null&&getContext() instanceof Home h&&h.film.canRepeatShort(exportToShare)){pause();h.film.repeatShort(exportToShare);}
  });
  repeat.setContentDescription("Повторить Shorts: изменить настройки и собрать новую копию из исходника");
  share=Home.button(c,"Поделиться",0xff14364e,this::shareExport);
  share.setVisibility(GONE);
  LayoutParams shareSpace=new LayoutParams(-1,-2);
  shareSpace.topMargin=Home.px(c,6);
  addView(share,shareSpace);
  offerVps=resultAction(c,"Отправить на VPS",()->{if(exportToShare!=null&&getContext() instanceof Home h)h.sendVideoResult(exportToShare);});
  folder=resultAction(c,"Открыть папку",()->{if(getContext() instanceof Home h)h.openExportFolder();});
  work=resultAction(c,"Продолжить монтаж",()->{if(getContext() instanceof Home h)h.continueMontage();});
  problem=text(c,14,0xffffbdad);
  problem.setVisibility(GONE);
  addView(problem,new LayoutParams(-1,-2));
  notes=Home.button(c,"Отчёт обработки",0xff192d46,()->detailsToggle());
  notes.setVisibility(GONE);
  addView(notes,new LayoutParams(-1,-2));
  details=text(c,14,0xffbed9ee);
  details.setTextIsSelectable(true);
  details.setVisibility(GONE);
  addView(details,new LayoutParams(-1,-2));
  setVisibility(GONE);
  slider.setEnabled(false);
 }

 private Button resultAction(Context c,String label,Runnable call){
  Button result=Home.button(c,label,Home.CARD,call);result.setVisibility(GONE);
  LayoutParams lp=new LayoutParams(-1,-2);lp.topMargin=Home.px(c,6);addView(result,lp);return result;
 }
 void landscape(boolean wide){
  int h=wide?Math.max(112,Math.min(235,getResources().getConfiguration().screenHeightDp-180)):235;
  var lp=(LinearLayout.LayoutParams)frame.getLayoutParams();lp.height=Home.px(getContext(),h);frame.setLayoutParams(lp);
 }
 void hidePreview(){collapse();}
 private static TextView text(Context c,int sp,int color){
  TextView t=new TextView(c);t.setTextColor(color);t.setTextSize(sp);
  t.setPadding(0,Home.px(c,5),0,Home.px(c,5));return t;
 }
 void showResult(Uri uri,long length){show(uri,length,false);}
 void showExport(Uri uri,long length){show(uri,length,true);}
 private void show(Uri uri,long length,boolean isExport){
  if(uri==null||!"content".equals(uri.getScheme()))return;
  exportToShare=isExport&&"media".equals(uri.getAuthority())?uri:null;
  for(Button b:new Button[]{share,offerVps,folder,work})b.setVisibility(exportToShare==null?GONE:VISIBLE);
  refreshRepeat();
  boolean same=uri.equals(source);
  if(!same){
   releaseMedia(false);
   source=uri;duration=PlaybackClock.bounded(length,length);
   position=0;finished=false;
   details.setText("");details.setVisibility(GONE);notes.setVisibility(GONE);
  }
  if(sectionVisible)setVisibility(VISIBLE);
  label.setText(duration>0?"Готовый ролик · "+PlaybackClock.duration(duration):"Готовый ролик");
  showTime(position);
 }
 void refreshRepeat(){
  repeat.setVisibility(getContext() instanceof Home h&&h.film.canRepeatShort(exportToShare)?VISIBLE:GONE);
 }
 private void shareExport(){
  Uri target=exportToShare;
  if(target==null||!target.equals(source)||!isShown())return;
  Intent send=new Intent(Intent.ACTION_SEND).setType("video/mp4")
   .putExtra(Intent.EXTRA_STREAM,target)
   .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
  send.setClipData(ClipData.newRawUri("ANDRIK MP4",target));
  try{
   pause();
   getContext().startActivity(Intent.createChooser(send,"Поделиться видео")
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
  }catch(ActivityNotFoundException|SecurityException e){
   problem.setText("Не удалось открыть меню отправки. Файл остался в Movies/ANDRIK.");
   problem.setVisibility(VISIBLE);
  }
 }
 void setDetails(String report){
  details.setText(report);notes.setVisibility(VISIBLE);
 }
 private void detailsToggle(){
  boolean open=details.getVisibility()==VISIBLE;
  details.setVisibility(open?GONE:VISIBLE);
  notes.setText(open?"Отчёт обработки":"Скрыть отчёт");
 }
 void section(boolean visible){
  sectionVisible=visible;
  if(!visible){releaseMedia(true);setVisibility(GONE);}
  else if(source!=null)setVisibility(VISIBLE);
 }
 private void collapse(){releaseMedia(true);setVisibility(GONE);}
 private void showTime(int value){
  position=PlaybackClock.bounded(value,duration);
  slider.setMax(Math.max(1,duration));slider.setProgress(position);
  clock.setText(PlaybackClock.timeline(position,duration));
 }
 private void seek(int target){
  if(video==null||!ready)return;
  boolean resume=wantPlayback;
  finished=target>=duration;
  video.seekTo(Math.min(Math.max(0,duration-1),target));
  if(finished&&resume)pause();
  showTime(target);
 }
 private void toggle(){
  if(source==null||!isShown())return;
  if(video==null){startLoad();return;}
  if(!ready||wantPlayback){pause();return;}
  if(finished||position>=duration){
   finished=false;video.seekTo(0);showTime(0);
  }
  wantPlayback=true;video.start();toggle.setText("Пауза");
  timer.removeCallbacks(tick);timer.post(tick);
 }
 private void startLoad(){
  problem.setVisibility(GONE);
  if(finished){finished=false;showTime(0);}
  wantPlayback=true;
  final VideoView current=new VideoView(getContext());
  video=current;
  frame.addView(current,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
  frame.setVisibility(VISIBLE);
  current.setContentDescription("Готовый ролик");
  toggle.setText("Отменить запуск");
  current.setOnPreparedListener(mp->{
   if(video!=current)return;
   if(!isShown()){releaseMedia(true);return;}
   int length=current.getDuration();
   if(length<=0){playbackError(current);return;}
   duration=length;ready=true;slider.setEnabled(true);
   showTime(position);
   label.setText("Готовый ролик · "+PlaybackClock.duration(duration));
   current.seekTo(Math.min(position,Math.max(0,duration-1)));
   if(wantPlayback){current.start();toggle.setText("Пауза");timer.post(tick);}
   else toggle.setText("Посмотреть");
  });
  current.setOnCompletionListener(mp->{
   if(video!=current)return;
   wantPlayback=false;finished=true;timer.removeCallbacks(tick);
   showTime(duration);toggle.setText("Сначала");
  });
  current.setOnErrorListener((mp,what,extra)->{playbackError(current);return true;});
  try{current.setVideoURI(source);}catch(RuntimeException e){playbackError(current);}
 }
 private void playbackError(VideoView current){
  if(video!=current)return;
  releaseMedia(false);
  problem.setText("Не удалось воспроизвести здесь. Сохранённый файл остался в Movies/ANDRIK.");
  problem.setVisibility(VISIBLE);
  toggle.setText("Запустить снова");
 }
 void pause(){
  timer.removeCallbacks(tick);wantPlayback=false;
  if(!ready){releaseMedia(true);return;}
  if(video!=null&&!finished){video.pause();if(!dragging)showTime(video.getCurrentPosition());}
  toggle.setText(finished?"Сначала":"Посмотреть");
 }
 void releaseMedia(boolean keepPosition){
  timer.removeCallbacks(tick);
  VideoView current=video;video=null;
  if(current!=null){
   if(keepPosition&&ready&&!dragging&&!finished)position=PlaybackClock.bounded(current.getCurrentPosition(),duration);
   current.setOnPreparedListener(null);current.setOnCompletionListener(null);current.setOnErrorListener(null);
   current.stopPlayback();frame.removeView(current);
  }
  if(!keepPosition){finished=false;position=0;}
  ready=false;dragging=false;wantPlayback=false;
  frame.setVisibility(GONE);slider.setEnabled(false);
  showTime(position);
  toggle.setText(finished?"Сначала":"Посмотреть");
 }
 @Override protected void onDetachedFromWindow(){releaseMedia(true);super.onDetachedFromWindow();}
}
