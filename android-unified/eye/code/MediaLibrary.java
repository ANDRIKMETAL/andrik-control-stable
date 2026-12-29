package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.CancellationSignal;
import android.text.*;
import android.text.format.Formatter;
import android.util.LruCache;
import android.util.Size;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Browser for an explicitly selected local folder. Favorites and tags are private app data. */
final class MediaLibrary extends LinearLayout {
 private static final int PAGE=12, MAX_FAVORITES=240;
 private final Home home;
 private final TextView summary,position;
 private final EditText query;
 private final LinearLayout cards;
 private final Button previous,next,folderBtn,tagFilterButton;
 private final SharedPreferences preferences,tagPreferences;
 private final java.util.Map<String,List<String>> tags=new java.util.HashMap<>();
 private MediaTags.Filter tagFilter=MediaTags.Filter.ALL;
 private static final String[] TAG_FILTERS={"Все клипы","С тегами","Без тегов"};
 private final Set<String> favorites;
 private final LruCache<Uri,Bitmap> thumbnails=new LruCache<>(32);
 private final ExecutorService thumbWorker=Executors.newSingleThreadExecutor();
 private CancellationSignal scanning,thumbing;
 private Uri tree;
 private List<MediaLibraryOrder.Item<LocalMediaScan.Entry>> items=List.of();
 private int page,sequence;
 private boolean ready,limited,favoritesOnly,previewBusy,closed;
 private String scanError="";
 private MediaLibraryOrder.Sort sort=MediaLibraryOrder.Sort.RECENT;
 private final Runnable delayedFilter=()->{page=0;render();};
 private record Thumbnail(Uri uri,ImageView view) {}

