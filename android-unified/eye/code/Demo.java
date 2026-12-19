package com.andrikmetal.eyelocal;
import android.os.*;
import android.graphics.Color;
import android.widget.*;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
public class Demo extends Home{
 static boolean showing;
 boolean fromEye;
 public void onCreate(Bundle b){
  super.onCreate(b);base();line("Проверка управления",24,Color.WHITE);
  TextView result=line("Нажми «Выполнить 1 шаг» на плавающей панели EYE. Тестовую кнопку не трогай.",16,0xffc7e4ff);
  result.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
  add("Тест кнопки",0xff1a4466,()->{
   result.setText(fromEye?"✓ EYE нажал кнопку · тест пройден":"Ручное нажатие · тест не пройден. Подтверди шаг в панели EYE.");
   result.setTextColor(fromEye?0xff70efc6:0xffffcf85);
   if(fromEye){
    Eye e=Eye.current;
    if(e!=null)e.finishDemoProof();
    android.util.Log.i("EyeSelfTest","DEMO_ACTION_VERIFIED");
   }
  });
  View test=list.getChildAt(list.getChildCount()-1);
  test.setId(R.id.eye_test);
  // Only this local test control is intentionally exposed. Keep obscured-touch filtering enabled.
  test.setAccessibilityDataSensitive(View.ACCESSIBILITY_DATA_SENSITIVE_NO);
  test.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
  test.setContentDescription("Тест кнопки");
  test.setAccessibilityDelegate(new View.AccessibilityDelegate(){
   @Override public boolean performAccessibilityAction(View view,int action,Bundle args){
    Eye e=Eye.current;
    fromEye=action==AccessibilityNodeInfo.ACTION_CLICK&&e!=null&&args!=null&&e.acceptDemoProof(args.getString("eye.step"));
    try{return super.performAccessibilityAction(view,action,args);}finally{fromEye=false;}
   }
  });
  add("Вернуться",0xff163145,()->{if(Eye.current!=null)Eye.current.stopEye();finish();});
 }
 @Override protected void onResume(){super.onResume();showing=true;}
 @Override protected void onPause(){showing=false;super.onPause();}
}
