package com.andrikmetal.eyelocal;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A single project-time ruler, with stacked read-only video and editable soundtrack lanes. */
final class AudioCutLane extends LinearLayout {
 /** Project interval and optional source interval for real waveform alignment. */
 record Span(long fromMs,long toMs,String label,long sourceFromMs,long sourceToMs){
  Span(long fromMs,long toMs,String label){this(fromMs,toMs,label,0,Math.max(0,toMs-fromMs));}
  Span{if(label==null)label="";}
 }
 /** Suggested party points are not project edit/split markers. */
 record Join(long at,int incoming,boolean effect){}
 record ZoomKey(long at,int clip){}
 record PartMarker(int track,long projectMs,int kind,int key){}
 interface Actions {
  default void seek(long projectMs){}
  default void select(int index){}
  /** The second index is the final position after removal and reinsertion. */
  default void move(int from,int to){}
  default void split(long projectMs){}
  default void addMarker(long projectMs){}
  default void trim(int index){}
  default void delete(int index){}
  default void join(int leftIndex){}
  default void select(int track,int index){if(track==0)select(index);}
  default void move(int track,int from,int to){if(track==0)move(from,to);}
  default void moveVideo(int from,int to){}
  default void dragStarted(){}
  default void split(int track,long projectMs){if(track==0)split(projectMs);}
  default void trim(int track,int index){if(track==0)trim(index);}
  default void delete(int track,int index){if(track==0)delete(index);}
  default void join(int track,int leftIndex){if(track==0)join(leftIndex);}
  default void scanWave(int track){}
  default void findParts(int track){}
  default void openPartMarker(PartMarker mark){}
  default void fadeTrack(int track){}
  default void addAudio(int track){}
  default void splitAtMarkers(){}
  default void removeMarker(){}
  default void openVideo(int index){}
  default void openJoin(int incoming){}
  default void splitVideo(long projectMs){}
  default void autoMarks(int track){}
  default void openTitles(int index){}
  default void openEffects(int index){}
 }
 private static final long[] STEPS={100,250,500,1000,2000,5000,10000,15000,30000,60000,120000,300000,600000};
 private static final int PAPER=0xff202126,GRID=0xff494b54,VIDEO=0xff35383f,VIDEO_EDGE=0xff555962,
          AUDIO=0xff24464c,AUDIO_EDGE=0xff5fb1b3,HIT=0xff70ecff,SELECT=0xfff0f7ff,MARKER=0xffffbf63,PLAY=0xfff4f7fb;
 private static final int[] PART_COLORS={0xffff8c7c,0xff78e6a3,0xffd4a0ff,0xffffc363};
 private static final String[] PART_NAMES={"● Барабаны","■ Гитара","▲ Вокал","◆ Возможный гроул"};
 private static final int MAX_PARTS=1800,VIDEO_ROW=-2;
 private final Actions actions;
 private final HorizontalScrollView scroll;
 private final TrackCanvas lanes;
 private final TextView clock,zoomLabel,partLegend,selection;
 private final Button less,more,split,videoSplit,autoMarks,mark,trim,drop,trackToggle,advanced;
 private int shownZoom=-1;
 private final int rulerHeight,videoHeight,audioHeight,extraHeight,gutter;
 private final LinearLayout laneRow,labels;
 private final ScaleGestureDetector pinch;
 private boolean multigesture;
 private List<Bitmap> frames=List.of();
 private List<Join> joins=List.of();
 private int selectedVideo=-1;
 private List<ZoomKey> zoomKeys=List.of();
 void zoomKeys(List<ZoomKey> keys){zoomKeys=List.copyOf(keys);lanes.invalidate();}
 private List<Span> video=List.of(),titles=List.of(),soundEffects=List.of();
 private List<List<Span>> musicRows=List.of(List.of());
 private List<Long> markers=List.of(),rhythm=List.of();
 private List<PartMarker> partPoints=List.of();
 private final boolean[] partRows=new boolean[3];
 private int shownPartMask=-1;
 private long length,head;
 private int chosen=-1,track,lastWidth,labelRows=-1;
 private double zoom=1;
 private boolean editable,extras;
 private final Wave[] waves=new Wave[3];
 private boolean monitorVideo;
 private int extractedRows;
 void extractions(int mask){
  if(extractedRows==mask)return;
  extractedRows=mask;labelRows=-1;
 }
 void monitorVideo(boolean video){
  if(monitorVideo==video)return;
  monitorVideo=video;labelRows=-1;rebuildRowLabels();lanes.invalidate();
 }
 private record Wave(MusicWavePolicy.Envelope envelope,float[] peaks,long duration){}

 AudioCutLane(Home home,Actions actions){this((Context)home,actions);}
 AudioCutLane(Context context,Actions actions){
  super(context);this.actions=actions==null?new Actions(){}:actions;
  setOrientation(VERTICAL);
  rulerHeight=dp(29);videoHeight=dp(56);audioHeight=dp(42);extraHeight=dp(32);gutter=dp(8);
  float font=context.getResources().getConfiguration().fontScale;
  boolean roomy=font<1.35f&&context.getResources().getConfiguration().screenWidthDp>=330;
  LinearLayout toolbar=new LinearLayout(context);
  toolbar.setOrientation(roomy?HORIZONTAL:VERTICAL);
  toolbar.setGravity(Gravity.CENTER_VERTICAL);
  less=MontageUi.button(context,"−",false,()->changeZoom(.5));less.setContentDescription("Уменьшить масштаб таймлайна");
  more=MontageUi.button(context,"+",false,()->changeZoom(2));more.setContentDescription("Увеличить масштаб таймлайна");
  clock=new TextView(context);clock.setTextSize(15);clock.setTextColor(MontageUi.INK);
  clock.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);
  clock.setGravity(roomy?Gravity.START|Gravity.CENTER_VERTICAL:Gravity.CENTER);
  clock.setPadding(dp(6),dp(2),dp(6),dp(2));
  clock.setSingleLine(true);clock.setEllipsize(android.text.TextUtils.TruncateAt.END);
  LinearLayout zoomStrip=new LinearLayout(context);zoomStrip.setGravity(Gravity.CENTER_VERTICAL);
  zoomLabel=new TextView(context);zoomLabel.setTextSize(11);zoomLabel.setTextColor(MontageUi.SUB);
  zoomLabel.setGravity(Gravity.CENTER);zoomLabel.setPadding(dp(4),dp(2),dp(4),dp(2));
  zoomStrip.addView(less,new LayoutParams(dp(48),dp(48)));
  zoomStrip.addView(zoomLabel,roomy?new LayoutParams(dp(81),-2):new LayoutParams(0,-2,1));
  zoomStrip.addView(more,new LayoutParams(dp(48),dp(48)));
  toolbar.addView(clock,roomy?new LayoutParams(0,-2,1):new LayoutParams(-1,-2));
  toolbar.addView(zoomStrip,new LayoutParams(roomy?-2:-1,-2));


