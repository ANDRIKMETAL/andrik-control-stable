package com.andrikmetal.eyelocal;

import android.graphics.Bitmap;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

final class MontageHeader extends LinearLayout {
 final TextView name,status,clock,hint,projectStatus,projectClock;
 final LinearLayout player;
 final FrameLayout projectFrame;
 final Button source,project,undo,redo,key,videoSound,projectMix;
 private final LinearLayout monitor;
 private final LinearLayout previewPanel,videoPanel;
 final PreviewFraming.Poster poster;
 private boolean hasProject,sourceOpened,wide;
 void workspaceWidth(boolean landscape){
  if(wide==landscape)return;
  wide=landscape;
  requestLayout();
 }
 private void childHeight(View child,int height){
  if(child.getLayoutParams().height!=height){child.getLayoutParams().height=height;child.forceLayout();
   // Ancestors with an unchanged measure spec still need to remeasure this child.
   for(var parent=child.getParent();parent instanceof View v&&v!=this;parent=v.getParent())v.forceLayout();
  }
 }
 @Override protected void onMeasure(int ws,int hs){
  // Use the *actual* pane width and remaining height. Density, system bars, large fonts and
  // contextual tools all change them; dimensions sampled in the constructor are stale on rotation.
  if(projectFrame!=null&&MeasureSpec.getMode(ws)!=MeasureSpec.UNSPECIFIED){
   View target=projectFrame;
   if(sourceOpened){for(int i=0;i<player.getChildCount();i++)if(player.getChildAt(i) instanceof VideoView){target=player.getChildAt(i);break;}}
   int inner=Math.max(1,MeasureSpec.getSize(ws)-getPaddingLeft()-getPaddingRight());
   int heightDp=getResources().getConfiguration().screenHeightDp;
   int portraitMax=MontageUi.dp(getContext(),Math.max(86,Math.min(242,heightDp*31/100)));
   int wanted=target==projectFrame?Math.min(Math.round(inner*9f/16f),wide?Integer.MAX_VALUE:portraitMax):
    wide?Math.round(inner*9f/16f):MontageUi.dp(getContext(),Math.min(155,Math.max(76,heightDp/5)));
   if(wide&&MeasureSpec.getMode(hs)!=MeasureSpec.UNSPECIFIED&&target.getVisibility()==VISIBLE){
    // Measure chrome at the current font size, including a wrapped title or source-player handles.
    childHeight(target,1);
    super.onMeasure(ws,MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
    int room=MeasureSpec.getSize(hs)-getMeasuredHeight()+1;
    wanted=Math.min(wanted,room);
   }
   childHeight(target,Math.max(1,wanted));
  }
  super.onMeasure(ws,hs);
 }
 MontageHeader(Home home,Runnable openSource,Runnable openProject,Runnable undoAction,Runnable redoAction,Runnable export){
  super(home);setOrientation(VERTICAL);setBackgroundColor(MontageUi.WORKSPACE);setPadding(MontageUi.dp(home,6),MontageUi.dp(home,4),MontageUi.dp(home,6),0);
  var conf=home.getResources().getConfiguration();
  int pad=MontageUi.dp(home,6),touch=MontageUi.dp(home,48);
  LinearLayout identity=new LinearLayout(home);identity.setGravity(Gravity.CENTER_VERTICAL);
  Button back=compact(home,"",false,home::backInside);
  MontageUi.flat(back,false);
  back.setContentDescription("Назад");back.setTooltipText("Назад");
  centeredIcon(back,MontageUi.Icon.BACK);
  LayoutParams backSize=new LayoutParams(touch,touch);backSize.setMarginEnd(pad);identity.addView(back,backSize);
  LinearLayout info=MontageUi.column(home);identity.addView(info,new LayoutParams(0,-2,1));
  name=MontageUi.label(info,"Монтажный стол",16,MontageUi.INK);
  name.setAccessibilityHeading(true);name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);name.setPadding(0,0,0,0);
  status=MontageUi.label(info,"Открываю проект",11,MontageUi.TEAL);status.setPadding(0,0,0,0);
  Button save=compact(home,"Экспорт",true,export);
  MontageUi.flat(save,true);save.setTextColor(0xff101b20);save.setPadding(MontageUi.dp(home,14),0,MontageUi.dp(home,14),0);
  LayoutParams saveSize=new LayoutParams(-2,touch);saveSize.setMarginStart(pad);identity.addView(save,saveSize);
  addView(identity,new LayoutParams(-1,-2));

  videoPanel=MontageUi.column(home);addView(videoPanel,new LayoutParams(-1,-2));
  projectFrame=new FrameLayout(home);projectFrame.setBackgroundColor(0xff090a0d);
  int maxH=Math.max(86,Math.min(242,conf.screenHeightDp*31/100));
  int height=Math.max(86,Math.min(maxH,Math.round((conf.screenWidthDp-12)*9f/16f)));
  LayoutParams frameSize=new LayoutParams(-1,MontageUi.dp(home,height));frameSize.topMargin=pad;
  videoPanel.addView(projectFrame,frameSize);
  poster=new PreviewFraming.Poster(home);poster.setScaleType(ImageView.ScaleType.FIT_CENTER);
  poster.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  showPoster(null);
  LinearLayout transport=new LinearLayout(home);transport.setGravity(Gravity.CENTER_VERTICAL);transport.setBaselineAligned(false);
  videoPanel.addView(transport,new LayoutParams(-1,touch));
  // Equal side columns keep Play centred, including rotation and the split workbench.
  monitor=new LinearLayout(home);monitor.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);monitor.setBaselineAligned(false);
  transport.addView(monitor,new LayoutParams(0,touch,1));
  videoSound=compact(home,"Видео",false,()->{});projectMix=compact(home,"Микс",false,()->{});
  for(Button b:new Button[]{videoSound,projectMix}){
   b.setMaxLines(1);b.setPadding(0,0,0,0);b.setTextAlignment(TEXT_ALIGNMENT_CENTER);
   b.setAutoSizeTextTypeUniformWithConfiguration(9,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
   b.setContentDescription(b==videoSound?"Слушать только исходный звук видео":"Слушать микс проекта как при экспорте");
   b.setTooltipText(b.getContentDescription());
   monitor.addView(b,new LayoutParams(0,touch,1));
  }
  project=compact(home,"▶",false,openProject);MontageUi.flat(project,false);
  project.setTextSize(20);project.setContentDescription("Воспроизвести монтаж");
  transport.addView(project,new LayoutParams(touch,touch));
  LinearLayout right=new LinearLayout(home);right.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);right.setBaselineAligned(false);
  transport.addView(right,new LayoutParams(0,touch,1));
  key=compact(home,"◇+",false,()->{});MontageUi.flat(key,false);key.setTextSize(17);key.setVisibility(GONE);
  key.setPadding(0,0,0,0);right.addView(key,new LayoutParams(0,touch,1));
  undo=compact(home,"",false,undoAction);redo=compact(home,"",false,redoAction);
  for(Button b:new Button[]{undo,redo}){
   boolean first=b==undo;String title=first?"Отменить":"Повторить";b.setContentDescription(title);b.setTooltipText(title);
   MontageUi.flat(b,false);centeredIcon(b,first?MontageUi.Icon.UNDO:MontageUi.Icon.REDO);
   right.addView(b,new LayoutParams(0,touch,1));
  }
  LinearLayout readout=new LinearLayout(home);readout.setGravity(Gravity.CENTER_VERTICAL);
  readout.setPadding(pad,0,pad,MontageUi.dp(home,5));videoPanel.addView(readout,new LayoutParams(-1,-2));
  projectClock=new TextView(home);projectClock.setTextSize(12);projectClock.setTextColor(MontageUi.INK);
  projectClock.setTypeface(android.graphics.Typeface.MONOSPACE);projectClock.setSingleLine(true);projectClock.setEllipsize(TextUtils.TruncateAt.END);
  readout.addView(projectClock,new LayoutParams(0,-2,1.35f));
  projectStatus=new TextView(home);projectStatus.setText("Предпросмотр монтажа");projectStatus.setTextColor(MontageUi.SUB);
  projectStatus.setTextSize(11);projectStatus.setGravity(Gravity.END);projectStatus.setMaxLines(2);projectStatus.setEllipsize(TextUtils.TruncateAt.END);
  projectStatus.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
  readout.addView(projectStatus,new LayoutParams(0,-2,1f));
  hint=MontageUi.label(this,"Добавь клип, чтобы открыть предпросмотр",13,MontageUi.SUB);
  source=compact(home,"Открыть исходник",false,openSource);source.setVisibility(GONE);
  source.setContentDescription("Просмотреть выбранный исходник отдельно");
  previewPanel=MontageUi.column(home);previewPanel.setPadding(pad,pad,pad,pad);
  previewPanel.setBackground(MontageUi.bg(home,0xff121e2c));previewPanel.setVisibility(GONE);
  addView(previewPanel,new LayoutParams(-1,-2));
  player=MontageUi.column(home);previewPanel.addView(player,new LayoutParams(-1,-2));
  clock=MontageUi.label(previewPanel,"",13,MontageUi.TEAL);clock.setVisibility(GONE);
 }
 private Button compact(Home home,String text,boolean primary,Runnable work){
  Button b=MontageUi.button(home,text,primary,work);b.setMinWidth(0);b.setMinimumWidth(0);
  b.setPadding(MontageUi.dp(home,6),0,MontageUi.dp(home,6),0);b.setTextSize(13);return b;
 }
 private static void centeredIcon(Button b,MontageUi.Icon icon){
  b.setIncludeFontPadding(false);b.setTextSize(0);b.setPadding(0,MontageUi.dp(b.getContext(),15),0,0);
  MontageUi.icon(b,icon,true);b.setCompoundDrawablePadding(0);
 }
 void showPoster(Bitmap bitmap){
  if(poster.getParent()!=projectFrame){projectFrame.removeAllViews();projectFrame.addView(poster,new FrameLayout.LayoutParams(-1,-1));}
  poster.setImageBitmap(bitmap);
 }
 void projectPresent(boolean present){hasProject=present;}
 void monitor(boolean original,boolean available,boolean mixAvailable){
  monitor.setVisibility(hasProject?VISIBLE:INVISIBLE);
  for(Button b:new Button[]{videoSound,projectMix}){
   boolean active=original==(b==videoSound),enabled=available&&(b==videoSound||mixAvailable);
   b.setEnabled(enabled);b.setAlpha(enabled?1f:.45f);
   if(b.isSelected()!=active||!(b.getBackground() instanceof android.graphics.drawable.InsetDrawable)){
    b.setSelected(active);MontageUi.flat(b,active);
    int inset=MontageUi.dp(getContext(),6);
    b.setBackground(new android.graphics.drawable.InsetDrawable(b.getBackground(),0,inset,0,inset));
    b.setPadding(0,0,0,0);b.setTextColor(active?0xff101b20:MontageUi.SUB);
   }
  }
 }
 void historyChanged(){visibility();}
 private void visibility(){
  videoPanel.setVisibility(sourceOpened||!hasProject&&!undo.isEnabled()&&!redo.isEnabled()?GONE:VISIBLE);
  projectFrame.setVisibility(project.isEnabled()&&hasProject?VISIBLE:GONE);
 }
 void sourceReady(boolean available,boolean opened){
  sourceOpened=opened;boolean show=available&&!opened;
  source.setVisibility(show?View.VISIBLE:View.GONE);source.setEnabled(show);
  previewPanel.setVisibility(opened?View.VISIBLE:View.GONE);
  visibility();
  hint.setVisibility(!available&&!opened?View.VISIBLE:View.GONE);
 }
 void position(long at,long total){
  String t=MontagePolicy.clock(at)+" / "+MontagePolicy.clock(total);
  if(!t.contentEquals(projectClock.getText()))projectClock.setText(t);
 }
 void saved(boolean dirty,boolean accessible){
  status.setText(!accessible?"Сохранение недоступно":dirty?"Есть изменения":"Сохранено");
 }
}
