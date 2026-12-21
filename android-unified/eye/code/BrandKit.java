package com.andrikmetal.eyelocal;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.*;
import java.util.List;
import java.util.function.Consumer;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.json.JSONException;

/** Per-project immutable settings; presets are private opt-in copies of the editable fields. */
final class BrandKit {
 private static final String PREFERENCES="andrik_brand_kit_v1", PRESET="preset";
 static final String[] PALETTES={"ANDRIK · бирюза","Рубин","Янтарь","Лёд","Фиолетовый"};
 static final String[] FONT_LABELS={"Без засечек","Сжатый","С засечками","Моноширинный"};
 static final String[] FONT_FAMILIES={"sans-serif","sans-serif-condensed","serif","monospace"};
 static final String[] POSITIONS={"Сверху слева","Сверху справа","Снизу слева","Снизу справа"};
 static final int[] ACCENTS={0xff83e5dc,0xffff7290,0xffffcb7f,0xffaaddff,0xffd0adff};
 static final int[] BACKGROUNDS={0xff071e26,0xff260c1c,0xff281a0b,0xff0a1b29,0xff21132f};
 static final int[] LOGO_SCALES={8,12,16,20,24};
 record Settings(Uri logo,boolean showLogo,int logoPosition,int logoScale,int palette,int font,
   boolean intro,boolean outro,boolean showTitles,boolean showLinks,int seconds,
   String song,String album,String linkText) {
  static final Settings DEFAULT=new Settings(null,true,1,1,0,0,false,false,true,true,3,"","","");
  Settings {
   if(logo!=null&&(!"content".equals(logo.getScheme())||logo.getAuthority()==null||logo.toString().length()>2048))logo=null;
   logoPosition=BrandPolicy.bound(logoPosition,0,POSITIONS.length-1);
   logoScale=BrandPolicy.bound(logoScale,0,LOGO_SCALES.length-1);
   palette=BrandPolicy.bound(palette,0,PALETTES.length-1);
   font=BrandPolicy.bound(font,0,FONT_FAMILIES.length-1);
   seconds=BrandPolicy.bound(seconds,1,7);
   song=BrandPolicy.clean(song,BrandPolicy.TEXT_LIMIT);
   album=BrandPolicy.clean(album,BrandPolicy.TEXT_LIMIT);
   linkText=String.join("\n",BrandPolicy.links(linkText));
  }
  Settings withLogo(Uri uri){return new Settings(uri,uri!=null,logoPosition,logoScale,palette,font,intro,outro,
   showTitles,showLinks,seconds,song,album,linkText);}
  boolean logoEnabled(){return showLogo&&logo!=null;}
  boolean cardEnabled(){return (intro||outro)&&((showTitles&&(!song.isEmpty()||!album.isEmpty()))||(showLinks&&!linkText.isEmpty()&&outro));}
  boolean enabled(){return logoEnabled()||cardEnabled();}
  List<String> links(){return BrandPolicy.links(linkText);}
  Bundle save(){
   Bundle b=new Bundle();
   if(logo!=null)b.putString("logo",logo.toString());
   b.putBoolean("showLogo",showLogo);b.putInt("logoPosition",logoPosition);b.putInt("logoScale",logoScale);
   b.putInt("palette",palette);b.putInt("font",font);b.putBoolean("intro",intro);b.putBoolean("outro",outro);
   b.putBoolean("showTitles",showTitles);b.putBoolean("showLinks",showLinks);b.putInt("seconds",seconds);
   b.putString("song",song);b.putString("album",album);b.putString("links",linkText);
   return b;
  }
  static Settings restore(Bundle b){
   if(b==null)return DEFAULT;
   String uri=b.getString("logo");
   return new Settings(uri==null?null:Uri.parse(uri),b.getBoolean("showLogo",true),b.getInt("logoPosition",1),
    b.getInt("logoScale",1),b.getInt("palette",0),b.getInt("font",0),b.getBoolean("intro"),b.getBoolean("outro"),
    b.getBoolean("showTitles",true),b.getBoolean("showLinks",true),b.getInt("seconds",3),
    b.getString("song"),b.getString("album"),b.getString("links"));
  }
 }
 private static final int PAGE=0xff0a121e, CARD=0xff121e2c, SURFACE=0xff0d1826, EDGE=0xff34495d;
 private static final int INK=0xfff0f7ff, MUTED=0xffbdccda, TEAL=0xff83e5dc, PRIMARY_INK=0xff082320;
 private static final ThreadPoolExecutor THUMBNAILS=new ThreadPoolExecutor(0,1,6,TimeUnit.SECONDS,
  new LinkedBlockingDeque<>(2),r->new Thread(r,"andrik-brand-thumbnail"),new ThreadPoolExecutor.DiscardOldestPolicy());
 private BrandKit(){}
 @FunctionalInterface interface LogoPicker {void pick(Consumer<Uri> receive);}

