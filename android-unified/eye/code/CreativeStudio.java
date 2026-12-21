package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Arrays;

final class CreativeStudio {
 private static final String[] ASPECT={"9:16","16:9","1:1"};
 private final Home home;
 private final MontageProject project;
 private AlertDialog working;
 private boolean generating;
 CreativeStudio(Home home,MontageProject project){this.home=home;this.project=project;}
 void cancel(){if(working!=null){var d=working;working=null;d.dismiss();}}
 void choose(){
  if(!available())return;
  final Bundle selected=project.save();
  if(selected.getInt("count")==0){project.message("Добавь исходные видео на вкладке «Медиа». Музыку можно выбрать на вкладке «Звук».");return;}
  ArrayList<CreativeStoryboard.Source> media=new ArrayList<>();
  try{
   for(int i=0;i<selected.getInt("count");i++){
    Bundle clip=selected.getBundle("clip."+i);
    boolean locked=clip.getBoolean("sceneLocked");
    int rate=locked?clip.getInt("rate",100):100;
    long ms=MontagePolicy.milliseconds(clip.getString("to"))-MontagePolicy.milliseconds(clip.getString("from"));
    if(!ClipRatePolicy.valid(ms,rate))throw new IllegalArgumentException();
    media.add(new CreativeStoryboard.Source(ClipRatePolicy.duration(ms,rate),rate,locked,
     clip.getString("sceneName",""),clip.getString("sceneNote","")));
   }
  }catch(RuntimeException invalid){project.message("В исходном проекте есть клипы с неверными границами.");return;}
  var modes=CreativeStoryboard.Mode.values();
  ScrollView scroll=new ScrollView(home);
  LinearLayout box=MontageUi.column(home);box.setPadding(project.px(16),project.px(8),project.px(16),project.px(12));scroll.addView(box);
  MontageUi.label(box,"Конструктор использует клипы и музыку открытого проекта. Создаёт отдельный черновик, не меняет исходники.",14,MontageUi.SUB);
  Spinner mode=project.choice(box,"Тип видео",Arrays.stream(modes).map(m->m.label).toArray(String[]::new));
  EditText words=text(box,"Описание, текст песни или сцены по строкам",6000,true);
  EditText duration=text(box,"Длительность, секунды",6,false);
  duration.setText("30");
  Spinner aspect=project.choice(box,"Формат",ASPECT);aspect.setSelection(1);
  Spinner pace=project.choice(box,"Темп",new String[]{"Быстро","Средне","Спокойно"});pace.setSelection(1);
  Spinner options=project.choice(box,"Сколько вариантов сравнить",new String[]{"1 вариант","2 варианта","3 варианта"});
  mode.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
   public void onNothingSelected(android.widget.AdapterView<?> v){}
   public void onItemSelected(android.widget.AdapterView<?> parent,android.view.View item,int pos,long id){aspect.setSelection(modes[pos].aspect-1);}
  });
  TextView info=MontageUi.label(box,"",14,MontageUi.TEAL);
  AlertDialog d=new AlertDialog.Builder(home).setTitle("Creative Studio").setView(scroll).setNegativeButton("Закрыть",null)
   .setPositiveButton("Просмотреть план",null).show();
  working=d;
  d.setOnDismissListener(dialog->{if(working==d)working=null;if(generating&&home.localModel!=null)home.localModel.cancel();generating=false;});
  Button proceed=d.getButton(AlertDialog.BUTTON_POSITIVE);
  if(home.studioModel()!=null&&home.studioModel().isReady()){
   Button ai=MontageUi.button(home,"Создать план с ИИ",true,()->{});
   box.addView(ai,box.indexOfChild(info));
   ai.setOnClickListener(v->{
    if(generating){home.localModel.cancel();return;}
    if(!available()||!home.powerReady())return;
    String brief=words.getText().toString().strip();
    if(brief.isEmpty()){info.setText("Введи тему или вставь текст.");return;}
    if(brief.length()>390)brief=CreativeStoryboard.shorten(brief,390);
    generating=true;proceed.setEnabled(false);words.setEnabled(false);ai.setText("Остановить генерацию");
    info.setText("Локальная модель подбирает сцены…");
    home.localModel.ask("Придумай четыре кратких визуальных сцены для "+modes[mode.getSelectedItemPosition()].label+
     ". Формат: четыре строки без списков и пояснений, до 45 символов на строку. Идея: "+brief,
     (ok,answer)->{
      generating=false;if(!d.isShowing()||!visible())return;
      proceed.setEnabled(true);words.setEnabled(true);ai.setText("Создать план с ИИ");
      if(!ok){info.setText(answer);return;}
      try{words.setText(SceneDraftPolicy.modelLines(answer));info.setText("Проверь или перепиши план перед сохранением.");}
      catch(IllegalArgumentException ex){info.setText(ex.getMessage());}
     });
   });
  }else if(LocalInference.INCLUDED){
   MontageUi.label(box,"Без модели доступен ручной сценарий и шаблоны. Локальная модель настраивается в «ИИ-помощнике».",14,MontageUi.SUB);
  }
  proceed.setOnClickListener(v->{
   if(!available())return;
   try{
    long target=MontagePolicy.milliseconds(duration.getText().toString());
    var type=modes[mode.getSelectedItemPosition()];
    BeatGrid.Grid grid=BeatGrid.decode(selected.getString("beatGrid"));
    if(type==CreativeStoryboard.Mode.VISUALIZER&&selected.getString("music")==null)
     throw new IllegalArgumentException("Для визуализатора сначала выбери музыку на вкладке «Звук».");
    if(type==CreativeStoryboard.Mode.VISUALIZER&&!StudioVisualizer.Settings.restore(selected.getBundle("studioVisualizer")).active())
     throw new IllegalArgumentException("Для визуализатора сначала нажми «Звуковой спектр» на вкладке «Звук».");
    var plans=new ArrayList<CreativeStoryboard.Plan>();
    for(int i=0;i<=options.getSelectedItemPosition();i++)plans.add(CreativeStoryboard.build(media,words.getText().toString(),
       target,aspect.getSelectedItemPosition()+1,pace.getSelectedItemPosition(),i,type,grid,selected.getInt("musicDelay")));
    d.dismiss();review(selected,plans,target);
   }catch(IllegalArgumentException bad){info.setText(bad.getMessage()==null?"Проверь длительность и материал.":bad.getMessage());}
  });
 }
 private EditText text(LinearLayout box,String hint,int max,boolean multiline){
  EditText text=new EditText(home);text.setHint(hint);text.setContentDescription(hint);
  text.setTextColor(MontageUi.INK);text.setHintTextColor(MontageUi.SUB);
  text.setInputType(multiline?InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE:
   InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
  text.setMaxLines(multiline?7:1);text.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});box.addView(text);return text;
 }
 private boolean visible(){return "montage".equals(home.activePanel)&&!home.isFinishing()&&!home.isDestroyed();}
 private boolean available(){return visible()&&!project.loading()&&!project.director.analyzing()&&!home.film.busy&&!home.modelBusy();}
 private void review(Bundle src,List<CreativeStoryboard.Plan> plans,long target){
  if(!available())return;
  ScrollView scroll=new ScrollView(home);LinearLayout box=MontageUi.column(home);
  box.setPadding(project.px(16),project.px(8),project.px(16),project.px(12));scroll.addView(box);
  Spinner select=project.choice(box,"Вариант",plans.stream().map(p->"Вариант "+(p.variant()+1)).toArray(String[]::new));
  TextView detail=MontageUi.label(box,"",14,MontageUi.INK);detail.setTextIsSelectable(true);
  Runnable refresh=()->{
   var plan=plans.get(select.getSelectedItemPosition());
   detail.setText((plan.length()<target?"Доступная длительность: "+MontagePolicy.seconds(plan.length())+" с из "+MontagePolicy.seconds(target)+" с.\n\n":"")+CreativeStoryboard.prompts(plan));
  };
  select.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
   public void onNothingSelected(android.widget.AdapterView<?> v){}
   public void onItemSelected(android.widget.AdapterView<?> a,android.view.View b,int c,long d){refresh.run();}
  });refresh.run();
  AlertDialog d=new AlertDialog.Builder(home).setTitle("Раскадровка").setView(scroll).setNegativeButton("Назад",null)
   .setNeutralButton("Копировать промпты",null).setPositiveButton("Сохранить проект",null).show();
  working=d;d.setOnDismissListener(dialog->{if(working==d)working=null;});
  d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{
   var clipboard=home.getSystemService(ClipboardManager.class);
   if(clipboard!=null){clipboard.setPrimaryClip(ClipData.newPlainText("Раскадровка ANDRIK",CreativeStoryboard.prompts(plans.get(select.getSelectedItemPosition()))));}
  });
  d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   if(!available())return;
   var plan=plans.get(select.getSelectedItemPosition());
   try{
    var entry=project.storeCreativeDraft(draft(src,plan),"Студия · "+plan.mode().label);
    d.dismiss();project.openDirectorDraft(entry.id());project.message("Готов отдельный черновик. Открой предпросмотр проекта.");
   }catch(Exception invalid){detail.setText("Не удалось сохранить черновик. "+(invalid.getMessage()==null?"":invalid.getMessage())+"\n\n"+detail.getText());}
  });
 }
 static Bundle draft(Bundle base,CreativeStoryboard.Plan plan){
  Bundle out=new Bundle(base);int count=base.getInt("count");
  for(int n=0;n<count;n++)out.remove("clip."+n);
  for(int n=0;n<TitleTrackPolicy.CAP;n++)out.remove("title."+n);
  out.putInt("count",plan.pieces().size());out.putInt("selected",0);out.putInt("aspect",plan.aspect());
  out.putInt("transition",0);out.remove("transition130");
  long at=0;int index=0,cap=0;
  int lockedCaptions=0;
  long[] originalStarts=new long[count+1];
  for(int n=0;n<count;n++){
   Bundle c=base.getBundle("clip."+n);
   originalStarts[n+1]=originalStarts[n]+ClipRatePolicy.duration(MontagePolicy.milliseconds(c.getString("to"))
    -MontagePolicy.milliseconds(c.getString("from")),c.getInt("rate",100));
   if(c.getBoolean("sceneLocked"))lockedCaptions+=lockedCues(base,originalStarts[n],originalStarts[n+1],0).size();
  }
  for(var piece:plan.pieces()){
   Bundle clip=new Bundle(base.getBundle("clip."+piece.source()));
   clip.remove("incoming130");
   long ms;
   if(!clip.getBoolean("sceneLocked")){
    long start=MontagePolicy.milliseconds(clip.getString("from")),end=MontagePolicy.milliseconds(clip.getString("to"));
    long from=start+piece.offset(),to=Math.min(end,from+piece.length());
    if(!ClipRatePolicy.valid(to-from,100))throw new IllegalArgumentException("Недостаточная длительность фрагмента.");
    clip.putString("from",MontagePolicy.seconds(from));clip.putString("to",MontagePolicy.seconds(to));
    clip.putInt("rate",100);clip.putString("sceneName",piece.name());clip.putString("sceneNote",piece.note());
    ms=to-from;
   }else{
    ms=ClipRatePolicy.duration(MontagePolicy.milliseconds(clip.getString("to"))-MontagePolicy.milliseconds(clip.getString("from")),clip.getInt("rate",100));
   }
   out.putBundle("clip."+index++,clip);
   if(clip.getBoolean("sceneLocked")){
    var kept=lockedCues(base,originalStarts[piece.source()],originalStarts[piece.source()+1],at);
    for(Bundle cue:kept){if(cap==TitleTrackPolicy.CAP)break;out.putBundle("title."+cap++,cue);}
    lockedCaptions-=kept.size();
   }else if(!piece.caption().isBlank()&&cap+lockedCaptions<TitleTrackPolicy.CAP){
    var cue=TitleTrackPolicy.checked(piece.caption(),at,at+ms,0,MontagePolicy.MAX_MS,piece.motion(),1,1,0,0);
    Bundle title=new Bundle();title.putString("text",cue.text());title.putInt("from",cue.from());title.putInt("to",cue.to());
    title.putInt("position",cue.position());title.putInt("motion",cue.motion());out.putBundle("title."+cap++,title);
   }
   at+=ms;
  }
  if(at>MontagePolicy.MAX_MS)throw new IllegalArgumentException("Длительность выше десяти минут.");
  out.putInt("titleCount",cap);
  return out;
 }
 private static ArrayList<Bundle> lockedCues(Bundle base,long start,long end,long newStart){
  ArrayList<Bundle> cues=new ArrayList<>();
  for(int i=0;i<Math.min(TitleTrackPolicy.CAP,base.getInt("titleCount"));i++){
   Bundle previous=base.getBundle("title."+i);
   if(previous==null)continue;
   long from=Math.max(start,previous.getInt("from")),to=Math.min(end,previous.getInt("to"));
   if(to-from<MontagePolicy.MIN_MS)continue;
   Bundle copy=new Bundle(previous);
   copy.putInt("from",(int)(newStart+from-start));copy.putInt("to",(int)(newStart+to-start));cues.add(copy);
  }
  return cues;
 }
}