 MediaLibrary(Home h){
  super(h);home=h;setOrientation(VERTICAL);
  preferences=h.getSharedPreferences("privateMediaLibrary",Context.MODE_PRIVATE);
  favorites=new HashSet<>(preferences.getStringSet("favorites",Set.of()));
  tagPreferences=h.getSharedPreferences("privateMediaTags",Context.MODE_PRIVATE);
  for(var row:tagPreferences.getAll().entrySet()){
   if(tags.size()>=MediaTags.MAX_FILES)break;
   if(!row.getKey().startsWith("v1|")||!(row.getValue() instanceof String value))continue;
   List<String> decoded=MediaTags.read(value);
   if(!decoded.isEmpty())tags.put(row.getKey(),decoded);
  }
  line(this,"Показываю видео из выбранной папки телефона, без подпапок и облака.",Home.SUBTLE);
  LinearLayout filters=new LinearLayout(h);filters.setGravity(Gravity.CENTER_VERTICAL);
  folderBtn=Home.button(h,"Выбрать папку",Home.CARD,()->{if(h.clipFolder()==null)h.chooseLatestFolder(0,false);else h.latestFolderSettings();});
  Button reload=Home.button(h,"Обновить",Home.CARD,()->load(true));
  attachPair(filters,folderBtn,reload);addView(filters);
  query=new EditText(h);query.setSingleLine(true);query.setHint("Поиск по названию и тегам");
  query.setContentDescription("Поиск клипов по названию и тегам");
  query.setInputType(InputType.TYPE_CLASS_TEXT);
  query.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
  query.setBackground(Home.bg(h,Home.CARD));query.setTextColor(android.graphics.Color.WHITE);
  query.setHintTextColor(Home.SUBTLE);query.setTextSize(15);query.setPadding(px(12),px(9),px(12),px(9));query.setMinHeight(px(48));
  LayoutParams searchSize=new LayoutParams(-1,-2);searchSize.topMargin=px(8);addView(query,searchSize);
  query.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int start,int count,int after){}
   public void onTextChanged(CharSequence s,int start,int before,int count){removeCallbacks(delayedFilter);postDelayed(delayedFilter,180);}
   public void afterTextChanged(Editable e){}
  });
  line(this,"Точный поиск тега: #крупный план",Home.SUBTLE);
  line(this,"Сортировка",Home.SUBTLE);
  Spinner ordering=new Spinner(h);
  String[] names={"Сначала новые","По названию","Сначала большие"};
  ArrayAdapter<String> adapter=new ArrayAdapter<String>(h,android.R.layout.simple_spinner_item,names){
   private TextView item(int p){
    TextView t=new TextView(home);t.setText(names[p]);t.setTextColor(android.graphics.Color.WHITE);
    t.setTextSize(15);t.setMinHeight(px(48));t.setGravity(Gravity.CENTER_VERTICAL);t.setPadding(px(12),0,px(12),0);
    return t;
   }
   @Override public View getView(int p,View v,android.view.ViewGroup g){return item(p);}
   @Override public View getDropDownView(int p,View v,android.view.ViewGroup g){return item(p);}
  };
  ordering.setAdapter(adapter);ordering.setContentDescription("Сортировка видео");
  ordering.setMinimumHeight(px(48));ordering.setBackground(Home.tapBg(h,Home.CARD));
  ordering.setPopupBackgroundDrawable(Home.bg(h,Home.CARD));
  addView(ordering,new LayoutParams(-1,-2));
  ordering.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
   public void onNothingSelected(AdapterView<?> v){}
   public void onItemSelected(AdapterView<?> v,View row,int pos,long id){
    sort=MediaLibraryOrder.Sort.values()[Math.max(0,Math.min(2,pos))];page=0;render();
   }
  });
  CheckBox only=new CheckBox(h);
  only.setText("Только избранное");only.setTextColor(Home.SUBTLE);only.setMinHeight(px(48));
  addView(only);only.setOnCheckedChangeListener((w,b)->{favoritesOnly=b;page=0;render();});
  tagFilterButton=Home.button(h,"Теги: все клипы",Home.CARD,this::pickTagFilter);
  addView(tagFilterButton,new LayoutParams(-1,-2));
  summary=line(this,"",Home.ACCENT);summary.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
  cards=new LinearLayout(h);cards.setOrientation(VERTICAL);addView(cards);
  position=line(this,"",Home.SUBTLE);position.setGravity(Gravity.CENTER_HORIZONTAL);
  LinearLayout navigation=new LinearLayout(h);
  previous=Home.button(h,"‹ Предыдущая",Home.CARD,()->{if(page>0){page--;render();revealSummary();}});
  next=Home.button(h,"Следующая ›",Home.CARD,()->{page++;render();revealSummary();});
  attachPair(navigation,previous,next);addView(navigation);
  render();
 }
 private int px(int d){return Home.px(home,d);}
 private TextView line(LinearLayout parent,String text,int color){
  TextView view=new TextView(home);view.setText(text);view.setTextColor(color);view.setTextSize(14);
  view.setPadding(0,px(6),0,px(6));parent.addView(view);return view;
 }
 private void attachPair(LinearLayout parent,View a,View b){
  LayoutParams one=new LayoutParams(0,-2,1);one.setMarginEnd(px(6));
  parent.addView(a,one);parent.addView(b,new LayoutParams(0,-2,1));
 }
 private boolean visible(){return !closed&&!home.isFinishing()&&!home.isDestroyed()&&"media-library".equals(home.activePanel);}
 void show(){load(false);}
 void close(){closed=true;cancel();thumbWorker.shutdownNow();}
 void cancel(){
  sequence++;
  removeCallbacks(delayedFilter);
  if(scanning!=null){scanning.cancel();scanning=null;ready=false;if(summary!=null&&visible())summary.setText("Чтение папки остановлено.");}
  cancelThumbs();
 }
 private void cancelThumbs(){if(thumbing!=null){thumbing.cancel();thumbing=null;}}
 private void load(boolean force){
  if(!visible())return;
  Uri now=home.clipFolder();
  if(!force&&java.util.Objects.equals(now,tree)&&(ready||scanning!=null)){render();return;}
  cancel();
  if(force||!java.util.Objects.equals(now,tree))thumbnails.evictAll();
  tree=now;ready=false;items=List.of();page=0;limited=false;scanError="";
  if(now==null){render();return;}
  CancellationSignal token=new CancellationSignal();scanning=token;render();
  new Thread(()->{
   LocalMediaScan.Result result=null;
   try{result=LocalMediaScan.scan(home.getApplicationContext(),now,token);}catch(Exception ignored){}
   LocalMediaScan.Result found=result;
   home.runOnUiThread(()->{
    if(!visible()||scanning!=token||token.isCanceled())return;
    scanning=null;
    if(found==null){scanError="Не удалось прочитать папку. Выбери её заново или нажми «Обновить».";render();return;}
    ArrayList<MediaLibraryOrder.Item<LocalMediaScan.Entry>> loaded=new ArrayList<>();
    for(var e:found.entries())loaded.add(new MediaLibraryOrder.Item<>(e.uri().toString(),e.name(),e.size(),e.modified(),e));
    items=List.copyOf(loaded);ready=true;limited=found.truncated();render();
   });
  },"andrik-media-scan").start();
 }
 private void revealSummary(){
  summary.post(()->summary.requestRectangleOnScreen(new Rect(0,0,summary.getWidth(),summary.getHeight()),false));
 }
 private void render(){
  if(summary==null||closed)return;
  cancelThumbs();cards.removeAllViews();
  folderBtn.setText(tree==null?"Выбрать папку":"Папка клипов");
  tagFilterButton.setEnabled(ready);
  tagFilterButton.setText("Теги: "+TAG_FILTERS[tagFilter.ordinal()].toLowerCase(java.util.Locale.forLanguageTag("ru")));
  previous.setVisibility(GONE);next.setVisibility(GONE);position.setText("");
  if(tree==null){summary.setText("Папка клипов ещё не выбрана.");return;}
  if(scanning!=null){summary.setText("Читаю список видео…");return;}
  if(!scanError.isEmpty()){summary.setText(scanError);return;}
  if(!ready){summary.setText("Нажми «Обновить», чтобы прочитать папку.");return;}
  List<MediaLibraryOrder.Item<LocalMediaScan.Entry>> shown=MediaLibraryOrder.filter(items,query.getText().toString(),sort,favoritesOnly,favorites,tagFilter,i->clipTags(i.value()));
  String limit=limited?" · показана часть большой папки":"";
  if(shown.isEmpty()){
   summary.setText((items.isEmpty()?"В этой папке нет видео.":"По этому фильтру ничего не найдено.")+limit);return;
  }
  int pages=(shown.size()+PAGE-1)/PAGE;
  page=Math.max(0,Math.min(page,pages-1));
  summary.setText("Видео: "+shown.size()+limit);
  if(pages>1){
   position.setText("Страница "+(page+1)+" / "+pages);
   previous.setVisibility(VISIBLE);previous.setEnabled(page>0);previous.setAlpha(page>0?1f:.5f);
   next.setVisibility(VISIBLE);next.setEnabled(page+1<pages);next.setAlpha(page+1<pages?1f:.5f);
  }
  ArrayList<Thumbnail> pending=new ArrayList<>();
  for(var selected:shown.subList(page*PAGE,Math.min(shown.size(),(page+1)*PAGE))){
   var entry=selected.value();
   LinearLayout row=new LinearLayout(home);row.setGravity(Gravity.CENTER_VERTICAL);
   row.setBackground(Home.tapBg(home,Home.CARD));row.setPadding(px(8),px(4),px(8),px(4));row.setMinimumHeight(px(63));
   row.setFilterTouchesWhenObscured(true);
   row.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
   row.setFocusable(true);
   row.setAccessibilityDelegate(new View.AccessibilityDelegate(){
    @Override public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo info){
     super.onInitializeAccessibilityNodeInfo(v,info);info.setClassName(Button.class.getName());
    }
   });
   ImageView picture=new ImageView(home);picture.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
   picture.setScaleType(ImageView.ScaleType.CENTER_CROP);picture.setBackgroundColor(0xff081c2c);
   LayoutParams thumbSize=new LayoutParams(px(70),px(46));thumbSize.setMarginEnd(px(9));row.addView(picture,thumbSize);
   Bitmap found=thumbnails.get(entry.uri());
   if(found!=null)picture.setImageBitmap(found);else pending.add(new Thumbnail(entry.uri(),picture));
   LinearLayout labels=new LinearLayout(home);labels.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);labels.setOrientation(VERTICAL);row.addView(labels,new LayoutParams(0,-2,1));
   String name=(favorites.contains(selected.key())?"★  ":"")+entry.name();
   TextView title=line(labels,name,0xffffffff);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);
   String size=entry.size()>0?Formatter.formatShortFileSize(home,entry.size()):"Размер не указан";
   String date=entry.modified()>0?android.text.format.DateFormat.getMediumDateFormat(home).format(new java.util.Date(entry.modified())):"";
   line(labels,size+(date.isEmpty()?"":" · "+date),Home.SUBTLE);
   String mark=String.join(" · ",clipTags(entry));
   if(!mark.isEmpty()){
    TextView tagLine=line(labels,mark,Home.ACCENT);tagLine.setMaxLines(2);tagLine.setEllipsize(TextUtils.TruncateAt.END);
   }
   row.setContentDescription(name+" · "+size+(date.isEmpty()?"":" · "+date)+(mark.isEmpty()?"":" · Теги: "+mark)+" · Открыть действия");
   row.setOnClickListener(v->options(entry));
   LayoutParams rowSize=new LayoutParams(-1,-2);rowSize.bottomMargin=px(6);cards.addView(row,rowSize);
  }
  if(visible()&&!pending.isEmpty())thumbs(pending);
 }
 private void thumbs(List<Thumbnail> batch){
  CancellationSignal token=new CancellationSignal();thumbing=token;
  thumbWorker.execute(()->{
   for(Thumbnail item:batch){
    if(token.isCanceled())return;
    Bitmap image=null;
    try{image=home.getContentResolver().loadThumbnail(item.uri(),new Size(128,80),token);}
    catch(Exception|OutOfMemoryError ignored){}
    if(image==null&&!token.isCanceled()){
     try(MediaMetadataRetriever retriever=new MediaMetadataRetriever()){
      retriever.setDataSource(home,item.uri());
      image=retriever.getScaledFrameAtTime(0,MediaMetadataRetriever.OPTION_CLOSEST_SYNC,128,80);
     }catch(Exception|OutOfMemoryError ignored){}
    }
    Bitmap frame=image;
    if(frame!=null)home.runOnUiThread(()->{
     if(token==thumbing&&visible()&&!token.isCanceled()){
      thumbnails.put(item.uri(),frame);item.view().setImageBitmap(frame);
     }else frame.recycle();
    });
   }
  });
 }
 private void options(LocalMediaScan.Entry item){
  if(!visible()||!LocalMediaScan.isChild(tree,item.uri())||!java.util.Objects.equals(tree,home.clipFolder()))return;
  String key=item.uri().toString();
  String[] actions={"Смотреть","Добавить в текущий монтаж","Открыть в Video Master",favorites.contains(key)?"Убрать из избранного":"В избранное","Изменить теги"};
  new AlertDialog.Builder(home).setTitle(item.name()).setItems(actions,(d,i)->{
   if(!visible()||!java.util.Objects.equals(tree,home.clipFolder()))return;
   if(i==0){preview(item);return;}
   if(i==1){home.addLibraryClip(tree,item.uri());return;}
   if(i==2){home.showPanel("video-master");home.master.open(item.uri());return;}
   if(i==4){editTags(item);return;}
   if(!favorites.remove(key)){
    if(favorites.size()>=MAX_FAVORITES){Toast.makeText(home,"Избранное заполнено: "+MAX_FAVORITES,Toast.LENGTH_SHORT).show();return;}
    favorites.add(key);
   }
   preferences.edit().putStringSet("favorites",new HashSet<>(favorites)).apply();render();
  }).setNegativeButton("Закрыть",null).show();
 }
 private void pickTagFilter(){
  if(!visible()||!ready)return;
  new AlertDialog.Builder(home).setTitle("Фильтр по тегам").setSingleChoiceItems(TAG_FILTERS,tagFilter.ordinal(),(d,i)->{
   if(visible()){tagFilter=MediaTags.Filter.values()[i];page=0;render();}
   d.dismiss();
  }).setNegativeButton("Отмена",null).show();
 }
 private String tagKey(LocalMediaScan.Entry item){return MediaTags.identity(item.uri().toString(),item.size(),item.modified());}
 private List<String> clipTags(LocalMediaScan.Entry item){
  String key=tagKey(item);return key==null?List.of():tags.getOrDefault(key,List.of());
 }
 private boolean currentItem(LocalMediaScan.Entry item){
  return visible()&&ready&&java.util.Objects.equals(tree,home.clipFolder())&&LocalMediaScan.isChild(tree,item.uri())
   &&items.stream().anyMatch(i->i.value().equals(item));
 }
 private void editTags(LocalMediaScan.Entry item){
  if(!currentItem(item))return;
  String key=tagKey(item);
  if(key==null){
   Toast.makeText(home,"У файла нет размера или даты изменения. Теги нельзя надёжно привязать.",Toast.LENGTH_LONG).show();return;
  }
  LinearLayout fields=new LinearLayout(home);fields.setOrientation(VERTICAL);fields.setPadding(px(18),0,px(18),px(8));
  line(fields,"До восьми тегов через запятую. Например: пейзаж, поезд, крупный план. Оставь поле пустым, чтобы снять теги.",Home.SUBTLE);
  EditText words=new EditText(home);words.setId(View.generateViewId());words.setContentDescription("Теги клипа через запятую");
  words.setTextColor(android.graphics.Color.WHITE);words.setMaxLines(4);
  words.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
  words.setFilters(new InputFilter[]{new InputFilter.LengthFilter(MediaTags.MAX_INPUT)});
  words.setText(MediaTags.encode(clipTags(item)));fields.addView(words);
  TextView info=line(fields,"",0xffffd6aa);
  ScrollView scroll=new ScrollView(home);scroll.addView(fields);
  AlertDialog d=new AlertDialog.Builder(home).setTitle("Теги: "+item.name()).setView(scroll)
   .setNegativeButton("Отмена",null).setPositiveButton("Сохранить",null).create();
  d.show();
  d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   if(!currentItem(item)){d.dismiss();return;}
   try{
    List<String> next=MediaTags.parse(words.getText().toString());
    if(!next.isEmpty()&&!tags.containsKey(key)&&tags.size()>=MediaTags.MAX_FILES)
     throw new IllegalArgumentException("Заполнен лимит тегов для 1000 клипов. Сними теги с ненужного клипа.");
    if(next.isEmpty()){tagPreferences.edit().remove(key).apply();tags.remove(key);}
    else{tagPreferences.edit().putString(key,MediaTags.encode(next)).apply();tags.put(key,next);}
    page=0;render();d.dismiss();
   }catch(IllegalArgumentException bad){info.setText(bad.getMessage());}
  });
 }
 private void preview(LocalMediaScan.Entry item){
  if(previewBusy)return;
  previewBusy=true;
  final int request=sequence;
  new Thread(()->{
   long duration=0;
   try{duration=new Film.Meta(home,item.uri()).ms;}catch(Exception ignored){}
   long length=duration;
   home.runOnUiThread(()->{
    previewBusy=false;
    if(!visible()||request!=sequence)return;
    if(length<1||length>Integer.MAX_VALUE){Toast.makeText(home,"Не удалось открыть это видео.",Toast.LENGTH_LONG).show();return;}
    home.master.play(item.name(),item.uri(),null,0,length,0);
   });
  },"andrik-library-preview").start();
 }
}
