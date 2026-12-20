package com.andrikmetal.eyelocal;

import android.content.SharedPreferences;
import android.os.Bundle;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONException;

public final class MontageLibraryTest {
 private static final String LEGACY="project", INDEX="library.index.v1", BODY="library.project.v1.";
 public static void main(String[] args)throws Exception{
  Fake fake=new Fake();
  MontageLibrary library=new MontageLibrary(fake.prefs);
  String first=library.active().id();
  check(library.read(first).getInt("count")==0);
  Bundle original=state("one",123456789012L);
  library.save(original);
  check(fake.applies==1);
  library.flush(original);
  check(fake.commits==2);
  MontageLibrary.Entry second=library.create("Второй проект");
  check(!second.id().equals(first)&&library.read(second.id()).getInt("count")==0&&library.active().equals(second));
  library.save(state("two",20000L));
  MontageLibrary.Entry third=library.duplicate(first,"Копия");
  check(clipsAt(library,first).equals(clipsAt(library,third.id())));
  library.open(first);
  library.rename(first,"Главный");
  rejects(()->library.rename(second.id()," ГЛАВНЫЙ "));
  rejects(()->library.delete(first));
  library.delete(third.id());
  check(!fake.data.containsKey(BODY+third.id()));
  check(new MontageLibrary(fake.prefs).active().name().equals("Главный"));
  check(clipsAt(library,second.id()).equals("content://fixture/two"));
  check(library.read(first).getBundle("clip.0").getLong("duration")==123456789012L);
  while(library.entries().size()<MontageLibrary.CAP)library.create("Проект #"+library.entries().size());
  rejects(()->library.create("Слишком много"));
  // Corrupt an inactive draft: neither selecting it nor duplicating it mutates the selected project.
  String before=library.active().id();
  String index=(String)fake.data.get(INDEX);fake.data.put(BODY+first,"{bad");
  rejects(()->library.open(first));rejects(()->library.duplicate(first,"Не создавать"));
  check(fake.data.get(INDEX).equals(index)&&library.active().id().equals(before));
  // The download's name survives a fresh project load and duplication, not just its id.
  Fake files=new Fake();
  MontageLibrary withDownload=new MontageLibrary(files.prefs);
  String id=withDownload.active().id();
  Bundle download=state("vps",15000);
  download.putInt("bitrateLevel",2);download.putInt("fpsChoice",3);
  String downloadUri="content://media/external_primary/downloads/42", downloadName="Clip-VPS-0123abcd.mp4";
  download.getBundle("clip.0").putString("uri",downloadUri);
  download.getBundle("clip.0").putString("vpsName",downloadName);
  download.getBundle("clip.0").putInt("rate",150);
  download.getBundle("clip.0").putString("reframe","1000,160,20,-40;3000,210,65,20;");
  download.getBundle("clip.0").putString("sceneName","Лира · лес");
  download.getBundle("clip.0").putString("sceneNote","Крупный план\nВыход к реке");
  download.getBundle("clip.0").putBoolean("sceneLocked",true);
  download.putInt("titleCount",1);
  Bundle title=new Bundle();title.putString("text","ANDRIK / Лира");
  title.putInt("from",1100);title.putInt("to",2600);title.putInt("position",2);
  title.putInt("motion",2);title.putInt("speed",1);title.putInt("accentColor",3);
  download.putBundle("title.0",title);
  download.putInt("musicDelay",1340);
  download.putString("beatGrid","500,240,240,19900,20");
  download.putInt("originalGain",62);download.putBoolean("mixOriginal",true);
  withDownload.flush(download);
  MontageLibrary fresh=new MontageLibrary(files.prefs);
  check(clipsAt(fresh,id).equals(downloadUri));
  check(fresh.read(id).getInt("musicDelay")==1340);
  check(fresh.read(id).getInt("originalGain")==62&&Boolean.TRUE.equals(fresh.read(id).get("mixOriginal")));
  check(fresh.read(id).getBundle("clip.0").getString("vpsName").equals(downloadName));
  String duplicated=fresh.duplicate(id,"Из VPS").id();
  check(fresh.read(duplicated).getString("beatGrid").equals("500,240,240,19900,20"));
  check(fresh.read(duplicated).getBundle("clip.0").getString("reframe").equals("1000,160,20,-40;3000,210,65,20;"));
  check(fresh.read(id).getInt("bitrateLevel")==2&&fresh.read(duplicated).getInt("fpsChoice")==3);
  check(fresh.read(duplicated).getBundle("clip.0").getString("vpsName").equals(downloadName));
  check(fresh.read(id).getBundle("clip.0").getInt("rate")==150);
  check(fresh.read(duplicated).getBundle("clip.0").getInt("rate")==150);
  check(fresh.read(id).getInt("titleCount")==1);
  Bundle copiedCue=fresh.read(duplicated).getBundle("title.0");
  check(copiedCue.getString("text").equals("ANDRIK / Лира")&&copiedCue.getInt("from")==1100&&copiedCue.getInt("to")==2600&&copiedCue.getInt("position")==2);
  check(copiedCue.getInt("motion")==2&&copiedCue.getInt("speed")==1&&copiedCue.getInt("accentColor")==3);
  Bundle scene=fresh.read(duplicated).getBundle("clip.0");
  check(scene.getString("sceneName").equals("Лира · лес")&&scene.getString("sceneNote").contains("\n")&&Boolean.TRUE.equals(scene.get("sceneLocked")));
  check(fresh.read(duplicated).getBundle("clip.0").getLong("duration")==15000);
  check(fresh.read(duplicated).getInt("musicDelay")==1340);
  check(fresh.read(duplicated).getInt("originalGain")==62&&Boolean.TRUE.equals(fresh.read(duplicated).get("mixOriginal")));
  // Migration leaves the original bytes intact; malformed legacy must never become a blank project.
  Fake migrate=new Fake();
  String bytes=MontageDraft.encode(state("legacy",931L));
  migrate.data.put(LEGACY,bytes);
  MontageLibrary moved=new MontageLibrary(migrate.prefs);
  check(moved.read(moved.active().id()).getString("beatGrid")==null);
  check(moved.read(moved.active().id()).getBundle("clip.0").getString("reframe")==null);
  check(moved.read(moved.active().id()).getInt("bitrateLevel")==0&&moved.read(moved.active().id()).getInt("fpsChoice")==0);
  check(clipsAt(moved,moved.active().id()).endsWith("/legacy")&&migrate.data.get(LEGACY).equals(bytes));
  moved.create("Новый");
  check(migrate.data.get(LEGACY).equals(bytes));
  Fake corrupt=new Fake();corrupt.data.put(LEGACY,"{}");
  rejects(()->new MontageLibrary(corrupt.prefs));
  check(!corrupt.data.containsKey(INDEX)&&corrupt.data.get(LEGACY).equals("{}"));
  Fake corruptIndex=new Fake();corruptIndex.data.put(LEGACY,bytes);corruptIndex.data.put(INDEX,"{}");
  rejects(()->new MontageLibrary(corruptIndex.prefs));
  check(corruptIndex.data.get(INDEX).equals("{}")&&corruptIndex.data.get(LEGACY).equals(bytes));
  Fake writeFail=new Fake();writeFail.data.put(LEGACY,bytes);writeFail.fail=true;
  rejects(()->new MontageLibrary(writeFail.prefs));check(writeFail.data.get(LEGACY).equals(bytes));
  Fake isolated=new Fake();
  MontageLibrary library124=new MontageLibrary(isolated.prefs);
  String open=library124.active().id();
  library124.flush(state("untouched",6000));
  String previousDraft=(String)isolated.data.get(BODY+open);
  MontageLibrary.Entry separate=library124.createSeparate("Auto Director",state("separate",7000));
  check(library124.active().id().equals(open)&&isolated.data.get(BODY+open).equals(previousDraft));
  check(clipsAt(new MontageLibrary(isolated.prefs),separate.id()).endsWith("/separate"));
  isolated.fail=true;
  rejects(()->library124.createSeparate("Failed",state("draft",7000)));
  check(library124.active().id().equals(open)&&library124.entries().size()==2&&isolated.data.get(BODY+open).equals(previousDraft));
  System.out.println("MONTAGE LIBRARY PASS");
 }
 private static Bundle state(String uri,long duration){
  Bundle all=new Bundle(),clip=new Bundle();
  all.putInt("count",1);all.putInt("selected",0);
  clip.putString("uri","content://fixture/"+uri);clip.putLong("duration",duration);all.putBundle("clip.0",clip);
  return all;
 }
 private static String clipsAt(MontageLibrary lib,String id)throws Exception{return lib.read(id).getBundle("clip.0").getString("uri");}
 private static void check(boolean ok){if(!ok)throw new AssertionError();}
 interface Action {void run()throws Exception;}
 private static void rejects(Action run)throws Exception{
  try{run.run();throw new AssertionError("Unexpected success");}catch(JSONException expected){}
 }
 static final class Fake {
  final Map<String,Object> data=new HashMap<>();
  boolean fail;int commits,applies;
  final SharedPreferences prefs=(SharedPreferences) Proxy.newProxyInstance(SharedPreferences.class.getClassLoader(),
   new Class<?>[]{SharedPreferences.class}, (proxy,m,args)->switch(m.getName()){
    case "getString"->(String)data.getOrDefault((String)args[0],args[1]);
    case "edit"->edit();
    default->throw new UnsupportedOperationException(m.getName());
   });
  private SharedPreferences.Editor edit(){
   Map<String,Object> changes=new HashMap<>();
   return (SharedPreferences.Editor)Proxy.newProxyInstance(SharedPreferences.Editor.class.getClassLoader(),
    new Class<?>[]{SharedPreferences.Editor.class},(proxy,m,args)->switch(m.getName()){
     case "putString"->{changes.put((String)args[0],args[1]);yield proxy;}
     case "remove"->{changes.put((String)args[0],null);yield proxy;}
     case "commit"->{commits++;if(fail)yield false;apply(changes);yield true;}
     case "apply"->{applies++;apply(changes);yield null;}
     default->throw new UnsupportedOperationException(m.getName());
    });
  }
  private void apply(Map<String,Object> changes){changes.forEach((key,value)->{if(value==null)data.remove(key);else data.put(key,value);});}
 }
}
