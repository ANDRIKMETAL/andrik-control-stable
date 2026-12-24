package com.andrikmetal.eyelocal;

import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public final class EyeAgent161Test {
 @Test public void realisticVoicePlan(){
  var p=EyeAgentPlan.parse("Возьми последний клип, сделай шортс на 40 секунд, добавь панораму 0,5×, проверь звук и сохрани");
  assertEquals(40,p.seconds());assertEquals(EyeAgentPlan.Framing.PANORAMA,p.framing());assertEquals(2,p.panTicks());assertTrue(p.requireAudio());
 }
 @Test public void spokenDurationAndEnglishSuffix(){
  var p=EyeAgentPlan.parse("Агент сделай shorts на сорок секунд, панорама 1.75x");
  assertEquals(40,p.seconds());assertEquals(7,p.panTicks());
 }
 @Test public void noModelNeeded(){assertEquals(EyeAgentPlan.Framing.AUTO,EyeAgentPlan.parse("сделай шортс на 15 секунд").framing());}
 @Test public void noUnrecognizedSideEffect(){
  for(String tail:new String[]{" и отправь на VPS"," и удали оригинал"," и опубликуй"," и назови его клип"," и панорама 309×"," и панорама 0,3×"," и панорама -1×"," и по центру и панорама"}){
   try{EyeAgentPlan.parse("сделай шортс на 40 секунд"+tail);fail(tail);}catch(IllegalArgumentException expected){}
  }
 }
 @Test public void invalidDurationRejected(){
  for(String sec:new String[]{"0","61","100","-2","1.5"}){
   try{EyeAgentPlan.parse("шортс "+sec+" секунд");fail(sec);}catch(IllegalArgumentException expected){}
  }
 }
 @Test public void noReplayWithoutEvidence()throws Exception{
  var p=EyeAgentPlan.parse("шортс 40 секунд, проверь звук");
  var initial=EyeAgentState.create(p);
  assertEquals(EyeAgentState.Stage.PLANNED,initial.stage());
  var ready=initial.bound("content://sample/clip",123,40000,true);
  var running=ready.stage(EyeAgentState.Stage.RUNNING,"");
  var recovered=EyeAgentState.restore(running.json());
  assertEquals(running,recovered);
  assertThrows(IllegalStateException.class,()->recovered.done("content://media/1","proof"));
  assertThrows(IllegalStateException.class,()->recovered.stage(EyeAgentState.Stage.READY,""));
  var verify=recovered.stage(EyeAgentState.Stage.PAUSED,"").stage(EyeAgentState.Stage.VERIFY,"");
  assertThrows(IllegalStateException.class,()->verify.done("content://media/1",""));
  var done=verify.done("content://media/1","1080×1920 · AAC decoded");
  assertEquals(done,EyeAgentState.restore(done.json()));
  assertThrows(IllegalStateException.class,()->done.stage(EyeAgentState.Stage.RUNNING,""));
 }
 @Test public void noAudioOrShortSourceCannotSatisfyExplicitPlan(){
  var s=EyeAgentState.create(EyeAgentPlan.parse("шортс 40 секунд, проверь звук"));
  assertThrows(IllegalArgumentException.class,()->s.bound("content://sample/clip",123,30000,true));
  assertThrows(IllegalArgumentException.class,()->s.bound("content://sample/clip",123,40000,false));
 }
 @Test public void generatedShortNeverBecomesLatestClip(){
  var s=EyeAgentState.create(EyeAgentPlan.parse("шортс 40 секунд"));
  assertTrue(LatestClipPolicy.generated(s.fileName()));assertFalse(LatestClipPolicy.video("video/mp4",s.fileName()));
 }
 @Test public void decodedPcmPeakIsMeasuredAndSilenceRespected() throws Exception{
  java.io.File f=java.io.File.createTempFile("agent-pcm-test",".wav");
  try{
   var b=java.nio.ByteBuffer.allocate(52).order(java.nio.ByteOrder.LITTLE_ENDIAN);
   b.putInt(0x46464952).putInt(44).putInt(0x45564157).putInt(0x20746d66).putInt(16);
   b.putShort((short)1).putShort((short)1).putInt(8000).putInt(16000).putShort((short)2).putShort((short)16).putInt(0x61746164).putInt(8);
   b.putShort((short)0).putShort((short)42).putShort((short)-32768).putShort((short)3);
   java.nio.file.Files.write(f.toPath(),b.array());assertEquals(32768,EyeAgentEvidence.wavPeak(f));
   for(int j=44;j<52;j++)b.put(j,(byte)0);
   java.nio.file.Files.write(f.toPath(),b.array());assertEquals(0,EyeAgentEvidence.wavPeak(f));
  }finally{f.delete();}
 }
 @Test public void actualAssistantEntryAndInterruptedTask(){
  String key="eye_agent_task_v1";
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   Home h=controller.get();
   var s=EyeAgentState.create(EyeAgentPlan.parse("шортс 40 секунд")).bound("content://sample/clip",123,40000,true).stage(EyeAgentState.Stage.RUNNING,"");
   h.memory().edit().putString(key,s.json()).commit();
   h.showPanel("assistant");assertNotNull(find(h.getWindow().getDecorView(),"EYE Agent · составить план",Button.class));
  }
  try(var controller=Robolectric.buildActivity(Home.class).setup()){
   Home h=controller.get();h.showPanel("assistant");
   assertNotNull(find(h.getWindow().getDecorView(),"Пауза · сначала проверяется",TextView.class));
   assertFalse(find(h.getWindow().getDecorView(),"Выполнить подтверждённый план",Button.class).isEnabled());
   h.memory().edit().remove(key).commit();
  }
 }
 static <T extends View> T find(View root,String text,Class<T> cls){
  if(cls.isInstance(root)&&root instanceof TextView v&&v.getText().toString().contains(text))return cls.cast(root);
  if(root instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){T x=find(g.getChildAt(i),text,cls);if(x!=null)return x;}
  return null;
 }
}
