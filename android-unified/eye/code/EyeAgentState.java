package com.andrikmetal.eyelocal;

import org.json.JSONObject;
import java.util.UUID;

/** A single durable job, fixed source and action arguments. No raw voice transcript or screen log. */
record EyeAgentState(String id, EyeAgentPlan.Plan plan, Stage stage, String source,
                     long modified,long length,boolean audio,String output,String proof) {
 enum Stage { PLANNED, READY, RUNNING, PAUSED, VERIFY, DONE, BLOCKED }
 EyeAgentState {
  if(id==null||!id.matches("[a-f0-9]{32}")||plan==null||stage==null||length<0||modified<0||
    source==null||output==null||proof==null||proof.length()>500)
   throw new IllegalArgumentException("Invalid task");
  if(stage!=Stage.PLANNED&&stage!=Stage.BLOCKED&&(source.isEmpty()||length<1000||modified<=0))
   throw new IllegalArgumentException("No bound source");
  if(stage==Stage.DONE&&(output.isEmpty()||proof.isEmpty()))
   throw new IllegalArgumentException("No readback evidence");
 }
 static EyeAgentState create(EyeAgentPlan.Plan p){
  return new EyeAgentState(UUID.randomUUID().toString().replace("-",""),p,Stage.PLANNED,"",0,0,false,"","");
 }
 String fileName(){return "ANDRIK_AGENT_"+id+".mp4";}
 EyeAgentState bound(String uri,long date,long duration,boolean hasAudio){
  if(stage!=Stage.PLANNED||uri.isEmpty()||duration<1000||duration!=plan.seconds()*1000L||
    plan.requireAudio()&&!hasAudio)throw new IllegalArgumentException("Source requirements not met");
  return new EyeAgentState(id,plan,Stage.READY,uri,date,duration,hasAudio,"","");
 }
 EyeAgentState stage(Stage next,String evidence){
  if(next==Stage.DONE)throw new IllegalArgumentException("Completion requires readback");
  if(!allowed(stage,next))throw new IllegalStateException(stage+" → "+next);
  return new EyeAgentState(id,plan,next,source,modified,length,audio,output,evidence);
 }
 EyeAgentState done(String uri,String evidence){
  if(stage!=Stage.VERIFY||uri.isEmpty()||evidence.isBlank())throw new IllegalStateException("Evidence missing");
  return new EyeAgentState(id,plan,Stage.DONE,source,modified,length,audio,uri,evidence);
 }
 static boolean allowed(Stage from,Stage to){
  return switch(from){
   case PLANNED->to==Stage.BLOCKED;
   case READY->to==Stage.RUNNING||to==Stage.VERIFY||to==Stage.BLOCKED;
   case RUNNING->to==Stage.PAUSED||to==Stage.VERIFY||to==Stage.BLOCKED;
   case PAUSED->to==Stage.VERIFY||to==Stage.READY||to==Stage.BLOCKED;
   case VERIFY->to==Stage.READY||to==Stage.PAUSED||to==Stage.BLOCKED;
   case BLOCKED->to==Stage.VERIFY;
   case DONE->false;
  };
 }
 String json() {
  try{return new JSONObject().put("v",1).put("id",id).put("seconds",plan.seconds()).put("framing",plan.framing().name())
   .put("speed",plan.panTicks()).put("requireAudio",plan.requireAudio()).put("stage",stage.name()).put("source",source)
   .put("modified",modified).put("length",length).put("audio",audio).put("output",output).put("proof",proof).toString();}
  catch(Exception e){throw new IllegalStateException(e);}
 }
 static EyeAgentState restore(String s)throws Exception{
  var j=new JSONObject(s);if(j.getInt("v")!=1)throw new IllegalArgumentException("schema");
  return new EyeAgentState(j.getString("id"),new EyeAgentPlan.Plan(j.getInt("seconds"),EyeAgentPlan.Framing.valueOf(j.getString("framing")),j.getInt("speed"),j.getBoolean("requireAudio")),
   Stage.valueOf(j.getString("stage")),j.getString("source"),j.getLong("modified"),j.getLong("length"),j.getBoolean("audio"),j.getString("output"),j.getString("proof"));
 }
}
