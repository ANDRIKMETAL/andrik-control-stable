package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.widget.*;
import java.util.List;
import java.util.function.Consumer;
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
 private BrandKit(){}
 static void show(Home home,Settings current,Consumer<Settings> apply,Runnable pickLogo){
  Panel panel=new Panel(home,current);
  ScrollView scroll=new ScrollView(home);scroll.setFillViewport(true);scroll.addView(panel.body);
  AlertDialog dialog=new AlertDialog.Builder(home).setTitle("Brand Kit · оформление").setView(scroll)
   .setPositiveButton("Применить",null).setNegativeButton("Отмена",null).create();
  MontageUi.add(panel.body,"Применить и выбрать логотип",false,()->{
   apply.accept(panel.values());dialog.dismiss();pickLogo.run();
  });
  MontageUi.add(panel.body,"Убрать логотип из проекта",false,()->{
   panel.logo=null;panel.showLogo.setChecked(false);panel.logoState();
  });
  MontageUi.add(panel.body,"Сохранить как мой стиль",false,()->{
   try{
    String data=MontageDraft.encode(panel.values().save());
    boolean stored=home.getSharedPreferences(PREFERENCES,Context.MODE_PRIVATE).edit().putString(PRESET,data).commit();
    panel.status.setText(stored?"Стиль сохранён отдельно от проекта.":"Не удалось сохранить стиль.");
   }catch(JSONException failure){panel.status.setText("Не удалось сохранить стиль.");}
  });
  MontageUi.add(panel.body,"Загрузить мой стиль",false,()->{
   String data=home.getSharedPreferences(PREFERENCES,Context.MODE_PRIVATE).getString(PRESET,null);
   if(data==null){panel.status.setText("Сохранённого стиля ещё нет.");return;}
   try{panel.set(Settings.restore(MontageDraft.decode(data)));panel.status.setText("Стиль загружен. Нажми «Применить».");}
   catch(JSONException failure){panel.status.setText("Не удалось открыть сохранённый стиль.");}
  });
  dialog.show();
  dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{apply.accept(panel.values());dialog.dismiss();});
 }
 private static final class Panel {
  final LinearLayout body;
  final CheckBox showLogo,intro,outro,showTitles,showLinks;
  final Spinner position,scale,palette,font,seconds;
  final EditText song,album,linkText;
  final TextView logoHint,status;
  Uri logo;
  Panel(Context c,Settings s){
   body=MontageUi.column(c);
   int p=MontageUi.dp(c,16);body.setPadding(p,0,p,p);
   MontageUi.label(body,"Логотип и карточки появятся в предпросмотре проекта и MP4. Ссылки будут текстом, не кнопками.",14,MontageUi.SUB);
   logoHint=MontageUi.label(body,"",14,MontageUi.TEAL);
   showLogo=check("Показывать логотип");
   position=spinner("Положение логотипа",POSITIONS);
   scale=spinner("Размер от короткой стороны",new String[]{"8%","12%","16%","20%","24%"});
   palette=spinner("Цвет карточек",PALETTES);
   font=spinner("Шрифт карточек",FONT_LABELS);
   intro=check("Вступительная карточка");
   outro=check("Финальная карточка");
   seconds=spinner("Время показа карточки",new String[]{"1 с","2 с","3 с","4 с","5 с","6 с","7 с"});
   showTitles=check("Показывать названия");
   song=field("Композиция",BrandPolicy.TEXT_LIMIT,false);
   album=field("Альбом",BrandPolicy.TEXT_LIMIT,false);
   showLinks=check("Показывать ссылки на финальной карточке");
   linkText=field("Ссылки или подписи платформ, по одной в строке",3*(BrandPolicy.LINK_LIMIT+1),true);
   status=MontageUi.label(body,"",14,MontageUi.TEAL);
   set(s);
  }
  void set(Settings s){
   logo=s.logo();showLogo.setChecked(s.showLogo());position.setSelection(s.logoPosition());scale.setSelection(s.logoScale());
   palette.setSelection(s.palette());font.setSelection(s.font());seconds.setSelection(s.seconds()-1);
   intro.setChecked(s.intro());outro.setChecked(s.outro());showTitles.setChecked(s.showTitles());
   showLinks.setChecked(s.showLinks());song.setText(s.song());album.setText(s.album());linkText.setText(s.linkText());logoState();
  }
  void logoState(){logoHint.setText(logo==null?"Логотип не выбран.":"Выбран локальный логотип.");showLogo.setEnabled(logo!=null);}
  Settings values(){
   return new Settings(logo,showLogo.isChecked(),position.getSelectedItemPosition(),scale.getSelectedItemPosition(),
    palette.getSelectedItemPosition(),font.getSelectedItemPosition(),intro.isChecked(),outro.isChecked(),showTitles.isChecked(),
    showLinks.isChecked(),seconds.getSelectedItemPosition()+1,song.getText().toString(),album.getText().toString(),linkText.getText().toString());
  }
  CheckBox check(String label){
   CheckBox b=new CheckBox(body.getContext());b.setText(label);b.setTextColor(MontageUi.INK);
   b.setMinimumHeight(MontageUi.dp(body.getContext(),48));body.addView(b);return b;
  }
  Spinner spinner(String label,String[] items){
   MontageUi.label(body,label,14,MontageUi.SUB);Context c=body.getContext();
   Spinner s=new Spinner(c);s.setContentDescription(label);var adapter=new ArrayAdapter<>(c,android.R.layout.simple_spinner_item,items);
   adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(adapter);
   s.setMinimumHeight(MontageUi.dp(c,48));body.addView(s,new LinearLayout.LayoutParams(-1,-2));return s;
  }
  EditText field(String label,int limit,boolean multi){
   MontageUi.label(body,label,14,MontageUi.SUB);Context c=body.getContext();EditText t=new EditText(c);
   t.setTextColor(Color.WHITE);t.setContentDescription(label);t.setInputType(InputType.TYPE_CLASS_TEXT|(multi?InputType.TYPE_TEXT_FLAG_MULTI_LINE:0));
   t.setMaxLines(multi?4:1);t.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});body.addView(t,new LinearLayout.LayoutParams(-1,-2));return t;
  }
 }
}
