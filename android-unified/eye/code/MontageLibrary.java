package com.andrikmetal.eyelocal;

import android.content.SharedPreferences;
import android.os.Bundle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Private named drafts. Stores metadata only, never deletes media or revokes URI grants. */
final class MontageLibrary {
 static final int CAP=20, NAME_MAX=60;
 private static final String INDEX="library.index.v1", LEGACY="project", KEY_PREFIX="library.project.v1.";
 private static final int MAX_INDEX=16_384, MAX_DRAFT=192_000, MAX_TOTAL=1_000_000;
 record Entry(String id,String name,long updatedAt){}
 private final SharedPreferences prefs;
 private List<Entry> all;
 private String selected;
 private boolean failed;

 MontageLibrary(SharedPreferences prefs)throws JSONException{
  this.prefs=prefs;
  String index=get(INDEX);
  if(index==null){
   String prior=get(LEGACY);
   boolean migrated=prior!=null;
   if(!migrated)prior=MontageDraft.encode(empty());
   checked(prior);
   Entry starter=new Entry(newId(),migrated?"Текущий монтаж":"Проект 1",now());
   List<Entry> entries=List.of(starter);
   commit(prefs.edit().putString(KEY_PREFIX+starter.id(),prior).putString(INDEX,index(entries,starter.id())));
   all=entries;selected=starter.id();
   return;
  }
  if(index.length()>MAX_INDEX)throw error("Список проектов слишком большой.");
  JSONObject root=new JSONObject(index);
  if(root.getInt("version")!=1)throw error("Неизвестный формат списка проектов.");
  JSONArray rows=root.getJSONArray("entries");
  if(rows.length()<1||rows.length()>CAP)throw error("Некорректный список проектов.");
  ArrayList<Entry> entries=new ArrayList<>(rows.length());
  for(int n=0;n<rows.length();n++){
   JSONObject o=rows.getJSONObject(n);
   String id=o.getString("id"), name=o.getString("name");
   long updated=o.getLong("updated");
   if(!validId(id)||!name.equals(normalName(name))||updated<0
       ||entries.stream().anyMatch(e->e.id().equals(id)||nameKey(e.name()).equals(nameKey(name))))
    throw error("Некорректная запись проекта.");
   entries.add(new Entry(id,name,updated));
  }
  selected=root.getString("active");
  all=List.copyOf(entries);
  if(find(selected)==null)throw error("Текущий проект не найден.");
 }
 synchronized List<Entry> entries(){return all;}
 synchronized Entry active(){return find(selected);}
 synchronized Bundle read(String id)throws JSONException{
  ready();require(id);return checked(get(KEY_PREFIX+id));
 }
 synchronized void save(Bundle state)throws JSONException{saveState(state,false);}
 synchronized void flush(Bundle state)throws JSONException{saveState(state,true);}
 private void saveState(Bundle state,boolean durable)throws JSONException{
  ready();String prior=get(KEY_PREFIX+selected);
  checked(prior); // Never overwrite unreadable data with an accidental empty state.
  String encoded=MontageDraft.encode(state);
  checked(encoded);
  if(encoded.equals(prior)){
   if(durable)commit(prefs.edit().putString(KEY_PREFIX+selected,encoded));
   return;
  }
  checkCapacity(selected,encoded);
  List<Entry> rows=change(selected,active().name(),now());
  SharedPreferences.Editor editor=prefs.edit().putString(KEY_PREFIX+selected,encoded).putString(INDEX,index(rows,selected));
  if(durable)commit(editor);else editor.apply();
  all=rows;
 }
 synchronized Entry create(String name)throws JSONException{
  return copy(name,MontageDraft.encode(empty()));
 }
 /** Creates a copy of the supplied current project and selects it. */
 synchronized Entry duplicate(String id,String name)throws JSONException{
  ready();require(id);return copy(name,get(KEY_PREFIX+id));
 }
 synchronized void open(String id)throws JSONException{
  read(id);if(id.equals(selected))return;
  commit(prefs.edit().putString(INDEX,index(all,id)));selected=id;
 }
 synchronized void rename(String id,String name)throws JSONException{
  ready();Entry before=require(id);
  String next=unique(name,id);
  if(next.equals(before.name()))return;
  List<Entry> rows=change(id,next,now());
  commit(prefs.edit().putString(INDEX,index(rows,selected)));all=rows;
 }
 /** Call only after explicit user confirmation. Active project cannot be deleted. */
 synchronized void delete(String id)throws JSONException{
  ready();require(id);
  if(id.equals(selected))throw error("Сначала открой другой проект.");
  ArrayList<Entry> rows=new ArrayList<>(all);rows.removeIf(e->e.id().equals(id));
  commit(prefs.edit().remove(KEY_PREFIX+id).putString(INDEX,index(rows,selected)));all=List.copyOf(rows);
 }
 synchronized Entry createSeparate(String name,Bundle state)throws JSONException{
  return copy(name,MontageDraft.encode(state),false);
 }
 private Entry copy(String name,String source)throws JSONException{return copy(name,source,true);}
 private Entry copy(String name,String source,boolean activate)throws JSONException{
  ready();
  if(all.size()>=CAP)throw error("Достигнут лимит проектов: "+CAP+".");
  String title=unique(name,null);
  checked(source);checkCapacity(null,source);
  Entry added=new Entry(newId(),title,now());
  ArrayList<Entry> rows=new ArrayList<>(all);rows.add(added);
  String active=activate?added.id():selected;
  commit(prefs.edit().putString(KEY_PREFIX+added.id(),source).putString(INDEX,index(rows,active)));
  all=List.copyOf(rows);selected=active;return added;
 }
 private void checkCapacity(String replacing,String update)throws JSONException{
  long total=update.length();
  for(Entry entry:all){
   if(entry.id().equals(replacing))continue;
   String value=get(KEY_PREFIX+entry.id());
   if(value!=null)total+=value.length();
   if(total>MAX_TOTAL)throw error("В проектах слишком много данных. Освободи место в списке черновиков.");
  }
 }
 private List<Entry> change(String id,String name,long time){
  ArrayList<Entry> result=new ArrayList<>(all);
  for(int i=0;i<result.size();i++)if(result.get(i).id().equals(id)){
   result.set(i,new Entry(id,name,time));break;
  }
  return List.copyOf(result);
 }
 private Entry find(String id){
  for(Entry entry:all)if(entry.id().equals(id))return entry;
  return null;
 }
 private Entry require(String id)throws JSONException{
  Entry entry=find(id);
  if(entry==null)throw error("Проект не найден.");
  return entry;
 }
 private String unique(String name,String skip)throws JSONException{
  String title=normalName(name);
  for(Entry entry:all)if(!entry.id().equals(skip)&&nameKey(entry.name()).equals(nameKey(title)))throw error("Проект с таким названием уже есть.");
  return title;
 }
 private static String normalName(String source)throws JSONException{
  if(source==null)throw error("Введи название проекта.");
  String title=Compat166.strip(source);
  if(title.isEmpty()||title.length()>NAME_MAX||title.codePoints().anyMatch(ch->Character.isISOControl(ch)||ch==0x2028||ch==0x2029))
   throw error("Название должно содержать от 1 до "+NAME_MAX+" символов, без переноса строки.");
  return title;
 }
 private static String nameKey(String s){return s.toLowerCase(Locale.ROOT);}
 private static String newId(){return UUID.randomUUID().toString();}
 private static boolean validId(String id){return id.matches("[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}");}
 private static long now(){return Math.max(0,System.currentTimeMillis());}
 private static Bundle empty(){Bundle b=new Bundle();b.putInt("count",0);b.putInt("selected",-1);return b;}
 private static Bundle checked(String source)throws JSONException{
  if(source==null||source.isEmpty()||source.length()>MAX_DRAFT)throw error("Черновик недоступен или повреждён.");
  Bundle b=MontageDraft.decode(source);
  if(!(b.get("count") instanceof Integer count)||count<0||count>12)throw error("В черновике не удалось прочитать список клипов.");
  for(int i=0;i<count;i++){
   Bundle clip=b.getBundle("clip."+i);
   if(clip==null||clip.getString("uri")==null||!clip.getString("uri").startsWith("content:")||clip.getLong("duration")<=0)
    throw error("В черновике повреждена запись клипа.");
  }
  return b;
 }
 private static String index(List<Entry> rows,String selected)throws JSONException{
  JSONArray items=new JSONArray();
  for(Entry row:rows)items.put(new JSONObject().put("id",row.id()).put("name",row.name()).put("updated",row.updatedAt()));
  return new JSONObject().put("version",1).put("active",selected).put("entries",items).toString();
 }
 private String get(String key)throws JSONException{
  try{return prefs.getString(key,null);}
  catch(ClassCastException e){throw error("Данные проектов недоступны.");}
 }
 private void ready()throws JSONException{
  if(failed)throw error("Не удалось сохранить проекты. Перезапусти приложение.");
 }
 private void commit(SharedPreferences.Editor editor)throws JSONException{
  if(!editor.commit()){failed=true;throw error("Не удалось сохранить проекты на телефоне.");}
 }
 private static JSONException error(String message){return new JSONException(message);}
}