 /** Full-screen native editor. File and form changes are staged until Apply. */
 static void show(Home home,Settings current,Consumer<Settings> apply,LogoPicker pickLogo){
  Dialog dialog=new Dialog(home,android.R.style.Theme_Material_NoActionBar);
  dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
  Panel panel=new Panel(home,current,pickLogo);
  LinearLayout page=MontageUi.column(home);page.setBackgroundColor(PAGE);
  LinearLayout header=MontageUi.column(home);padding(header,16,14,16,10);
  caption(header,"ANDRIK  /  ОФОРМЛЕНИЕ",11,TEAL,true).setLetterSpacing(.10f);
  caption(header,"Brand Kit",23,INK,true).setAccessibilityHeading(true);
  caption(header,"Оформление текущего проекта",14,MUTED,false);
  page.addView(header,new LinearLayout.LayoutParams(-1,-2));

  ScrollView scroll=new ScrollView(home);scroll.setFillViewport(true);scroll.setClipToPadding(false);
  padding(scroll,14,4,14,14);scroll.addView(panel.body,new ScrollView.LayoutParams(-1,-2));
  page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));

  LinearLayout footer=MontageUi.column(home);padding(footer,14,8,14,10);
  footer.setBackground(shape(home,CARD,EDGE,0));
  Button cancel=button(home,"Отмена",false,dialog::dismiss);
  Button accept=button(home,"Применить",true,()->{apply.accept(panel.values());dialog.dismiss();});
  MontageUi.pair(footer,cancel,accept);
  page.addView(footer,new LinearLayout.LayoutParams(-1,-2));
  page.setFocusableInTouchMode(true);page.requestFocus();
  dialog.setContentView(page);dialog.setCanceledOnTouchOutside(false);
  dialog.setOnDismissListener(ignored->panel.close());
  Window window=dialog.getWindow();
  if(window!=null){
   window.setBackgroundDrawable(new ColorDrawable(PAGE));
   window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
   window.setStatusBarColor(PAGE);window.setNavigationBarColor(PAGE);
   window.setDecorFitsSystemWindows(false);
   page.setOnApplyWindowInsetsListener((view,insets)->{
    var safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
    view.setPadding(safe.left,safe.top,safe.right,safe.bottom);return insets;
   });
   window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
  }
  dialog.show();
  if(window!=null){
   window.setLayout(-1,-1);
   var bars=window.getInsetsController();
   if(bars!=null)bars.setSystemBarsAppearance(0,
    android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|
    android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
   page.requestApplyInsets();
  }
 }
 private static final class Panel {
  final Home home;
  final LinearLayout body;
  final Switch showLogo,intro,outro,showTitles,showLinks;
  final Spinner position,scale,palette,font,seconds;
  final EditText song,album,linkText;
  final TextView logoHint,status,paletteSample;
  final ImageView logoPreview;
  final Button choose,remove;
  Uri logo;
  boolean closed;int thumbnailVersion,pickerVersion;
  Panel(Home c,Settings s,LogoPicker picker){
   home=c;body=MontageUi.column(c);
   var identity=section("01  /  Логотип","Логотип добавляется поверх видео. Файл остаётся на устройстве.");
   LinearLayout logoRow=new LinearLayout(c);logoRow.setGravity(Gravity.CENTER_VERTICAL);
   logoPreview=new ImageView(c);logoPreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
   logoPreview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
   logoPreview.setBackground(shape(c,SURFACE,EDGE,10));padding(logoPreview,8,8,8,8);
   int icon=MontageUi.dp(c,56);logoRow.addView(logoPreview,new LinearLayout.LayoutParams(icon,icon));
   LinearLayout logoDetails=MontageUi.column(c);padding(logoDetails,10,0,0,0);
   logoHint=caption(logoDetails,"",14,INK,true);
   caption(logoDetails,"Статический PNG, JPG или WebP",12,MUTED,false);
   logoRow.addView(logoDetails,new LinearLayout.LayoutParams(0,-2,1));identity.addView(logoRow,new LinearLayout.LayoutParams(-1,-2));
   choose=add(identity,"Выбрать логотип",true,()->{
    int token=++pickerVersion;
    picker.pick(uri->{
     if(closed||token!=pickerVersion)return;
     if(uri==null){
      logoHint.setText("Не удалось открыть выбранное изображение. Попробуй другой файл.");
      return;
     }
     logo=uri;showLogoLater(true);
    });
   });
   remove=add(identity,"Убрать логотип",false,()->{pickerVersion++;logo=null;showLogoLater(false);});
   showLogo=toggle(identity,"Накладывать на видео");
   position=spinner(identity,"Положение логотипа",POSITIONS);
   scale=spinner(identity,"Размер от короткой стороны",new String[]{"8%","12%","16%","20%","24%"});

   var appearance=section("02  /  Оформление карточек","Единый стиль для начала и финала.");
   paletteSample=caption(appearance,"ANDRIK  /  Образец",16,TEAL,true);
   paletteSample.setGravity(Gravity.CENTER);paletteSample.setMinHeight(MontageUi.dp(c,52));padding(paletteSample,8,6,8,6);
   palette=spinner(appearance,"Цветовая палитра",PALETTES);
   font=spinner(appearance,"Шрифт",FONT_LABELS);
   palette.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
    @Override public void onItemSelected(AdapterView<?> v,View row,int n,long id){updatePalette();}
    @Override public void onNothingSelected(AdapterView<?> v){}
   });
   font.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
    @Override public void onItemSelected(AdapterView<?> v,View row,int n,long id){updatePalette();}
    @Override public void onNothingSelected(AdapterView<?> v){}
   });

   var cards=section("03  /  Начало и финал","Эти карточки появятся в предпросмотре и войдут в MP4.");
   intro=toggle(cards,"Вступительная карточка");
   outro=toggle(cards,"Финальная карточка");
   seconds=spinner(cards,"Длительность одной карточки",new String[]{"1 секунда","2 секунды","3 секунды","4 секунды","5 секунд","6 секунд","7 секунд"});
   showTitles=toggle(cards,"Показывать названия");
   song=field(cards,"Композиция","Название композиции",BrandPolicy.TEXT_LIMIT,false);
   album=field(cards,"Альбом","Название альбома",BrandPolicy.TEXT_LIMIT,false);
   showLinks=toggle(cards,"Ссылки на финальной карточке");
   linkText=field(cards,"Подписи платформ или ссылки","До трёх строк, по одной на платформу",3*(BrandPolicy.LINK_LIMIT+1),true);
   caption(cards,"На видео ссылки отображаются текстом.",12,MUTED,false);

   var style=section("04  /  Мой стиль","Один личный шаблон, который можно перенести в другой проект.");
   add(style,"Сохранить текущие настройки как стиль",false,this::savePreset);
   add(style,"Загрузить сохранённый стиль",false,this::loadPreset);
   status=caption(style,"",14,TEAL,false);status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
   set(s);
  }
  private void updatePalette(){
   int i=BrandPolicy.bound(palette.getSelectedItemPosition(),0,PALETTES.length-1);
   int f=BrandPolicy.bound(font.getSelectedItemPosition(),0,FONT_FAMILIES.length-1);
   paletteSample.setBackground(shape(home,BACKGROUNDS[i],ACCENTS[i],10));
   paletteSample.setTextColor(ACCENTS[i]);paletteSample.setTypeface(Typeface.create(FONT_FAMILIES[f],Typeface.BOLD));
  }
  private void savePreset(){
   try{
    String data=MontageDraft.encode(values().save());
    boolean stored=home.getSharedPreferences(PREFERENCES,Context.MODE_PRIVATE).edit().putString(PRESET,data).commit();
    status.setText(stored?"Стиль сохранён отдельно от проекта.":"Не удалось сохранить стиль.");
   }catch(JSONException failure){status.setText("Не удалось сохранить стиль.");}
  }
  private void loadPreset(){
   String data=home.getSharedPreferences(PREFERENCES,Context.MODE_PRIVATE).getString(PRESET,null);
   if(data==null){status.setText("Сохранённого стиля ещё нет.");return;}
   try{set(Settings.restore(MontageDraft.decode(data)));status.setText("Стиль загружен. Проверь настройки и нажми «Применить».");}
   catch(JSONException failure){status.setText("Не удалось открыть сохранённый стиль.");}
  }
  void set(Settings s){
   pickerVersion++;logo=s.logo();showLogo.setChecked(s.showLogo());position.setSelection(s.logoPosition());scale.setSelection(s.logoScale());
   palette.setSelection(s.palette());font.setSelection(s.font());seconds.setSelection(s.seconds()-1);
   intro.setChecked(s.intro());outro.setChecked(s.outro());showTitles.setChecked(s.showTitles());
   showLinks.setChecked(s.showLinks());song.setText(s.song());album.setText(s.album());linkText.setText(s.linkText());logoState();updatePalette();
  }
  void showLogoLater(boolean visible){showLogo.setChecked(visible);logoState();}
  void logoState(){
   Uri expected=logo;
   logoHint.setText(expected==null?"Логотип не выбран":"Логотип выбран");
   choose.setText(expected==null?"Выбрать логотип":"Заменить логотип");
   showLogo.setEnabled(expected!=null);position.setEnabled(expected!=null);scale.setEnabled(expected!=null);
   remove.setVisibility(expected!=null?View.VISIBLE:View.GONE);
   logoPreview.setImageResource(android.R.drawable.ic_menu_gallery);
   int token=++thumbnailVersion;
   if(expected==null)return;
   THUMBNAILS.execute(()->{
    Bitmap bitmap=null;
    try{bitmap=BrandOverlay.decode(home.getApplicationContext(),expected);}catch(Exception|OutOfMemoryError unavailable){}
    Bitmap result=bitmap;
    home.runOnUiThread(()->{
     if(closed||token!=thumbnailVersion){if(result!=null)result.recycle();return;}
     if(result!=null)logoPreview.setImageBitmap(result);
     else logoHint.setText("Логотип недоступен. Выбери файл снова.");
    });
   });
  }
  void close(){closed=true;thumbnailVersion++;logoPreview.setImageDrawable(null);}
  Settings values(){
   return new Settings(logo,showLogo.isChecked(),position.getSelectedItemPosition(),scale.getSelectedItemPosition(),
    palette.getSelectedItemPosition(),font.getSelectedItemPosition(),intro.isChecked(),outro.isChecked(),showTitles.isChecked(),
    showLinks.isChecked(),seconds.getSelectedItemPosition()+1,song.getText().toString(),album.getText().toString(),linkText.getText().toString());
  }
  LinearLayout section(String title,String summary){
   LinearLayout part=MontageUi.column(home);padding(part,12,10,12,12);
   part.setBackground(shape(home,CARD,EDGE,14));
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=MontageUi.dp(home,10);body.addView(part,lp);
   caption(part,title,17,INK,true).setAccessibilityHeading(true);caption(part,summary,13,MUTED,false);return part;
  }
  Switch toggle(LinearLayout into,String label){
   Switch b=new Switch(home);b.setText(label);b.setTextSize(15);b.setTextColor(INK);b.setMinHeight(MontageUi.dp(home,48));
   b.setThumbTintList(stateColors(TEAL,0xffa4afbd));b.setTrackTintList(stateColors(0xff3f827d,0xff425467));
   into.addView(b,new LinearLayout.LayoutParams(-1,-2));return b;
  }
  Spinner spinner(LinearLayout into,String label,String[] items){
   caption(into,label,13,MUTED,true);Spinner s=new Spinner(home);s.setContentDescription(label);
   var adapter=new ArrayAdapter<String>(home,android.R.layout.simple_spinner_item,items){
    @Override public View getView(int i,View rec,android.view.ViewGroup p){
     TextView t=(TextView)super.getView(i,rec,p);t.setTextColor(INK);t.setTextSize(15);return t;
    }
    @Override public View getDropDownView(int i,View rec,android.view.ViewGroup p){
     TextView t=(TextView)super.getDropDownView(i,rec,p);t.setTextColor(INK);t.setTextSize(15);t.setBackgroundColor(CARD);return t;
    }
   };
   adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(adapter);
   // Keep the native dropdown indicator; overriding background removes Android's affordance.
   s.setBackgroundTintList(ColorStateList.valueOf(TEAL));s.setMinimumHeight(MontageUi.dp(home,48));
   into.addView(s,new LinearLayout.LayoutParams(-1,-2));return s;
  }
  EditText field(LinearLayout into,String label,String hint,int limit,boolean multi){
   caption(into,label,13,MUTED,true);EditText t=new EditText(home);
   t.setTextColor(INK);t.setHintTextColor(0xffaebdcc);t.setHint(hint);t.setContentDescription(label);
   t.setInputType(InputType.TYPE_CLASS_TEXT|(multi?InputType.TYPE_TEXT_FLAG_MULTI_LINE:0));t.setTextSize(15);
   if(multi){t.setMinLines(2);t.setMaxLines(5);t.setGravity(Gravity.TOP|Gravity.START);}
   else t.setSingleLine(true);
   t.setMinHeight(MontageUi.dp(home,48));t.setBackground(shape(home,SURFACE,EDGE,10));padding(t,11,8,11,8);
   t.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});into.addView(t,new LinearLayout.LayoutParams(-1,-2));return t;
  }
 }
 private static ColorStateList stateColors(int enabled,int disabled){
  return new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{enabled,disabled});
 }
 private static TextView caption(LinearLayout into,String text,int sp,int color,boolean bold){
  TextView v=new TextView(into.getContext());v.setText(text);v.setTextSize(sp);v.setTextColor(color);padding(v,0,3,0,3);
  if(bold)v.setTypeface(Typeface.DEFAULT_BOLD);into.addView(v,new LinearLayout.LayoutParams(-1,-2));return v;
 }
 private static Button add(LinearLayout into,String text,boolean prominent,Runnable run){
  Button b=button(into.getContext(),text,prominent,run);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=MontageUi.dp(into.getContext(),6);into.addView(b,lp);return b;
 }
 private static Button button(Context c,String text,boolean prominent,Runnable run){
  Button b=new Button(c);b.setAllCaps(false);b.setText(text);b.setTextSize(15);b.setTextColor(prominent?PRIMARY_INK:INK);
  b.setBackground(new RippleDrawable(ColorStateList.valueOf(prominent?0x44082020:0x3383e5dc),
   shape(c,prominent?TEAL:SURFACE,prominent?TEAL:EDGE,10),null));
  b.setMinHeight(MontageUi.dp(c,48));b.setMaxLines(Integer.MAX_VALUE);padding(b,9,6,9,6);
  b.setOnClickListener(v->run.run());return b;
 }
 private static GradientDrawable shape(Context c,int fill,int edge,int radius){
  GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setStroke(MontageUi.dp(c,1),edge);g.setCornerRadius(MontageUi.dp(c,radius));return g;
 }
 private static void padding(View v,int l,int t,int r,int b){
  Context c=v.getContext();v.setPadding(MontageUi.dp(c,l),MontageUi.dp(c,t),MontageUi.dp(c,r),MontageUi.dp(c,b));
 }
}