  laneRow=new LinearLayout(context);laneRow.setBackgroundColor(PAPER);
  labels=MontageUi.column(context);
  int labelWidth=dp((int)(61*Math.min(1.55f,Math.max(1f,font))));
  laneRow.addView(labels,new LayoutParams(labelWidth,-1));
  scroll=new HorizontalScrollView(context){
   @Override public boolean dispatchTouchEvent(MotionEvent e){
    int action=e.getActionMasked();
    if(action==MotionEvent.ACTION_DOWN)multigesture=false;
    if(action==MotionEvent.ACTION_POINTER_DOWN&&!multigesture){
     MotionEvent stop=MotionEvent.obtain(e);stop.setAction(MotionEvent.ACTION_CANCEL);
     super.dispatchTouchEvent(stop);stop.recycle();lanes.stopDrag();
     multigesture=true;getParent().requestDisallowInterceptTouchEvent(true);
    }
    pinch.onTouchEvent(e);
    if(multigesture){
     if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
      multigesture=false;getParent().requestDisallowInterceptTouchEvent(false);
     }
     return true;
    }
    return super.dispatchTouchEvent(e);
   }
   @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
    super.onLayout(changed,l,t,r,b);applyZoom();
   }
   @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){
    super.onSizeChanged(w,h,oldw,oldh);
    if(w!=oldw){
     // Preserve the time under the pointer (or the centre of a deliberately panned
     // viewport) rather than reusing a pixel offset when the split workspace rotates.
     if(oldw>0&&w>0&&lastWidth>0&&length>0){
      int left=getScrollX();float hx=lanes.x(head);
      float pivot=hx>=left&&hx<=left+oldw?(hx-left)/oldw:.5f;
      long anchor=lanes.time(left+oldw*pivot);
      post(()->{
       if(getWidth()!=w)return;
       updateWidth(false);
       predictedScroll=Math.max(0,Math.min(lastWidth-w,Math.round(lanes.x(anchor)-w*pivot)));
       if(lanes.getWidth()==lastWidth)applyZoom();
      });
     }else post(()->updateWidth(false));
    }
   }
  };
  pinch=new ScaleGestureDetector(context,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
   @Override public boolean onScale(ScaleGestureDetector d){
    float pivot=Math.max(0,Math.min(scroll.getWidth(),d.getFocusX()));
    zoomAt(d.getScaleFactor(),pivot);
    return true;
   }
  });
  pinch.setQuickScaleEnabled(false);
  scroll.setFillViewport(true);scroll.setHorizontalScrollBarEnabled(false);
  scroll.setLayoutDirection(LAYOUT_DIRECTION_LTR);scroll.setOverScrollMode(OVER_SCROLL_NEVER);
  lanes=new TrackCanvas(context);
  scroll.addView(lanes,new FrameLayout.LayoutParams(dp(100),-1));
  laneRow.addView(scroll,new LayoutParams(0,-1,1));
  addView(laneRow,new LayoutParams(-1,lanesHeight()));
  rebuildRowLabels();
  var quick=new LinearLayout(context);
  quick.setOrientation(font>=1.55f?VERTICAL:HORIZONTAL);
  quick.setPadding(0,dp(4),0,0);
  videoSplit=action("Резать видео",true,()->this.actions.splitVideo(head));
  videoSplit.setContentDescription("Разделить видео у указателя");
  split=action("Резать аудио",false,()->this.actions.split(track,head));
  split.setContentDescription("Разделить аудио у указателя");
  autoMarks=action("Автометки",false,()->this.actions.autoMarks(track));
  for(Button b:new Button[]{videoSplit,split,autoMarks}){
   b.setMinimumWidth(0);b.setMinWidth(0);b.setPadding(dp(4),dp(7),dp(4),dp(7));
   var lp=font>=1.55f?new LayoutParams(-1,-2):new LayoutParams(0,-1,1);
   if(b!=autoMarks){lp.setMarginEnd(dp(font>=1.55f?0:4));lp.bottomMargin=dp(font>=1.55f?3:0);}
   quick.addView(b,lp);
  }
  addView(quick,new LayoutParams(-1,-2));
  partLegend=MontageUi.label(this,"",11,MontageUi.SUB);
  partLegend.setVisibility(GONE);
  selection=new TextView(context);selection.setTextSize(13);selection.setTextColor(MontageUi.SUB);
  selection.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
  trim=action("Обрезать",false,()->this.actions.trim(track,chosen));
  trim.setContentDescription("Обрезать выбранный аудиофрагмент");
  mark=action("+ Метка",false,()->this.actions.addMarker(head));
  mark.setContentDescription("Поставить метку у указателя");
  drop=action("Удалить",false,()->this.actions.delete(track,chosen));
  drop.setContentDescription("Удалить выбранный аудиофрагмент");
  LinearLayout tools=MontageUi.disclosure(this,"Инструменты дорожек и масштаб",false);
  tools.addView(toolbar,new LayoutParams(-1,-2));
  trackToggle=action("Дорожка",false,this::chooseTrack);
  advanced=action("Ещё инструменты",false,this::showAdvanced);
  tools.addView(selection);pair(tools,trim,drop);pair(tools,mark,advanced);tools.addView(trackToggle,new LayoutParams(-1,-2));
  syncControls();
 }
 private TextView laneLabel(Context context,String text,int color){
  TextView v=new TextView(context);v.setText(text);v.setTextSize(11);v.setTypeface(Typeface.DEFAULT_BOLD);
  v.setSingleLine(true);v.setEllipsize(android.text.TextUtils.TruncateAt.END);v.setGravity(Gravity.CENTER);
  v.setTextColor(color);return v;
 }
 private Button action(String label,boolean primary,Runnable work){
  Button button=MontageUi.button(getContext(),label,primary,work);
  button.setTextSize(13);return button;
 }
 private void pair(LinearLayout into,Button first,Button second){
  LinearLayout row=new LinearLayout(getContext());row.setOrientation(HORIZONTAL);
  LayoutParams lp=new LayoutParams(0,-1,1);lp.setMarginEnd(dp(6));
  row.addView(first,lp);row.addView(second,new LayoutParams(0,-1,1));
  LayoutParams margin=new LayoutParams(-1,-2);margin.topMargin=dp(3);into.addView(row,margin);
 }
 private static void available(Button button,boolean enabled){
  if(button.isEnabled()!=enabled)button.setEnabled(enabled);
  float opacity=enabled?1f:.46f;if(button.getAlpha()!=opacity)button.setAlpha(opacity);
 }
 private void showAdvanced(){
  Context context=getContext();
  List<Span> selected=audio();boolean have=chosen>=0&&chosen<selected.size();
  ScrollView content=new ScrollView(context);
  LinearLayout options=MontageUi.column(context);options.setPadding(dp(14),dp(6),dp(14),dp(10));
  content.addView(options,new FrameLayout.LayoutParams(-1,-2));
  var menu=new android.app.AlertDialog.Builder(context).setTitle("Инструменты аудио")
   .setView(content).setNegativeButton("Закрыть",null).create();
  option(options,menu,"Склеить со следующим",editable&&have&&chosen+1<selected.size(),()->actions.join(track,chosen));
  option(options,menu,"Показать звуковую волну",editable&&!selected.isEmpty(),()->actions.scanWave(track));
  option(options,menu,"Автометки партий",editable&&!selected.isEmpty(),()->actions.findParts(track));
  option(options,menu,"Появление и затухание звука",editable&&!selected.isEmpty(),()->actions.fadeTrack(track));
  option(options,menu,"Разделить аудио по меткам",editable&&!selected.isEmpty()&&!markers.isEmpty(),actions::splitAtMarkers);
  option(options,menu,"Убрать ближайшую метку",editable&&!markers.isEmpty(),actions::removeMarker);
  option(options,menu,"Выбрать предыдущий фрагмент",!selected.isEmpty()&&(chosen<0||chosen>0),()->pickRelative(-1));
  option(options,menu,"Выбрать следующий фрагмент",!selected.isEmpty()&&(chosen<0||chosen+1<selected.size()),()->pickRelative(1));
  option(options,menu,"Переместить фрагмент раньше",editable&&have&&chosen>0,()->moveRelative(-1));
  option(options,menu,"Переместить фрагмент позже",editable&&have&&chosen+1<selected.size(),()->moveRelative(1));
  menu.show();
 }
 private void option(LinearLayout into,android.app.AlertDialog menu,String label,boolean enabled,Runnable run){
  Button button=MontageUi.add(into,label,false,()->{menu.dismiss();run.run();});
  available(button,enabled);
 }
 private int audioTop(){return rulerHeight+videoHeight;}
 private int titleTop(){return audioTop()+musicRows.size()*audioHeight;}
 private int effectTop(){return titleTop()+extraHeight;}
 private int lanesHeight(){return titleTop()+(extras?2*extraHeight:0);}
 private List<Span> audio(){return musicRows.get(track);}
 private void rebuildRowLabels(){
  int count=musicRows.size()+(extras?100:0);
  if(count==labelRows)return;
  labelRows=count;labels.removeAllViews();
  Context context=getContext();
  labels.addView(laneLabel(context,"Секунды",MontageUi.SUB),new LayoutParams(-1,rulerHeight));
  labels.addView(laneLabel(context,"Видео",0xffc4d2ec),new LayoutParams(-1,videoHeight));
  for(int n=0;n<musicRows.size();n++)
   labels.addView(laneLabel(context,trackLabel(n),monitorVideo?MontageUi.SUB:MontageUi.TEAL),new LayoutParams(-1,audioHeight));
  if(extras){
   labels.addView(laneLabel(context,"Текст",0xffe6c1ff),new LayoutParams(-1,extraHeight));
   labels.addView(laneLabel(context,"Эффекты",MARKER),new LayoutParams(-1,extraHeight));
  }
  android.view.ViewGroup.LayoutParams lp=laneRow.getLayoutParams();lp.height=lanesHeight();laneRow.setLayoutParams(lp);
 }
 private String trackLabel(int n){
  if((extractedRows&(1<<n))!=0)return "WAV "+(n+1);
  return musicRows.size()==1&&!extras?"Аудио":n==0?"Музыка 1":"Звук "+(n+1);
 }
 private void chooseTrack(){
  if(musicRows.size()<2)return;
  String[] names=new String[musicRows.size()];
  for(int n=0;n<names.length;n++)names[n]=trackLabel(n);
  new android.app.AlertDialog.Builder(getContext()).setTitle("Аудиодорожка")
   .setSingleChoiceItems(names,track,(dialog,which)->{select(which,-1);dialog.dismiss();})
   .setNegativeButton("Закрыть",null).show();
 }
 private void pickRelative(int delta){
  List<Span> row=audio();
  int next=chosen<0?0:chosen+delta;
  if(next>=0&&next<row.size()){
   select(track,next);position(row.get(next).fromMs());actions.seek(head);reveal(head);
  }
 }
 private void moveRelative(int delta){
  int to=chosen+delta;
  if(editable&&chosen>=0&&to>=0&&to<audio().size())actions.move(track,chosen,to);
 }
 private int dp(int value){return MontageUi.dp(getContext(),value);}
 /** Single-track overload for compatibility with the first lane. */
 void show(List<Span> video,List<Span> audio,List<Long> markers,long durationMs,long playheadMs,int selectedAudio,boolean editable){
  setContent(video,List.of(audio==null?List.of():audio),null,null,markers,durationMs,playheadMs,0,selectedAudio,editable,false);
 }
 /** Feed ordered, non-overlapping audio spans in composition milliseconds; text/FX are read-only ranges. */
 void show(List<Span> video,List<List<Span>> musicRows,List<Span> titles,List<Span> soundEffects,List<Long> markers,
           long durationMs,long playheadMs,int selectedTrack,int selectedAudio,boolean editable){
  setContent(video,musicRows,titles,soundEffects,markers,durationMs,playheadMs,selectedTrack,selectedAudio,editable,true);
 }
 private void setContent(List<Span> video,List<List<Span>> inputRows,List<Span> titles,List<Span> soundEffects,List<Long> markers,
                         long durationMs,long playheadMs,int selectedTrack,int selectedAudio,boolean editable,boolean extras){
  long nextLength=Math.max(0,durationMs);
  List<Span> nextVideo=video==null?List.of():List.copyOf(video);
  ArrayList<List<Span>> rows=new ArrayList<>(3);
  if(inputRows!=null)for(int i=0;i<Math.min(3,inputRows.size());i++)
   rows.add(inputRows.get(i)==null?List.of():List.copyOf(inputRows.get(i)));
  if(rows.isEmpty())rows.add(List.of());
  List<List<Span>> nextRows=List.copyOf(rows);
  if(length!=nextLength||!musicRows.equals(nextRows)||!this.video.equals(nextVideo)||!editable)lanes.stopDrag();
  this.video=nextVideo;this.musicRows=nextRows;this.extras=extras;
  this.titles=titles==null?List.of():List.copyOf(titles);
  this.soundEffects=soundEffects==null?List.of():List.copyOf(soundEffects);
  if(markers==null||markers.isEmpty())this.markers=List.of();
  else{
   ArrayList<Long> copy=new ArrayList<>(markers.size());
   for(Long m:markers)if(m!=null&&m>=0&&m<=nextLength)copy.add(m);
   this.markers=List.copyOf(copy);
  }
  this.editable=editable;
  this.track=Math.max(0,Math.min(nextRows.size()-1,selectedTrack));
  this.chosen=selectedAudio>=0&&selectedAudio<audio().size()?selectedAudio:-1;
  this.length=nextLength;this.head=Math.max(0,Math.min(length,playheadMs));
  rebuildRowLabels();updateWidth(false);syncPartLegend();syncControls();lanes.invalidate();
 }
 void videoArt(List<Bitmap> pictures,int picked,List<Join> transitions){
  frames=new ArrayList<>(pictures);selectedVideo=picked;joins=List.copyOf(transitions);lanes.invalidate();
 }
 void follow(long ms){
  position(ms);
  if(multigesture||lanes.pressed)return;
  int p=Math.round(lanes.x(head)),left=scroll.getScrollX(),width=scroll.getWidth();
  if(p<left||p>left+width-dp(8))scroll.scrollTo(Math.max(0,p-width/4),0);
 }
 void rhythmMarkers(List<Long> times){
  rhythm=AccentPolicy.ordered(times);syncPartLegend();lanes.invalidate();
 }
 void partMarkers(List<PartMarker> marks){
  if(marks==null||marks.isEmpty())partPoints=List.of();
  else{
   ArrayList<PartMarker> valid=new ArrayList<>(Math.min(MAX_PARTS,marks.size()));
   for(PartMarker point:marks){
    if(point==null||point.track()<0||point.track()>=partRows.length||point.projectMs()<0||
      point.kind()<0||point.kind()>=PART_COLORS.length)continue;
    valid.add(point);if(valid.size()==MAX_PARTS)break;
   }
   valid.sort(Comparator.comparingInt(PartMarker::track).thenComparingLong(PartMarker::projectMs)
    .thenComparingInt(PartMarker::kind).thenComparingInt(PartMarker::key));
   partPoints=List.copyOf(valid);
  }
  syncPartLegend();lanes.invalidate();
 }
 private boolean visiblePart(PartMarker point){return length>0&&point.track()<musicRows.size()&&point.projectMs()<length;}
 private void syncPartLegend(){
  java.util.Arrays.fill(partRows,false);
  int mask=0;
  for(PartMarker point:partPoints){
   if(!visiblePart(point))continue;
   partRows[point.track()]=true;mask|=1<<point.kind();
  }
  if(!rhythm.isEmpty())mask|=16;
  if(mask==shownPartMask)return;
  shownPartMask=mask;
  if(mask==0){partLegend.setVisibility(GONE);return;}
  StringBuilder label=new StringBuilder("Автометки:");
  if(!rhythm.isEmpty())label.append("  ▾ Удары");
  int[] starts=new int[PART_NAMES.length];
  for(int n=0;n<PART_NAMES.length;n++)if((mask&(1<<n))!=0){label.append("  ");starts[n]=label.length();label.append(PART_NAMES[n]);}
  SpannableString styled=new SpannableString(label);
  for(int n=0;n<PART_NAMES.length;n++)if(starts[n]>0)styled.setSpan(new ForegroundColorSpan(PART_COLORS[n]),
   starts[n],starts[n]+PART_NAMES[n].length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  partLegend.setText(styled);partLegend.setVisibility(VISIBLE);
 }
 void position(long ms){
  long value=Math.max(0,Math.min(length,ms));
  if(value==head)return;
  head=value;syncClock();lanes.invalidate();
 }
 /** Scroll the one shared viewport only when needed; safe to use when selecting from outside this view. */
 void reveal(long projectMs){
  int x=Math.round(lanes.x(projectMs));
  int left=scroll.getScrollX(),width=scroll.getWidth(),pad=dp(22);
  if(x<left+pad||x>left+width-pad)scroll.smoothScrollTo(Math.max(0,x-width/2),0);
 }
 /** Real waveform sampled over the same source intervals given in Span. */
 void waveform(MusicWavePolicy.Envelope value){waveform(0,value);}
 void waveform(int track,MusicWavePolicy.Envelope value){
  if(track<0||track>=waves.length)return;
  waves[track]=value==null?null:new Wave(value,null,0);lanes.invalidate();
 }
 void waveform(float[] normalizedPeaks,long sourceDurationMs){waveform(0,normalizedPeaks,sourceDurationMs);}
 void waveform(int track,float[] normalizedPeaks,long sourceDurationMs){
  if(track<0||track>=waves.length)return;
  waves[track]=normalizedPeaks==null?null:new Wave(null,normalizedPeaks.clone(),Math.max(0,sourceDurationMs));
  lanes.invalidate();
 }
 private float peak(Wave wave,long from,long to){
  if(wave.envelope()!=null)return wave.envelope().peak(from,to);
  float[] peaks=wave.peaks();long peakDuration=wave.duration();
  if(peaks==null||peaks.length==0||peakDuration<=0||from>=peakDuration||to<=0)return 0;
  int a=(int)Math.max(0,Math.min(peaks.length-1,from*peaks.length/(double)peakDuration));
  int b=(int)Math.max(a,Math.min(peaks.length-1,(Math.max(from,to-1))*peaks.length/(double)peakDuration));
  float max=0;for(int n=a;n<=b;n++)if(Float.isFinite(peaks[n]))max=Math.max(max,peaks[n]);
  return Math.min(1,max);
 }
 private void select(int row,int index){
  if(row<0||row>=musicRows.size()||index< -1||index>=musicRows.get(row).size())return;
  track=row;chosen=index;syncControls();lanes.invalidate();actions.select(row,index);
 }
 private void syncControls(){
  syncClock();
  List<Span> audio=audio();
  trackToggle.setVisibility(musicRows.size()>1?VISIBLE:GONE);trackToggle.setText(trackLabel(track)+" ▾");
  trackToggle.setContentDescription("Выбрать аудиодорожку. Сейчас "+trackLabel(track));
  boolean have=chosen>=0&&chosen<audio.size();
  available(trim,editable&&have);available(drop,editable&&have);
  available(advanced,!audio.isEmpty()||!markers.isEmpty());
  if(!have)selection.setText(audio.isEmpty()?"Аудиодорожка пуста":"Выбери аудиофрагмент на шкале.");
  else{
   Span s=audio.get(chosen);
   selection.setText(trackLabel(track)+" · №"+(chosen+1)+" · "+MontagePolicy.clock(s.toMs()-s.fromMs()));
  }
 }
 private void syncClock(){
  String position=MontagePolicy.clock(head);
  if(!position.contentEquals(clock.getText())){clock.setText(position);clock.setContentDescription("Указатель "+position);}
  int percent=(int)Math.round(zoom*100);
  if(shownZoom!=percent){
   shownZoom=percent;zoomLabel.setText("Масштаб\n"+percent+"%");
   zoomLabel.setContentDescription("Масштаб "+percent+" процентов");
  }
  available(split,editable&&length>0&&!audio().isEmpty());
  available(videoSplit,editable&&length>0&&!video.isEmpty());available(autoMarks,editable&&length>0);
  available(mark,editable&&length>0);
  available(less,length>0&&zoom>1.001);available(more,length>0&&zoom+0.001<maxZoom());
 }
 private double maxZoom(){return Math.max(1,Math.min(128,length/1200d));}
 private void changeZoom(double by){
  int viewport=Math.max(1,scroll.getWidth()),oldLeft=scroll.getScrollX();
  int oldHead=Math.round(lanes.x(head));
  boolean headShown=oldHead>=oldLeft&&oldHead<=oldLeft+viewport;
  float pivot=headShown?oldHead-oldLeft:viewport*.5f;
  zoomAt(by,pivot);
 }
 private long zoomAnchor;
 private float zoomPivot;
 private int predictedScroll=-1;
 private void applyZoom(){
  if(predictedScroll>=0){scroll.scrollTo(predictedScroll,0);predictedScroll=-1;}
 }
 private void zoomAt(double by,float pivot){
  int from=predictedScroll>=0?predictedScroll:scroll.getScrollX();
  zoomAnchor=lanes.time(from+pivot);zoomPivot=pivot;
  double next=Math.max(1,Math.min(maxZoom(),zoom*by));
  if(Math.abs(zoom-next)<.00001)return;
  zoom=next;updateWidth(true);syncClock();
  predictedScroll=Math.max(0,Math.min(lastWidth-scroll.getWidth(),Math.round(lanes.x(zoomAnchor)-zoomPivot)));
  if(lanes.getWidth()==lastWidth)applyZoom();
  lanes.invalidate();
 }
 private void updateWidth(boolean force){
  zoom=Math.min(zoom,maxZoom());int viewport=scroll.getWidth();
  if(viewport<=0)return;
  int width=(int)Math.max(viewport,Math.min(dp(55_000),Math.round((viewport-2d*gutter)*zoom)+2L*gutter));
  if(force||lastWidth!=width){
   lastWidth=width;android.view.ViewGroup.LayoutParams lp=lanes.getLayoutParams();lp.width=width;lanes.setLayoutParams(lp);
  }
 }

 private final class TrackCanvas extends View {
  private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
  private final RectF rect=new RectF();
  private final Rect bitmapCrop=new Rect();
  private final RectF bitmapDst=new RectF();
  private final Path flag=new Path();
  private final float[][] lastPartDraw=new float[3][PART_COLORS.length];
  private final int slop;

  private float pressedX,pressedY,viewportFingerX,ghostX,ghostY;
  private int pressTrack=-1,pending=-1,dragRow=-1,dragging=-1,destination=-1;
  private boolean ruler,pressed,moved;
  private long lastSeek=-1;
  private final Runnable hold=()->{
   if(!pressed||moved||pending<0||!editable)return;
   List<Span> pieces=spans(pressTrack);
   if(pending>=pieces.size()||pieces.size()<2)return;
   dragRow=pressTrack;dragging=pending;destination=pending;ghostX=pressedX;ghostY=pressedY;
   viewportFingerX=ghostX-scroll.getScrollX();
   if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
   performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
   actions.dragStarted();invalidate();
  };
  private final Runnable edge=new Runnable(){
   @Override public void run(){
    if(dragging<0||!onDragRow(ghostY))return;
    int margin=dp(30),view=scroll.getWidth(),delta=viewportFingerX<margin?-dp(12):viewportFingerX>view-margin?dp(12):0;
    if(delta==0)return;
    int was=scroll.getScrollX();scroll.scrollBy(delta,0);
    if(was!=scroll.getScrollX()){updateDrag(viewportFingerX+scroll.getScrollX());postDelayed(this,22);}
   }
  };
  TrackCanvas(Context context){
   super(context);slop=ViewConfiguration.get(context).getScaledTouchSlop();
   setClickable(true);setFocusable(true);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  }
  @Override protected void onMeasure(int widthSpec,int heightSpec){
   super.onMeasure(widthSpec,heightSpec);
   if(lastWidth>0&&MeasureSpec.getMode(widthSpec)!=MeasureSpec.EXACTLY)
    setMeasuredDimension(lastWidth,getMeasuredHeight());
  }
  private float runWidth(){return Math.max(1,(lastWidth>0?lastWidth:getWidth())-2f*gutter);}
  float x(long time){return gutter+(length<=0?0:runWidth()*(Math.max(0,Math.min(length,time))/(float)length));}
  long time(float screenX){return length<=0?0:Math.max(0,Math.min(length,Math.round((screenX-gutter)/runWidth()*length)));}
  @Override protected void onDraw(Canvas c){
   super.onDraw(c);
   float left=scroll.getScrollX(),right=left+scroll.getWidth();
   c.drawColor(PAPER);
   p.setColor(0xff18191d);c.drawRect(left,rulerHeight,right,audioTop(),p);
   p.setStrokeWidth(dp(1));p.setColor(GRID);c.drawLine(left,rulerHeight-.5f,right,rulerHeight-.5f,p);
   if(length>0)drawTicks(c,left,right);
   if(video.isEmpty())empty(c,left,rulerHeight,videoHeight,"Нет видео");
   for(int i=0;i<video.size();i++)drawSpan(c,video.get(i),i,rulerHeight,videoHeight,-1,left,right);
   for(int row=0;row<musicRows.size();row++){
    int top=audioTop()+row*audioHeight;
    p.setColor(row==track?0xff1a3033:0xff162329);c.drawRect(left,top,right,top+audioHeight,p);
    p.setColor(GRID);c.drawLine(left,top,right,top,p);
    List<Span> audio=musicRows.get(row);
    if(audio.isEmpty())empty(c,left,top,audioHeight,row==0?"Нажми, чтобы добавить музыку":"Нажми, чтобы добавить звук");
    for(int i=0;i<audio.size();i++)drawSpan(c,audio.get(i),i,top,audioHeight,row,left,right);
   }
   if(extras){
    p.setColor(0xff251d32);c.drawRect(left,titleTop(),right,effectTop(),p);
    p.setColor(0xff30251f);c.drawRect(left,effectTop(),right,getHeight(),p);
    p.setColor(GRID);c.drawLine(left,titleTop(),right,titleTop(),p);c.drawLine(left,effectTop(),right,effectTop(),p);
    if(titles.isEmpty())empty(c,left,titleTop(),extraHeight,"Нет титров");
    if(soundEffects.isEmpty())empty(c,left,effectTop(),extraHeight,"Нет эффектов");
    for(int i=0;i<titles.size();i++)drawSpan(c,titles.get(i),i,titleTop(),extraHeight,-2,left,right);
    for(int i=0;i<soundEffects.size();i++)drawSpan(c,soundEffects.get(i),i,effectTop(),extraHeight,-3,left,right);
   }
   p.setColor(HIT);p.setStrokeWidth(dp(1));
   for(long m:rhythm){
    float px=x(m);if(px<left-dp(6)||px>right+dp(6))continue;
    int y=rulerHeight-dp(7);
    c.drawLine(px,y,px,getHeight(),p);
    flag.reset();flag.moveTo(px-dp(4),y-dp(3));flag.lineTo(px+dp(4),y-dp(3));flag.lineTo(px,y+dp(4));flag.close();c.drawPath(flag,p);
   }
   p.setColor(MARKER);p.setStrokeWidth(dp(1));
   for(long m:markers){
    float mx=x(m);if(mx<left-10||mx>right+10)continue;
    c.drawLine(mx,dp(15),mx,getHeight(),p);
    flag.reset();flag.moveTo(mx,dp(8));flag.lineTo(mx+dp(5),dp(13));flag.lineTo(mx,dp(18));flag.lineTo(mx-dp(5),dp(13));flag.close();c.drawPath(flag,p);
   }
   drawParts(c,left,right);
   for(ZoomKey m:zoomKeys){
    float px=x(m.at());if(px<left-dp(6)||px>right+dp(6))continue;
    int py=rulerHeight+dp(9);int r=dp(5);
    flag.reset();flag.moveTo(px,py-r);flag.lineTo(px+r,py);flag.lineTo(px,py+r);flag.lineTo(px-r,py);flag.close();
    p.setColor(0xffcf9fff);c.drawPath(flag,p);
    p.setStrokeWidth(dp(1));p.setStyle(Paint.Style.STROKE);p.setColor(0xff26143d);c.drawPath(flag,p);p.setStyle(Paint.Style.FILL);
   }
   for(Join j:joins){
    float px=x(j.at());if(px<left-dp(10)||px>right+dp(10))continue;
    int py=rulerHeight+videoHeight/2;float r=dp(j.effect()?10:8);
    p.setColor(j.effect()?MARKER:0xe9f0f8ff);c.drawRoundRect(px-r,py-r,px+r,py+r,dp(3),dp(3),p);
    p.setColor(0xff102733);p.setStrokeWidth(dp(1));
    float a=dp(4);
    if(j.effect()){
     c.drawLine(px-a,py-a,px+a,py+a,p);c.drawLine(px-a,py+a,px+a,py-a,p);
    }else c.drawLine(px,py-a,px,py+a,p);
   }
   drawDrag(c,left,right);
   if(length>0){
    float at=x(head);p.setColor(0xb8000000);p.setStrokeWidth(dp(3));c.drawLine(at,dp(2),at,getHeight(),p);
    p.setColor(PLAY);p.setStrokeWidth(dp(1));c.drawLine(at,dp(2),at,getHeight(),p);
    flag.reset();flag.moveTo(at-dp(5),0);flag.lineTo(at+dp(5),0);flag.lineTo(at,dp(8));flag.close();c.drawPath(flag,p);
   }
  }
  private List<Span> spans(int row){
   return row==VIDEO_ROW?video:row>=0&&row<musicRows.size()?musicRows.get(row):List.of();
  }
  private int rowTop(int row){return row==VIDEO_ROW?rulerHeight:audioTop()+row*audioHeight;}
  private int rowHeight(int row){return row==VIDEO_ROW?videoHeight:audioHeight;}
  private boolean onDragRow(float y){
   int top=rowTop(dragRow);return y>=top-slop&&y<top+rowHeight(dragRow)+slop;
  }
  private void drawDrag(Canvas c,float left,float right){
   if(dragging<0)return;
   List<Span> pieces=spans(dragRow);
   if(dragging>=pieces.size()||destination<0||destination>=pieces.size())return;
   float top=rowTop(dragRow),end=top+rowHeight(dragRow);
   Span picked=pieces.get(dragging);
   p.setColor(0xa0131c27);
   c.drawRoundRect(x(picked.fromMs()),top+dp(3),x(picked.toMs()),end-dp(3),dp(5),dp(5),p);
   boolean inside=onDragRow(ghostY);
   if(inside&&destination!=dragging){
    Span slot=pieces.get(destination);
    float at=x(destination>dragging?slot.toMs():slot.fromMs());
    p.setColor(HIT);p.setStrokeWidth(dp(3));c.drawLine(at,top+dp(2),at,end-dp(2),p);
    c.drawCircle(at,top+dp(4),dp(3),p);
   }
   String caption=Compat166.blank(picked.label())?(dragRow==VIDEO_ROW?"Клип ":"Аудио ")+(dragging+1):picked.label();
   p.setTextSize(dp(11));p.setTypeface(Typeface.DEFAULT_BOLD);
   caption=android.text.TextUtils.ellipsize(caption,new android.text.TextPaint(p),dp(94),
    android.text.TextUtils.TruncateAt.END).toString();
   float width=p.measureText(caption)+dp(18);
   float start=Math.max(left+dp(3),Math.min(right-width-dp(3),ghostX-width/2));
   float y=top+(end-top-dp(22))/2;
   p.setColor(inside?0xff126c72:0xff465361);
   c.drawRoundRect(start,y,start+width,y+dp(22),dp(5),dp(5),p);
   p.setColor(MontageUi.INK);c.drawText(caption,start+dp(9),y+dp(15),p);
  }
  private Join hitJoin(float px,float py){
   if(py<rulerHeight||py>=audioTop()||Math.abs(py-(rulerHeight+videoHeight/2f))>dp(14))return null;
   Join picked=null;float nearest=dp(13);
   for(Join j:joins){float d=Math.abs(px-x(j.at()));if(d<nearest){nearest=d;picked=j;}}
   return picked;
  }
  private float partX(PartMarker point){
   float px=x(point.projectMs())+dp(7)*(point.kind()-1);
   return Math.max(dp(4),Math.min(x(length)+gutter-dp(4),px));
  }
  private float partY(int row){return audioTop()+row*audioHeight+audioHeight-dp(8);}
  private void drawParts(Canvas c,float left,float right){
   if(partPoints.isEmpty())return;
   for(float[] row:lastPartDraw)java.util.Arrays.fill(row,Float.NEGATIVE_INFINITY);
   float radius=dp(3);
   p.setStyle(Paint.Style.FILL);
   for(PartMarker point:partPoints){
    if(!visiblePart(point))continue;
    float px=partX(point),py=partY(point.track());
    if(px<left-radius||px>right+radius||px-lastPartDraw[point.track()][point.kind()]<dp(8))continue;
    lastPartDraw[point.track()][point.kind()]=px;
    p.setColor(PAPER);c.drawCircle(px,py,radius+dp(1),p);
    p.setColor(PART_COLORS[point.kind()]);
    switch(point.kind()){
     case 0->c.drawCircle(px,py,radius,p);
     case 1->c.drawRoundRect(px-radius,py-radius,px+radius,py+radius,dp(1),dp(1),p);
     case 3->{
      flag.reset();flag.moveTo(px,py-radius);flag.lineTo(px+radius,py);flag.lineTo(px,py+radius);flag.lineTo(px-radius,py);
      flag.close();c.drawPath(flag,p);
     }
     default->{
      flag.reset();flag.moveTo(px,py-radius);flag.lineTo(px+radius,py+radius);flag.lineTo(px-radius,py+radius);
      flag.close();c.drawPath(flag,p);
     }
    }
   }
  }
  private PartMarker hitPart(float px,float py){
   int row=hitTrack(py);
   if(row<0||!partRows[row]||Math.abs(py-partY(row))>dp(9))return null;
   float best=dp(10);PartMarker picked=null;
   for(PartMarker point:partPoints){
    if(point.track()!=row||!visiblePart(point))continue;
    float d=Math.abs(px-partX(point));
    if(d<best){best=d;picked=point;}
   }
   return picked;
  }
  private void drawTicks(Canvas c,float left,float right){
   long step=STEPS[STEPS.length-1];
   for(long tick:STEPS)if(tick*runWidth()/length>=dp(53)){step=tick;break;}
   long first=time(left-gutter)/step*step;
   float size=dp(11);p.setTextSize(size);p.setTypeface(Typeface.MONOSPACE);
   long minor=step/5;
   if(minor>=20&&minor*runWidth()/length>=dp(6)){
    for(long t=time(left-gutter)/minor*minor;t<=length&&x(t)<right;t+=minor){
     if(t%step==0)continue;p.setColor(GRID);c.drawLine(x(t),rulerHeight-dp(4),x(t),rulerHeight,p);
    }
   }
   for(long t=first;t<=length&&x(t)<right+dp(15);t+=step){
    float x=x(t);if(x<left-dp(60))continue;
    p.setColor(GRID);c.drawLine(x,rulerHeight-dp(10),x,rulerHeight,p);
    p.setColor(MontageUi.SUB);c.drawText(tickLabel(t,step<1000),x+dp(3),rulerHeight-dp(11),p);
   }
  }
  private String tickLabel(long ms,boolean fractional){
   long m=ms/60000,s=ms/1000%60;
   String base=(m<10?"0":"")+m+":"+(s<10?"0":"")+s;
   if(!fractional)return base;
   long fraction=ms%1000;
   return base+","+(fraction<100?"0":"")+(fraction/10);
  }
  private void empty(Canvas c,float left,int top,int height,String label){
   p.setTypeface(Typeface.DEFAULT);p.setColor(MontageUi.SUB);p.setTextSize(dp(11));
   c.save();c.clipRect(left,top,left+scroll.getWidth(),top+height);
   c.drawText(label,left+dp(9),top+height*.59f,p);c.restore();
  }
  private void drawSpan(Canvas c,Span s,int index,int top,int height,int row,float left,float right){
   boolean sound=row>=0,active=sound&&row==track&&index==chosen||row==-1&&index==selectedVideo;
   if(s.fromMs()>=s.toMs())return;
   float a=x(s.fromMs()),b=x(s.toMs());
   if(b<left||a>right||b<=a)return;
   float cap=dp(4),mid=(top+height*.45f);
   rect.set(a+Math.min(dp(1),(b-a)*.15f),top+cap,b-Math.min(dp(1),(b-a)*.15f),top+height-cap);
   p.setStyle(Paint.Style.FILL);p.setColor(sound?(monitorVideo?0xff29323b:AUDIO):row==-2?0xff53396c:row==-3?0xff69472f:VIDEO);c.drawRoundRect(rect,dp(5),dp(5),p);
   Bitmap bmp=row==-1&&index<frames.size()?frames.get(index):null;
   if(bmp!=null&&!bmp.isRecycled()&&rect.width()>dp(5)){
    c.save();c.clipRect(rect);
    float tileW=dp(76),imageLeft=rect.left;
    if(imageLeft<left)imageLeft+=Math.floor((left-imageLeft)/tileW)*tileW;
    int cropW=Math.min(bmp.getWidth(),Math.max(1,Math.round(tileW*bmp.getHeight()/rect.height())));
    int cx=(bmp.getWidth()-cropW)/2;
    bitmapCrop.set(cx,0,cx+cropW,bmp.getHeight());p.setFilterBitmap(true);
    for(float bx=imageLeft;bx<Math.min(right,rect.right);bx+=tileW){
     int frameShade=active?0x08000000:0x24000000;
     bitmapDst.set(bx,rect.top,bx+tileW,rect.bottom);
     c.drawBitmap(bmp,bitmapCrop,bitmapDst,p);
     p.setColor(frameShade);c.drawRect(bitmapDst,p);
    }
    c.restore();
   }
   p.setColor(sound&&monitorVideo?0xff677b8e:active?SELECT:sound?AUDIO_EDGE:row==-2?0xffae79d5:row==-3?MARKER:VIDEO_EDGE);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(active?2:1));c.drawRoundRect(rect,dp(5),dp(5),p);p.setStyle(Paint.Style.FILL);
   if(b-a<dp(14))return;
   c.save();c.clipRect(Math.max(a+dp(3),left),top+cap,Math.min(b-dp(3),right),top+height-cap);
   p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(dp(11));p.setColor(MontageUi.INK);
   String label=Compat166.blank(s.label())?(sound?"Аудио ":row==-2?"Титр ":row==-3?"Эффект ":"Клип ")+(index+1):s.label();
   if(sound&&monitorVideo){label="Только в миксе";p.setColor(MontageUi.SUB);}
   float lx=Math.max(a+dp(5),left+dp(3));
   if(bmp!=null){p.setColor(0xbc081321);c.drawRoundRect(lx-dp(2),top+height-dp(19),
    lx+Math.min(p.measureText(label),dp(132))+dp(2),top+height-dp(5),dp(3),dp(3),p);p.setColor(MontageUi.INK);}
   c.drawText(label,lx,top+(sound?dp(15):bmp!=null?height-dp(8):dp(21)),p);
   Wave wave=sound?waves[row]:null;
   if(wave!=null){
    boolean partRail=partRows[row];
    float center=mid+dp(partRail?2:6);int spacing=Math.max(2,dp(2));
    long sourceLength=Math.max(1,s.sourceToMs()-s.sourceFromMs());
    long duration=Math.max(1,s.toMs()-s.fromMs());
    float bar=a+dp(5);
    if(bar<left)bar+=Math.max(0,Math.floor((left-bar)/spacing))*spacing;
    p.setColor(monitorVideo?0x997d94a3:0xe694efdf);p.setStrokeWidth(Math.max(1,spacing-1));
    for(;bar<Math.min(b-dp(4),right+spacing);bar+=spacing){
     long local=Math.max(0,time(bar)-s.fromMs()),localNext=Math.max(local+1,time(bar+spacing)-s.fromMs());
     long f=s.sourceFromMs()+Math.min(duration,local)*sourceLength/duration;
     long t=s.sourceFromMs()+Math.min(duration,localNext)*sourceLength/duration;
     float amplitude=peak(wave,f,Math.max(f+1,t));float h=dp(1)+amplitude*dp(partRail?6:10);
     c.drawLine(bar,center-h,bar,center+h,p);
    }
   }
   c.restore();
  }
  private int hitTrack(float y){
   if(y<audioTop()||y>=titleTop())return -1;
   return (int)(y-audioTop())/audioHeight;
  }
  private int hit(List<Span> spans,float positionX){
   for(int n=0;n<spans.size();n++){
    Span s=spans.get(n);if(positionX>=x(s.fromMs())&&positionX<x(s.toMs()))return n;
   }
   return -1;
  }
  private void seekTouch(float x,boolean commit){
   position(time(x));
   long now=android.os.SystemClock.uptimeMillis();
   if(commit||now-lastSeek>=32){lastSeek=now;actions.seek(head);}
  }
  private void updateDrag(float contentX){
   ghostX=contentX;
   int target=0;List<Span> audio=spans(dragRow);
   if(audio.isEmpty())return;
   for(int i=0;i<audio.size();i++){
    if(i==dragging)continue;
    Span s=audio.get(i);if(x(s.fromMs()+(s.toMs()-s.fromMs())/2)<contentX)target++;
   }
   destination=Math.max(0,Math.min(audio.size()-1,target));invalidate();
  }
  void stopDrag(){
   if((ruler||dragging>=0)&&getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
   pressed=false;ruler=false;pressTrack=-1;pending=-1;dragRow=-1;dragging=-1;destination=-1;moved=false;
   removeCallbacks(hold);removeCallbacks(edge);
  }
  @Override public boolean onTouchEvent(MotionEvent event){
   float px=event.getX(),py=event.getY();
   switch(event.getActionMasked()){
    case MotionEvent.ACTION_DOWN->{
     if(length<=0)return false;pressed=true;moved=false;ruler=py<rulerHeight;pressedX=px;pressedY=py;
     pressTrack=py>=rulerHeight&&py<audioTop()?VIDEO_ROW:hitTrack(py);
     pending=hit(spans(pressTrack),px);
     if(!ruler&&pending>=0&&editable&&hitPart(px,py)==null&&hitJoin(px,py)==null)
      postDelayed(hold,ViewConfiguration.getLongPressTimeout());
     return true;
    }
    case MotionEvent.ACTION_POINTER_DOWN->{stopDrag();return true;}
    case MotionEvent.ACTION_MOVE->{
     if(!pressed)return true;

     if(dragging>=0){
      ghostY=py;viewportFingerX=px-scroll.getScrollX();updateDrag(px);
      removeCallbacks(edge);postDelayed(edge,20);return true;
     }
     if(Math.abs(px-pressedX)>slop||Math.abs(py-pressedY)>slop){moved=true;removeCallbacks(hold);}
     return true;
    }
    case MotionEvent.ACTION_UP->{
     if(!pressed){stopDrag();return true;}
     int from=dragging,which=pending,row=pressTrack,movingRow=dragRow;
     boolean validDrop=from>=0&&onDragRow(py);
     if(validDrop)updateDrag(px);
     int to=destination;
     boolean wasRuler=ruler,wasMoved=moved;
     stopDrag();invalidate();
     if(from>=0){
      if(validDrop&&editable&&to>=0&&from!=to){
       if(movingRow==VIDEO_ROW)actions.moveVideo(from,to);else actions.move(movingRow,from,to);
      }
      return true;
     }
     if(wasRuler){
      if(!wasMoved){
       long best=-1;float distance=dp(8);
       for(long mark:rhythm){float d=Math.abs(px-x(mark));if(d<distance){distance=d;best=mark;}}
       for(long mark:markers){float d=Math.abs(px-x(mark));if(d<distance){distance=d;best=mark;}}
       if(best>=0){position(best);actions.seek(head);}else seekTouch(px,true);
      }
      return true;
     }
     if(!wasMoved){
      PartMarker part=hitPart(px,py);
      if(part!=null){
       position(part.projectMs());actions.seek(head);performClick();actions.openPartMarker(part);return true;
      }
      if(py>=rulerHeight&&py<audioTop()&&editable){
       if(py<=rulerHeight+dp(17)){
        ZoomKey closest=null;float distance=dp(8);
        for(ZoomKey key:zoomKeys){
         float candidate=Math.abs(x(key.at())-px);
         if(candidate<=distance){closest=key;distance=candidate;}
        }
        if(closest!=null){
         position(closest.at());actions.seek(head);actions.openVideo(closest.clip());performClick();return true;
        }
       }
       Join hit=hitJoin(px,py);
       if(hit!=null){seekTouch(x(hit.at()),true);actions.openJoin(hit.incoming());return true;}
      }
      int videoIndex=py>=rulerHeight&&py<audioTop()?hit(video,px):-1;
      boolean blankAudio=row>=0&&row<musicRows.size()&&musicRows.get(row).isEmpty();
      if(row>=0)select(row,which);
      seekTouch(px,true);performClick();
      if(videoIndex>=0)actions.openVideo(videoIndex);
      if(blankAudio&&editable)actions.addAudio(row);
      if(extras&&py>=titleTop()){
       if(py<effectTop())actions.openTitles(hit(titles,px));
       else actions.openEffects(hit(soundEffects,px));
      }
     }
     return true;
    }
    case MotionEvent.ACTION_CANCEL->{stopDrag();invalidate();return true;}
   }
   return true;
  }
  @Override public boolean performClick(){return super.performClick();}
  @Override protected void onDetachedFromWindow(){stopDrag();super.onDetachedFromWindow();}
 }
}
