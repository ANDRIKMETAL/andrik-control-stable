package com.andrikmetal.eyelocal;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.*;
import java.util.*;
import java.util.concurrent.CancellationException;

public final class MasterDeviceInstrument extends Instrumentation {
 @Override public void onCreate(Bundle args){super.onCreate(args);start();}
 @Override public void onStart(){
  Bundle r=new Bundle();
  try{r.putString("stream",exercise());finish(Activity.RESULT_OK,r);}
  catch(Throwable e){r.putString("stream",android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,r);}
 }
 private String exercise()throws Exception{
  Context app=getTargetContext();
  File aa=fixture(app,"real-a.mp3"),bb=fixture(app,"real-b.wav");
  MasterBackend backend=new MasterBackend(app);
  MasterBackend.Source a=new MasterBackend.Source(Uri.fromFile(aa),"ANDROID-SMOKE-a.mp3");
  MasterBackend.Source b=new MasterBackend.Source(Uri.fromFile(bb),"ANDROID-SMOKE-b.wav");
  StringBuilder report=new StringBuilder("\nANDRIK device mastering\n");
  MasterBackend.Progress p=(stage,f)->{};
  var beforeA=backend.analyze(a,()->false,p);
  var beforeB=backend.analyze(b,()->false,p);
  must(beforeA.stats().durationSeconds()>8&&beforeB.stats().durationSeconds()>8,"Native decoder durations");
  var base=MasterPresets.auto(MasterPresets.preset(10),beforeA.stats(),0,beforeB.stats());
  MasterBackend.Render audible=null;
  try{
   for(var fmt:MasterBackend.Format.values()){
    var cfg=new MasterBackend.Options(base.dsp(),-14,-1,true,true,fmt==MasterBackend.Format.WAV16,fmt,44100,320);
    var result=backend.render(fmt==MasterBackend.Format.MP3?a:b,cfg,fmt==MasterBackend.Format.WAV24,()->false,p);
    must(result.after().truePeakDbtp()<=-.94,"Peak limit "+fmt+" "+result.after().truePeakDbtp());
    must(Math.abs(result.after().durationSeconds()-9)<.25,"Length "+fmt);
    must(Math.abs(result.after().lufsI()+14)<=1,"Integrated level "+fmt+" "+result.after().lufsI());
    report.append(fmt).append(" ").append(result.after().lufsI()).append(" LUFS / ").append(result.after().truePeakDbtp()).append(" dBTP\n");
    if(result.saved()!=null){app.getContentResolver().delete(result.saved(),null,null);}
    if(fmt==MasterBackend.Format.MP3)audible=result;
    else result.file().delete();
   }
   var neutral=MasterPresets.preset(12);
   double common=MasterBackend.albumShift(List.of(beforeA,beforeB),neutral);
   var x=backend.renderAlbum(a,neutral,common,false,()->false,p);
   var y=backend.renderAlbum(b,neutral,common,false,()->false,p);
   try{
    double before=beforeA.stats().lufsI()-beforeB.stats().lufsI();
    double after=x.after().lufsI()-y.after().lufsI();
    must(Math.abs(before-after)<.4,"Relative album loudness changed");
   }finally{x.file().delete();y.file().delete();}
   try{backend.render(b,neutral,false,()->true,p);throw new AssertionError("Cancel ignored");}
   catch(CancellationException expected){}
   var parameters=MasterPresets.encode(base);
   must(MasterPresets.decode(parameters,null).equals(base),"Settings round trip");
   Intent intent=new Intent(app,MasteringActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
   Activity screen=startActivitySync(intent);
   try{
    waitForIdleSync();
    must(has(screen.getWindow().getDecorView(),"Автомастеринг"),"Mastering Activity content");
    must(has(screen.getWindow().getDecorView(),"Альбом"),"Album section");
   }finally{runOnMainSync(screen::finish);}
   return report+"PASS: local decoder, 5 export formats, published copy, album offset, cancel, settings, Activity.\n";
  }finally{if(audible!=null)audible.file().delete();aa.delete();bb.delete();}
 }
 private static boolean has(View v,String label){
  if(v instanceof TextView text&&text.getText().toString().contains(label))return true;
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++)if(has(g.getChildAt(i),label))return true;
  return false;
 }
 private File fixture(Context app,String name)throws IOException{
  File target=new File(app.getCacheDir(),name);
  try(InputStream s=getContext().getAssets().open(name);OutputStream d=new FileOutputStream(target)){s.transferTo(d);}
  return target;
 }
 private static void must(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
