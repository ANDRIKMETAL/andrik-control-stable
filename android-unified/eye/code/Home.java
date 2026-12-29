package com.andrikmetal.eyelocal;
import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.*;


import android.view.*;
import android.widget.*;
import java.util.*;
public class Home extends Activity {
 LinearLayout list; TextView status;
 static final int PAGE=0xff071521, BORDER=0xff31536a, ACCENT=0xff70ecdd, SUBTLE=0xffb5ccdb;
 static final int CARD=0xff10283a, MAIN_ACTION=0xff00564e;
 static int px(Context c,int v){return Math.round(v*c.getResources().getDisplayMetrics().density);}
 static GradientDrawable bg(Context c,int color){
  GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(px(c,16));d.setStroke(px(c,1),BORDER);return d;
 }
 static RippleDrawable tapBg(Context c,int color){
  int end=Color.rgb(Color.red(color)*4/5,Color.green(color)*4/5,Color.blue(color)*4/5);
  GradientDrawable fill=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{color,end});
  fill.setCornerRadius(px(c,14));
  fill.setStroke(px(c,1),color==MAIN_ACTION?0xff258e86:color==0xff773149?0xffaa5068:BORDER);
  return new RippleDrawable(ColorStateList.valueOf(0x3370ecdd),fill,null);
 }
 static Button button(Context c,String label,int color,Runnable call){
  Button b=new Button(c);b.setText(label);b.setTextSize(15);b.setGravity(Gravity.CENTER);b.setIncludeFontPadding(true);b.setSingleLine(false);b.setMaxLines(Integer.MAX_VALUE);b.setTextColor(Color.WHITE);b.setAllCaps(false);
  b.setBackground(tapBg(c,color));b.setFilterTouchesWhenObscured(true);
  b.setMinimumHeight(px(c,52));b.setMinHeight(px(c,52));b.setTypeface(Typeface.DEFAULT_BOLD);
  b.setPadding(px(c,14),px(c,8),px(c,14),px(c,8));
  b.setOnClickListener(v->call.run());return b;
 }
 TextView line(String s,int size,int color){
  TextView v=new TextView(this);v.setText(s);v.setTextColor(color);v.setTextSize(size);v.setPadding(0,px(this,6),0,px(this,8));list.addView(v);return v;
 }
 void add(String s,int color,Runnable r){
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,px(this,4),0,px(this,4));list.addView(button(this,s,color,r),lp);
 }
 ScrollView dashboard;
 LinearLayout body,hub,bottomActions;
 private LinearLayout productHeader,dashboardPage,headerIdentity,wideMontageRow;
 private ImageView headerMark;
 private TextView headerBrand,headerPhone;
 private Button stopButton;
 private boolean dashboardIme,landscape,wideMontage;
 private final Map<LinearLayout,List<OriginalView>> responsive=new LinkedHashMap<>();
 private record OriginalView(View view,LinearLayout.LayoutParams params){}
 private static boolean landscapeNow(Context c){return c.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;}
 boolean wideMode(){return landscape;}
 private void snapshot(LinearLayout panel){
  List<OriginalView> children=new ArrayList<>();for(int i=0;i<panel.getChildCount();i++){View v=panel.getChildAt(i);
   children.add(new OriginalView(v,new LinearLayout.LayoutParams((LinearLayout.LayoutParams)v.getLayoutParams())));}
  responsive.put(panel,List.copyOf(children));
 }
 private static void detach(View v){if(v.getParent() instanceof ViewGroup p)p.removeView(v);}
 private void restorePanel(LinearLayout panel,List<OriginalView> views){
  for(var v:views)detach(v.view());panel.removeAllViews();panel.setOrientation(LinearLayout.VERTICAL);
  for(var v:views)panel.addView(v.view(),new LinearLayout.LayoutParams(v.params()));
 }
 private LinearLayout splitRow(LinearLayout panel){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.TOP);panel.addView(row,new LinearLayout.LayoutParams(-1,-2));return row;}
 private void addHalf(LinearLayout row,View v,int index){var lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(index%2==0?0:px(this,4),px(this,3),index%2==0?px(this,4):0,px(this,3));row.addView(v,lp);}
 // Native buttons keep their spans, drawables, focus and click handlers. Measure
 // wrapped captions at the *final* column width; each tile then receives the
 // tallest measured height. No fixed maximum height or font-size override.
 private static final class HomeCardGrid extends ViewGroup {
  final int gapX,gapY;int cellW,cellH;
  HomeCardGrid(Context c){super(c);gapX=px(c,8);gapY=px(c,6);}
  protected void onMeasure(int ws,int hs){
   int width=MeasureSpec.getSize(ws),usable=Math.max(0,width-getPaddingLeft()-getPaddingRight());
   cellW=Math.max(0,(usable-gapX)/2);cellH=0;int visible=0;
   int exactWidth=MeasureSpec.makeMeasureSpec(cellW,MeasureSpec.EXACTLY);
   for(int i=0;i<getChildCount();i++){View v=getChildAt(i);if(v.getVisibility()==GONE)continue;
    v.measure(exactWidth,MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
    cellH=Math.max(cellH,v.getMeasuredHeight());visible++;}
   int exactHeight=MeasureSpec.makeMeasureSpec(cellH,MeasureSpec.EXACTLY);
   for(int i=0;i<getChildCount();i++){View v=getChildAt(i);if(v.getVisibility()!=GONE)v.measure(exactWidth,exactHeight);}
   int rows=(visible+1)/2;
   setMeasuredDimension(resolveSize(width,ws),resolveSize(getPaddingTop()+rows*cellH+Math.max(0,rows-1)*gapY+getPaddingBottom(),hs));
  }
  protected void onLayout(boolean changed,int l,int t,int r,int b){
   boolean rtl=getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;int n=0;
   for(int i=0;i<getChildCount();i++){View v=getChildAt(i);if(v.getVisibility()==GONE)continue;
    boolean start=(n%2==0)!=rtl;int x=start?getPaddingLeft():getWidth()-getPaddingRight()-cellW;
    int y=getPaddingTop()+(n/2)*(cellH+gapY);v.layout(x,y,x+cellW,y+cellH);n++;}
  }
 }
 private void layoutHub(List<OriginalView> views,boolean wide){
  restorePanel(hub,views);
  // Three guided actions stay in the same visual order in both orientations.
  // On a wide screen the secondary destinations occupy their own column.
  if(!wide||views.size()!=6)return;
  for(var v:views)detach(v.view());hub.removeAllViews();
  LinearLayout columns=splitRow(hub);
  LinearLayout main=new LinearLayout(this),other=new LinearLayout(this);
  main.setOrientation(LinearLayout.VERTICAL);other.setOrientation(LinearLayout.VERTICAL);
  var lp=new LinearLayout.LayoutParams(0,-2,1.15f);lp.setMarginEnd(px(this,10));
  columns.addView(main,lp);columns.addView(other,new LinearLayout.LayoutParams(0,-2,.85f));
  for(int i=0;i<4;i++){var v=views.get(i);main.addView(v.view(),new LinearLayout.LayoutParams(v.params()));}
  for(int i=4;i<views.size();i++){var v=views.get(i);other.addView(v.view(),new LinearLayout.LayoutParams(v.params()));}
 }
 private static final String RESPONSIVE_PAIR="ANDRIK-landscape-pair";
 private void layoutSimplePanel(LinearLayout panel,List<OriginalView> views,boolean wide){
  // Move only buttons, never detach embedded players, file lists or running tasks.
  for(var v:views)if(v.view() instanceof Button)detach(v.view());
  for(int i=panel.getChildCount()-1;i>=0;i--)if(RESPONSIVE_PAIR.equals(panel.getChildAt(i).getTag()))panel.removeViewAt(i);
  for(int i=0,pos=0;i<views.size();){var item=views.get(i);
   if(!(item.view() instanceof Button)){int at=panel.indexOfChild(item.view());if(at>=0)pos=at+1;i++;continue;}
   pos=Math.min(pos,panel.getChildCount());
   if(wide&&i+1<views.size()&&views.get(i+1).view() instanceof Button){
    LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.TOP);row.setTag(RESPONSIVE_PAIR);panel.addView(row,pos++,new LinearLayout.LayoutParams(-1,-2));
    addHalf(row,item.view(),0);addHalf(row,views.get(i+1).view(),1);i+=2;
   }else{panel.addView(item.view(),pos++,new LinearLayout.LayoutParams(item.params()));i++;}
  }
 }
 private void captureResponsive(){
  snapshot(hub);
  for(String key:List.of("sound","phone","shorts","files","settings","history","tools")){LinearLayout panel=panels.get(key);if(panel!=null)snapshot(panel);}
 }
 private void applyResponsive(boolean wide){
  if(productHeader==null||hub==null||dashboard==null)return;
  boolean changed=landscape!=wide;landscape=wide;int oldY=dashboard.getScrollY();
  int mark=px(this,wide?34:44);headerMark.setLayoutParams(new LinearLayout.LayoutParams(mark,mark));
  productHeader.setPadding(px(this,14),px(this,wide?3:13),px(this,14),px(this,wide?3:10));
  headerIdentity.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);headerIdentity.setGravity(Gravity.CENTER_VERTICAL);
  headerBrand.setTextSize(wide?10:11);headerPhone.setTextSize(wide?16:22);
  headerBrand.setLayoutParams(new LinearLayout.LayoutParams(wide?-2:-1,-2));headerPhone.setLayoutParams(new LinearLayout.LayoutParams(wide?-2:-1,-2));
  service.setLayoutParams(wide?new LinearLayout.LayoutParams(0,-2,1):new LinearLayout.LayoutParams(-1,-2));
  service.setMaxLines(wide?1:Integer.MAX_VALUE);service.setEllipsize(wide?android.text.TextUtils.TruncateAt.END:null);
  headerBrand.setPadding(0,0,wide?px(this,12):0,0);headerPhone.setPadding(0,0,wide?px(this,12):0,0);
  service.setPadding(0,wide?0:px(this,2),0,0);
  navigation.setMinimumHeight(px(this,wide?38:52));navigation.setMinHeight(px(this,wide?38:52));
  // Keep the full Settings label on one line even with accessible font scaling.
  int navW=Math.max(px(this,122), (int)Math.ceil(navigation.getPaint().measureText("Настройки"))+navigation.getCompoundPaddingLeft()+navigation.getCompoundPaddingRight()+px(this,2));
  navigation.setLayoutParams(wide?new LinearLayout.LayoutParams(navW,-2):new LinearLayout.LayoutParams(0,-2,.64f));
  bottomActions.setPadding(px(this,14),px(this,wide?2:6),px(this,14),px(this,wide?3:8));
  stopButton.setMinHeight(px(this,wide?38:52));stopButton.setMinimumHeight(px(this,wide?38:52));
  body.setPadding(px(this,14),px(this,4),px(this,14),px(this,wide?12:24));
  if(changed)for(var entry:responsive.entrySet())if(entry.getKey()==hub)layoutHub(entry.getValue(),wide);else layoutSimplePanel(entry.getKey(),entry.getValue(),wide);
  if(resultPlayer!=null)resultPlayer.landscape(wide);
  updateMontageChrome();dashboard.post(()->{if(!isFinishing()&&!isDestroyed())dashboard.scrollTo(0,oldY);});
 }
 private void arrangeMontage(boolean wide){
  if(montage==null||wideMontageRow==null||wideMontage==wide)return;
  int oldY=dashboard.getScrollY();
  // Keep the source/project player attached: a SurfaceView must not be reparented
  // during rotation. Only resize the permanent montage host.
  wideMontageRow.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
  montage.top().setLayoutParams(wide?new LinearLayout.LayoutParams(0,-1,.42f):new LinearLayout.LayoutParams(-1,-2));
  dashboard.setLayoutParams(wide?new LinearLayout.LayoutParams(0,-1,.58f):new LinearLayout.LayoutParams(-1,0,1));
  wideMontage=wide;montage.onLandscapeChanged(wide);
  dashboard.post(()->{if(!isFinishing()&&!isDestroyed())dashboard.scrollTo(0,oldY);});
 }
 @Override public void onConfigurationChanged(android.content.res.Configuration config){
  super.onConfigurationChanged(config);if(getClass()!=Home.class||dashboard==null)return;
  boolean wide=config.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
  if(wide!=landscape)applyResponsive(wide);
 }
 InlineResultPlayer resultPlayer;
 VideoMaster master;
 MediaLibrary mediaLibrary;
 ReadyExports readyExports;
 ExportProgress exportProgress;
 TextView history;
 LinearLayout diagnostics;
 Button navigation;
 final Map<String,LinearLayout> panels=new LinkedHashMap<>();
 final Map<String,Button> actions=new LinkedHashMap<>();
 final Map<String,String> hints=new HashMap<>();
 // Only consume the Android Back button/edge gesture inside a panel.
 // At the hub Android keeps its normal return-to-previous-app behavior.
 String activePanel="";
 boolean panelBackRegistered;
 private BackApi33 panelBack;
 @android.annotation.TargetApi(33) private static final class BackApi33 {
  final android.window.OnBackInvokedCallback callback;
  BackApi33(Home h){callback=h::backInside;}
  void set(Home h,boolean inside){if(inside)h.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,callback);else h.getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(callback);}
 }
 @SuppressWarnings("deprecation") @Override public void onBackPressed(){if(!activePanel.isEmpty())backInside();else super.onBackPressed();}
 void backInside(){
  if("montage".equals(activePanel)&&film.busy){
   new AlertDialog.Builder(this).setTitle("Экспорт ещё идёт").setMessage("Монтажный стол можно свернуть без остановки экспорта. Проект останется в приложении.")
    .setNegativeButton("Остаться",null).setPositiveButton("В главное меню",(d,w)->showPanel("")).show();
   return;
  }
  showPanel(parentOf(activePanel));
 }
 static String parentOf(String key){
  return switch(key){case "video-master","media-library","files","history","phone"->"tools";default->"";};
 }
 void syncPanelBack(){
  boolean inside=!activePanel.isEmpty();
  if(inside==panelBackRegistered)return;
  if(Build.VERSION.SDK_INT>=33){if(panelBack==null)panelBack=new BackApi33(this);panelBack.set(this,inside);}
  panelBackRegistered=inside;
 }
 TextView capacity;
 private static Path glyph(String shape){
  Path path=new Path();
  String[] words=shape.replaceAll("([MLHVZ])"," $1 ").trim().split(" +");
  float x=0,y=0;
  for(int i=0;i<words.length;){
   String op=words[i++];
   if(op.equals("Z")){path.close();continue;}
   if(!op.equals("V"))x=Float.parseFloat(words[i++]);
   if(!op.equals("H"))y=Float.parseFloat(words[i++]);
   if(op.equals("M"))path.moveTo(x,y);else path.lineTo(x,y);
  }
  return path;
 }
 void quick(LinearLayout row,String name,String hint,int tint,int fill,String shape,Runnable run){
  Button item=button(this,name,fill,run);
  android.text.SpannableString label=new android.text.SpannableString(name+"\n"+hint);
  int start=name.length()+1;
  label.setSpan(new android.text.style.RelativeSizeSpan(.78f),start,label.length(),0);
  label.setSpan(new android.text.style.ForegroundColorSpan(SUBTLE),start,label.length(),0);
  item.setText(label);
  item.setGravity(Gravity.CENTER);
  item.setTextSize(14);
  item.setPadding(px(this,2),px(this,8),px(this,2),px(this,8));
  item.setMinWidth(0);item.setMinimumWidth(0);
  item.setMinHeight(px(this,76));item.setMinimumHeight(px(this,76));
  GradientDrawable card=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{fill,0xff0a1725});
  card.setCornerRadius(px(this,16));card.setStroke(px(this,1),(tint&0xffffff)|0x55000000);
  item.setBackground(new RippleDrawable(ColorStateList.valueOf(0x3370ecdd),card,null));
  android.graphics.drawable.ShapeDrawable icon=new android.graphics.drawable.ShapeDrawable(
   new android.graphics.drawable.shapes.PathShape(glyph(shape),24,24));
  Paint ink=icon.getPaint();ink.setColor(tint);ink.setStyle(Paint.Style.STROKE);
  ink.setStrokeWidth(1.8f);ink.setStrokeJoin(Paint.Join.ROUND);ink.setStrokeCap(Paint.Cap.ROUND);
  int size=px(this,22);icon.setBounds(0,0,size,size);
  item.setCompoundDrawablesRelative(null,icon,null,null);item.setCompoundDrawablePadding(px(this,3));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);
  if(row.getChildCount()>0)lp.setMarginStart(px(this,8));
  row.addView(item,lp);
 }
 LinearLayout quickRow(){
  LinearLayout row=new LinearLayout(this);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=px(this,8);
  hub.addView(row,lp);return row;
 }
 void homeCards(){
  list=hub;
  TextView intro=line("Что хотите сделать?",19,Color.WHITE);
  intro.setTypeface(Typeface.DEFAULT_BOLD);intro.setAccessibilityHeading(true);
  hubItem("montage","Создать клип","Выбрать видео, обрезать, добавить музыку и сохранить");
  hubItem("shorts","Сделать Shorts","Выбрать видео, нужный отрезок и вертикальный кадр");
  hubItem("sound","Улучшить звук","Автоматический мастеринг песни или альбома");
  hubItem("exports","Готовые файлы","Открыть, прослушать или поделиться");
  hubItem("tools","Другие инструменты","Проверка видео, медиатека, настройки и история");
 }
 void dashboardHeader(){
  LinearLayout page=new LinearLayout(this);dashboardPage=page;
  page.setOrientation(LinearLayout.VERTICAL);
  page.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff0a2b3d,0xff071824,0xff050e1a}));
  int gap=px(this,14);
  page.setOnApplyWindowInsetsListener((view,insets)->{
   Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
   int keyboard=insets.getInsets(WindowInsets.Type.ime()).bottom;
   view.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,keyboard));
   dashboardIme=keyboard>bars.bottom;
   updateMontageChrome();
   return insets;
  });
  LinearLayout header=new LinearLayout(this);productHeader=header;
  header.setGravity(Gravity.CENTER);
  GradientDrawable headerFill=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
    new int[]{0xff0e2634,PAGE});
  header.setBackground(headerFill);
  header.setPadding(gap,px(this,13),gap,px(this,10));
  ImageView mark=new ImageView(this);headerMark=mark;mark.setImageResource(R.drawable.mark);
  header.addView(mark,new LinearLayout.LayoutParams(px(this,44),px(this,44)));
  list=new LinearLayout(this);headerIdentity=list;list.setOrientation(1);list.setPadding(px(this,10),0,0,0);
  TextView brand=line("ANDRIK",11,0xff78dfff);
  headerBrand=brand;brand.setTypeface(Typeface.DEFAULT_BOLD);brand.setLetterSpacing(.10f);brand.setPadding(0,0,0,0);
  TextView phone=line("STUDIO",22,Color.WHITE);
  headerPhone=phone;phone.setTypeface(Typeface.DEFAULT_BOLD);phone.setAccessibilityHeading(true);phone.setPadding(0,0,0,0);
  service=line("",12,SUBTLE);service.setGravity(Gravity.START);
  service.setPadding(0,px(this,2),0,0);
  header.addView(list,new LinearLayout.LayoutParams(0,-2,1));
  navigation=button(this,"Настройки",CARD,()->{if(activePanel.isEmpty())showPanel("settings");else backInside();});
  header.addView(navigation,new LinearLayout.LayoutParams(0,-2,0.64f));
  page.addView(header);
  dashboard=new ScrollView(this);
  dashboard.setFillViewport(true);dashboard.setVerticalFadingEdgeEnabled(false);
  list=new LinearLayout(this);
  list.setOrientation(LinearLayout.VERTICAL);
  list.setPadding(gap,px(this,4),gap,px(this,24));
  dashboard.setClipToPadding(false);dashboard.setSmoothScrollingEnabled(true);
  dashboard.addView(list);
  page.addView(dashboard,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout footer=new LinearLayout(this);bottomActions=footer;
  footer.setBackgroundColor(0xff0a1c2a);
  footer.setPadding(gap,px(this,6),gap,px(this,8));
  Button stop=button(this,"Остановить обработку",0xff773149,this::stopAll);stopButton=stop;
  stop.setContentDescription("Остановить текущую обработку");
  footer.addView(stop,new LinearLayout.LayoutParams(0,-2,1));
  page.addView(footer);
  setContentView(page);page.requestApplyInsets();
  status=line("",14,0xffbde9ff);
  status.setVisibility(View.GONE);
  status.addTextChangedListener(new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence t,int a,int b,int c){}
   public void onTextChanged(CharSequence t,int a,int b,int c){}
   public void afterTextChanged(android.text.Editable t){
    status.setVisibility(t.length()==0||"Выбери действие".contentEquals(t)?View.GONE:View.VISIBLE);
   }
  });
  int p=px(this,12);
  status.setPadding(p,p,p,p);
  status.setBackground(bg(this,CARD));
  status.setTextIsSelectable(true);
  status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
  exportProgress=new ExportProgress(this);
  list.addView(exportProgress,new LinearLayout.LayoutParams(-1,-2));
  resultPlayer=new InlineResultPlayer(this);
  LinearLayout.LayoutParams resultParams=new LinearLayout.LayoutParams(-1,-2);
  resultParams.topMargin=px(this,8);resultParams.bottomMargin=px(this,8);
  list.addView(resultPlayer,resultParams);
 }
 void action(String key,String label,String hint,Runnable run){
  Button b=button(this,label,MAIN_ACTION,run);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
  lp.setMargins(0,px(this,4),0,px(this,4));
  list.addView(b,lp);
  hints.put(key,hint);
  actions.put(key,b);
 }
 void showPanel(String key){
  if(hub==null)return;
  activePanel=panels.containsKey(key)?key:"";
  navigation.setText(activePanel.isEmpty()?"Настройки":"‹ Назад");
  syncPanelBack();
  if(montage!=null&&!"montage".equals(key)){montage.cancelAccents();montage.leaveMontage();}
  updateMontageChrome();
  if(smartShorts!=null&&!"shorts".equals(key))smartShorts.stop();
  if(master!=null&&!"video-master".equals(key)){master.releasePreview();master.cancelDiagnosis(false);}
  if(mediaLibrary!=null&&!"media-library".equals(key))mediaLibrary.cancel();
  if(resultPlayer!=null){resultPlayer.pause();resultPlayer.section(key.isEmpty()||"shorts".equals(key)||"video-master".equals(key)||"files".equals(key)||"montage".equals(key));}
  for(Map.Entry<String,LinearLayout> pane:panels.entrySet())pane.getValue().setVisibility(pane.getKey().equals(key)?View.VISIBLE:View.GONE);
  hub.setVisibility(panels.containsKey(key)?View.GONE:View.VISIBLE);
  if(readyExports!=null){if("exports".equals(key))readyExports.refresh();else readyExports.leave();}
  if("media-library".equals(key)&&mediaLibrary!=null)mediaLibrary.show();
  if("video-master".equals(key)&&master!=null)master.resumeQcThumbs();
  if("montage".equals(key)&&montage!=null)montage.recheckMedia();
  if("phone".equals(key)&&diagnostics!=null)refreshDiagnostics();
  if("history".equals(key)&&history!=null)history.setText(taskHistory());
  dashboard.post(()->dashboard.scrollTo(0,0));
 }
 void updateMontageChrome(){
  boolean open="montage".equals(activePanel);
  arrangeMontage(open&&landscape);
  if(productHeader!=null)productHeader.setVisibility(open?View.GONE:View.VISIBLE);
  if(body!=null)body.setBackgroundColor(open?MontageUi.WORKSPACE:Color.TRANSPARENT);
  updateStopVisibility();
  if(montage!=null){
   montage.top().setVisibility(open&&!dashboardIme?View.VISIBLE:View.GONE);
   montage.dock().setVisibility(open&&!dashboardIme&&montage.guidedDockVisible()?View.VISIBLE:View.GONE);
  }
 }
 private void updateStopVisibility(){
  boolean running=film.busy||reading||modelBusy()||(master!=null&&master.diagnosing())
    ||(smartShorts!=null&&smartShorts.analyzing())||(montage!=null&&(montage.loading()||montage.director.analyzing()));
  if(bottomActions!=null)bottomActions.setVisibility(!"montage".equals(activePanel)&&!dashboardIme&&running?View.VISIBLE:View.GONE);
 }
 void panel(String key,String title){
  LinearLayout area=new LinearLayout(this);
  area.setOrientation(LinearLayout.VERTICAL);area.setVisibility(View.GONE);
  body.addView(area);panels.put(key,area);list=area;
  TextView heading=line(title,20,Color.WHITE);
  heading.setGravity(Gravity.START);heading.setPadding(0,px(this,8),0,px(this,12));
  heading.setTypeface(Typeface.DEFAULT_BOLD);heading.setAccessibilityHeading(true);
 }
 static android.graphics.drawable.Drawable arrow(Context c){
  android.graphics.drawable.ShapeDrawable icon=new android.graphics.drawable.ShapeDrawable(
   new android.graphics.drawable.shapes.PathShape(glyph("M8 5L15 12L8 19"),24,24));
  Paint pen=icon.getPaint();pen.setColor(0xff83e4fa);pen.setStyle(Paint.Style.STROKE);
  pen.setStrokeWidth(2);pen.setStrokeCap(Paint.Cap.ROUND);
  icon.setIntrinsicWidth(px(c,20));icon.setIntrinsicHeight(px(c,20));return icon;
 }
 private android.graphics.drawable.Drawable sectionIcon(String key,int color){
  String shape=switch(key){
   case "shorts"->"M5 2H19V22H5Z M10 8L15 12L10 16Z";
   case "sound"->"M3 10V14 M7 6V18 M12 2V22 M17 7V17 M21 10V14";
   case "montage"->"M2 7H22V20H2Z M2 7L4 3H22L20 7 M7 3L5 7 M13 3L11 7 M10 11L16 14L10 17Z";
   case "video-master"->"M2 4H22V18H2Z M6 21H18 M9 10L11 12L16 7";
   case "media-library"->"M2 5H18V17H2Z M5 21H22V9 M8 8L13 11L8 14Z";
   case "files"->"M2 6H10L12 8H22V20H2Z M2 10H22";
   case "exports"->"M2 6H9L11 8H22V20H2Z M7 14L10 17L17 10";
   case "history"->"M3 3H21V21H3Z M7 8H17 M7 12H17 M7 16H13";
   default->"M4 4H20V20H4Z M8 12H16";
  };
  android.graphics.drawable.ShapeDrawable icon=new android.graphics.drawable.ShapeDrawable(
   new android.graphics.drawable.shapes.PathShape(glyph(shape),24,24));
  Paint pen=icon.getPaint();pen.setColor(color);pen.setStyle(Paint.Style.STROKE);
  pen.setStrokeWidth(1.7f);pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);
  icon.setIntrinsicWidth(px(this,23));icon.setIntrinsicHeight(px(this,23));return icon;
 }
 void hubItem(String key,String label,String subtitle){
  boolean featured=Set.of("montage","shorts","sound").contains(key);
  String text=label+"\n"+subtitle;
  android.text.SpannableString caption=new android.text.SpannableString(text);
  caption.setSpan(new android.text.style.StyleSpan(Typeface.NORMAL),label.length()+1,text.length(),0);
  caption.setSpan(new android.text.style.RelativeSizeSpan(.78f),label.length()+1,text.length(),0);
  caption.setSpan(new android.text.style.ForegroundColorSpan(featured?0xffbaefdf:SUBTLE),label.length()+1,text.length(),0);
  Button card=button(this,label,featured?MAIN_ACTION:CARD,()->showPanel(key));
  card.setCompoundDrawablesRelativeWithIntrinsicBounds(sectionIcon(key,featured?Color.WHITE:ACCENT),null,arrow(this),null);
  card.setCompoundDrawablePadding(px(this,8));card.setText(caption);card.setTextSize(15);card.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
  card.setPadding(px(this,17),px(this,10),px(this,17),px(this,10));
  card.setMinHeight(px(this,featured?64:52));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,px(this,4),0,px(this,4));
  hub.addView(card,lp);
 }
 void incoming(Intent in){
  if(in==null||hub==null)return;
  if(QuickMp4Import.isShare(in)){
   Uri source=QuickMp4Import.selectedShare(in);
   if(source==null){Toast.makeText(this,"Поделись одним MP4 с доступом на чтение.",Toast.LENGTH_LONG).show();return;}
   if(montage==null||film.busy||reading||modelBusy()||montage.loading()){
    Toast.makeText(this,"Сначала заверши обработку, затем поделись MP4 ещё раз.",Toast.LENGTH_LONG).show();return;
   }
   int token=generation;
   String project=montage.importProjectName(),projectId=montage.importProjectId();
   new AlertDialog.Builder(this).setTitle("Добавить MP4 в монтаж?")
    .setMessage("Проект: "+project+"\nКлип будет добавлен в конец. Исходник не изменится.")
    .setNegativeButton("Отмена",null).setPositiveButton("Добавить",(dialog,which)->{
     if(token!=generation||!Objects.equals(projectId,montage.importProjectId())){
      Toast.makeText(this,"Проект сменился. Поделись MP4 ещё раз.",Toast.LENGTH_LONG).show();return;
     }
     showPanel("montage");montage.importMp4(source,token);
    }).show();
   return;
  }
 }
 @Override protected void onNewIntent(Intent in){
  super.onNewIntent(in);
  incoming(in);
 }
 @Override public void onCreate(Bundle b){
  super.onCreate(b);if(getClass()!=Home.class)return;
  if(b!=null){
   latestAfterFolder=b.getInt("latest.after-folder");latestRepairAfterFolder=b.getBoolean("latest.repair-after-folder");
   montagePickerGeneration=b.getInt("montage.picker-generation",-1);generation=b.getInt("task.generation");
  }
  dashboardHeader();
  body=list;
  hub=new LinearLayout(this);hub.setOrientation(LinearLayout.VERTICAL);body.addView(hub);
  list=hub;
  hints.put("studio","Выбери действие");
  hints.put("settings","Настройки и дополнительные функции");
  homeCards();
  panel("shorts","Сделать Shorts · 9:16");
  GuidedUi.step(list,"1. Выберите видео");
  GuidedUi.note(list,"Откройте клип. Затем задайте начало и конец, проверьте отрезок и сохраните вертикальное видео.");
  action("shorts","Выбрать видео","Выбери исходник для вертикального ролика.",()->pick(10,seconds()));
  LinearLayout shortsMain=list;
  list=GuidedUi.disclosure(shortsMain,"Автоматический подбор фрагментов",false);
  smartShorts=new SmartShorts(this);list.addView(smartShorts);
  list=GuidedUi.disclosure(shortsMain,"Дополнительные возможности Shorts",false);
  add("Собрать по сценам · 9:16",CARD,()->pick(PICK_SCENE,seconds()));
  add("Взять последний клип",CARD,()->latestShorts(seconds(),false));
  add("Настроить длительность",CARD,this::defaults);
  GuidedUi.note(list,"Для последнего клипа можно выбрать папку в дополнительных инструментах.");
  list=shortsMain;
  panel("sound","Улучшить звук");
  GuidedUi.note(list,"Выберите, что хотите обработать. Исходные файлы всегда остаются без изменений.");
  add("Улучшить одну песню",MAIN_ACTION,()->startActivity(new Intent(this,MasteringActivity.class)));
  add("Обработать весь альбом",MAIN_ACTION,()->startActivity(new Intent(this,MasteringActivity.class).putExtra(MasteringActivity.ENTRY_ALBUM,true)));
  add("Извлечь звук из видео",CARD,()->pick(20,30));
  LinearLayout soundMain=list;list=GuidedUi.disclosure(soundMain,"Дополнительные инструменты звука",false);
  add("Выровнять папку · LUFS",CARD,()->startActivity(new Intent(this,TrackLevelActivity.class)));
  add("Прослушать последний M4A",CARD,this::playAudio);
  add("Редактировать дорожки в монтаже",CARD,()->{showPanel("montage");montage.showAudioLane();});
  list=soundMain;
  panel("video-master","Video Master");
  master=new VideoMaster(this);list.addView(master);
  hints.put("video","Открой Video Master и выбери исходник.");
  panel("montage","Монтажный стол");
  list.setBackgroundColor(MontageUi.WORKSPACE);
  list.getChildAt(0).setVisibility(View.GONE);
  montage=new MontageProject(this);
  list.addView(montage);
  int workspaceAt=dashboardPage.indexOfChild(dashboard);
  dashboardPage.removeView(dashboard);
  wideMontageRow=new LinearLayout(this);wideMontageRow.setOrientation(LinearLayout.VERTICAL);
  dashboardPage.addView(wideMontageRow,workspaceAt,new LinearLayout.LayoutParams(-1,0,1));
  wideMontageRow.addView(montage.top(),new LinearLayout.LayoutParams(-1,-2));
  wideMontageRow.addView(dashboard,new LinearLayout.LayoutParams(-1,0,1));
  dashboardPage.addView(montage.dock(),new LinearLayout.LayoutParams(-1,-2));
  updateMontageChrome();
  panel("tools","Другие инструменты");
  GuidedUi.note(list,"Выберите нужный инструмент. Для обычного монтажа, Shorts и мастеринга ничего здесь настраивать не нужно.");
  add("Проверить и улучшить видео",MAIN_ACTION,()->showPanel("video-master"));
  add("Медиатека",CARD,()->showPanel("media-library"));
  add("Папка исходных клипов",CARD,()->showPanel("files"));
  add("История заданий",CARD,()->showPanel("history"));
  add("Состояние телефона",CARD,()->showPanel("phone"));
  add("Настройки студии",CARD,()->showPanel("settings"));
  panel("phone","Состояние телефона");
  diagnostics=new LinearLayout(this);diagnostics.setOrientation(1);
  list.addView(diagnostics,new LinearLayout.LayoutParams(-1,-2));
  add("Обновить показатели",MAIN_ACTION,this::refreshDiagnostics);
  panel("media-library","Медиатека");
  mediaLibrary=new MediaLibrary(this);list.addView(mediaLibrary);
  panel("files","Файлы");
  line("Выбери папку для команды «Последний клип». Остальные файлы можно открывать по одному.",14,0xffbed9ee);
  add("Папка исходных клипов",0xff14364e,this::latestFolderSettings);
  panel("exports","Готовые файлы");readyExports=new ReadyExports(this);list.addView(readyExports);
  panel("history","История заданий");
  line("Только на этом телефоне. Имена файлов, содержимое кадров и тексты команд не сохраняются.",14,0xffbed9ee);
  history=line("",14,0xffbde9ff);
  history.setTextIsSelectable(true);
  panel("settings","Настройки студии");
  add("Длительность Shorts по умолчанию",CARD,this::defaults);
  add("Папка исходных клипов",CARD,this::latestFolderSettings);
  add("Другие инструменты",CARD,()->showPanel("tools"));
  line("Работает на телефоне без подключения к сети. Исходные файлы не изменяются.",14,SUBTLE);
  list=body;
  captureResponsive();applyResponsive(landscapeNow(this));
  monitor.post(checkPower);
  if(b==null||!QuickMp4Import.isShare(getIntent()))incoming(getIntent());
  if(b!=null){
   String restored=b.getString("active.panel");
   if(restored!=null)showPanel(restored);
   else if(b.getBoolean("montage.shown"))showPanel("montage");
  }
  dashboard.post(()->{
   if(isDestroyed()||isFinishing())return;
   refreshDiagnostics();
  });
 }
 boolean modelBusy(){return false;}
 SmartShorts smartShorts;
 Film film=new Film(this); Uri last,lastAudio;TextView service;int length=30;boolean reading;
 private static final String CLIP_FOLDER="source_clip_folder";
 private static final int PICK_CLIP_FOLDER=19;
 private static final int PICK_SCENE=23;
 private static final int PICK_PREVIEW=24;
 private static final int PICK_MONTAGE=25, PICK_MONTAGE_MUSIC=26, PICK_QUICK_MP4=27, PICK_TIMELINE_AUDIO=28, PICK_MONTAGE_GALLERY=29;
 MontageProject montage;
 private int montagePickerGeneration=-1;
 private static final int PICK_PUNCH_MAIN=174,PICK_PUNCH_EXTRA=175;
 private CancellationSignal latestCancel;
 private int latestAfterFolder;
 private boolean latestRepairAfterFolder;
 private Dialog playerDialog;
 void pair(String a,Runnable ra,String b,Runnable rb){
  LinearLayout row=new LinearLayout(this);
  for(int j=0;j<2;j++){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(j*px(this,4),px(this,4),(1-j)*px(this,4),px(this,4));row.addView(button(this,j==0?a:b,j==0?0xff14364e:0xff26304d,j==0?ra:rb),lp);}
  list.addView(row);
 }
 void msg(String s){if(status!=null&&!isDestroyed()){updateStopVisibility();status.setText(s);status.post(()->status.requestRectangleOnScreen(new Rect(0,0,status.getWidth(),Math.min(status.getHeight(),px(this,96)))));}}
 int generation;
 void stopAll(){
  if(montage!=null){montage.studio.cancel();montage.photos.cancel();montage.director.cancel();montage.cancelImport();}
  if(smartShorts!=null)smartShorts.stop();if(mediaLibrary!=null)mediaLibrary.cancel();if(master!=null)master.cancelDiagnosis(true);
  if(resultPlayer!=null)resultPlayer.releaseMedia(true);generation++;
  latestAfterFolder=0;latestRepairAfterFolder=false;if(latestCancel!=null)latestCancel.cancel();if(playerDialog!=null)playerDialog.dismiss();
  film.stop();recordTask("Остановлено владельцем");msg("Обработка остановлена");
 }
 String phoneHealth(){
  ActivityManager.MemoryInfo r=new ActivityManager.MemoryInfo();getSystemService(ActivityManager.class).getMemoryInfo(r);
  Intent b=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
  BatteryManager bm=getSystemService(BatteryManager.class);
  int batt=bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
  int current=bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
  String battery=batt>=0&&batt<=100?batt+" %":"нет данных";
  String temp=b!=null&&b.hasExtra(BatteryManager.EXTRA_TEMPERATURE)?" · "+b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,0)/10.0+" °C":"";
  String use=current!=Integer.MIN_VALUE&&current!=0?String.format(Locale.getDefault(),"\nБатарея сейчас: %,.0f мА (%s)",Math.abs(current/1000.0),current<0?"расход всего телефона":"зарядка"):"";
  String pause=powerLimit();
  return String.format(Locale.getDefault(),"%s · Android %s\nЗаряд: %s%s\nСвободно %.1f ГиБ ОЗУ · %.1f ГиБ места",Build.MODEL,Build.VERSION.RELEASE,battery,temp,r.availMem/1073741824.,getFilesDir().getUsableSpace()/1073741824.)+use+(pause.isEmpty()?"":"\n"+pause);
 }
 void health(){msg(phoneHealth());}
 private LinearLayout group(String name){
  TextView title=new TextView(this);title.setText(name);title.setTextSize(14);title.setTextColor(ACCENT);
  title.setTypeface(Typeface.DEFAULT_BOLD);title.setAccessibilityHeading(true);title.setPadding(0,px(this,8),0,px(this,6));
  diagnostics.addView(title);
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setBackground(bg(this,0xff0a1c2a));
  box.setPadding(px(this,12),px(this,4),px(this,12),px(this,4));
  diagnostics.addView(box,new LinearLayout.LayoutParams(-1,-2));return box;
 }
 private void metric(LinearLayout box,String name,String value){
  if(box.getChildCount()>0){View rule=new View(this);rule.setBackgroundColor(0xff223e50);box.addView(rule,new LinearLayout.LayoutParams(-1,1));}
  LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(0,px(this,9),0,px(this,9));
  TextView k=new TextView(this),v=new TextView(this);k.setText(name);v.setText(value);
  k.setTextSize(14);v.setTextSize(14);k.setTextColor(SUBTLE);v.setTextColor(Color.WHITE);
  v.setGravity(Gravity.END);v.setTypeface(Typeface.DEFAULT_BOLD);
  row.addView(k,new LinearLayout.LayoutParams(0,-2,1));row.addView(v,new LinearLayout.LayoutParams(0,-2,1.15f));
  box.addView(row,new LinearLayout.LayoutParams(-1,-2));
 }
 private static int ratio(long part,long total){
  return total<=0?-1:(int)Math.round(Math.max(0,Math.min(1,part/(double)total))*100);
 }
 private void measure(LinearLayout box,String title,String value,int fraction){
  metric(box,title,value);
  if(fraction<0||fraction>100)return;
  ProgressBar gauge=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  gauge.setMax(100);gauge.setProgress(fraction);
  gauge.setProgressTintList(ColorStateList.valueOf(fraction<16?0xffef9c9b:ACCENT));
  gauge.setProgressBackgroundTintList(ColorStateList.valueOf(0xff264253));
  gauge.setContentDescription(title+": "+fraction+" процентов");
  LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,px(this,8));size.bottomMargin=px(this,12);
  box.addView(gauge,size);
 }
 void refreshDiagnostics(){
  diagnostics.removeAllViews();
  ActivityManager.MemoryInfo mem=new ActivityManager.MemoryInfo();getSystemService(ActivityManager.class).getMemoryInfo(mem);
  BatteryManager bm=getSystemService(BatteryManager.class);
  int pct=bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
  int current=bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
  Intent battery=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
  LinearLayout box=group("Устройство");
  metric(box,"Модель",Build.MODEL);metric(box,"Android",Build.VERSION.RELEASE);
  measure(box,"Заряд батареи",pct>=0&&pct<=100?pct+" %":"—",pct);
  metric(box,"Температура АКБ",battery!=null&&battery.hasExtra(BatteryManager.EXTRA_TEMPERATURE)?
   String.format(Locale.getDefault(),"%.1f °C",battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,0)/10.0):"—");
  metric(box,"Ток батареи",current==0||current==Integer.MIN_VALUE?"—":String.format(Locale.getDefault(),"%+.1f мА",current/1000.));
  box=group("Свободные ресурсы");
  measure(box,"Оперативная память",String.format(Locale.getDefault(),"%.1f ГиБ",mem.availMem/1073741824.),ratio(mem.availMem,mem.totalMem));
  measure(box,"Хранилище",String.format(Locale.getDefault(),"%.1f ГиБ",getFilesDir().getUsableSpace()/1073741824.),ratio(getFilesDir().getUsableSpace(),getFilesDir().getTotalSpace()));
  String pause=powerLimit();if(!pause.isEmpty())metric(box,"Ограничение",pause);
  phoneAction(box,"Папка клипов",clipFolder()==null?"Выбрать папку":"Выбрана · изменить",this::phoneFolder);
 }
 private void phoneFolder(){
  if(clipFolder()==null)chooseLatestFolder(0,false);
  else latestFolderSettings();
 }
 private void refreshPhoneCards(){
  if("phone".equals(activePanel)&&diagnostics!=null)refreshDiagnostics();
 }
 private void phoneAction(LinearLayout box,String title,String subtitle,Runnable action){
  Button item=button(this,title+"\n"+subtitle,CARD,action);
  item.setTextSize(14);item.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
  item.setCompoundDrawablesRelativeWithIntrinsicBounds(null,null,arrow(this),null);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=px(this,6);lp.bottomMargin=px(this,4);
  box.addView(item,lp);
 }
 String taskHistory(){
  return memory().getString("task_history","История пока пуста.");
 }
 void recordTask(String event){
  // Call with app-defined event types only.
  switch(event){
   case "Остановлено владельцем","Клип отправлен на локальную проверку","Проверка клипа не выполнена","Готовый ролик сохранён","Ошибка экспорта","Видео проверено","Звук M4A сохранён","Звук не извлечён","Подобран старт Shorts","Переход для Shorts не подтверждён" -> {}
   default -> {return;}
  }
  String stamp=new java.text.SimpleDateFormat("dd.MM HH:mm",Locale.ROOT).format(new Date());
  StringBuilder next=new StringBuilder(stamp).append(" · ").append(event);
  String[] old=memory().getString("task_history","").split("\n");
  for(int i=0;i<Math.min(39,old.length);i++)if(!old[i].isEmpty())next.append('\n').append(old[i]);
  memory().edit().putString("task_history",next.toString()).apply();
  if(history!=null)history.setText(next);
 }
 SharedPreferences memory(){return getSharedPreferences("studio_local",MODE_PRIVATE);}
 int seconds(){return memory().getInt("seconds",30);}
 void defaults(){
  String[] labels=new String[ShortsFraming.MAX_SECONDS/5];
  for(int i=0;i<labels.length;i++)labels[i]=5*(i+1)+" с";
  new AlertDialog.Builder(this).setTitle("Длина Shorts по умолчанию").setSingleChoiceItems(labels,seconds()/5-1,(d,i)->{
   memory().edit().putInt("seconds",5*(i+1)).apply();d.dismiss();msg("Shorts по умолчанию · "+seconds()+" с");
  }).setNegativeButton("Отмена",null).show();
 }
 String powerLimit(){return powerLimit(true);}
 // Reading a file's metadata and choosing a source do not start an encoder.
 // A short playback may run on low battery, but not when the phone is overheated.
 String previewPowerLimit(){return powerLimit(false);}
 private String powerLimit(boolean checkCharge){
  Intent b=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
  int percent=checkCharge?getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY):-1;
  return StudioThermal.limit(percent,b==null?0:b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,0),getSystemService(PowerManager.class).getCurrentThermalStatus());
 }
 boolean powerReady(){
  String warning=powerLimit();
  if(warning.isEmpty())return true;
  if(status==null)Toast.makeText(this,warning,Toast.LENGTH_LONG).show();else msg(warning);
  return false;
 }
 final Handler monitor=new Handler(Looper.getMainLooper());
 final Runnable checkPower=new Runnable(){
  public void run(){
   if(isDestroyed()||isFinishing())return;
   if(hasWindowFocus())updateHeaderStatus();
   updateStopVisibility();
   if((film.busy&&film.tr!=null)||(master!=null&&master.diagnosing())||(smartShorts!=null&&smartShorts.analyzing())||(montage!=null&&montage.director.analyzing())){
    String warning=powerLimit();
    if(!warning.isEmpty()){
     if(film.busy&&film.tr!=null)film.stop();
     if(master!=null)master.cancelDiagnosis(true);
     if(smartShorts!=null&&smartShorts.analyzing())smartShorts.stop();
     if(montage!=null&&montage.director.analyzing())montage.director.cancel();
     msg(warning);
    }
   }
   monitor.postDelayed(this,5000);
  }
 };
 Uri clipFolder(){
  String stored=memory().getString(CLIP_FOLDER,"");
  if(stored.isEmpty())return null;
  Uri tree=Uri.parse(stored);
  return LatestClip.localFolder(tree)&&getContentResolver().getPersistedUriPermissions().stream()
   .anyMatch(p->p.isReadPermission()&&tree.equals(p.getUri()))?tree:null;
 }
 void latestFolderSettings(){
  Uri tree=clipFolder();
  AlertDialog.Builder box=new AlertDialog.Builder(this).setTitle("Папка исходных клипов")
   .setMessage(tree==null?"Папка не выбрана. Студия прочитает только видео в выбранной папке памяти телефона, без вложенных папок.":"Папка выбрана. Студия имеет только доступ на чтение и не видит остальные папки.")
   .setPositiveButton(tree==null?"Выбрать папку":"Сменить папку",(d,i)->chooseLatestFolder(0,false))
   .setNegativeButton("Назад",null);
  if(tree!=null)box.setNeutralButton("Забыть папку",(d,i)->{
   if(film.busy){msg("Сначала заверши обработку или нажми «Стоп».");return;}
   if(latestCancel!=null)latestCancel.cancel();
   generation++;
   memory().edit().remove(CLIP_FOLDER).apply();
   boolean used=montage!=null&&montage.usesFolder(tree);
   if(!used)releaseClipFolder(tree);
   msg(used?"Папка убрана из медиатеки; доступ сохранён для монтажного проекта.":"Доступ к папке снят");
   if(mediaLibrary!=null&&"media-library".equals(activePanel))mediaLibrary.show();
   refreshPhoneCards();
  });
  box.show();
 }
 private void releaseClipFolder(Uri tree){
  if(tree==null)return;
  try{getContentResolver().releasePersistableUriPermission(tree,Intent.FLAG_GRANT_READ_URI_PERMISSION);}
  catch(SecurityException ignored){}
 }
 void chooseLatestFolder(int next,boolean repair){
  if(film.busy||reading||modelBusy()){msg("Сначала заверши обработку.");return;}
  latestAfterFolder=next;latestRepairAfterFolder=repair;
  try{startActivityForResult(LatestClip.picker(),PICK_CLIP_FOLDER);}
  catch(ActivityNotFoundException e){latestAfterFolder=0;msg("Не удалось открыть приложение «Файлы».");}
 }
 String safeDisplay(String name){
  String text=Compat166.strip(name.replaceAll("[\\p{Cc}\\p{Cf}]",""));
  return text.codePointCount(0,text.length())>100?
   text.substring(0,text.offsetByCodePoints(0,100))+"…":text;
 }
 void latestShorts(int seconds,boolean repair){
  if(seconds<1||seconds>ShortsFraming.MAX_SECONDS){msg("Укажи длительность от 1 до 60 секунд.");return;}
  if(film.busy||reading||modelBusy()){msg("Сначала заверши обработку.");return;}
  if(!powerReady())return;
  Uri folder=clipFolder();
  if(folder==null){
   new AlertDialog.Builder(this).setTitle("Где искать последний клип?")
    .setMessage("Один раз выбери отдельную папку в памяти телефона. Студия будет читать только видео прямо в ней. Исходники не изменятся.")
    .setPositiveButton("Выбрать папку",(d,i)->chooseLatestFolder(seconds,repair)).setNegativeButton("Отмена",null).show();
   return;
  }
  int token=generation;
  CancellationSignal cancel=new CancellationSignal();
  latestCancel=cancel;reading=true;
  recordTask("Клип отправлен на локальную проверку");
  msg("Ищу последнее изменённое видео и проверяю качество…");
  new Thread(()->{
   try{
    LatestClip.Entry clip=LatestClip.find(getContentResolver(),folder,cancel);
    cancel.throwIfCanceled();
    Film.Meta meta=new Film.Meta(this,clip.uri());
    long end=Math.min(meta.ms,seconds*1000L);
    if(end<350)throw new java.io.IOException("Этот клип слишком короткий для экспорта.");
    Film.Review report=film.review(clip.uri(),meta,end,cancel);
    cancel.throwIfCanceled();
    runOnUiThread(()->{
     latestDone(cancel);if(token!=generation||isFinishing()||isDestroyed()||!powerReady())return;
     if(!folder.equals(clipFolder())||film.busy||modelBusy())return;
     String when=java.text.DateFormat.getDateTimeInstance().format(new Date(clip.modified()));
     String length=String.format(Locale.ROOT,"%.1f",end/1000.);
     boolean brighten=FilmChecks.mildBrightening(repair,report.frames(),report.dimWithDetail());
     String summary=safeDisplay(clip.name())+" · "+when+"\n\n"+report.description()+
       "\n\nКопия: первые "+length+" с, 9:16 с автоподгонкой по композиции, H.264/AAC. "+
       (brighten?"Слегка осветлил: все проверенные кадры были тёмными, но с деталями.":"Яркость не менял.")+
       " Липсинк, испорченные кадры и шум автоматически не исправлялись.";
     film.renderAutoShort(clip.uri(),meta,0,end,brighten?1:0,false,out->{
      if(token==generation)previewLatest(out,summary);
     });
    });
   }catch(Exception e){
    String reason=e instanceof java.io.IOException&&e.getMessage()!=null?e.getMessage():"Не удалось прочитать видео или доступ к папке закрыт.";
    runOnUiThread(()->{latestDone(cancel);if(token==generation&&!cancel.isCanceled()&&!isFinishing()&&!isDestroyed()){recordTask("Проверка клипа не выполнена");msg(reason);}});
   }
  },"eye-latest-clip").start();
 }
 void latestDone(CancellationSignal cancel){if(latestCancel==cancel){latestCancel=null;reading=false;}}
 void showVideoResult(Uri result,long durationMs){
  if(isFinishing()||isDestroyed()||resultPlayer==null)return;
  last=result;resultPlayer.showExport(result,durationMs);
 }
 void openExportFolder(){
  Uri folder=android.provider.DocumentsContract.buildDocumentUri("com.android.externalstorage.documents","primary:Movies/ANDRIK Studio");
  Intent open=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("video/*")
   .putExtra(Intent.EXTRA_LOCAL_ONLY,true).putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,folder);
  try{startActivity(open);}catch(ActivityNotFoundException|SecurityException e){msg("Папка экспорта: Movies/ANDRIK Studio");}
 }
 void continueMontage(){
  showPanel("montage");
  if(resultPlayer!=null)resultPlayer.hidePreview();
 }
 void previewLatest(Uri result,String report){
  if(isFinishing()||isDestroyed()||resultPlayer==null||!result.equals(last))return;
  resultPlayer.setDetails(report);
 }
 void addLibraryClip(Uri tree,Uri file){
  if(tree==null||!tree.equals(clipFolder())||!LocalMediaScan.isChild(tree,file))return;
  addLocalClip(file);
 }
 private void addLocalClip(Uri file){
  if(montage==null)return;
  if(film.busy||reading||modelBusy()||montage.loading()){msg("Сначала заверши обработку или импорт.");return;}
  if(montage.full()){msg("В текущем проекте уже 12 клипов. Освободи место в монтажном столе.");return;}
  showPanel("montage");
  montage.addFiles(java.util.List.of(file),false,generation);
 }
 void clearMontagePicker(){montagePickerGeneration=-1;}
 void pickPunchAudio(boolean extra){
  if(montage==null||film.busy||reading||modelBusy()||montage.loading())return;
  if(extra&&montage.extraAudioFull()){montage.message("Все звуковые дорожки заняты.");return;}
  montage.releasePreview();montagePickerGeneration=generation;
  Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*");
  try{startActivityForResult(picker,extra?PICK_PUNCH_EXTRA:PICK_PUNCH_MAIN);}
  catch(ActivityNotFoundException|SecurityException e){montagePickerGeneration=-1;montage.message("Нет приложения для выбора аудио.");}
 }
 void pickTimelineAudio(int lane){
  if(montage==null)return;
  if(lane<=0){pickMontage(true);return;}
  if(film.busy||reading||modelBusy()||montage.loading()){montage.message("Сначала заверши обработку.");return;}
  if(montage.extraAudioFull()){montage.message("Доступны основная и две дополнительные аудиодорожки.");return;}
  montage.releasePreview();montagePickerGeneration=generation;
  Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*");
  try{startActivityForResult(picker,PICK_TIMELINE_AUDIO);}
  catch(ActivityNotFoundException|SecurityException e){montagePickerGeneration=-1;montage.message("Нет приложения для выбора аудио.");}
 }
 void pickQuickMp4(){
  if(montage==null)return;
  if(film.busy||reading||modelBusy()||montage.loading()){montage.message("Сначала заверши обработку.");return;}
  if(montage.full()){montage.message("В проекте уже 12 клипов.");return;}
  montage.releasePreview();montagePickerGeneration=generation;
  Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("video/mp4");
  try{startActivityForResult(picker,PICK_QUICK_MP4);}
  catch(ActivityNotFoundException|SecurityException e){montagePickerGeneration=-1;montage.message("Нет приложения для выбора MP4.");}
 }
 void pickMontage(boolean music){
  if(montage==null)return;
  if(film.busy||reading||modelBusy()){montage.message("Сначала заверши обработку.");return;}
  if(montage.loading()){montage.message("Сначала дождись чтения выбранных файлов.");return;}
  if(!music&&montage.full()){montage.message("В проекте уже 12 клипов.");return;}
  montage.releasePreview();
  montagePickerGeneration=generation;
  if(!music){
   ClipSourcePicker.show(this,PICK_MONTAGE_GALLERY,PICK_MONTAGE,montage.slots(),this::clearMontagePicker);return;
  }
  Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*");
  try{startActivityForResult(picker,PICK_MONTAGE_MUSIC);}
  catch(ActivityNotFoundException|SecurityException e){montagePickerGeneration=-1;montage.message("Нет приложения для выбора файлов.");}
 }
 void pick(int code,int n){
  if(film.busy||reading||modelBusy()){msg("Уже идёт обработка.");return;}
  // Opening Gallery/Files is not rendering. Manual Shorts remains selectable
  // even when a low charge or thermal limit prevents heavyweight work.
  if(code!=10&&code!=PICK_SCENE&&code!=11&&code!=PICK_PREVIEW&&!powerReady())return;
  length=n;
  ClipSourcePicker.show(this,code,code,1,()->{});
 }
 @Override protected void onActivityResult(int n,int result,Intent data){
  super.onActivityResult(n,result,data);
  if(n==MontageRelink.PICK){if(montage!=null)montage.relinkResult(result,data);return;}
  if(n==StudioPhotos.PICK){if(montage!=null)montage.photos.picked(result,data);return;}
  if(n==MontageProject.PICK_BRAND||n==MontageProject.PICK_SOUND){
   if(montage!=null)montage.pickStudioResult(n,result,data);return;
  }
  if(n==AutoDirector.PICK){if(montage!=null)montage.director.picked(result,data);return;}
  if(n==SmartShorts.PICK){if(smartShorts!=null)smartShorts.picked(result,data);return;}
  if(n==VideoMaster.PICK){if(master!=null&&result==RESULT_OK&&data!=null)master.open(data.getData());return;}
  if(n==MontageProject.PICK_SUBTITLE_MODEL){if(montage!=null)montage.subtitleModelPicked(result,data);return;}
  if(n==PICK_PUNCH_MAIN||n==PICK_PUNCH_EXTRA){
   int token=montagePickerGeneration;montagePickerGeneration=-1;
   if(token!=generation||result!=RESULT_OK||data==null||isFinishing()||isDestroyed()||montage==null)return;
   Uri source=QuickMp4Import.source(data.getData());
   if(source==null||(data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION)==0){montage.message("Нет доступа к аудиофайлу.");return;}
   showPanel("montage");
   if(n==PICK_PUNCH_EXTRA)montage.addExtraAudio(source,true);else montage.addPunchAudio(source,token);
   return;
  }
  if(n==PICK_TIMELINE_AUDIO){
   int token=montagePickerGeneration;montagePickerGeneration=-1;
   if(token!=generation||result!=RESULT_OK||data==null||isFinishing()||isDestroyed()||montage==null)return;
   Uri source=QuickMp4Import.source(data.getData());
   if(source==null||(data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION)==0){
    montage.message("Нет доступа к аудиофайлу.");return;
   }
   showPanel("montage");montage.addExtraAudio(source);return;
  }
  if(n==PICK_QUICK_MP4){
   int token=montagePickerGeneration;montagePickerGeneration=-1;
   if(token!=generation||result!=RESULT_OK||data==null||isFinishing()||isDestroyed()||montage==null)return;
   Uri source=QuickMp4Import.source(data.getData());
   if(source==null||(data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION)==0){
    montage.message("Нет доступа к выбранному MP4.");return;
   }
   showPanel("montage");montage.importMp4(source,token);return;
  }
  if(n==PICK_MONTAGE||n==PICK_MONTAGE_GALLERY||n==PICK_MONTAGE_MUSIC){
   int token=montagePickerGeneration;montagePickerGeneration=-1;
   if(token!=generation||result!=RESULT_OK||data==null||isFinishing()||isDestroyed()||montage==null)return;
   boolean music=n==PICK_MONTAGE_MUSIC;
   if((data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION)==0){
    montage.message("Нет доступа к выбранным файлам на чтение.");return;
   }
   ArrayList<Uri> chosen=new ArrayList<>();
   ClipData multi=data.getClipData();
   if(multi!=null){
    if(multi.getItemCount()>(music?1:montage.slots())){
     montage.message("Выбери не больше "+(music?1:montage.slots())+" файл(ов).");return;
    }
    for(int i=0;i<multi.getItemCount();i++)chosen.add(multi.getItemAt(i).getUri());
   }else chosen.add(data.getData());
   if(chosen.isEmpty()||chosen.stream().anyMatch(uri->uri==null||!"content".equals(uri.getScheme()))){
    montage.message("Выбери доступные файлы в системном меню «Файлы».");return;
   }
   if(film.busy||reading||modelBusy()){montage.message("Сначала заверши обработку.");return;}
   showPanel("montage");
   if(n==PICK_MONTAGE_GALLERY)montage.addGalleryVideos(chosen,token);else montage.addFiles(chosen,music,token);
   return;
  }
  if(n==PICK_CLIP_FOLDER){
   int then=latestAfterFolder;boolean repair=latestRepairAfterFolder;latestAfterFolder=0;latestRepairAfterFolder=false;
   if(result!=RESULT_OK||data==null||data.getData()==null)return;
   Uri folder=data.getData();
   if(!LatestClip.localFolder(folder)){msg("Выбери папку во внутренней памяти телефона, не облако и не корень хранилища.");return;}
   if((data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION)==0){msg("Нет доступа к папке на чтение.");return;}
   Uri old=clipFolder();
   try{getContentResolver().takePersistableUriPermission(folder,Intent.FLAG_GRANT_READ_URI_PERMISSION);}
   catch(SecurityException e){msg("Не удалось сохранить доступ к папке.");return;}
   memory().edit().putString(CLIP_FOLDER,folder.toString()).apply();
   if(old!=null&&!old.equals(folder)&&(montage==null||!montage.usesFolder(old)))releaseClipFolder(old);
   if(mediaLibrary!=null&&"media-library".equals(activePanel))mediaLibrary.show();
   msg("Папка исходных клипов выбрана");refreshPhoneCards();
   if(then>0)latestShorts(then,repair);
   return;
  }
  if(result!=RESULT_OK||data==null||data.getData()==null)return;
  Uri uri=data.getData();if(!"content".equals(uri.getScheme()))return;
  if(n==PICK_PREVIEW){
   if(resultPlayer!=null){msg("Выбранное видео · просмотр без изменений");resultPlayer.showResult(uri,0L);}
   return;
  }
  // For manual Shorts, metadata/trim options remain available; the actual
  // export rechecks the power guard in Film.renderShort.
  if(n==10||n==11){
   if(film.busy||reading||modelBusy()){msg("Сначала заверши обработку.");return;}
   film.open(uri,n==10,length);
  }
  if(n==20){if(!reading&&!modelBusy())film.audioOnly(uri);else msg("Сначала заверши обработку.");}
  if(n==PICK_SCENE){if(!reading&&!modelBusy())film.chooseScene(uri,length);else msg("Сначала заверши обработку.");}
 }
 void play(){
  if(last==null){msg("Сначала собери Shorts. Старые ролики в Movies/ANDRIK Studio.");return;}
  if(resultPlayer!=null){resultPlayer.showExport(last,0L);resultPlayer.requestRectangleOnScreen(new Rect(0,0,resultPlayer.getWidth(),Math.min(resultPlayer.getHeight(),px(this,170))));}
 }
 void playAudio(){
  if(lastAudio==null){msg("Сначала извлеки звук. Предыдущие копии: Music/ANDRIK Studio.");return;}
  android.media.MediaPlayer player=new android.media.MediaPlayer();
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Прослушать M4A")
   .setMessage("Локальная копия · AAC")
   .setPositiveButton("Воспроизвести",null).setNegativeButton("Закрыть",null).create();
  try{
   player.setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build());
   player.setDataSource(this,lastAudio);
   if(playerDialog!=null)playerDialog.dismiss();
   playerDialog=dialog;
   dialog.setOnDismissListener(d->{player.release();if(playerDialog==dialog)playerDialog=null;});
   dialog.show();
   Button toggle=dialog.getButton(AlertDialog.BUTTON_POSITIVE);toggle.setEnabled(false);
   player.setOnPreparedListener(p->{if(dialog.isShowing())toggle.setEnabled(true);});
   player.setOnCompletionListener(p->{if(dialog.isShowing())toggle.setText("Воспроизвести");});
   player.setOnErrorListener((p,a,b)->{dialog.dismiss();msg("Локальный звук не воспроизводится.");return true;});
   toggle.setOnClickListener(v->{
    if(player.isPlaying()){player.pause();toggle.setText("Воспроизвести");}
    else{player.start();toggle.setText("Пауза");}
   });
   player.prepareAsync();
  }catch(Exception e){
   if(dialog.isShowing())dialog.dismiss();else player.release();
   msg("Не удалось открыть M4A.");
  }
 }
 private void updateHeaderStatus(){
  if(service!=null)service.setText("Без интернета");
 }
 protected void onResume(){super.onResume();updateHeaderStatus();if(master!=null&&"video-master".equals(activePanel))master.resumeQcThumbs();if(mediaLibrary!=null&&"media-library".equals(activePanel))mediaLibrary.show();if(montage!=null&&"montage".equals(activePanel))montage.recheckMedia();if("phone".equals(activePanel)&&diagnostics!=null)refreshDiagnostics();}
 @Override protected void onSaveInstanceState(Bundle out){
  super.onSaveInstanceState(out);
  out.putString("active.panel",activePanel);
  out.putInt("montage.picker-generation",montagePickerGeneration);
  if(montage!=null){
   out.putBoolean("montage.shown",montage.isShown());
  }
  out.putInt("task.generation",generation);
  out.putInt("latest.after-folder",latestAfterFolder);
  out.putBoolean("latest.repair-after-folder",latestRepairAfterFolder);
 }
 @Override protected void onPause(){if(smartShorts!=null)smartShorts.closePreview();if(master!=null)master.releasePreview();if(montage!=null)montage.releasePreview();if(resultPlayer!=null)resultPlayer.releaseMedia(true);super.onPause();}
 protected void onStop(){if(montage!=null){montage.cancelReverseWork();montage.studio.cancel();if(montage.photos.busy())montage.photos.cancel();montage.director.cancel();montage.flushPending();}if(smartShorts!=null)smartShorts.stop();if(montage!=null){montage.closeProjectPreview();montage.cancelAccents();montage.cancelPartScan();}if(mediaLibrary!=null)mediaLibrary.cancel();if(master!=null)master.cancelDiagnosis(false);if(playerDialog!=null)playerDialog.dismiss();super.onStop();}
 protected void onDestroy(){if(readyExports!=null)readyExports.leave();if(montage!=null){montage.stopFileRequests();montage.photos.close();montage.studio.cancel();montage.director.close();}if(smartShorts!=null)smartShorts.close();if(mediaLibrary!=null)mediaLibrary.close();if(master!=null){master.cancelDiagnosis(false);master.closeQc();}activePanel="";syncPanelBack();if(montage!=null)montage.releasePreview();if(resultPlayer!=null)resultPlayer.releaseMedia(false);if(latestCancel!=null)latestCancel.cancel();monitor.removeCallbacks(checkPower);film.stop();super.onDestroy();}
}
