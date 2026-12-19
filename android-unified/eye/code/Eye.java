package com.andrikmetal.eyelocal;
import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.hardware.HardwareBuffer;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
import android.widget.*;
import java.util.*;

public class Eye extends AccessibilityService {
 static final String CAP="com.lemon.lvoverseas";
 static final String PREFS="eye_action_safety";
 static final long SESSION_MS=300000, START_MS=15000, CONFIRM_MS=30000;
 static final int MAX_STEPS=5;
 static Eye current;
 static Bitmap picture;
 Handler h=new Handler(Looper.getMainLooper());
 WindowManager wm; LinearLayout card; WindowManager.LayoutParams layout;
 ArrayDeque<String> plan=new ArrayDeque<>();
 String proof;
 String target="",request="";boolean demo,started,demoVerified,capturePending;int generation,confirmation;long deadline;
 private int scrollWindow=-1, scrollAction; private long scrollStart;
 private AccessibilityNodeInfo scrollSource;
 private boolean scrollVerified;
 public void onServiceConnected(){
  current=this;wm=getSystemService(WindowManager.class);
  configurePackages();
 }
 void configurePackages(){
  AccessibilityServiceInfo info=getServiceInfo();
  if(info!=null){
   info.packageNames=isCapCutAllowed(this)?new String[]{getPackageName(),CAP}:new String[]{getPackageName()};
   setServiceInfo(info);
  }
 }
 static boolean isCapCutAllowed(Context c){return c.getSharedPreferences(PREFS,MODE_PRIVATE).getBoolean("allow_capcut",false);}
 static void setCapCutAllowed(Context c,boolean allowed){
  c.getSharedPreferences(PREFS,MODE_PRIVATE).edit().putBoolean("allow_capcut",allowed).apply();
  Eye e=current;
  if(e!=null){
   if(!allowed&&CAP.equals(e.target)){e.audit("Разрешение CapCut снято");e.stopEye();}
   e.configurePackages();
  }
 }
 static String auditSummary(Context c){
  String log=c.getSharedPreferences(PREFS,MODE_PRIVATE).getString("audit","");
  return log.isEmpty()?"Журнал пока пуст. Скриншоты, команды и содержимое экрана в журнал не записываются.":log;
 }
 void audit(String event){
  // Only program-defined event names and time are allowed; never log node labels or commands.
  SharedPreferences p=getSharedPreferences(PREFS,MODE_PRIVATE);
  String[] old=p.getString("audit","").split("\n");
  String stamp=new java.text.SimpleDateFormat("dd.MM HH:mm:ss",Locale.ROOT).format(new Date());
  StringBuilder next=new StringBuilder(stamp).append(" · ").append(demo?"Тест":"CapCut").append(" · ").append(event);
  for(int i=0;i<Math.min(39,old.length);i++)if(!old[i].isEmpty())next.append('\n').append(old[i]);
  p.edit().putString("audit",next.toString()).apply();
 }
 public void onAccessibilityEvent(AccessibilityEvent e){
  if(scrollSource==null||e==null||e.getEventType()!=AccessibilityEvent.TYPE_VIEW_SCROLLED||
   !CAP.contentEquals(e.getPackageName()==null?"":e.getPackageName())||e.getWindowId()!=scrollWindow||
   e.getEventTime()<scrollStart)return;
  AccessibilityNodeInfo source=e.getSource();
  if(source==null||!scrollSource.equals(source))return;
  int dy=e.getScrollDeltaY();
  if((scrollAction==AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN.getId()&&dy>0)||
     (scrollAction==AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP.getId()&&dy<0)||
     (scrollAction==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD&&dy>0)||
     (scrollAction==AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD&&dy<0))scrollVerified=true;
 }
 public void onInterrupt(){stopEye();}
 public void onDestroy(){stopEye();if(current==this)current=null;super.onDestroy();}
 void stopEye(){
  generation++;confirmation++;plan.clear();proof=null;demoVerified=false;capturePending=false;scrollSource=null;
  target="";request="";started=false;h.removeCallbacksAndMessages(null);
  if(card!=null){try{wm.removeViewImmediate(card);}catch(Exception ignored){}card=null;}
 }
 void arm(boolean test,String q){
  stopEye();demo=test;
  if(!test&&!isCapCutAllowed(this))return;
  target=test?getPackageName():CAP;request=q==null?"":q;deadline=SystemClock.elapsedRealtime()+SESSION_MS;
  audit("Сеанс запрошен");
  h.postDelayed(this::tick,450);
 }
 AccessibilityNodeInfo root(){
  if(target.isEmpty()||(!demo&&!isCapCutAllowed(this))||SystemClock.elapsedRealtime()>=deadline||
    getSystemService(KeyguardManager.class).isKeyguardLocked()||!getSystemService(PowerManager.class).isInteractive())return null;
  AccessibilityNodeInfo n=getRootInActiveWindow();
  if(n==null||!target.contentEquals(n.getPackageName()==null?"":n.getPackageName())||n.isPassword())return null;
  AccessibilityWindowInfo win=n.getWindow();
  if(win==null||win.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION||!win.isActive()||!win.isFocused()||
    win.isInPictureInPictureMode()||win.getDisplayId()!=Display.DEFAULT_DISPLAY)return null;
  if(demo&&!hasDemo(n))return null;
  return n;
 }
 String testId(){return getResources().getResourceName(R.id.eye_test);}
 boolean hasDemo(AccessibilityNodeInfo n){return Demo.showing&&
  (!n.findAccessibilityNodeInfosByViewId(testId()).isEmpty()||
   !n.findAccessibilityNodeInfosByText("Проверка управления").isEmpty());}
 void testReady(int session,int tries){
  if(generation!=session||card==null||!demo||capturePending)return;
  AccessibilityNodeInfo n=root();
  if(n==null){stopEye();return;}
  ArrayList<Step> a=options(n);
  if(a.size()==1){confirm(a.get(0));return;}
  if(tries>0)h.postDelayed(()->testReady(session,tries-1),250);
  else {header("Доступная тестовая кнопка не найдена");btn(row(),"Повторить поиск",0xff006455,()->testReady(session,10));}
 }
 void tick(){
  if(target.isEmpty())return;
  try{
   AccessibilityNodeInfo n=root();
   if(n==null){if(started||SystemClock.elapsedRealtime()>deadline-SESSION_MS+START_MS){audit("Целевое окно недоступно · остановлено");stopEye();return;}}
   else if(!started){
    started=true;card=new LinearLayout(this);card.setOrientation(1);card.setBackground(Home.bg(this,0xfa0b2031));int p=Home.px(this,8);card.setPadding(p,p,p,p);
    layout=new WindowManager.LayoutParams(-1,-2,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
    layout.gravity=Gravity.BOTTOM;layout.y=Home.px(this,32);wm.addView(card,layout);
    if(demo){header("Ищу тестовую кнопку…");testReady(generation,12);}
    else if(request.isEmpty())menu("CapCut · выбери шаг");
    else{
     String[] parts=clean(request).split(" *(?:,? затем |;| потом ) *");request="";
     if(parts.length>MAX_STEPS)menu("Максимум "+MAX_STEPS+" шагов");
     else{Collections.addAll(plan,parts);choose(plan.removeFirst());}
    }
   }
   h.postDelayed(this::tick,500);
  }catch(Exception e){stopEye();}
 }
 LinearLayout row(){LinearLayout r=new LinearLayout(this);card.addView(r);return r;}
 void btn(LinearLayout r,String title,int c,Runnable action){
  Button b=Home.button(this,title,c,()->{if(card==null)return;try{if(root()==null){stopEye();return;}action.run();}catch(Exception e){stopEye();}});
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(3,3,3,3);r.addView(b,lp);
 }
 void header(String text){
  confirmation++;card.removeAllViews();LinearLayout bar=row();
  btn(bar,"EYE  ↕",0xff153d59,()->{layout.gravity=layout.gravity==Gravity.BOTTOM?Gravity.TOP:Gravity.BOTTOM;wm.updateViewLayout(card,layout);});
  btn(bar,"Кадр",0xff233953,this::capture);stopButton(bar);
  TextView info=new TextView(this);info.setTextColor(0xffa8f4ec);info.setTextSize(15);info.setText(text);info.setPadding(12,9,12,9);card.addView(info);
 }
 void stopButton(LinearLayout r){
  Button b=Home.button(this,"Стоп",0xff842d42,()->{audit("Остановлено владельцем");stopEye();});
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(3,3,3,3);r.addView(b,lp);
 }
 static class Step{
  AccessibilityNodeInfo node;int action;String label,identity;
  Step(AccessibilityNodeInfo n,int a,String s){node=n;action=a;label=s;Rect b=new Rect();n.getBoundsInScreen(b);identity=n.getWindowId()+"|"+a+"|"+s+"|"+b.flattenToString()+"|"+n.getViewIdResourceName();}
 }
 static String clean(String s){return EyeActionPolicy.clean(s);}
 ArrayList<Step> options(AccessibilityNodeInfo n){
  ArrayList<Step> a=new ArrayList<>();if(n==null)return a;
  if(demo){
   String id=testId();
   List<AccessibilityNodeInfo> candidates=n.findAccessibilityNodeInfosByViewId(id);
   if(candidates.isEmpty())candidates=n.findAccessibilityNodeInfosByText("Тест кнопки");
   for(AccessibilityNodeInfo k:candidates){
    if(k.isVisibleToUser()&&k.isEnabled()&&k.isClickable()&&!k.isEditable()&&!k.isPassword()&&k.getWindowId()==n.getWindowId()&&
     getPackageName().equals(String.valueOf(k.getPackageName()))&&
     (id.equals(k.getViewIdResourceName())||"тест кнопки".equals(clean(String.valueOf(k.getContentDescription())))))
     a.add(new Step(k,AccessibilityNodeInfo.ACTION_CLICK,"Тест кнопки"));
   }
   return a;
  }
  ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(n);
  for(int i=0;i<500&&!q.isEmpty();i++){
   AccessibilityNodeInfo k=q.remove();
   if(k.isPassword()||k.isEditable()||k.getWindowId()!=n.getWindowId()||!target.equals(String.valueOf(k.getPackageName())))continue;
   if(k.isVisibleToUser()&&k.isEnabled()){
    String s=k.getText()==null?"":k.getText().toString().trim();
    String desc=k.getContentDescription()==null?"":k.getContentDescription().toString().trim();
    if(s.isEmpty())s=desc;
    if(k.isClickable()&&s.length()<=55&&EyeActionPolicy.safeEditorClick(s,desc+" "+k.getViewIdResourceName()))a.add(new Step(k,AccessibilityNodeInfo.ACTION_CLICK,s));
    if(k.isScrollable()){
     List<AccessibilityNodeInfo.AccessibilityAction> actions=k.getActionList();
     boolean vertical="android.widget.ScrollView".contentEquals(k.getClassName()==null?"":k.getClassName())||
      "androidx.core.widget.NestedScrollView".contentEquals(k.getClassName()==null?"":k.getClassName());
     boolean down=actions.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN);
     boolean up=actions.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP);
     for(AccessibilityNodeInfo.AccessibilityAction act:k.getActionList()){
      int id=act.getId();
      if(id==AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN.getId()||
       (vertical&&!down&&id==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD))a.add(new Step(k,id,"Прокрути вниз"));
      if(id==AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP.getId()||
       (vertical&&!up&&id==AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD))a.add(new Step(k,id,"Прокрути вверх"));
     }
    }
   }
   for(int j=0;j<k.getChildCount()&&q.size()<500;j++){AccessibilityNodeInfo c=k.getChild(j);if(c!=null)q.add(c);}
  }return a;
 }
 void menu(String msg){plan.clear();header(msg);LinearLayout r=row();btn(r,"Кнопки экрана",0xff006455,()->page(0));btn(r,"Свернуть",0xff203e55,()->{
  card.removeAllViews();LinearLayout b=row();btn(b,"EYE · раскрыть",0xff193758,()->menu("Выбери шаг"));stopButton(b);
 });}
 void page(int offset){
  ArrayList<Step> a=options(root());if(offset>=a.size())offset=0;
  header(a.isEmpty()?"Нет доступных кнопок. Можно снять кадр.":"Элементы · "+(offset+1)+"–"+Math.min(offset+4,a.size())+" из "+a.size());
  for(int i=offset;i<Math.min(offset+4,a.size());i++){Step s=a.get(i);btn(row(),s.label,0xff193850,()->confirm(s));}
  int next=offset+4;LinearLayout r=row();btn(r,"Назад",0xff254157,()->menu("Выбери шаг"));if(a.size()>4)btn(r,next<a.size()?"Дальше":"Сначала",0xff254157,()->page(next));
 }
 void choose(String q){
  String name=clean(q).replaceFirst("^(нажми|открой|tap) +","");
  Step found=null;
  for(Step s:options(root()))if(clean(s.label).equals(name)){if(found!=null){menu("Несколько совпадений. Выбери вручную.");return;}found=s;}
  if(found==null)menu("Точного совпадения нет. Выбери вручную.");else confirm(found);
 }
 void confirm(Step s){
  Rect r=new Rect();s.node.getBoundsInScreen(r);
  header("Предпросмотр · "+(demo?"Тест":"CapCut")+" · "+s.label+" · "+r.centerX()+", "+r.centerY());
  int permit=confirmation;
  long validUntil=SystemClock.elapsedRealtime()+CONFIRM_MS;
  LinearLayout bar=row();btn(bar,"Выполнить 1 шаг",0xff006657,()->{
   if(!EyeActionPolicy.permitCurrent(confirmation,permit,SystemClock.elapsedRealtime(),validUntil)){menu("Подтверждение устарело. Выбери шаг заново.");return;}
   confirmation++;
   ArrayList<Step> latest=options(root());Step match=null;
   for(Step v:latest)if(v.node.equals(s.node)&&v.identity.equals(s.identity)){if(match!=null){menu("Неоднозначная кнопка");return;}match=v;}
   if(match==null){menu("Экран изменился. Выбери заново.");return;}
   AccessibilityNodeInfo live=root();
   if(live==null||live.getWindowId()!=match.node.getWindowId()){audit("Окно сменилось · действие заблокировано");stopEye();return;}
   audit(demo?"Подтверждено тестовое нажатие":match.action==AccessibilityNodeInfo.ACTION_CLICK?"Подтверждено нажатие в редакторе":"Подтверждена прокрутка");
   if(demo){
    proof=UUID.randomUUID().toString();
    demoVerified=false;
    Bundle data=new Bundle();data.putString("eye.step",proof);
    boolean accepted=match.node.performAction(AccessibilityNodeInfo.ACTION_CLICK,data);
    if(!accepted){proof=null;audit("Тестовое действие отклонено");showDemoResult(false);return;}
    header("Жду подтверждения от тестового экрана…");
    int gen=generation;
    h.postDelayed(()->awaitDemo(gen,6),200);
    return;
   }
   if(match.action!=AccessibilityNodeInfo.ACTION_CLICK){
    scrollSource=match.node;scrollWindow=match.node.getWindowId();scrollAction=match.action;
    scrollStart=SystemClock.uptimeMillis();scrollVerified=false;
   }
   if(!match.node.performAction(match.action)){scrollSource=null;audit("Android отклонил действие");menu("Действие отклонено.");return;}
   header("Android принял команду. Проверяю результат…");
   int gen=generation;
   int expectedWindow=live.getWindowId();
   boolean scroll=match.action!=AccessibilityNodeInfo.ACTION_CLICK;
   h.postDelayed(()->after(gen,expectedWindow,scroll,5),450);
  });btn(bar,"Отмена",0xff2e405b,()->menu("Отменено"));
 }
 boolean acceptDemoProof(String value){
  if(!demo||!Demo.showing||!started||proof==null||!proof.equals(value)||SystemClock.elapsedRealtime()>=deadline)return false;
  proof=null;return true;
 }
 void finishDemoProof(){if(demo&&Demo.showing&&started)demoVerified=true;}
 void showDemoResult(boolean verified){
  proof=null;
  header(verified?"✓ Тестовый экран подтвердил нажатие":"Тестовый экран не подтвердил нажатие");
  btn(row(),"Повторить тест",0xff006455,()->testReady(generation,10));
 }
 void awaitDemo(int gen,int left){
  if(generation!=gen||card==null||!demo||capturePending)return;
  if(root()==null){stopEye();return;}
  if(!demoVerified&&left>0){h.postDelayed(()->awaitDemo(gen,left-1),250);return;}
  audit(demoVerified?"Тест подтверждён экраном":"Тест не подтверждён");
  showDemoResult(demoVerified);
 }
 void after(int gen,int expectedWindow,boolean scroll,int left){
  if(generation!=gen||card==null||capturePending)return;
  AccessibilityNodeInfo n=root();
  if(n==null||n.getWindowId()!=expectedWindow){audit("Целевое окно сменилось · сценарий остановлен");stopEye();return;}
  if(scroll&&!scrollVerified&&left>0){h.postDelayed(()->after(gen,expectedWindow,true,left-1),350);return;}
  boolean verified=scroll&&scrollVerified;
  scrollSource=null;
  audit(verified?"Прокрутка подтверждена событием Android":"Нужна ручная проверка результата");
  header(verified?"Прокрутка подтверждена. Проверь экран.":"Результат не подтверждён автоматически. Проверь экран.");
  LinearLayout b=row();
  if(!plan.isEmpty())btn(b,"Результат верный · дальше",0xff006455,()->{
   AccessibilityNodeInfo now=root();
   if(now==null||now.getWindowId()!=expectedWindow){stopEye();return;}
   audit("Владелец подтвердил результат");
   choose(plan.removeFirst());
  });
  btn(b,plan.isEmpty()?"К шагам":"Прервать сценарий",0xff254157,()->menu("Выбери шаг"));
 }
 void capture(){
  if(capturePending)return;
  AccessibilityNodeInfo n=root();if(n==null){stopEye();return;}int win=n.getWindowId(),id=generation;
  plan.clear();proof=null;scrollSource=null;
  capturePending=true;
  header("Снимок текущего окна · локально");
  takeScreenshotOfWindow(win,getMainExecutor(),new TakeScreenshotCallback(){
   public void onFailure(int e){if(id==generation&&card!=null){capturePending=false;menu("Снимок недоступен · "+e);}}
   public void onSuccess(ScreenshotResult s){
    try(HardwareBuffer buf=s.getHardwareBuffer()){
     if(id!=generation||card==null)return;
     capturePending=false;
     AccessibilityNodeInfo v=root();if(v==null||v.getWindowId()!=win){stopEye();return;}
     Bitmap b=Bitmap.wrapHardwareBuffer(buf,s.getColorSpace());
     if(b==null){menu("Снимок недоступен");return;}
     if(picture!=null){picture.recycle();picture=null;}
     try{picture=b.copy(Bitmap.Config.ARGB_8888,false);}finally{b.recycle();}
     if(picture==null){menu("Снимок недоступен");return;}
     // Never silently upload; only the private in-process Preview can consume it.
     Bitmap pending=picture;
     startActivity(new Intent(Eye.this,Preview.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
     stopEye();
     new Handler(Looper.getMainLooper()).postDelayed(()->{
      if(picture==pending){picture=null;pending.recycle();}
     },15000);
    }catch(Exception e){
     if(id==generation){if(picture!=null){picture.recycle();picture=null;}stopEye();}
    }
   }
  });
 }
}
