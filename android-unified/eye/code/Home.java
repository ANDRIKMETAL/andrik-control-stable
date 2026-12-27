package com.andrikmetal.eyelocal;
import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.speech.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public class Home extends Activity {
 LinearLayout list; TextView status; EditText command;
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
 void base(){
  ScrollView sc=new ScrollView(this);sc.setFillViewport(true);
  sc.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff0a2b3d,PAGE,0xff050e1a}));
  list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);
  int t=px(this,16);list.setPadding(t,t,t,t);sc.addView(list);setContentView(sc);
  sc.setOnApplyWindowInsetsListener((v,insets)->{
   Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
   v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;
  });sc.requestApplyInsets();
  TextView brand=line("ANDRIK / MOBILE",12,ACCENT);brand.setLetterSpacing(.10f);brand.setTypeface(Typeface.DEFAULT_BOLD);
 }
 void permissions(){
  new AlertDialog.Builder(this).setTitle("Разрешённые приложения")
   .setMessage("Тестовый экран EYE доступен всегда. Управление CapCut "+(Eye.isCapCutAllowed(this)?"разрешено":"выключено")+". Другие приложения недоступны.")
   .setPositiveButton(Eye.isCapCutAllowed(this)?"Запретить CapCut":"Разрешить CapCut",(d,i)->{
    Eye.setCapCutAllowed(this,!Eye.isCapCutAllowed(this));msg(Eye.isCapCutAllowed(this)?"CapCut разрешён":"CapCut выключен");
    refreshPhoneCards();
   }).setNegativeButton("Назад",null).show();
 }
 void go(boolean demo){
  if(modelBusy()){msg("Сначала останови локальную модель.");return;}
  if(!demo&&!Eye.isCapCutAllowed(this)){msg("CapCut выключен. Открой «Управление экраном» → «Разрешённые приложения».");return;}
  if(Eye.current==null){msg("Открой «Управление экраном» → «Специальные возможности» и включи «ANDRIK · Управление экраном».");return;}
  Intent target=demo?new Intent(this,Demo.class):getPackageManager().getLaunchIntentForPackage(Eye.CAP);
  if(target==null){status.setText("Не найдена международная версия CapCut. Попробуй тест.");return;}
  String q=demo?"Тест кнопки":command.getText().toString().trim();
  if(q.length()>150){status.setText("Вставь только одну короткую команду.");return;}
  Eye.current.arm(demo,q);
  try{startActivity(target);}catch(Exception e){Eye.current.stopEye();status.setText("Не удалось открыть приложение.");}
 }
 ScrollView dashboard;
 LinearLayout body,hub,bottomActions;
 private LinearLayout productHeader,dashboardPage,headerIdentity,wideMontageRow;
 private ImageView headerMark;
 private TextView headerBrand,headerPhone;
 private Button voiceButton,stopButton;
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
  for(int i=4;i<views.size();i++)if(views.get(i).view() instanceof Button card){
   int x=px(this,wide?10:17);int y=px(this,10);card.setPadding(x,y,x,y);card.setCompoundDrawablePadding(px(this,wide?5:8));}
  if(!wide||views.size()<5)return;
  for(var v:views)detach(v.view());hub.removeAllViews();
  LinearLayout columns=splitRow(hub);LinearLayout left=new LinearLayout(this);left.setOrientation(LinearLayout.VERTICAL);
  HomeCardGrid right=new HomeCardGrid(this);right.setPadding(0,px(this,3),0,px(this,3));
  var lp=new LinearLayout.LayoutParams(0,-2,.88f);lp.setMarginEnd(px(this,10));columns.addView(left,lp);columns.addView(right,new LinearLayout.LayoutParams(0,-2,1.12f));
  for(int i=0;i<4;i++){var v=views.get(i);left.addView(v.view(),new LinearLayout.LayoutParams(v.params()));}
  for(int i=4;i<views.size();i++)right.addView(views.get(i).view(),new ViewGroup.LayoutParams(-1,-2));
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
  for(String key:List.of("sound","phone","assistant","screen","shorts","files","settings","history","vps")){LinearLayout p=panels.get(key);if(p!=null)snapshot(p);}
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
  for(Button b:new Button[]{voiceButton,stopButton}){b.setMinHeight(px(this,wide?38:52));b.setMinimumHeight(px(this,wide?38:52));b.setPadding(px(this,14),px(this,wide?3:8),px(this,14),px(this,wide?3:8));}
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
 final android.window.OnBackInvokedCallback panelBack=this::backInside;
 void backInside(){
  if("montage".equals(activePanel)&&film.busy){
   new AlertDialog.Builder(this).setTitle("Экспорт ещё идёт").setMessage("Монтажный стол можно свернуть без остановки экспорта. Проект останется в приложении.")
    .setNegativeButton("Остаться",null).setPositiveButton("В главное меню",(d,w)->showPanel("")).show();
   return;
  }
  showPanel(parentOf(activePanel));
 }
 static String parentOf(String key){
  return "";
 }
 void syncPanelBack(){
  boolean inside=!activePanel.isEmpty();
  if(inside==panelBackRegistered)return;
  if(inside)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,panelBack);
  else getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(panelBack);
  panelBackRegistered=inside;
 }


 TextView capacity,controlState;
 VpsPanel vps;
 Button vpsQuick;
 TextView connectionBadge;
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
  LinearLayout stats=new LinearLayout(this);stats.setOrientation(1);
  stats.setBackground(bg(this,0xff0b2333));int p=px(this,12);stats.setPadding(p,p,p,p);
  hub.addView(stats,new LinearLayout.LayoutParams(-1,-2));
  list=stats;
  LinearLayout connect=new LinearLayout(this);connect.setGravity(Gravity.CENTER_VERTICAL);
  stats.addView(connect);
  TextView info=new TextView(this);connectionBadge=info;info.setText("VPS отключён");info.setTextSize(15);
  info.setTextColor(0xff84e5ff);info.setTypeface(Typeface.DEFAULT_BOLD);
  connect.addView(info,new LinearLayout.LayoutParams(0,-2,1));
  vpsQuick=button(this,"Подключить",MAIN_ACTION,()->{if(vps!=null)vps.quickConnect();});
  vpsQuick.setTextSize(13);
  vpsQuick.setPadding(px(this,8),px(this,7),px(this,8),px(this,7));
  LinearLayout.LayoutParams connectSize=new LinearLayout.LayoutParams(0,-2,1);
  connectSize.setMarginStart(px(this,8));connect.addView(vpsQuick,connectSize);

  capacity=line("",14,Color.WHITE);
  controlState=line("",12,SUBTLE);controlState.setPadding(0,0,0,0);
  list=hub;
  Button state=button(this,"Состояние телефона",0xff0b1927,()->showPanel("phone"));
  state.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
  state.setCompoundDrawablesRelativeWithIntrinsicBounds(null,null,arrow(this),null);
  LinearLayout.LayoutParams stateSize=new LinearLayout.LayoutParams(-1,-2);stateSize.topMargin=px(this,8);
  hub.addView(state,stateSize);
  TextView fast=line("Быстрые действия",16,Color.WHITE);
  fast.setTypeface(Typeface.DEFAULT_BOLD);fast.setAccessibilityHeading(true);
  LinearLayout first=quickRow();
  quick(first,"Shorts","9:16",0xff66deff,0xff0d354b,"M5 2H19V22H5Z M10 8L15 12L10 16Z",()->showPanel("shorts"));
  quick(first,"Звук","M4A · LUFS",0xffc7a6ff,0xff2b2046,"M3 10V14 M7 6V18 M12 2V22 M17 7V17 M21 10V14",()->showPanel("sound"));
  quick(first,"На VPS","SFTP",0xffffaa9b,0xff402330,"M3 15V21H21V15 M12 16V3 M5 10L12 3L19 10",()->showPanel("vps"));
  hubItem("montage","Монтажный стол","Клипы, кадр и музыка");
  hubItem("exports","Готовые файлы","Сохранённые видео и звук");
  hubItem("video-master","Video Master","Проверка и просмотр видео");
  hubItem("assistant","ИИ-помощник","EYE Agent · задачи и сценарии");
  hubItem("screen","Управление экраном","CapCut и тест нажатия");
  hubItem("media-library","Медиатека","Видео, поиск и избранное");
  hubItem("files","Файлы","Текст, папки и дубли");
  hubItem("history","История заданий","Локальные действия");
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
  TextView brand=line("ANDRIK   /   MOBILE",11,0xff78dfff);
  headerBrand=brand;brand.setTypeface(Typeface.DEFAULT_BOLD);brand.setLetterSpacing(.10f);brand.setPadding(0,0,0,0);
  TextView phone=line("Honor 90",22,Color.WHITE);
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
  Button speak=button(this,"Сказать команду",MAIN_ACTION,this::voice);
  Button stop=button(this,"Стоп",0xff773149,this::stopAll);voiceButton=speak;stopButton=stop;
  stop.setContentDescription("Стоп: остановить задание и управление");
  LinearLayout.LayoutParams speakSize=new LinearLayout.LayoutParams(0,-2,2);
  speakSize.setMarginEnd(px(this,8));
  footer.addView(speak,speakSize);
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
  if(vps!=null&&!"vps".equals(key))vps.cancelRemoteWork();
  if(resultPlayer!=null){resultPlayer.pause();resultPlayer.section(key.isEmpty()||"shorts".equals(key)||"assistant".equals(key)||"video-master".equals(key)||"files".equals(key)||"montage".equals(key));}
  for(Map.Entry<String,LinearLayout> pane:panels.entrySet())pane.getValue().setVisibility(pane.getKey().equals(key)?View.VISIBLE:View.GONE);
  hub.setVisibility(panels.containsKey(key)?View.GONE:View.VISIBLE);
  if(readyExports!=null){if("exports".equals(key))readyExports.refresh();else readyExports.leave();}
  if(command!=null&&!"assistant".equals(key)){
   command.clearFocus();
   getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(command.getWindowToken(),0);
  }
  if("media-library".equals(key)&&mediaLibrary!=null)mediaLibrary.show();
  if("video-master".equals(key)&&master!=null)master.resumeQcThumbs();
  if("montage".equals(key)&&montage!=null)montage.recheckMedia();
  if("phone".equals(key)&&diagnostics!=null)refreshDiagnostics();
  if("history".equals(key)&&history!=null)history.setText(taskHistory());
  if("assistant".equals(key)&&eyeAgent!=null)eyeAgent.show();
  dashboard.post(()->dashboard.scrollTo(0,0));
 }
 private void updateMontageChrome(){
  boolean open="montage".equals(activePanel);
  arrangeMontage(open&&landscape);
  if(productHeader!=null)productHeader.setVisibility(open?View.GONE:View.VISIBLE);
  if(body!=null)body.setBackgroundColor(open?MontageUi.WORKSPACE:Color.TRANSPARENT);
  if(bottomActions!=null)bottomActions.setVisibility(open||dashboardIme?View.GONE:View.VISIBLE);
  if(montage!=null){
   montage.top().setVisibility(open&&!dashboardIme?View.VISIBLE:View.GONE);
   montage.dock().setVisibility(open&&!dashboardIme?View.VISIBLE:View.GONE);
  }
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
   case "montage"->"M2 7H22V20H2Z M2 7L4 3H22L20 7 M7 3L5 7 M13 3L11 7 M10 11L16 14L10 17Z";
   case "video-master"->"M2 4H22V18H2Z M6 21H18 M9 10L11 12L16 7";
   case "assistant"->"M3 4H21V16H11L6 21V16H3Z M7 9H17 M7 12H14";
   case "screen"->"M3 9V3H9 M15 3H21V9 M21 15V21H15 M9 21H3V15 M12 8V16 M8 12H16";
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
  boolean featured="montage".equals(key);
  String text=label+"\n"+subtitle;
  android.text.SpannableString caption=new android.text.SpannableString(text);
  caption.setSpan(new android.text.style.StyleSpan(Typeface.NORMAL),label.length()+1,text.length(),0);
  caption.setSpan(new android.text.style.RelativeSizeSpan(.78f),label.length()+1,text.length(),0);
  caption.setSpan(new android.text.style.ForegroundColorSpan(featured?0xffbaefdf:SUBTLE),label.length()+1,text.length(),0);
  Button card=button(this,label,featured?MAIN_ACTION:CARD,()->showPanel(key));
  card.setCompoundDrawablesRelativeWithIntrinsicBounds(sectionIcon(key,featured?Color.WHITE:ACCENT),null,arrow(this),null);
  card.setCompoundDrawablePadding(px(this,8));card.setText(caption);card.setTextSize(15);card.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
  card.setPadding(px(this,17),px(this,10),px(this,17),px(this,10));
  card.setMinHeight(px(this,52));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,px(this,4),0,px(this,4));
  hub.addView(card,lp);
 }
 // The external link can only select a section. No extras, file URIs or commands enter this path.
 static String section(String uri){
  if(uri==null)return "";
  return switch(uri){
   case "andrikeye://open/studio" -> "studio";
   case "andrikeye://open/shorts" -> "shorts";
   case "andrikeye://open/video" -> "video";
   case "andrikeye://open/ocr" -> "ocr";
   case "andrikeye://open/capcut" -> "capcut";
   case "andrikeye://open/settings" -> "settings";
   default -> "";
  };
 }
 static String destination(String key){
  return switch(key==null?"":key){
   case "shorts" -> "shorts";
   case "video" -> "video-master";
   case "capcut" -> "screen";
   case "ocr" -> "files";
   case "settings" -> "settings";
   default -> "";
  };
 }
 void incoming(Intent in){
  if(in==null||hub==null)return;
  if(Intent.ACTION_VIEW.equals(in.getAction())){
   if(in.getPackage()!=null&&!getPackageName().equals(in.getPackage()))return;
   if(in.getComponent()!=null&&!getComponentName().equals(in.getComponent()))return;
   String key=section(in.getDataString());
   if(key.isEmpty())return;
   showPanel(destination(key));
   for(Map.Entry<String,Button> item:actions.entrySet()){
    boolean selected=item.getKey().equals(key);
    Button b=item.getValue();
    b.setSelected(selected);
    b.setBackground(tapBg(this,selected?0xff00776b:MAIN_ACTION));
   }
   if(!reading&&!film.busy&&!modelBusy())status.setText(hints.get(key));
   return;
  }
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
  if(Intent.ACTION_SEND.equals(in.getAction())||Intent.ACTION_PROCESS_TEXT.equals(in.getAction())){
   CharSequence cs=in.getCharSequenceExtra(Intent.ACTION_SEND.equals(in.getAction())?Intent.EXTRA_TEXT:Intent.EXTRA_PROCESS_TEXT);
   if(cs!=null&&cs.length()<=150){
    showPanel("assistant");
    command.setText(cs.toString().trim());
   }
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

  panel("assistant","ИИ-помощник");
  line("Команды обрабатываются на телефоне. Модель не выполняет самостоятельные действия.",14,0xffbed9ee);
  command=new EditText(this);command.setHint("Сделай шортс на 15 секунд");command.setTextSize(16);command.setSingleLine(true);command.setTextColor(Color.WHITE);
  command.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(151)});
  command.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_GO);command.setOnEditorActionListener((v,i,e)->{parse();return true;});
  command.setHintTextColor(SUBTLE);command.setBackground(bg(this,CARD));command.setPadding(px(this,14),px(this,12),px(this,14),px(this,12));command.setMinHeight(px(this,50));
  list.addView(command);
  add("Разобрать команду",MAIN_ACTION,this::parse);
  line("EYE AGENT · локальный планировщик задач",16,ACCENT);
  eyeAgent=new EyeAgentPanel(this,list);
  add("Мои сценарии",0xff14364e,this::scenarios);
  if(LocalInference.INCLUDED)add("Модель Qwen · эксперимент",0xff0f4654,this::localChat);

  line("Для диктовки нажми «Сказать команду» внизу. Микрофон включается только по нажатию.",14,SUBTLE);

  panel("screen","Управление экраном");
  line("Сначала разреши CapCut и включи службу. Каждый шаг требует подтверждения.",14,SUBTLE);
  action("capcut","Открыть CapCut","Нажми «Открыть CapCut» на телефоне. Служба EYE настраивается отдельно.",()->{command.setText("");go(false);});
  add("Проверить на тестовом экране",0xff285478,()->go(true));
  add("Разрешённые приложения",CARD,this::permissions);
  add("Специальные возможности",0xff14344c,()->new AlertDialog.Builder(this).setTitle("Нужно только для управления экраном")
   .setMessage("Служба имеет доступ к интерфейсу. EYE использует его только в CapCut и на тестовом экране. Включай её вручную и только если она нужна.")
   .setPositiveButton("Открыть настройки Android",(d,i)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).setNegativeButton("Отмена",null).show());

  panel("shorts","Shorts · 9:16");
  action("shorts","Выбрать видео","Выбери исходник для вертикального ролика.",()->pick(10,seconds()));
  add("Собрать по сценам · 9:16",CARD,()->pick(PICK_SCENE,seconds()));
  add("Взять последний клип",CARD,()->latestShorts(seconds(),false));
  add("Настроить длительность",CARD,this::defaults);
  line("Для последнего клипа выбери папку в разделе «Файлы».",14,SUBTLE);
  smartShorts=new SmartShorts(this);list.addView(smartShorts);

  panel("sound","Звук");
  add("ANDRIK Mastering Studio",MAIN_ACTION,()->startActivity(new Intent(this,MasteringActivity.class)));
  add("Выровнять папку · LUFS",MAIN_ACTION,()->startActivity(new Intent(this,TrackLevelActivity.class)));
  add("Извлечь звук из видео",MAIN_ACTION,()->pick(20,30));
  add("Прослушать последний M4A",CARD,this::playAudio);
  add("Редактировать дорожки в монтаже",CARD,()->{showPanel("montage");montage.showAudioLane();});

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

  panel("phone","Состояние телефона");
  diagnostics=new LinearLayout(this);diagnostics.setOrientation(1);
  list.addView(diagnostics,new LinearLayout.LayoutParams(-1,-2));
  add("Обновить показатели",MAIN_ACTION,this::refreshDiagnostics);
  add("Самопроверка без личных файлов",0xff453470,this::selfTest);

  panel("media-library","Медиатека");
  mediaLibrary=new MediaLibrary(this);list.addView(mediaLibrary);

  panel("files","Файлы");
  line("Выбери папку для команды «Последний клип». Остальные файлы можно открывать по одному.",14,0xffbed9ee);
  action("ocr","Прочитать текст","Нажми «Прочитать текст» и выбери фото или снимок экрана.",()->pick(12,30));

  add("Проверить папки старых версий",0xff14364e,this::pickLegacyFolder);
  add("Найти точные дубли",0xff14364e,this::pickDuplicateFolder);
  add("Папка исходных клипов",0xff14364e,this::latestFolderSettings);

  panel("vps","VPS · SFTP");
  vps=new VpsPanel(this,connectionBadge);

  panel("exports","Готовые файлы");readyExports=new ReadyExports(this);list.addView(readyExports);
  panel("history","История заданий");
  line("Только на этом телефоне. Имена файлов, содержимое кадров и тексты команд не сохраняются.",14,0xffbed9ee);
  history=line("",14,0xffbde9ff);
  history.setTextIsSelectable(true);
  add("Журнал управления экраном",0xff14364e,()->new AlertDialog.Builder(this).setTitle("Действия на экране").setMessage(Eye.auditSummary(this)).setPositiveButton("Закрыть",null).show());

  panel("settings","Настройки");
  add("Первый запуск · подсказки",0xff14364e,this::firstRun);
  add("Копия настроек",0xff14364e,()->{
   if(film.busy||reading||modelBusy()){msg("Сначала заверши обработку.");return;}
   startActivity(new Intent(this,SettingsTransfer.class));
  });
  add("VPS · параметры и SSH-ключ",CARD,()->showPanel("vps"));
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
   if(!memory().getBoolean("unified-guide-seen",false)&&isLauncher(getIntent()))firstRun();
  });
 }
 LocalInference localModel;
 EyeAgentPanel eyeAgent;
 void agentChooseFolder(){chooseLatestFolder(0,false);}
 boolean modelBusy(){return localModel!=null&&localModel.isBusy();}
 SmartShorts smartShorts;
 Film film=new Film(this); Uri last,lastAudio;TextView service;int length=30;boolean reading;
 SpeechRecognizer mic;
 private static final String CLIP_FOLDER="source_clip_folder";
 private static final int PICK_CLIP_FOLDER=19;
 private static final int PICK_LEGACY_FOLDER=21;
 private static final int PICK_DUPLICATE_FOLDER=22;
 private static final int PICK_SCENE=23;
 private static final int PICK_PREVIEW=24;
 private static final int PICK_MONTAGE=25, PICK_MONTAGE_MUSIC=26, PICK_QUICK_MP4=27, PICK_TIMELINE_AUDIO=28, PICK_MONTAGE_GALLERY=29;
 MontageProject montage;
 private int montagePickerGeneration=-1;
 private static final int PICK_PUNCH_MAIN=174,PICK_PUNCH_EXTRA=175;
 private int inventoryPickerGeneration=-1;
 private CancellationSignal inventoryCancel;
 private CancellationSignal latestCancel;
 private int latestAfterFolder;
 private boolean latestRepairAfterFolder;
 private Dialog playerDialog;
 void pair(String a,Runnable ra,String b,Runnable rb){
  LinearLayout row=new LinearLayout(this);
  for(int j=0;j<2;j++){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(j*px(this,4),px(this,4),(1-j)*px(this,4),px(this,4));row.addView(button(this,j==0?a:b,j==0?0xff14364e:0xff26304d,j==0?ra:rb),lp);}
  list.addView(row);
 }
 void msg(String s){if(status!=null&&!isDestroyed()){status.setText(s);status.post(()->status.requestRectangleOnScreen(new Rect(0,0,status.getWidth(),Math.min(status.getHeight(),px(this,96)))));}}
 int generation;
 void stopAll(){if(eyeAgent!=null)eyeAgent.pause();if(montage!=null){montage.studio.cancel();montage.photos.cancel();montage.director.cancel();}if(smartShorts!=null)smartShorts.stop();if(mediaLibrary!=null)mediaLibrary.cancel();if(master!=null)master.cancelDiagnosis(true);if(vps!=null)vps.stop("Остановлено.");if(montage!=null)montage.cancelImport();if(resultPlayer!=null)resultPlayer.releaseMedia(true);generation++;inventoryPickerGeneration=-1;if(inventoryCancel!=null)inventoryCancel.cancel();latestAfterFolder=0;latestRepairAfterFolder=false;if(latestCancel!=null)latestCancel.cancel();if(playerDialog!=null)playerDialog.dismiss();if(localModel!=null)localModel.cancel();if(Eye.current!=null)Eye.current.stopEye();if(mic!=null){mic.cancel();mic.destroy();mic=null;}film.stop();recordTask("Остановлено владельцем");msg("Стоп · режим управления выключен");}
 void selfTest(){
  if(film.busy||reading||modelBusy()||!powerReady())return;
  int token=generation;reading=true;msg("Проверяю команды, OCR и короткий ролик…");
  new Thread(()->{
   try{
    if(Brain.parse("сделай шортс на двадцать пять секунд")!=Brain.Kind.SHORTS||Brain.duration("двадцать пять секунд")!=25||Brain.parse("нажми Удалить")!=Brain.Kind.UNKNOWN||Brain.limit(14,330,1).isEmpty())throw new IllegalStateException("Команды 8.0");
    if(Brain.classify("сделай шортс на 15 секунд")!=0||Brain.duration("сделай шортс на 15 секунд")!=15||Brain.classify("заряд телефона")!=2||Brain.classify("текст с фото")!=1||Brain.classify("удали видео")!=4)throw new IllegalStateException("Команды");
    android.util.Log.i("EyeSelfTest","COMMANDS_PASS");
    film.ocrOk=false;
    try{
    Bitmap b=Bitmap.createBitmap(950,300,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);c.drawColor(Color.WHITE);
    Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);brush.setTextSize(84);brush.setColor(Color.BLACK);
    c.drawText("АНДРИК 123",45,115,brush);c.drawText("LOCAL 456",45,240,brush);
    String t=Reader.read(this,b);
    String digits=Reader.read(this,b,true).replaceAll("[^0-9]","");
    android.util.Log.i("EyeSelfTest","OCR_DIGITS "+digits);
    c.drawColor(Color.BLACK);
    brush.setColor(Color.WHITE);
    c.drawText("АНДРИК 123",45,115,brush);c.drawText("LOCAL 456",45,240,brush);
    String dark=Reader.read(this,b);
    b.recycle();
    if(!dark.contains("АНДРИК")||!dark.contains("456"))throw new IllegalStateException("OCR тёмного кадра");
    android.util.Log.i("EyeSelfTest","OCR_DARK_PASS");
    android.util.Log.i("EyeSelfTest","OCR_SAMPLE "+t);
    if(!t.contains("АНДРИК")||!t.contains("LOCAL")||!t.contains("456"))throw new IllegalStateException("OCR");
    android.util.Log.i("EyeSelfTest","OCR_PASS");
    film.ocrOk=true;
    }catch(Exception|LinkageError err){android.util.Log.w("EyeSelfTest","OCR_ERROR "+err);}
    java.io.File sample=new java.io.File(getCacheDir(),"test.mp4");
    try(java.io.InputStream in=getAssets().open("test.mp4");java.io.FileOutputStream out=new java.io.FileOutputStream(sample)){in.transferTo(out);}
    Uri u=Uri.fromFile(sample);Film.Meta m=new Film.Meta(this,u);
    runOnUiThread(()->{reading=false;if(token==generation&&!isDestroyed()&&!isFinishing()&&powerReady()){film.test=true;film.run(u,m,0,m.ms,false);}});
   }catch(Throwable e){android.util.Log.w("EyeSelfTest","SELFTEST_ERROR "+e);runOnUiThread(()->{reading=false;msg("Самопроверка остановилась · "+e.getMessage());});}
  }).start();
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
  boolean speech=false,cap=false;
  try{speech=SpeechRecognizer.isOnDeviceRecognitionAvailable(this);}catch(RuntimeException ignored){}
  try{cap=getPackageManager().getLaunchIntentForPackage(Eye.CAP)!=null;}catch(RuntimeException ignored){}
  box=group("Службы и подключения");
  metric(box,"Офлайн-речь",speech?"Служба найдена":"Недоступна");
  metric(box,"Управление экраном",Eye.current==null?"Выключено":"Подключено");
  metric(box,"Доступ к CapCut",!cap?"Не установлен":Eye.isCapCutAllowed(this)?"Разрешён":"Выключен");
  metric(box,"Сервер",connectionBadge.getText().toString());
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
 boolean isLauncher(Intent in){return in!=null&&Intent.ACTION_MAIN.equals(in.getAction())&&in.hasCategory(Intent.CATEGORY_LAUNCHER);}
 void firstRun(){ guideStep(0); }
 void guideStep(int step){
  if(isFinishing()||isDestroyed())return;
  String[] names={"Проверка телефона","Папка клипов","Голос и управление экраном"};
  String[] desc={
    "Проверим заряд, память, офлайн-голос и доступные компоненты. Личные файлы не читаются.",
    "Для команды «Последний клип» можно один раз выбрать отдельную папку. Это необязательно.",
    "Дай доступ к микрофону только если хочешь говорить. Управление экраном включается отдельно вручную; для студии оно не нужно."};
  String[] panelsToOpen={"phone","files","assistant"};
  new AlertDialog.Builder(this).setTitle("Первый запуск · "+(step+1)+"/3 · "+names[step])
   .setMessage(desc[step]).setNeutralButton("Открыть раздел",(d,i)->{showPanel(panelsToOpen[step]);memory().edit().putBoolean("unified-guide-seen",true).apply();})
   .setPositiveButton(step==2?"Готово":"Дальше",(d,i)->{if(step<2)guideStep(step+1);else memory().edit().putBoolean("unified-guide-seen",true).apply();})
   .setNegativeButton("Позже",(d,i)->memory().edit().putBoolean("unified-guide-seen",true).apply()).show();
 }
 String taskHistory(){
  return memory().getString("task_history","История пока пуста.");
 }
 void recordTask(String event){
  // Call with app-defined event types only.
  switch(event){
   case "EYE Agent: план создан","EYE Agent: результат проверен","Остановлено владельцем","Клип отправлен на локальную проверку","Проверка клипа не выполнена","Готовый ролик сохранён","Ошибка экспорта","Видео проверено","Текст распознан","OCR не прочитал текст","Звук M4A сохранён","Звук не извлечён","Подобран старт Shorts","Переход для Shorts не подтверждён" -> {}
   default -> {return;}
  }
  String stamp=new java.text.SimpleDateFormat("dd.MM HH:mm",Locale.ROOT).format(new Date());
  StringBuilder next=new StringBuilder(stamp).append(" · ").append(event);
  String[] old=memory().getString("task_history","").split("\n");
  for(int i=0;i<Math.min(39,old.length);i++)if(!old[i].isEmpty())next.append('\n').append(old[i]);
  memory().edit().putString("task_history",next.toString()).apply();
  if(history!=null)history.setText(next);
 }
 SharedPreferences memory(){return getSharedPreferences("eye8_local",MODE_PRIVATE);}
 int seconds(){return memory().getInt("seconds",30);}
 void defaults(){
  String[] labels=new String[ShortsFraming.MAX_SECONDS/5];
  for(int i=0;i<labels.length;i++)labels[i]=5*(i+1)+" с";
  new AlertDialog.Builder(this).setTitle("Длина Shorts по умолчанию").setSingleChoiceItems(labels,seconds()/5-1,(d,i)->{
   memory().edit().putInt("seconds",5*(i+1)).apply();d.dismiss();msg("Shorts по умолчанию · "+seconds()+" с");
  }).setNegativeButton("Отмена",null).show();
 }
 void scenarios(){
  String[] names=new String[3];
  for(int i=0;i<3;i++)names[i]=(i+1)+" · "+memory().getString("cmd"+i,"Свободно");
  new AlertDialog.Builder(this).setTitle("Локальные сценарии").setItems(names,(dialog,i)->{
   String key="cmd"+i, saved=memory().getString(key,null), q=command.getText().toString().trim();
   AlertDialog.Builder box=new AlertDialog.Builder(this).setTitle("Сценарий "+(i+1))
    .setMessage("Сохраняется только текст команды на этом телефоне. Загрузка не запускает действие.\n\nВ поле ввода · "+q)
    .setPositiveButton(saved==null?"Сохранить":"Заменить",(d,j)->{
     Brain.Kind kind=Brain.parse(q);
     if(kind==Brain.Kind.UNKNOWN||kind==Brain.Kind.STOP||((kind==Brain.Kind.SHORTS||kind==Brain.Kind.LATEST_CLIP)&&Brain.duration(q)==0)){
      msg("Введи допустимую команду перед сохранением.");return;
     }
     memory().edit().putString(key,q).putString(key+"_type",kind.name()).apply();msg("Сценарий "+(i+1)+" сохранён");
    });
   if(saved!=null)box.setNeutralButton("Загрузить",(d,j)->{
    command.setText(saved);command.setSelection(saved.length());msg("Проверь команду и нажми «Разобрать»");
   }).setNegativeButton("Удалить",(d,j)->new AlertDialog.Builder(this).setTitle("Удалить сценарий "+(i+1)+"?")
    .setPositiveButton("Удалить",(a,b)->{memory().edit().remove(key).remove(key+"_type").apply();msg("Сценарий удалён");})
    .setNegativeButton("Отмена",null).show());
   box.show();
  }).setNegativeButton("Закрыть",null).show();
 }
 String powerLimit(){return powerLimit(true);}
 // Reading a file's metadata and choosing a source do not start an encoder.
 // A short playback may run on low battery, but not when the phone is overheated.
 String previewPowerLimit(){return powerLimit(false);}
 private String powerLimit(boolean checkCharge){
  Intent b=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
  int percent=checkCharge?getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY):-1;
  return Brain.limit(percent,b==null?0:b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,0),getSystemService(PowerManager.class).getCurrentThermalStatus());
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
 void parse(){
  String q=command.getText().toString().trim();
  if(eyeAgent!=null&&EyeAgentPlan.routed(q)){showPanel("assistant");eyeAgent.propose(q);return;}
  Brain.Kind kind=Brain.parse(q);
  if(kind==Brain.Kind.STOP){stopAll();return;}
  if(film.busy||reading){msg("Дождись завершения текущего задания");return;}
  if(kind==Brain.Kind.CAPCUT){go(false);return;}
  if(kind==Brain.Kind.UNKNOWN){msg("Неизвестная или запрещённая команда. Выбери действие в студии.");return;}
  int n=Brain.duration(q,seconds());
  if((kind==Brain.Kind.SHORTS||kind==Brain.Kind.LATEST_CLIP)&&n==0){msg("Укажи длительность от 1 до 60 секунд.");return;}
  if(kind==Brain.Kind.LATEST_CLIP){latestShorts(n,LatestClipPolicy.repairsRequested(Brain.clean(q)));return;}
  // These local commands read only a user-selected file, or display phone diagnostics.
  // Selecting a file and tapping the existing export action remain separate decisions.
  if(kind==Brain.Kind.HEALTH){showPanel("phone");return;}
  pick(kind==Brain.Kind.SHORTS?10:kind==Brain.Kind.OCR?12:11,n);
 }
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
   .setMessage(tree==null?"Папка не выбрана. EYE прочитает только видео в выбранной папке памяти телефона, без вложенных папок.":"Папка выбрана. EYE имеет только доступ на чтение и не видит остальные папки.")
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
  String text=name.replaceAll("[\\p{Cc}\\p{Cf}]","").strip();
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
    .setMessage("Один раз выбери отдельную папку в памяти телефона. EYE будет читать только видео прямо в ней. Исходники не изменятся.")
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
 void sendVideoResult(Uri result){
  if(vps==null||result==null||!"media".equals(result.getAuthority()))return;
  showPanel("vps");vps.offerExport(result);
 }
 void openExportFolder(){
  Uri folder=android.provider.DocumentsContract.buildDocumentUri("com.android.externalstorage.documents","primary:Movies/ANDRIK");
  Intent open=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("video/*")
   .putExtra(Intent.EXTRA_LOCAL_ONLY,true).putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,folder);
  try{startActivity(open);}catch(ActivityNotFoundException|SecurityException e){msg("Папка экспорта: Movies/ANDRIK");}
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
  addLocalClip(file,null);
 }
 void openDownloadedClip(VpsMediaDownload.Result file,boolean edit){
  if(edit){addLocalClip(file.uri(),file);return;}
  if(master==null||film.busy||reading||modelBusy()){msg("Сначала заверши обработку.");return;}
  showPanel("video-master");
  master.open(file.uri());
 }
 private void addLocalClip(Uri file,VpsMediaDownload.Result download){
  if(montage==null)return;
  if(film.busy||reading||modelBusy()||montage.loading()){msg("Сначала заверши обработку или импорт.");return;}
  if(montage.full()){msg("В текущем проекте уже 12 клипов. Освободи место в монтажном столе.");return;}
  showPanel("montage");
  if(download==null)montage.addFiles(java.util.List.of(file),false,generation);
  else montage.addDownloaded(download,generation);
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
  if(code!=12){ClipSourcePicker.show(this,code,code,1,()->{});return;}
  Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
   .putExtra(Intent.EXTRA_LOCAL_ONLY,true).setType("image/*");
  try{startActivityForResult(picker,code);}
  catch(ActivityNotFoundException|SecurityException e){
   msg("Нет приложения для выбора файлов.");
  }
 }
 void pickDuplicateFolder(){
  if(film.busy||reading||modelBusy()){msg("Сначала заверши обработку.");return;}
  if(!powerReady())return;
  new AlertDialog.Builder(this).setTitle("Найти точные дубли")
   .setMessage("Выбери рабочую папку ANDRIK. Для подтверждения копий сравню содержимое подходящих файлов только в этой папке. Похожее видео в другом качестве не считается дублем. Ничего не удалю и не отправлю.")
   .setPositiveButton("Выбрать папку",(d,i)->{
    inventoryPickerGeneration=generation;
    try{startActivityForResult(DuplicateFinder.picker(),PICK_DUPLICATE_FOLDER);}
    catch(ActivityNotFoundException e){inventoryPickerGeneration=-1;msg("Не удалось открыть «Файлы».");}
   }).setNegativeButton("Отмена",null).show();
 }
 void scanDuplicateFolder(Uri uri){
  if(LegacyInventory.target(uri)==null){msg("Выбери рабочую папку ANDRIK во внутренней памяти.");return;}
  if(film.busy||reading||modelBusy()){msg("Сначала заверши обработку.");return;}
  if(!powerReady())return;
  int token=generation;
  CancellationSignal cancel=new CancellationSignal();
  inventoryCancel=cancel;reading=true;msg("Сравниваю файлы на телефоне. Ничего не удаляю.");
  new Thread(()->{
   String report;
   try{
    var a=DuplicateFinder.scan(getContentResolver(),uri,cancel);
    StringBuilder body=new StringBuilder(a.target().path())
     .append("\n\nГрупп точных дублей: ").append(a.groupCount())
     .append(" · лишних копий в этих группах: ").append(a.duplicateCopies());
    if(a.partial())body.append("\nПроверка частичная: часть файлов пропущена или не прочиталась.");
    for(var g:a.groups()){
     body.append("\n\n").append(g.fileCount()).append(" × ").append(g.bytesPerFile()).append(" байт");
     for(String name:g.names())body.append("\n• ").append(name);
     if(g.omittedNames()>0)body.append("\n… ещё ").append(g.omittedNames());
    }
    if(a.omittedGroupCount()>0)body.append("\n… групп вне списка: ").append(a.omittedGroupCount());
    report=body.append("\n\nНичего не удалено. Вложенные папки не проверялись.").toString();
   }catch(Exception e){report=null;}
   final String result=report;
   runOnUiThread(()->{
    if(inventoryCancel!=cancel)return;
    inventoryCancel=null;reading=false;
    if(token!=generation||cancel.isCanceled()||isFinishing()||isDestroyed())return;
    if(result==null){msg("Не удалось проверить эту папку.");return;}
    msg("Сравнение завершено");
    TextView output=new TextView(this);output.setText(result);output.setTextSize(15);
    int pad=px(this,18);
    output.setPadding(pad,pad,pad,pad);
    ScrollView scroll=new ScrollView(this);scroll.addView(output);
    new AlertDialog.Builder(this).setTitle("Точные дубли").setView(scroll).setPositiveButton("Закрыть",null).show();
   });
  },"andrik-local-duplicates").start();
 }
 void pickLegacyFolder(){
  if(film.busy||reading||modelBusy()){msg("Сначала заверши обработку.");return;}
  new AlertDialog.Builder(this).setTitle("Проверить папку старой версии")
   .setMessage("Выбери папку во внутренней памяти: Movies/ANDRIK, Pictures/ANDRIK или INPUT, OUTPUT, VIDEO, AUDIO, PHOTO внутри ANDRIK. Посчитаю только файлы прямо в ней. Ничего не копирую, не меняю и не отправляю.")
   .setPositiveButton("Выбрать папку",(d,i)->{
    inventoryPickerGeneration=generation;
    try{startActivityForResult(LegacyInventory.picker(),PICK_LEGACY_FOLDER);}
    catch(ActivityNotFoundException e){inventoryPickerGeneration=-1;msg("Не удалось открыть «Файлы».");}
   }).setNegativeButton("Отмена",null).show();
 }
 void scanLegacyFolder(Uri uri){
  if(LegacyInventory.target(uri)==null){msg("Выбери одну из семи рабочих папок во внутренней памяти.");return;}
  if(film.busy||reading||modelBusy()){msg("Сначала заверши обработку.");return;}
  final int token=generation;
  final CancellationSignal cancel=new CancellationSignal();
  inventoryCancel=cancel;reading=true;msg("Проверяю папку. Файлы не изменяются.");
  new Thread(()->{
   String report;
   try{
    var a=LegacyInventory.scan(getContentResolver(),uri,cancel);
    report=String.format(Locale.ROOT,"%s\n\nФайлов: %d\nВидео: %d · Аудио: %d · Изображения: %d · Другие: %d",
      a.target().path(),a.fileCount(),a.videoCount(),a.audioCount(),a.imageCount(),a.otherCount());
    if(a.truncated())report+="\nЧастичный подсчёт: папка слишком большая.";
    report+="\n\nВложенные папки и внутренние настройки приложений не проверялись. Копии файлов не созданы.";
   }catch(Exception e){report=null;}
   final String result=report;
   runOnUiThread(()->{
    if(inventoryCancel!=cancel)return;
    inventoryCancel=null;reading=false;
    if(token!=generation||cancel.isCanceled()||isFinishing()||isDestroyed())return;
    if(result==null){msg("Не удалось прочитать папку. Выбери её ещё раз.");return;}
    msg("Проверка папки завершена");
    new AlertDialog.Builder(this).setTitle("Локальная проверка папки").setMessage(result).setPositiveButton("Закрыть",null).show();
   });
  },"andrik-legacy-inventory").start();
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
  if(n==VpsPanel.KEY||n==VpsPanel.SEND){if(vps!=null)vps.result(n,result,data);return;}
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
  if(n==PICK_LEGACY_FOLDER||n==PICK_DUPLICATE_FOLDER){
   int token=inventoryPickerGeneration;inventoryPickerGeneration=-1;
   if(token==generation&&result==RESULT_OK&&data!=null&&(data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION)!=0){
    if(n==PICK_DUPLICATE_FOLDER)scanDuplicateFolder(data.getData());
    else scanLegacyFolder(data.getData());
   }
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

  if(LocalModels.forRequest(n)!=null&&LocalInference.INCLUDED){
   if(localModel==null)localModel=new LocalInference(this);
   if(film.busy||reading||modelBusy()||!powerReady()){msg("Сначала заверши обработку или дай телефону остыть.");return;}
   int token=generation;
   msg("Копирую и проверяю локальную модель…");
   localModel.importModel(uri,LocalModels.forRequest(n),(ok,text)->{if(token==generation&&!isFinishing()&&!isDestroyed())msg(text);});
   return;
  }
  // For manual Shorts, metadata/trim options remain available; the actual
  // export rechecks the power guard in Film.renderShort.
  if(n==10||n==11){
   if(film.busy||reading||modelBusy()){msg("Сначала заверши обработку.");return;}
   film.open(uri,n==10,length);
  }
  if(n==12)ocr(uri,null);
  if(n==20){if(!reading&&!modelBusy())film.audioOnly(uri);else msg("Сначала заверши обработку.");}
  if(n==PICK_SCENE){if(!reading&&!modelBusy())film.chooseScene(uri,length);else msg("Сначала заверши обработку.");}
 }
 void ocr(Uri uri,Bitmap src){
  new AlertDialog.Builder(this).setTitle("Что прочитать?").setItems(new String[]{"Русский и английский","Только числа"},(d,i)->scan(uri,src,i==1)).setNegativeButton("Отмена",null).show();
 }
 void scan(Uri uri,Bitmap src,boolean digits){
  int token=generation;if(reading||modelBusy()||!powerReady())return;reading=true;msg("Читаю текст · русский и английский…");
  new Thread(()->{
   String text;
   try{Bitmap bitmap=src!=null?src:ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,info,source)->{
     decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);int side=Math.max(info.getSize().getWidth(),info.getSize().getHeight());
     if(side>2400)decoder.setTargetSampleSize((side+2399)/2400);
    });
    OcrQuality.Result result=Reader.readResult(this,bitmap,digits);
    text=result.text;
    if(!text.isEmpty())text=(result.lowConfidence()?"Низкая уверенность · сверь с оригиналом":"Оценка OCR")+" · "+result.confidence+"/100\n\n"+text;
    if(text.isEmpty())text="Читаемый текст не найден.";
   }catch(Exception|LinkageError e){text="Не удалось распознать изображение.";}
   String done=text;runOnUiThread(()->{reading=false;if(token!=generation||isFinishing()||isDestroyed())return;recordTask(done.contains("\n\n")?"Текст распознан":"OCR не прочитал текст");msg("Распознавание завершено");TextView v=new TextView(this);v.setText(done);v.setTextSize(16);v.setTextIsSelectable(true);v.setPadding(35,25,35,25);ScrollView sc=new ScrollView(this);sc.addView(v);new AlertDialog.Builder(this).setTitle("Проверь цифры и похожие буквы (3 и З)").setView(sc).setNegativeButton("Закрыть",null).setPositiveButton("Копировать",(d,i)->getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("EYE",done.contains("\n\n")?done.substring(done.indexOf("\n\n")+2):done))).show();});
  }).start();
 }
 LocalInference studioModel(){
  if(!LocalInference.INCLUDED)return null;
  if(localModel==null)localModel=new LocalInference(this);
  return localModel;
 }
 void localChat(){if(LocalInference.INCLUDED)OfflineModelPanel.show(this);}
 void play(){
  if(last==null){msg("Сначала собери Shorts. Старые ролики в Movies/ANDRIK.");return;}
  if(resultPlayer!=null){resultPlayer.showExport(last,0L);resultPlayer.requestRectangleOnScreen(new Rect(0,0,resultPlayer.getWidth(),Math.min(resultPlayer.getHeight(),px(this,170))));}
 }
 void playAudio(){
  if(lastAudio==null){msg("Сначала извлеки звук. Предыдущие копии: Music/ANDRIK.");return;}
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
 void voice(){
  if(!SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){msg("На устройстве нет офлайн-распознавания. Введи команду текстом.");return;}
  if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=0){requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},42);return;}
  try{
   if(mic!=null)mic.destroy();
   mic=SpeechRecognizer.createOnDeviceSpeechRecognizer(this);
   final int voiceGeneration=generation;
   mic.setRecognitionListener(new RecognitionListener(){
    public void onReadyForSpeech(Bundle p){msg("Слушаю…");}public void onBeginningOfSpeech(){}public void onRmsChanged(float v){}public void onBufferReceived(byte[] a){}public void onEndOfSpeech(){}public void onEvent(int n,Bundle b){}public void onPartialResults(Bundle b){}
    public void onError(int n){msg("Офлайн-речь недоступна · "+n+". Проверь русский языковой пакет или введи текст.");}
    public void onResults(Bundle b){if(voiceGeneration!=generation||isFinishing()||isDestroyed())return;ArrayList<String> a=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(a!=null&&!a.isEmpty()){command.setText(a.get(0));parse();}}
   });
   mic.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ru-RU").putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true));
  }catch(Exception e){msg("Используй ввод текста.");}
 }
 public void onRequestPermissionsResult(int n,String[] p,int[] g){super.onRequestPermissionsResult(n,p,g);if(n==42&&g.length>0&&g[0]==0)voice();else msg("Можно вводить текст без микрофона.");}
 private void updateHeaderStatus(){
  if(service==null)return;
  BatteryManager bm=getSystemService(BatteryManager.class);
  int pct=bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
  Intent b=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
  ActivityManager.MemoryInfo mem=new ActivityManager.MemoryInfo();
  getSystemService(ActivityManager.class).getMemoryInfo(mem);
  String battery=pct>=0&&pct<=100?pct+"%":"—";
  String temp=b!=null&&b.hasExtra(BatteryManager.EXTRA_TEMPERATURE)?b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,0)/10.0+"°C":"—";
  service.setText(battery+"  ·  "+temp);
  if(capacity!=null)capacity.setText(String.format(Locale.getDefault(),"Свободно %.1f ГиБ   ·   ОЗУ %.1f ГиБ",getFilesDir().getUsableSpace()/1073741824.,mem.availMem/1073741824.));
  if(controlState!=null)controlState.setText((Eye.current==null?"Управление выключено":"Служба подключена")+
   (localModel!=null&&localModel.isReady()?"  ·  Qwen готова":""));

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
 protected void onStop(){if(montage!=null){montage.cancelReverseWork();montage.studio.cancel();if(montage.photos.busy())montage.photos.cancel();montage.director.cancel();montage.flushPending();}if(smartShorts!=null)smartShorts.stop();if(montage!=null){montage.closeProjectPreview();montage.cancelAccents();montage.cancelPartScan();}if(mediaLibrary!=null)mediaLibrary.cancel();if(master!=null)master.cancelDiagnosis(false);if(vps!=null){vps.cancelBiometric();vps.cancelRemoteWork();}if(playerDialog!=null)playerDialog.dismiss();super.onStop();if(localModel!=null)localModel.cancel();}
 protected void onDestroy(){if(eyeAgent!=null)eyeAgent.close();if(readyExports!=null)readyExports.leave();if(montage!=null){montage.stopFileRequests();montage.photos.close();montage.studio.cancel();montage.director.close();}if(smartShorts!=null)smartShorts.close();if(mediaLibrary!=null)mediaLibrary.close();if(master!=null){master.cancelDiagnosis(false);master.closeQc();}if(vps!=null)vps.stop("Остановлено.");activePanel="";syncPanelBack();if(montage!=null)montage.releasePreview();if(resultPlayer!=null)resultPlayer.releaseMedia(false);if(inventoryCancel!=null)inventoryCancel.cancel();if(latestCancel!=null)latestCancel.cancel();if(localModel!=null)localModel.close();monitor.removeCallbacks(checkPower);film.stop();if(mic!=null)mic.destroy();super.onDestroy();}
}
