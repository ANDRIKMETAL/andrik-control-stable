package com.andrikmetal.eyelocal;
import android.content.*;
import android.net.Uri;
import android.media.MediaMetadataRetriever;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.graphics.Bitmap;
import android.os.*;
import android.provider.MediaStore;
import android.view.WindowManager;
import android.widget.*;
import android.app.AlertDialog;
import androidx.media3.common.MediaItem;import androidx.media3.common.MimeTypes;
import androidx.media3.common.Effect;
import androidx.media3.effect.Presentation;
import androidx.media3.effect.Crop;
import androidx.media3.effect.FrameDropEffect;
import androidx.media3.effect.Brightness;
import androidx.media3.effect.Contrast;
import androidx.media3.effect.ScaleAndRotateTransformation;
import androidx.media3.transformer.*;
import java.util.*;
import java.io.*;

final class Film {
 final Home ui; Transformer tr; File file; boolean busy,test,ocrOk,audioExport; volatile boolean canceled; final Object publication = new Object(); boolean committed;
 private CrossfadeRender crossfadeRender;
 private String agentOutputName;
 // Only the native agent may reserve its uniquely named output; normal exports are unchanged.
 void renderAgentShort(ShortRecipe recipe,Meta orig,String name,java.util.function.Consumer<Uri> completion){
  if(busy||agentOutputName!=null||name==null||!name.matches("ANDRIK_AGENT_[a-f0-9]{32}[.]mp4"))throw new IllegalStateException("Invalid agent export");
  agentOutputName=name;
  try{renderShort(recipe,orig,completion);}finally{if(!busy)agentOutputName=null;}
 }
 Film(Home u){ui=u;}
 static class Meta{
  int w,h; long ms;boolean audio;String fps; int bitrate;
  Meta(Context ctx,Uri input)throws Exception{
   try(MediaMetadataRetriever m=new MediaMetadataRetriever()){
    m.setDataSource(ctx,input);
    w=Integer.parseInt(m.extractMetadata(18));h=Integer.parseInt(m.extractMetadata(19));
    ms=Long.parseLong(m.extractMetadata(9));
    audio="yes".equalsIgnoreCase(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO));
    int rot=Integer.parseInt(Objects.toString(m.extractMetadata(24),"0"));
    if(rot%180!=0){int t=w;w=h;h=t;}
    fps=m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE);
    try{bitrate=Integer.parseInt(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE));}catch(NumberFormatException ignored){}
    if(w<1||h<1||ms<=0)throw new IOException();
   }
   // Some providers omit HAS_AUDIO even when the file contains playable AAC.
   if(!audio)try{audio=AudioMetadata.read(ctx,input).audioTracks()>0;}
   catch(Exception|LinkageError unsupported){/* Keep a readable silent video usable. */}
  }
  public String toString(){return w+" × "+h+"  ·  "+String.format(Locale.ROOT,"%.2f",ms/1000.)+" с  ·  "+(audio?"со звуком":"без звука")+(fps!=null?" · съёмка "+fps+" fps":"");}
 }
 void open(Uri uri,boolean make,int len){
  if(busy)return;
  ui.msg("Читаю параметры видео…");busy=true;canceled=false;
  new Thread(()->{
   try{
    Meta m=new Meta(ui,uri);String report=make?m.toString():review(uri,m);
    ui.runOnUiThread(()->{
     busy=false;if(canceled||ui.isDestroyed()||ui.isFinishing())return;
     ui.msg(m.toString());if(make)editOptions(uri,m,len,true);
     else {ui.recordTask("Видео проверено");new AlertDialog.Builder(ui).setTitle("ANDRIK VIDEO MASTER").setMessage(report)
       .setPositiveButton("Обработать копию",(d,i)->editOptions(uri,m,len,false))
       .setNegativeButton("Закрыть",null).show();}
    });
   }catch(Exception e){ui.runOnUiThread(()->{busy=false;if(!canceled&&!ui.isDestroyed())ui.msg("Не удалось прочитать видео. Выбери локальный MP4.");});}
  },"eye-video-inspect").start();
 }
 void chooseScene(Uri uri,int seconds){
  final long targetMs=1000L*Math.max(1,Math.min(seconds,ShortsFraming.MAX_SECONDS));
  if(busy)return;
  String warning=ui.powerLimit();
  if(!warning.isEmpty()){
   // Keep the user's selected URI available instead of silently abandoning it.
   new AlertDialog.Builder(ui).setTitle("Подбор по сценам отложен")
    .setMessage(warning+" Можно выбрать отрезок вручную; экспорт будет доступен после снятия ограничения.")
    .setPositiveButton("Выбрать вручную",(d,i)->open(uri,true,seconds))
    .setNegativeButton("Отмена",null).show();
   return;
  }
  final int requested=ui.generation;
  busy=true;canceled=false;committed=false;
  ui.msg("Ищу заметную смену кадра в начале клипа…");
  new Thread(()->{
   try{
    Meta m=new Meta(ui,uri);
    if(m.ms<SceneSelection.MIN_MS)throw new IOException();
    SceneSelection.Choice plan=SceneSampler.analyze(ui,uri,m.ms,targetMs,()->canceled||tooHot());
    ui.runOnUiThread(()->{
     busy=false;
     if(canceled||requested!=ui.generation||!uiAlive())return;
     if(!ui.powerReady())return;
     String from=String.format(Locale.ROOT,"%.1f",plan.from()/1000.);
     String to=String.format(Locale.ROOT,"%.1f",plan.to()/1000.);
     ui.recordTask(plan.transition()?"Подобран старт Shorts":"Переход для Shorts не подтверждён");
     ui.msg("Предложенный фрагмент · "+from+"–"+to+" с");
     new AlertDialog.Builder(ui).setTitle("Shorts по смене кадра")
      .setMessage((plan.transition()?"Нашёл заметную смену изображения около "+from+" с. Точку выбрал по редкой выборке, не по музыке или сюжету.":m.ms<=targetMs?"Исходник не длиннее выбранной длительности. Предлагаю весь клип.":"Уверенной смены нет. Предлагаю начать с нуля.")+
       "\n\nФрагмент: "+from+"–"+to+" с. Автокадрирование 9:16 по композиции: крупный, квадратный или общий план. Если в исходнике есть звук, он попадёт в копию. Исходник не меняется.")
      .setPositiveButton("Собрать копию",(d,i)->{
       if(requested==ui.generation&&uiAlive()&&ui.powerReady())renderAutoShort(uri,m,plan.from(),plan.to(),0,false,null);
      }).setNeutralButton("Выбрать вручную",(d,i)->{
       if(requested==ui.generation&&uiAlive())editOptions(uri,m,seconds,true);
      }).setNegativeButton("Отмена",null).show();
    });
   }catch(java.util.concurrent.CancellationException e){
    ui.runOnUiThread(()->{
     busy=false;
     if(!canceled&&requested==ui.generation&&uiAlive())ui.msg("Поиск прерван из-за нагрева телефона.");
    });
   }catch(Exception|OutOfMemoryError e){
    ui.runOnUiThread(()->{
     busy=false;if(!canceled&&requested==ui.generation&&uiAlive())ui.msg("Не удалось проверить кадры. Выбери начало вручную в «Сделать Shorts».");
    });
   }
  },"eye-scene-sampling").start();
 }
 String review(Uri uri,Meta m){
  return review(uri,m,m.ms,null).description();
 }
 record Review(String description,int frames,int dimWithDetail){}
 StringBuilder trackDetails(Uri uri,Meta m){
  StringBuilder s=new StringBuilder(m.toString());
  if(m.bitrate>0)s.append(String.format(Locale.ROOT," · %.1f Мбит/с",m.bitrate/1000000.));
  MediaExtractor e=new MediaExtractor();
  try{
   e.setDataSource(ui,uri,null);
   Long videoStart=null,audioStart=null;
   for(int i=0;i<e.getTrackCount()&&i<32;i++){
    MediaFormat f=e.getTrackFormat(i);String type=f.getString(MediaFormat.KEY_MIME);
    if(type==null||(!type.startsWith("video/")&&!type.startsWith("audio/")))continue;
    s.append("\n").append(type);
    if(type.startsWith("video/")&&f.containsKey(MediaFormat.KEY_FRAME_RATE)){
     Number rate=f.getNumber(MediaFormat.KEY_FRAME_RATE);if(rate!=null)s.append(" · ").append(rate).append(" fps в дорожке");
    }
    e.selectTrack(i);
    long first=e.getSampleTime();
    if(first>=0){if(type.startsWith("video/")&&videoStart==null)videoStart=first;
     if(type.startsWith("audio/")&&audioStart==null)audioStart=first;}
    e.unselectTrack(i);
   }
   if(videoStart!=null&&audioStart!=null)
    s.append("\nРазница первых меток аудио и видео: ").append((audioStart-videoStart)/1000).append(" мс (не проверка липсинка).");
  }catch(Exception ignored){s.append("\nДетали дорожек недоступны.");}finally{e.release();}
  return s;
 }
 Review review(Uri uri,Meta m,long sampleMs,CancellationSignal cancel){
  StringBuilder s=trackDetails(uri,m);
  ArrayList<String> dark=new ArrayList<>(),light=new ArrayList<>();int frames=0,dim=0;
  try(MediaMetadataRetriever r=new MediaMetadataRetriever()){
   r.setDataSource(ui,uri);
   for(int j=0;j<7&&(cancel==null?!canceled:!cancel.isCanceled());j++){
    long ms=sampleMs*(2*j+1)/14;
    Bitmap frame=r.getScaledFrameAtTime(ms*1000L,MediaMetadataRetriever.OPTION_CLOSEST,96,96);
    if(frame==null)continue;
    try{
     if(frame.getConfig()==Bitmap.Config.HARDWARE){
      Bitmap software=frame.copy(Bitmap.Config.ARGB_8888,false);
      if(software==null)continue;
      frame.recycle();frame=software;
     }
     int[] px=new int[frame.getWidth()*frame.getHeight()];
     frame.getPixels(px,0,frame.getWidth(),0,0,frame.getWidth(),frame.getHeight());
     int black=0,white=0,highlight=0;long sum=0;
     for(int p:px){int y=FilmChecks.luminance(p);sum+=y;if(y<18)black++;if(y>237)white++;if(y>220)highlight++;}
     String mark=String.format(Locale.ROOT,"%.1f",ms/1000.);
     if(black>=px.length*.96)dark.add(mark);
     if(white>=px.length*.96)light.add(mark);
     if(FilmChecks.darkWithDetail(px.length,sum,black,highlight))dim++;
     frames++;
    }finally{if(!frame.isRecycled())frame.recycle();}
   }
  }catch(Exception ignored){}
  s.append("\n\nВыборочная проверка: ").append(frames).append("/7 кадров.");
  if(frames>0){
   s.append("\nПочти чёрные, с: ").append(dark.isEmpty()?"не попались":String.join(", ",dark));
   s.append("\nПочти белые, с: ").append(light.isEmpty()?"не попались":String.join(", ",light));
   s.append("\nНе заменяет просмотр: короткие дефекты могут не попасть в выборку.");
  }
  return new Review(s.toString(),frames,dim);
 }
 /** Immutable recipe tied to the input document, never to the rendered MP4. */
 record ShortRecipe(Uri source,long start,long end,int framing,boolean fit,int color,boolean blur,boolean punch,int panSpeed,int panAmplitude){
  ShortRecipe{panSpeed=ShortsFraming.panSpeed(panSpeed);panAmplitude=ShortsFraming.panAmplitude(panAmplitude);}
  ShortRecipe(Uri source,long start,long end,int framing,boolean fit,int color,boolean blur,boolean punch,int panSpeed){
   this(source,start,end,framing,fit,color,blur,punch,panSpeed,ShortsFraming.PAN_AMPLITUDE_DEFAULT);
  }
  ShortRecipe(Uri source,long start,long end,int framing,boolean fit,int color,boolean blur,boolean punch){
   this(source,start,end,framing,fit,color,blur,punch,ShortsFraming.PAN_SPEED_DEFAULT);
  }
 }
 private ShortRecipe lastShortRecipe;
 private Uri lastShortOutput;
 boolean canRepeatShort(Uri output){
  return output!=null && output.equals(lastShortOutput) && lastShortRecipe!=null && output.equals(ui.last);
 }
 // Called only by the success callback after verifying and publishing a new result.
 void rememberShort(Uri output,ShortRecipe recipe){
  if(output==null||!output.equals(ui.last)||!"media".equals(output.getAuthority())
     ||recipe.source()==null||!"content".equals(recipe.source().getScheme())||output.equals(recipe.source()))return;
  lastShortOutput=output;lastShortRecipe=recipe;
  if(ui.resultPlayer!=null)ui.resultPlayer.refreshRepeat();
 }
 void repeatShort(Uri output){
  if(!canRepeatShort(output)||!uiAlive())return;
  if(busy||ui.reading||ui.modelBusy()){ui.msg("Сначала заверши обработку.");return;}
  final ShortRecipe recipe=lastShortRecipe;
  final int requested=ui.generation;
  busy=true;canceled=false;committed=false;
  ui.msg("Открываю исходный клип с прежними настройками…");
  new Thread(()->{
   Meta m=null;
   try{m=new Meta(ui.getApplicationContext(),recipe.source());}catch(Exception ignored){}
   final Meta current=m;
   ui.runOnUiThread(()->{
    busy=false;
    if(canceled||requested!=ui.generation||!uiAlive()||!canRepeatShort(output))return;
    if(current==null){ui.msg("Исходник недоступен. Выбери его заново в Shorts. Готовый ролик сохранён.");return;}
    editOptions(recipe.source(),current,0,true,recipe);
   });
  },"eye-short-reopen").start();
 }
 void editOptions(Uri uri,Meta m,int len,boolean shorts){
  editOptions(uri,m,len,shorts,null);
 }
 private void editOptions(Uri uri,Meta m,int len,boolean shorts,ShortRecipe previous){
  final int requested=ui.generation;
  LinearLayout l=new LinearLayout(ui);l.setOrientation(1);int pad=Home.px(ui,22);l.setPadding(pad,Home.px(ui,6),pad,Home.px(ui,8));
  l.setFocusableInTouchMode(true);
  String summary=m+"\nИсходник не меняется. Результат сохраню в Movies/ANDRIK.";
  CheckBox fit=new CheckBox(ui);fit.setText("Весь кадр с полями");
  if(shorts)formNote(l,summary);
  TextView powerNote=shorts?formNote(l,""):null;
  if(powerNote!=null){
   powerNote.setTextColor(0xffffb48e);
   powerNote.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
   updateShortsPowerNote(powerNote,ui.powerLimit());
  }
  LinearLayout times=new LinearLayout(ui);
  if(shorts)l.addView(times);
  EditText a=shorts?shortBoundary(times,"Начало",previous==null?"0":MontagePolicy.seconds(previous.start())):null;
  EditText b=shorts?shortBoundary(times,"Конец",MontagePolicy.seconds(previous==null?ShortsRange.initialEnd(m.ms,len):previous.end())):null;
  TextView duration=shorts?formNote(l,""):null;
  Button review=shorts?Home.button(ui,"Проверить отрезок",Home.CARD,()->{
   if(requested!=ui.generation||!uiAlive())return;
   if(busy||ui.reading||ui.modelBusy()){ui.msg("Сначала заверши обработку.");return;}
   String previewWarning=ui.previewPowerLimit();
   if(!previewWarning.isEmpty()){
    updateShortsPowerNote(powerNote,previewWarning);
    Toast.makeText(ui,previewWarning,Toast.LENGTH_LONG).show();
    return;
   }
   updateShortsPowerNote(powerNote,ui.powerLimit());
   try{
    MasterPolicy.Window range=ShortsRange.parse(m.ms,a.getText().toString(),b.getText().toString());
    ui.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(a.getWindowToken(),0);
    a.clearFocus();b.clearFocus();l.requestFocus();
    if(range.end()>Integer.MAX_VALUE){duration.setText("Этот таймкод слишком большой для просмотра.");return;}
    ui.master.previewShortSource(uri,range);
   }catch(IllegalArgumentException ex){duration.setText(ex.getMessage());}
  }):null;
  if(shorts){
   duration.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
   l.addView(review);
   formNote(l,"Проверка показывает исходник. Кадрирование, цвет и размытие применятся при экспорте.");
  }
  Spinner alignment=shorts?choice(l,"Кадрирование",new String[]{"Авто · по композиции","По центру","Левая часть","Правая часть","Панорама ↔"}):null;
  final SeekBar panSpeed=shorts?new SeekBar(ui):null;
  final SeekBar panAmplitude=shorts?new SeekBar(ui):null;
  if(shorts){l.addView(fit);TextView help=new TextView(ui);l.addView(help);
   LinearLayout panControls=new LinearLayout(ui);panControls.setOrientation(LinearLayout.VERTICAL);
   panControls.setVisibility(android.view.View.GONE);
   l.addView(panControls);
   TextView speedLabel=formNote(panControls,"");
   speedLabel.setTextColor(Home.ACCENT);
   panSpeed.setMax(ShortsFraming.PAN_SPEED_MAX-ShortsFraming.PAN_SPEED_MIN);
   panSpeed.setProgress((previous==null?ShortsFraming.PAN_SPEED_DEFAULT:previous.panSpeed())-ShortsFraming.PAN_SPEED_MIN);
   panSpeed.setContentDescription("Скорость панорамы");
   panControls.addView(panSpeed,new LinearLayout.LayoutParams(-1,-2));
   formNote(panControls,"Медленно 0,25×   ·   обычно 1×   ·   быстро 3×");
   Runnable labelSpeed=()->{
    String value=String.format(Locale.ROOT,"%.2f",ShortsFraming.panMultiplier(panSpeed.getProgress()+ShortsFraming.PAN_SPEED_MIN)).replaceAll("0+$","").replaceAll("[.]$","").replace('.',',');
    speedLabel.setText("Скорость панорамы · "+value+"×");
   };
   panSpeed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
    @Override public void onProgressChanged(SeekBar bar,int progress,boolean user){labelSpeed.run();}
    @Override public void onStartTrackingTouch(SeekBar bar){}
    @Override public void onStopTrackingTouch(SeekBar bar){}
   });
   labelSpeed.run();
   TextView amplitudeLabel=formNote(panControls,"");
   amplitudeLabel.setTextColor(Home.ACCENT);
   panAmplitude.setMax(100);
   panAmplitude.setProgress(previous==null?ShortsFraming.PAN_AMPLITUDE_DEFAULT:previous.panAmplitude());
   panAmplitude.setContentDescription("Амплитуда панорамы");
   panControls.addView(panAmplitude,new LinearLayout.LayoutParams(-1,-2));
   formNote(panControls,"0% — центр · 30% — лёгкое скольжение · 100% — до краёв");
   Runnable labelAmplitude=()->amplitudeLabel.setText("Амплитуда панорамы · "+panAmplitude.getProgress()+"%");
   panAmplitude.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
    @Override public void onProgressChanged(SeekBar bar,int progress,boolean user){labelAmplitude.run();}
    @Override public void onStartTrackingTouch(SeekBar bar){}
    @Override public void onStopTrackingTouch(SeekBar bar){}
   });
   labelAmplitude.run();
   final String autoHelp="Авто выбирает крупный, квадратный или общий план по композиции сцены, даже если лиц не видно. Для постоянного широкого плана включи «Весь кадр с полями».";
   help.setText(autoHelp);
   alignment.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
    @Override public void onItemSelected(AdapterView<?> parent,android.view.View v,int pos,long id){
     fit.setVisibility(pos==4?android.view.View.GONE:android.view.View.VISIBLE);
     panControls.setVisibility(pos==4&&ShortsFraming.canPan(m.w,m.h)?android.view.View.VISIBLE:android.view.View.GONE);
     help.setText(pos==4
      ?(ShortsFraming.canPan(m.w,m.h)?"Окно 9:16 плавно скользит влево и вправо от центра. Амплитуда задаёт расстояние, скорость — частоту движения.":"У исходника нет запаса по ширине: сохранится весь кадр без движения.")
      :pos==0?autoHelp:"Фиксированная область кадра без движения.");
    }
    @Override public void onNothingSelected(AdapterView<?> parent){}
   });
  }
  CheckBox punch=new CheckBox(ui);
  if(shorts){
   punch.setText("Автоудар · зум на сильных акцентах");punch.setEnabled(m.audio);
   l.addView(punch);
   formNote(l,m.audio?"Кадр резко приближается на сильном музыкальном акценте и плавно возвращается.":"В клипе нет звуковой дорожки: автоудар недоступен.");
   if(previous!=null){
    alignment.setSelection(previous.framing());fit.setChecked(previous.fit());
    punch.setChecked(previous.punch()&&m.audio);
   }
  }
  Spinner color=choice(l,"Цвет",new String[]{"Без изменений","Слегка светлее","Слегка контрастнее"});
  CheckBox blur=new CheckBox(ui);blur.setText("Размыть левый верхний угол (фиксированная зона)");l.addView(blur);
  if(previous!=null){color.setSelection(previous.color());blur.setChecked(previous.blur());}
  String blurNote="Размытие использует область 19 × 12% исходного кадра; логотипы автоматически не ищет.";
  if(shorts)formNote(l,blurNote);
  ScrollView form=new ScrollView(ui);form.addView(l);
  AlertDialog.Builder builder=new AlertDialog.Builder(ui).setTitle(shorts?"Shorts · 9:16":"Копия без кадрирования")
   .setView(form).setNegativeButton("Отмена",null).setPositiveButton("Собрать",null);
  if(!shorts)builder.setMessage(summary+" "+blurNote);
  AlertDialog dialog=builder.create();dialog.show();
  if(dialog.getWindow()!=null)
   dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
  l.requestFocus();
  Button collect=dialog.getButton(AlertDialog.BUTTON_POSITIVE);
  if(shorts){
   Runnable refresh=()->{
    try{
     var range=ShortsRange.parse(m.ms,a.getText().toString(),b.getText().toString());
     duration.setText("Длительность: "+MontagePolicy.seconds(range.length())+" с");
     duration.setTextColor(Home.ACCENT);collect.setEnabled(true);review.setEnabled(true);
    }catch(IllegalArgumentException ex){
     duration.setText(ex.getMessage());duration.setTextColor(0xffffb48e);
     collect.setEnabled(false);review.setEnabled(false);
    }
   };
   var watcher=new android.text.TextWatcher(){
    public void beforeTextChanged(CharSequence s,int p,int c,int next){}
    public void onTextChanged(CharSequence s,int p,int prev,int c){refresh.run();}
    public void afterTextChanged(android.text.Editable e){}
   };
   a.addTextChangedListener(watcher);b.addTextChangedListener(watcher);refresh.run();
  }
  collect.setOnClickListener(v->{
   if(requested!=ui.generation||!uiAlive()){dialog.dismiss();return;}
   if(busy||ui.reading||ui.modelBusy()){ui.msg("Сначала заверши обработку.");return;}
   long start=0,end=m.ms;
   if(shorts){
    try{
     var range=ShortsRange.parse(m.ms,a.getText().toString(),b.getText().toString());
     start=range.start();end=range.end();
    }catch(IllegalArgumentException ex){duration.setText(ex.getMessage());return;}
   }
   if(!shorts&&(m.ms>600000||m.w>3840||m.h>3840)){ui.msg("Для полной копии выбери видео до 10 минут и 4K.");return;}
   if(!shorts&&color.getSelectedItemPosition()==0&&!blur.isChecked()){ui.msg("Выбери коррекцию цвета или размытие.");return;}
   if(shorts){
    String warning=ui.powerLimit();
    updateShortsPowerNote(powerNote,warning);
    if(!warning.isEmpty()){
     ui.msg(warning);
     Toast.makeText(ui,"Экспорт отложен. "+warning,Toast.LENGTH_LONG).show();
     return; // Stay in the editor: all selections survive until a manual retry.
    }
   }else if(!ui.powerReady())return;
   int position=shorts?alignment.getSelectedItemPosition():0;
   dialog.dismiss();
   if(shorts){
    renderShort(new ShortRecipe(uri,start,end,position,position!=4&&fit.isChecked(),color.getSelectedItemPosition(),
      blur.isChecked(),m.audio&&punch.isChecked(),panSpeed.getProgress()+ShortsFraming.PAN_SPEED_MIN,panAmplitude.getProgress()),m,null);
   }else{
    render(uri,m,start,end,false,false,1,color.getSelectedItemPosition(),blur.isChecked());
   }
  });
 }
 private void updateShortsPowerNote(TextView note,String warning){
  note.setText(warning.isEmpty()?"":"Экспорт отложен. "+warning+" Настройки сохранены в этом окне.");
  note.setVisibility(warning.isEmpty()?android.view.View.GONE:android.view.View.VISIBLE);
 }
 private TextView formNote(LinearLayout box,String text){
  TextView note=new TextView(ui);note.setText(text);note.setPadding(0,Home.px(ui,5),0,Home.px(ui,7));
  box.addView(note);return note;
 }
 private EditText shortBoundary(LinearLayout row,String label,String val){
  LinearLayout col=new LinearLayout(ui);col.setOrientation(LinearLayout.VERTICAL);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(row.getChildCount()>0)lp.setMarginStart(Home.px(ui,10));
  row.addView(col,lp);
  EditText field=num(col,label,"");
  field.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789:,."));
  field.setRawInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
  field.setText(val);field.setSingleLine(true);field.setContentDescription(label+" (секунды или мин:сек)");field.setHint("64 или 1:04");
  return field;
 }
 void openMontage(Uri uri){
  if(busy){ui.msg("Дождись завершения текущего задания или нажми «Стоп».");return;}
  final int requested=ui.generation;
  ui.msg("Читаю параметры видео для монтажного стола…");
  busy=true;canceled=false;committed=false;
  new Thread(()->{
   try{
    Meta orig=new Meta(ui,uri);
    ui.runOnUiThread(()->{
     busy=false;
     if(!canceled&&requested==ui.generation&&uiAlive())montageOptions(uri,orig,requested);
    });
   }catch(Exception e){
    ui.runOnUiThread(()->{
     busy=false;
     if(!canceled&&requested==ui.generation&&uiAlive())ui.msg("Не удалось открыть видео. Выбери читаемый локальный файл, например MP4.");
    });
   }
  },"eye-montage-inspect").start();
 }
 void montageOptions(Uri uri,Meta orig,int requested){
  LinearLayout fields=new LinearLayout(ui);fields.setOrientation(LinearLayout.VERTICAL);
  int pad=Home.px(ui,22);fields.setPadding(pad,Home.px(ui,8),pad,Home.px(ui,12));fields.setFocusableInTouchMode(true);
  TextView info=new TextView(ui);info.setText(orig+"\nИсходник не меняется. Результат появится в Movies/ANDRIK.");fields.addView(info);
  EditText start=num(fields,"Начало, с","0");
  EditText end=num(fields,"Конец, с",MontagePolicy.seconds(orig.ms));
  start.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
  end.setInputType(start.getInputType());
  start.setSingleLine(true);end.setSingleLine(true);
  Spinner aspect=choice(fields,"Формат кадра",new String[]{"Как в исходнике","Вертикальный 9:16","Горизонтальный 16:9"});
  Spinner framing=choice(fields,"Заполнение кадра",new String[]{"Весь кадр · с полями","Заполнить · обрезка по центру"});
  Spinner rotation=choice(fields,"Поворот",new String[]{"Не поворачивать","90° вправо","180°","90° влево"});
  Spinner sound=choice(fields,"Звук",new String[]{"Сохранить звук исходника","Убрать звук из копии"});
  sound.setEnabled(orig.audio);
  Spinner color=choice(fields,"Цвет",new String[]{"Без изменений","Слегка светлее","Слегка контрастнее"});
  Spinner resolution=choice(fields,"Размер экспорта",new String[]{"До 1080p","До 720p"});
  TextView range=new TextView(ui);range.setPadding(0,Home.px(ui,12),0,0);fields.addView(range);
  java.util.function.Supplier<MontagePolicy.Plan> selected=()->MontagePolicy.plan(orig.ms,orig.w,orig.h,
   start.getText().toString(),end.getText().toString(),aspect.getSelectedItemPosition(),
   rotation.getSelectedItemPosition(),sound.getSelectedItemPosition()==1,resolution.getSelectedItemPosition()==0?1080:720,framing.getSelectedItemPosition()==1);
  Runnable refresh=()->{
   framing.setEnabled(aspect.getSelectedItemPosition()!=MontagePolicy.FIT_SOURCE);
   try{MontagePolicy.Plan plan=selected.get();range.setText("Копия: "+MontagePolicy.seconds(plan.end()-plan.start())+" с · "+plan.width()+" × "+plan.height()+(plan.crop()?" · обрезка по центру":""));}
   catch(IllegalArgumentException e){range.setText(e.getMessage());}
  };
  android.text.TextWatcher watch=new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence s,int p,int c,int a){}
   public void onTextChanged(CharSequence s,int p,int b,int c){refresh.run();}
   public void afterTextChanged(android.text.Editable e){}
  };
  start.addTextChangedListener(watch);end.addTextChangedListener(watch);
  AdapterView.OnItemSelectedListener listen=new AdapterView.OnItemSelectedListener(){
   public void onItemSelected(AdapterView<?> parent,android.view.View view,int pos,long id){refresh.run();}
   public void onNothingSelected(AdapterView<?> parent){}
  };
  for(Spinner p:new Spinner[]{aspect,framing,rotation,sound,color,resolution})p.setOnItemSelectedListener(listen);
  ScrollView scroll=new ScrollView(ui);scroll.addView(fields);
  AlertDialog d=new AlertDialog.Builder(ui).setTitle("Монтажный стол")
   .setView(scroll).setNegativeButton("Отмена",null).setPositiveButton("Экспорт копии",null).create();
  d.show();
  if(d.getWindow()!=null)d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
  fields.requestFocus();refresh.run();
  d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   if(requested!=ui.generation||!uiAlive()){d.dismiss();return;}
   if(busy){range.setText("Дождись завершения текущего задания.");return;}
   try{
    MontagePolicy.Plan plan=selected.get();
    if(!ui.powerReady())return;
    if(orig.w>4096||orig.h>4096){range.setText("Для монтажа выбери исходник не больше 4096 пикселей по каждой стороне.");return;}
    render(uri,orig,plan.start(),plan.end(),false,true,1,color.getSelectedItemPosition(),false,null,plan);
    if(busy)d.dismiss();
   }catch(IllegalArgumentException e){range.setText(e.getMessage());}
  });
 }
 Spinner choice(LinearLayout l,String label,String[] vals){
  TextView t=new TextView(ui);t.setText(label);l.addView(t);
  Spinner picker=new Spinner(ui);
  ArrayAdapter<String> adapter=new ArrayAdapter<>(ui,android.R.layout.simple_spinner_item,vals);
  adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);picker.setAdapter(adapter);l.addView(picker);return picker;
 }
 EditText num(LinearLayout l,String label,String val){
  TextView t=new TextView(ui);t.setText(label);l.addView(t);
  EditText e=new EditText(ui);e.setInputType(2);e.setText(val);l.addView(e);return e;
 }
 void run(Uri uri,Meta orig,long start,long end,boolean fit){
  // The self-test deliberately exercises the fixed layout, not the content analyzer.
  renderShort(new ShortRecipe(uri,start,end,fit?0:1,fit,0,false,false),orig,null);
 }
 void render(Uri uri,Meta orig,long start,long end,boolean shorts,boolean fit,int align,int color,boolean blur){
  render(uri,orig,start,end,shorts,fit,align,color,blur,null,null);
 }
 void renderAutoShort(Uri uri,Meta orig,long start,long end,int color,boolean blur,java.util.function.Consumer<Uri> completion){
  renderShort(new ShortRecipe(uri,start,end,0,false,color,blur,false),orig,completion);
 }
 void renderShort(ShortRecipe recipe,Meta orig,java.util.function.Consumer<Uri> completion){
  if(busy||!uiAlive()||!ui.powerReady())return;
  long length=recipe.end()-recipe.start();
  if(recipe.start()<0||recipe.end()>orig.ms||length<350||length>ShortsRange.MAX_MS){ui.msg("Проверь границы отрезка Shorts.");return;}
  boolean auto=recipe.framing()==0&&!recipe.fit()&&ShortsFraming.canPan(orig.w,orig.h);
  boolean punch=recipe.punch()&&orig.audio;
  final int requested=ui.generation;
  java.util.function.Consumer<Uri> done=out->{
   if(requested!=ui.generation||!uiAlive())return;
   rememberShort(out,recipe);
   if(completion!=null)completion.accept(out);
  };
  if(!auto&&!punch){renderPlannedShort(recipe,orig,null,null,done);return;}
  busy=true;canceled=false;committed=false;
  String first=auto?"Анализ композиции":"Поиск музыкальных ударов";
  ui.msg(first+"…");progress(first);
  ui.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  new Thread(()->{
   ShortsAutoFrame.Scan scan=null;Effect beat=null;String error=null;boolean stopped=false;
   java.util.function.BooleanSupplier stop=()->canceled||tooHot();
   try{
    if(auto)scan=ShortsAutoFrame.analyze(ui.getApplicationContext(),recipe.source(),orig,recipe.start(),recipe.end(),stop,percent->{
     if(percent%5==0||percent==100)ui.runOnUiThread(()->{
      if(!canceled&&requested==ui.generation&&uiAlive()&&ui.exportProgress!=null)ui.exportProgress.value(percent);
     });
    });
    if(auto&&(scan==null||scan.found()==0)){
     throw new IOException("Не удалось прочитать кадры для автоподгонки.");
    }
    if(punch){
     ui.runOnUiThread(()->{if(!canceled&&requested==ui.generation&&uiAlive())progress("Поиск музыкальных ударов");});
     var hits=ShortsPunchFrame.analyze(ui.getApplicationContext(),recipe.source(),recipe.start(),recipe.end(),stop);
     if(!hits.isEmpty())beat=new ShortsPunchFrame(hits);
    }
    stopped=stop.getAsBoolean();
   }catch(java.util.concurrent.CancellationException|android.os.OperationCanceledException ex){stopped=true;}
   catch(OutOfMemoryError ex){error="Не хватило памяти для анализа фрагмента. Закрой другие приложения или выбери более короткий отрезок.";}
   catch(Exception ex){error=auto&&(scan==null||scan.found()==0)?"Не удалось прочитать кадры для автоподгонки. Можно выбрать фиксированный кадр.":"Не удалось проанализировать дорожку для автоудара. Попробуй без него.";}
   final String failure=error;final boolean wasStopped=stopped;
   final ShortsAutoFrame.Scan result=scan;final Effect impact=beat;
   ui.runOnUiThread(()->{
    busy=false;ui.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    if(ui.exportProgress!=null)ui.exportProgress.clear();
    if(canceled||requested!=ui.generation||!uiAlive()){agentOutputName=null;return;}
    if(wasStopped||!ui.powerReady()){agentOutputName=null;if(wasStopped)ui.msg("Анализ остановлен. Проверь нагрев телефона.");return;}
    if(failure!=null){boolean agent=agentOutputName!=null;agentOutputName=null;ui.msg(failure);if(!agent)editOptions(recipe.source(),orig,0,true,recipe);return;}
    // A masked player can be a strong subject even with zero face detections.
    Effect framing=result==null?null:new ShortsAutoFrame(result);
    java.util.function.Consumer<Uri> notify=out->{
     done.accept(out);
     if(punch&&impact==null&&uiAlive())Toast.makeText(ui,"Сильных акцентов в этом отрезке не найдено: зум не добавлен.",Toast.LENGTH_LONG).show();
    };
    renderPlannedShort(recipe,orig,framing,impact,notify);
    if(!busy)agentOutputName=null;
   });
  },"eye-short-analysis").start();
 }
 private void renderPlannedShort(ShortRecipe r,Meta m,Effect autoFrame,Effect beat,java.util.function.Consumer<Uri> completion){
  int mode=r.framing();
  Effect frame=mode==4?new ShortsPanFrame(r.end()-r.start(),r.panSpeed(),r.panAmplitude()):autoFrame;
  int align=mode==2?0:mode==3?2:1;
  boolean fit=mode!=4&&(r.fit()||(mode==0&&frame==null));
  render(r.source(),m,r.start(),r.end(),true,fit,align,r.color(),r.blur(),completion,null,frame,beat);
 }
 private void render(Uri uri,Meta orig,long start,long end,boolean shorts,boolean fit,int align,int color,boolean blur,java.util.function.Consumer<Uri> completion,MontagePolicy.Plan montage){
  render(uri,orig,start,end,shorts,fit,align,color,blur,completion,montage,null,null);
 }
 private void render(Uri uri,Meta orig,long start,long end,boolean shorts,boolean fit,int align,int color,boolean blur,java.util.function.Consumer<Uri> completion,MontagePolicy.Plan montage,Effect framing,Effect beat){
  if(busy)return;
  if(tooHot()){if(ui.exportProgress!=null)ui.exportProgress.clear();test=false;ui.msg("Телефон перегрет. Дай ему остыть перед экспортом.");return;}
  if(ui.getCacheDir().getUsableSpace()<400000000L){if(ui.exportProgress!=null)ui.exportProgress.clear();test=false;ui.msg("Освободи хотя бы 400 МБ.");return;}
  file=new File(ui.getCacheDir(),"eye-"+UUID.randomUUID()+".mp4");
  busy=true;canceled=false;committed=false;ui.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);ui.msg("Экспорт MP4… Оставь приложение открытым.");progress("Экспорт MP4");
  try{
   MediaItem.Builder source=new MediaItem.Builder().setUri(uri);
   if(shorts||(montage!=null&&(start!=0||end!=orig.ms)))source.setClippingConfiguration(new MediaItem.ClippingConfiguration.Builder().setStartPositionMs(start).setEndPositionMs(end).build());
   ArrayList<Effect> filters=new ArrayList<>();
   if(blur)filters.add(new CornerBlur());
   if(color==1)filters.add(new Brightness(0.035f));
   if(color==2)filters.add(new Contrast(0.12f));
   if(framing!=null)filters.add(framing);
   else if(shorts){
    if(!fit&&align!=1){
     float[] c=FilmChecks.crop(orig.w,orig.h,align);
     filters.add(new Crop(c[0],c[1],c[2],c[3]));
    }
    filters.add(Presentation.createForWidthAndHeight(1080,1920,fit?Presentation.LAYOUT_SCALE_TO_FIT:Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP));
   }
   // Apply in the portrait canvas after framing. Audio & its timestamps remain unchanged.
   if(beat!=null)filters.add(beat);
   if(montage!=null){
    if(montage.turn()!=0)filters.add(new ScaleAndRotateTransformation.Builder().setRotationDegrees(-90f*montage.turn()).build());
    filters.add(Presentation.createForWidthAndHeight(montage.width(),montage.height(),montage.crop()?Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP:Presentation.LAYOUT_SCALE_TO_FIT));
   }
   final boolean expectAudio=orig.audio&&(montage==null||!montage.mute());
   EditedMediaItem edit=new EditedMediaItem.Builder(source.build()).setRemoveAudio(montage!=null&&montage.mute())
    .setEffects(new Effects(Collections.emptyList(),filters)).build();
   tr=new Transformer.Builder(ui).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC).addListener(new Transformer.Listener(){
    @Override public void onError(Composition c,ExportResult r,ExportException e){if(test)android.util.Log.w("EyeSelfTest","ERR "+e.getCause());else ui.recordTask("Ошибка экспорта");finish("Экспорт остановлен · "+e.getErrorCodeName());}
    @Override public void onCompleted(Composition c,ExportResult r){
     tr=null;ui.msg("Проверяю размер, длительность и звуковую дорожку…");progress("Проверка MP4");
     new Thread(()->publish(orig,end-start,montage!=null?montage.width():shorts?1080:orig.w,montage!=null?montage.height():shorts?1920:orig.h,expectAudio,completion),"eye-video-verify").start();
    }
   }).build();
   tr.start(edit,file.getAbsolutePath());tick();
  }catch(Exception e){finish("Экспорт недоступен для этого видео.");}
 }
 record Clip(Uri uri,long startMs,long endMs,int turn,int color,boolean mute,int gain,int rate,List<ReframePolicy.Key> reframes,
             int videoFx,int fxIntensity,MontageTransitions.Settings incoming,MontageEdgeMotion.Settings edgeMotion,ClipMask.Settings mask){
  Clip(Uri uri,long startMs,long endMs,int turn,int color,boolean mute,int gain,int rate,List<ReframePolicy.Key> reframes,
       int videoFx,int fxIntensity,MontageTransitions.Settings incoming,MontageEdgeMotion.Settings edgeMotion){
   this(uri,startMs,endMs,turn,color,mute,gain,rate,reframes,videoFx,fxIntensity,incoming,edgeMotion,ClipMask.Settings.NONE);
  }
  Clip(Uri uri,long startMs,long endMs,int turn,int color,boolean mute,int gain,int rate,List<ReframePolicy.Key> reframes){
   this(uri,startMs,endMs,turn,color,mute,gain,rate,reframes,0,2,null,MontageEdgeMotion.Settings.NONE);
  }
  Clip{
   if(mask==null)mask=ClipMask.Settings.NONE;
   if(edgeMotion==null)edgeMotion=MontageEdgeMotion.Settings.NONE;
   videoFx=MontageVideoFxPolicy.safeMode(videoFx);
   fxIntensity=MontageVideoFxPolicy.safeIntensity(fxIntensity);
  }
 }
 record TimelineExport(TimelinePolicy.Plan plan,int clipCount,boolean replacement,boolean studioEffect,boolean dipToBlack,int videoBps,int targetFps,FastTrimPolicy.Bounds fastCut){}
 record ExportNumbers(int averageVideoBps,int frames,long durationMs){}
 boolean exportTimeline(List<Clip> sequence,Uri music,int aspect,int quality,boolean crop,boolean dipToBlack,int musicGain,long musicDelay,boolean mixOriginal,int originalGain,List<TitleTrackPolicy.Cue> titles,int bitrateLevel,int fpsChoice,boolean fast){
  return exportTimeline(sequence,music,aspect,quality,crop,dipToBlack,musicGain,musicDelay,mixOriginal,originalGain,titles,bitrateLevel,fpsChoice,fast,StudioAudio.Settings.DEFAULT,BrandKit.Settings.DEFAULT);
 }
 boolean exportTimeline(List<Clip> sequence,Uri music,int aspect,int quality,boolean crop,boolean dipToBlack,int musicGain,long musicDelay,boolean mixOriginal,int originalGain,List<TitleTrackPolicy.Cue> titles,int bitrateLevel,int fpsChoice,boolean fast,StudioAudio.Settings studioAudio){
  return exportTimeline(sequence,music,aspect,quality,crop,dipToBlack,musicGain,musicDelay,mixOriginal,originalGain,titles,bitrateLevel,fpsChoice,fast,studioAudio,BrandKit.Settings.DEFAULT);
 }
 boolean exportTimeline(List<Clip> sequence,Uri music,int aspect,int quality,boolean crop,boolean dipToBlack,int musicGain,long musicDelay,boolean mixOriginal,int originalGain,List<TitleTrackPolicy.Cue> titles,int bitrateLevel,int fpsChoice,boolean fast,StudioAudio.Settings studioAudio,BrandKit.Settings brand){
  return exportTimeline(sequence,music,aspect,quality,crop,dipToBlack,musicGain,musicDelay,mixOriginal,originalGain,titles,bitrateLevel,fpsChoice,fast,studioAudio,brand,StudioVisualizer.Settings.DEFAULT);
 }
 boolean exportTimeline(List<Clip> sequence,Uri music,int aspect,int quality,boolean crop,boolean dipToBlack,int musicGain,long musicDelay,boolean mixOriginal,int originalGain,List<TitleTrackPolicy.Cue> titles,int bitrateLevel,int fpsChoice,boolean fast,StudioAudio.Settings studioAudio,BrandKit.Settings brand,StudioVisualizer.Settings visualizer){
  return exportTimeline(sequence,music,aspect,quality,crop,dipToBlack,musicGain,musicDelay,mixOriginal,originalGain,titles,bitrateLevel,fpsChoice,fast,studioAudio,brand,visualizer,List.of(),List.of());
 }
 boolean exportTimeline(List<Clip> sequence,Uri music,int aspect,int quality,boolean crop,boolean dipToBlack,int musicGain,long musicDelay,boolean mixOriginal,int originalGain,List<TitleTrackPolicy.Cue> titles,int bitrateLevel,int fpsChoice,boolean fast,StudioAudio.Settings studioAudio,BrandKit.Settings brand,StudioVisualizer.Settings visualizer,List<AudioCutTrack.Span> musicCuts,List<ExtraAudioTracks.Track> additionalAudio){
  return exportTimeline(sequence,music,aspect,quality,crop,dipToBlack,musicGain,musicDelay,mixOriginal,originalGain,titles,bitrateLevel,fpsChoice,fast,studioAudio,brand,visualizer,musicCuts,additionalAudio,null);
 }
 boolean exportTimeline(List<Clip> sequence,Uri music,int aspect,int quality,boolean crop,boolean dipToBlack,int musicGain,long musicDelay,boolean mixOriginal,int originalGain,List<TitleTrackPolicy.Cue> titles,int bitrateLevel,int fpsChoice,boolean fast,StudioAudio.Settings studioAudio,BrandKit.Settings brand,StudioVisualizer.Settings visualizer,List<AudioCutTrack.Span> musicCuts,List<ExtraAudioTracks.Track> additionalAudio,MontageTransitions.Settings projectTransition){
  return exportTimeline(sequence,music,aspect,quality,crop,dipToBlack,musicGain,musicDelay,mixOriginal,originalGain,titles,bitrateLevel,fpsChoice,fast,studioAudio,brand,visualizer,musicCuts,additionalAudio,projectTransition,MontagePunch.Plan.NONE);
 }
 boolean exportTimeline(List<Clip> sequence,Uri music,int aspect,int quality,boolean crop,boolean dipToBlack,int musicGain,long musicDelay,boolean mixOriginal,int originalGain,List<TitleTrackPolicy.Cue> titles,int bitrateLevel,int fpsChoice,boolean fast,StudioAudio.Settings studioAudio,BrandKit.Settings brand,StudioVisualizer.Settings visualizer,List<AudioCutTrack.Span> musicCuts,List<ExtraAudioTracks.Track> additionalAudio,MontageTransitions.Settings projectTransition,MontagePunch.Plan punch){
  List<AudioCutTrack.Span> cuts=List.copyOf(musicCuts);
  List<ExtraAudioTracks.Track> tracks=ExtraAudioTracks.validate(additionalAudio);
  if(busy){ui.msg("Дождись завершения текущего задания или нажми «Стоп».");return false;}
  if(!ui.powerReady())return false;
  if(sequence==null||sequence.isEmpty()||sequence.size()>TimelinePolicy.MAX_CLIPS){
   ui.msg("Добавь от одного до "+TimelinePolicy.MAX_CLIPS+" клипов.");return false;
  }
  if(ui.getCacheDir().getUsableSpace()<400_000_000L){ui.msg("Освободи хотя бы 400 МБ для монтажа.");return false;}
  ArrayList<Clip> clips=new ArrayList<>(sequence);
  if(dipToBlack&&clips.size()>1&&clips.stream().anyMatch(c->c!=null&&c.rate()!=100)){ui.msg("Для клипов с другой скоростью выбери «Обычная склейка».");return false;}
  for(Clip c:clips)if(c==null||!documentUri(c.uri())){ui.msg("Добавь видео через системный выбор файлов.");return false;}
  if(music!=null&&!documentUri(music)){ui.msg("Добавь музыку через системный выбор файлов.");return false;}
  final List<TitleTrackPolicy.Cue> captions=List.copyOf(titles);
  final int requested=ui.generation;
  busy=true;canceled=false;committed=false;
  ui.msg("Монтажный стол · проверяю файлы проекта…");progress("Проверка клипов проекта");
  new Thread(()->{
   try{
    ArrayList<Meta> metas=new ArrayList<>();
    ArrayList<TimelinePolicy.Input> edits=new ArrayList<>();
    for(int i=0;i<clips.size();i++){
     if(canceled)throw new InterruptedIOException();
     Clip c=clips.get(i);
     final Meta m;
     try{m=new Meta(ui,c.uri());}catch(Exception e){throw new IOException("Не удалось прочитать клип "+(i+1)+". Выбери его снова.");}
     metas.add(m);
     edits.add(new TimelinePolicy.Input(m.ms,c.startMs(),c.endMs(),m.w,m.h,c.turn(),c.color(),m.audio&&!c.mute(),c.rate()));
    }
    boolean hasMusic=music!=null;
    boolean keepOriginal=!hasMusic||mixOriginal;
    long musicUs=0;
    if(hasMusic){
     final AudioMetadata track;
     try{track=AudioMetadata.read(ui,music);}catch(Exception e){throw new IOException("Не удалось прочитать выбранную музыку.");}
     if(track.audioTracks()!=1||!track.sample())throw new IOException("Выбери музыку с одной читаемой аудиодорожкой.");
     musicUs=track.lengthUs();
    }
    var schedule=MontageDecor.crossfade(clips,projectTransition);
    MontageDecor.checkCrossfade(clips,schedule);
    TimelinePolicy.Plan basePlan=schedule.adjust(TimelinePolicy.plan(edits,aspect,quality,hasMusic,musicUs),hasMusic,musicUs);
    StudioAudio.EffectInput effect=StudioAudio.inspect(ui,studioAudio.effect(),basePlan.durationMs());
    List<ExtraAudioTracks.Input> extra=ExtraAudioTracks.inspect(ui.getApplicationContext(),tracks,basePlan.durationMs());
    TimelinePolicy.Plan plan=effect==null&&extra.isEmpty()?basePlan:new TimelinePolicy.Plan(basePlan.durationMs(),basePlan.width(),basePlan.height(),
     true,true,basePlan.loopMusic(),basePlan.musicEndMs());
    int videoBps=ExportTuning.videoBps(quality,bitrateLevel);
    int targetFps=ExportTuning.targetFps(fpsChoice);
    long estimate=ExportTuning.estimatedBytes(plan.durationMs(),videoBps,plan.expectedAudio());
    if(estimate>0&&ui.getCacheDir().getUsableSpace()<2*estimate+50_000_000L)
     throw new IOException("Недостаточно места для экспорта и копии. Освободи место или снизь битрейт.");
    FastTrimPolicy.Bounds fastCut=null;
    if(fast){
     if(clips.size()!=1)throw new IOException("Обрезка без перекодирования доступна для одного MP4.");
     Clip c=clips.get(0);Meta m=metas.get(0);
     if(!FastTrimPolicy.plain(aspect==MontagePolicy.FIT_SOURCE,plan.width()==m.w&&plan.height()==m.h,
      c.rate(),c.turn(),c.color(),c.mute(),c.gain(),originalGain,
      hasMusic||!punch.hits().isEmpty()||c.mask().active()||c.videoFx()!=0||c.edgeMotion().active()||!tracks.isEmpty()||effect!=null||brand.enabled()||visualizer.rendering()||!captions.isEmpty()||!c.reframes().isEmpty(),videoBps!=0||targetFps!=0))
      throw new IOException("Без перекодирования можно только обрезать один MP4 без смены формата, качества, звука, титров и эффектов. Иначе выбери обычный экспорт.");
     try{fastCut=FastTrim.inspect(ui,c.uri(),m,c.startMs(),c.endMs());}
     catch(IOException|IllegalArgumentException ex){throw ex;}
     catch(Exception ex){throw new IOException("Не удалось проверить ключевые кадры MP4. Используй обычный экспорт.");}
    }
    final FastTrimPolicy.Bounds validatedCut=fastCut;
    long delay=hasMusic?TimelineDragPolicy.offset(plan.durationMs(),musicDelay):0;
    long sourceMusicUs=musicUs;
    int peak=0;boolean someOriginal=false,allOriginal=true;
    for(int i=0;i<clips.size();i++){
     boolean present=keepOriginal&&metas.get(i).audio&&!clips.get(i).mute();
     someOriginal|=present;allOriginal&=present;
     if(present)peak=Math.max(peak,clips.get(i).gain());
    }
    boolean fillOriginalGaps=someOriginal&&!allOriginal;
    ExtraAudioTracks.Levels levels=ExtraAudioTracks.levels(StudioAudioPolicy.mix(hasMusic,mixOriginal,peak,originalGain,musicGain,
     effect==null?0:effect.cue().gain()),peak,extra);
    StudioAudioPolicy.Mix mix=levels.base();
    if(hasMusic&&!cuts.isEmpty())AudioCutTrack.validate(cuts,sourceMusicUs/1000);
    else if(hasMusic&&(delay>0||studioAudio.fades()))TimelineDragPolicy.musicPieces(plan.durationMs(),delay,musicUs);
    Effects visuals=validatedCut==null?MontageDecor.withTransitions(BrandOverlay.append(ui.getApplicationContext(),
     StudioVisualizer.withEffects(ReframeEffect.withTitles(clips,captions,schedule,punch),visualizer,plan.durationMs()),brand,plan.durationMs()),clips,projectTransition,schedule):null;
    ui.runOnUiThread(()->{
     if(canceled||requested!=ui.generation||!uiAlive()){finish("Монтаж остановлен");return;}
     if(!ui.powerReady()){finish("Экспорт отложен: проверь заряд и температуру телефона.");return;}
     TimelineExport job=new TimelineExport(plan,clips.size(),hasMusic,effect!=null||!extra.isEmpty(),dipToBlack&&clips.size()>1,videoBps,targetFps,validatedCut);
     if(validatedCut!=null)startFastTrim(clips.get(0),metas.get(0),job);
     else{
      boolean fitCrop=aspect!=MontagePolicy.FIT_SOURCE&&crop;
      Runnable render=()->startTimeline(clips,metas,music,fitCrop,mix.soundtrack(),fillOriginalGaps,delay,sourceMusicUs,
       studioAudio,effect,mix.effectGain(),visuals,job,cuts,extra,levels.gains());
      if(!schedule.active())render.run();
      else{
       ui.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
       crossfadeRender=new CrossfadeRender(ui,clips,metas,schedule,mix.soundtrack(),fitCrop,plan.width(),plan.height(),
        ()->busy&&!canceled&&requested==ui.generation&&uiAlive()&&!tooHot(),
        n->{String phase="Готовлю наплыв "+n+" / "+schedule.joins().size();ui.msg(phase);progress(phase);},
        render,this::finish);
       crossfadeRender.start();
      }
     }
    });
   }catch(IOException|IllegalArgumentException e){
    ui.runOnUiThread(()->finish(canceled?"Монтаж остановлен":e.getMessage()));
   }catch(RuntimeException e){
    ui.runOnUiThread(()->finish(canceled?"Монтаж остановлен":"Не удалось проверить файлы проекта."));
   }
  },"eye-timeline-inspect").start();
  return true;
 }
 private static boolean documentUri(Uri uri){return uri!=null&&"content".equals(uri.getScheme());}
 private static long spanUs(Clip c){return ClipRatePolicy.duration(c.endMs()-c.startMs(),c.rate())*1000;}
 private void startFastTrim(Clip clip,Meta meta,TimelineExport project){
  file=new File(ui.getCacheDir(),"eye-fast-trim-"+UUID.randomUUID()+".mp4");
  final File job=file;
  ui.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  ui.msg("Быстрая обрезка MP4…");progress("Копирование дорожек");
  try{
   var media=new EditedMediaItem.Builder(FastTrim.edit(clip.uri(),project.fastCut())).build();
   var sequence=new EditedMediaItemSequence.Builder(List.of(media)).build();
   var composition=new Composition.Builder(List.of(sequence)).setTransmuxVideo(true).setTransmuxAudio(true).build();
   tr=new Transformer.Builder(ui).addListener(new Transformer.Listener(){
    @Override public void onError(Composition c,ExportResult r,ExportException e){
     if(file==job&&busy)finish(canceled?"Монтаж остановлен":"Обрезка без перекодирования недоступна для этого файла. Используй обычный экспорт.");
    }
    @Override public void onCompleted(Composition c,ExportResult r){
     if(file!=job||!busy)return;
     if(canceled||!FastTrim.copied(r,meta.audio)){
      finish(canceled?"Монтаж остановлен":"Копирование дорожек не подтвердилось. Файл не сохранён. Используй обычный экспорт.");return;
     }
     tr=null;ui.msg("Проверяю границы и дорожки…");progress("Проверка MP4");
     ExportNumbers numbers=new ExportNumbers(r.averageVideoBitrate,r.videoFrameCount,r.durationMs);
     new Thread(()->publish(meta,project.plan().durationMs(),meta.w,meta.h,meta.audio,null,project,numbers),"eye-fast-trim-verify").start();
    }
   }).build();
   tr.start(composition,job.getAbsolutePath());tick();
  }catch(Exception e){finish("Не удалось запустить копирование MP4. Используй обычный экспорт.");}
 }
 private void startTimeline(List<Clip> clips,List<Meta> metas,Uri music,boolean crop,TimelineMixPolicy.Plan mix,boolean fillOriginalGaps,
                            long delay,long musicUs,StudioAudio.Settings studioAudio,
                            StudioAudio.EffectInput effect,int effectGain,Effects titleEffects,TimelineExport project,List<AudioCutTrack.Span> musicCuts,List<ExtraAudioTracks.Input> extra,List<Integer> extraGains){
  TimelinePolicy.Plan plan=project.plan();
  file=new File(ui.getCacheDir(),"eye-montage-"+UUID.randomUUID()+".mp4");
  final File job=file;
  ui.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  ui.msg("Экспорт проекта MP4… Оставь приложение открытым.");progress("Монтаж проекта");
  try{
   ArrayList<EditedMediaItem> items=new ArrayList<>();
   long clipStartUs=0;
   if(crossfadeRender!=null)items.addAll(crossfadeRender.items(false));
   else for(int i=0;i<clips.size();i++){
    Clip c=clips.get(i);Meta m=metas.get(i);
    MediaItem.Builder source=new MediaItem.Builder().setUri(c.uri());
    if(project.dipToBlack()||c.startMs()!=0||c.endMs()!=m.ms){
     source.setClippingConfiguration(new MediaItem.ClippingConfiguration.Builder()
      .setStartPositionMs(c.startMs()).setEndPositionMs(c.endMs()).build());
    }
    ArrayList<Effect> filters=new ArrayList<>();
    if(c.turn()!=0)filters.add(new ScaleAndRotateTransformation.Builder().setRotationDegrees(-90f*c.turn()).build());
    SceneGradeAndroid.append(filters,c.color());
    filters.add(Presentation.createForWidthAndHeight(plan.width(),plan.height(),
     crop?Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP:Presentation.LAYOUT_SCALE_TO_FIT));
    filters.addAll(MontageVideoFx.effects(c.videoFx(),c.fxIntensity()));
    ClipMask.append(filters,c.mask());
    if(project.dipToBlack()){
     long fadeIn=i==0?0:TimelinePolicy.fadeUs(spanUs(clips.get(i-1)),spanUs(c));
     long fadeOut=i==clips.size()-1?0:TimelinePolicy.fadeUs(spanUs(c),spanUs(clips.get(i+1)));
     filters.add(new DipToBlack(clipStartUs,spanUs(c),fadeIn,fadeOut));
    }
    clipStartUs+=spanUs(c);
    boolean removeAudio=!mix.keepClips()||c.mute();
    items.add(new EditedMediaItem.Builder(source.build()).setRemoveAudio(removeAudio)
     .setEffects(ClipRateEffects.of(c.rate(),!removeAudio&&m.audio,false,mix.clip(c.gain()),filters)).build());
   }
   ArrayList<EditedMediaItemSequence> sequences=new ArrayList<>();
   sequences.add(new EditedMediaItemSequence.Builder(items).build());
   if(music!=null&&!musicCuts.isEmpty()){
    sequences.add(AudioCutComposition.music(music,musicUs,plan.durationMs(),delay,mix.musicGain(),studioAudio,musicCuts,null,null));
   }else if(music!=null&&(delay>0||studioAudio.fades())){
    sequences.add(StudioAudio.music(music,musicUs,plan.durationMs(),delay,mix.musicGain(),studioAudio,null));
   }else if(project.replacement()){
    MediaItem.Builder source=new MediaItem.Builder().setUri(music);
    if(plan.musicEndMs()>0)source.setClippingConfiguration(new MediaItem.ClippingConfiguration.Builder().setEndPositionMs(plan.musicEndMs()).build());
    EditedMediaItem soundtrack=new EditedMediaItem.Builder(source.build()).setRemoveVideo(true)
     .setEffects(new Effects(MontageGain.processors(mix.musicGain()),Collections.emptyList())).build();
    sequences.add(new EditedMediaItemSequence.Builder(soundtrack).setIsLooping(plan.loopMusic()).build());
   }
   if(effect!=null)sequences.add(StudioAudio.effect(effect,effectGain,null));
   ExtraAudioTracks.appendExport(sequences,extra,plan.durationMs(),extraGains);
   ArrayList<Effect> outputEffects=new ArrayList<>(titleEffects.videoEffects);
   if(project.targetFps()>0)outputEffects.add(FrameDropEffect.createDefaultFrameDropEffect(project.targetFps()));
   Composition composition=new Composition.Builder(sequences)
    .setEffects(new Effects(titleEffects.audioProcessors,outputEffects)).setTransmuxAudio(false).setTransmuxVideo(false).experimentalSetForceAudioTrack(plan.fillAudioGaps()||fillOriginalGaps||delay>0||!musicCuts.isEmpty()).build();
   Transformer.Builder builder=new Transformer.Builder(ui).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC);
   if(project.videoBps()>0)builder.setEncoderFactory(new DefaultEncoderFactory.Builder(ui)
    .setRequestedVideoEncoderSettings(new VideoEncoderSettings.Builder().setBitrate(project.videoBps()).build()).build());
   tr=builder.addListener(new Transformer.Listener(){
     @Override public void onError(Composition c,ExportResult r,ExportException e){
      if(file!=job||!busy)return;
      if(!canceled&&uiAlive())ui.recordTask("Ошибка экспорта монтажа");
      finish(canceled?"Монтаж остановлен":"Экспорт проекта не удался · "+e.getErrorCodeName()+". Исходники не изменены.");
     }
     @Override public void onCompleted(Composition c,ExportResult r){
      if(file!=job||!busy)return;
      tr=null;ui.msg("Проверяю видео и звук проекта…");progress("Проверка видео и звука");
      ExportNumbers numbers=new ExportNumbers(r.averageVideoBitrate,r.videoFrameCount,r.durationMs);
      new Thread(()->publish(metas.get(0),plan.durationMs(),plan.width(),plan.height(),plan.expectedAudio(),null,project,numbers),
       "eye-timeline-verify").start();
     }
    }).build();
   tr.start(composition,job.getAbsolutePath());tick();
  }catch(Exception e){finish("Экспорт недоступен для этого проекта. Исходники не изменены.");}
 }
 /** Video Master copies; filters and A/V retiming stay outside the montage workflow. */
 boolean exportMaster(Uri uri,Meta m,MasterPolicy.Region region,MasterPolicy.Window colorWhen,int look,long shift,boolean hq,java.util.function.Consumer<Uri> completion){
  if(busy){ui.msg("Дождись завершения текущего задания.");return false;}
  if(!ui.powerReady())return false;
  if(m.ms>MasterPolicy.MAX_MS||m.w>4096||m.h>4096){ui.msg("Выбери видео до 10 минут и 4096 пикселей по каждой стороне.");return false;}
  if(ui.getCacheDir().getUsableSpace()<400_000_000L){ui.msg("Освободи хотя бы 400 МБ.");return false;}
  long expected=m.ms;
  ArrayList<EditedMediaItemSequence> sequences=new ArrayList<>();
  try{
   if(shift!=0){
    if(!m.audio){ui.msg("Для сдвига нужна звуковая дорожка.");return false;}
    MasterPolicy.Tracks tracks=MasterPolicy.sync(m.ms,shift);
    expected=tracks.video().length();
    EditedMediaItem video=new EditedMediaItem.Builder(masterItem(uri,tracks.video())).setRemoveAudio(true).build();
    EditedMediaItem audio=new EditedMediaItem.Builder(masterItem(uri,tracks.audio())).setRemoveVideo(true).build();
    sequences.add(new EditedMediaItemSequence.Builder(Collections.singletonList(video)).build());
    sequences.add(new EditedMediaItemSequence.Builder(Collections.singletonList(audio)).build());
   }else{
    Effect effect=new MasterEffect(region,colorWhen,look);
    EditedMediaItem source=new EditedMediaItem.Builder(MediaItem.fromUri(uri))
     .setEffects(new Effects(Collections.emptyList(),Collections.singletonList(effect))).build();
    sequences.add(new EditedMediaItemSequence.Builder(Collections.singletonList(source)).build());
   }
  }catch(IllegalArgumentException e){ui.msg(e.getMessage());return false;}
  final long length=expected;
  file=new File(ui.getCacheDir(),"eye-master-"+UUID.randomUUID()+".mp4");
  final File job=file;
  busy=true;canceled=false;committed=false;
  ui.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  ui.msg("Video Master · экспорт копии MP4…");progress("Экспорт Video Master");
  try{
   Transformer.Builder builder=new Transformer.Builder(ui).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC);
   if(hq)builder.setEncoderFactory(new DefaultEncoderFactory.Builder(ui)
    .setRequestedVideoEncoderSettings(new VideoEncoderSettings.Builder().setBitrate(MasterPolicy.hqBitrate(m.w,m.h,m.bitrate)).build()).setEnableFallback(false).build());
   tr=builder.addListener(new Transformer.Listener(){
    @Override public void onError(Composition c,ExportResult r,ExportException e){
     if(file==job&&busy){if(!canceled&&uiAlive())ui.recordTask("Ошибка Video Master");finish(canceled?"Экспорт остановлен":"Отмена экспорта Video Master · "+e.getErrorCodeName()+". Исходник не изменён.");}
    }
    @Override public void onCompleted(Composition c,ExportResult r){
     if(file!=job||!busy)return;
     tr=null;ui.msg("Проверяю копию Video Master…");progress("Проверка MP4");
     new Thread(()->publish(m,length,m.w,m.h,m.audio,completion),"eye-master-verify").start();
    }
   }).build();
   tr.start(new Composition.Builder(sequences).setTransmuxVideo(false).setTransmuxAudio(false).build(),job.getAbsolutePath());tick();
   return true;
  }catch(Exception e){finish("Video Master не смог открыть этот файл или параметры кодирования.");return false;}
 }
 private static MediaItem masterItem(Uri uri,MasterPolicy.Window window){
  return new MediaItem.Builder().setUri(uri).setClippingConfiguration(new MediaItem.ClippingConfiguration.Builder()
   .setStartPositionMs(window.start()).setEndPositionMs(window.end()).build()).build();
 }
 void tick(){
  if(tr==null||!busy)return;
  if(tooHot()){stop();ui.msg("Экспорт остановлен: телефон перегрет.");return;}
  ProgressHolder p=new ProgressHolder();
  if(tr.getProgress(p)==Transformer.PROGRESS_STATE_AVAILABLE&&ui.exportProgress!=null)ui.exportProgress.value(p.progress);
  Transformer current=tr;
  ui.list.postDelayed(()->{if(tr==current)tick();},700);
 }
 void audioOnly(Uri uri){
  if(busy||!ui.powerReady())return;
  if(ui.getCacheDir().getUsableSpace()<100_000_000L){ui.msg("Освободи хотя бы 100 МБ для копии звука.");return;}
  file=new File(ui.getCacheDir(),"eye-audio-"+UUID.randomUUID()+".m4a");
  busy=true;canceled=false;committed=false;audioExport=true;
  ui.msg("Проверяю звуковую дорожку…");
  new Thread(()->{
   try{
    AudioMetadata m=AudioMetadata.read(ui,uri);
    ui.runOnUiThread(()->{
     if(canceled||!uiAlive()){finish("Извлечение звука остановлено");return;}
     if(!AudioOutputChecks.eligibleInput(m.audioTracks(),m.sample(),m.lengthUs())){
      ui.recordTask("Звук не извлечён");
      finish(m.audioTracks()>1?"В файле несколько аудиодорожек. Выбери видео с одной.":"Нужна читаемая звуковая дорожка длительностью от 0,35 с до 10 минут.");return;
     }
     if(!ui.powerReady()){finish("Извлечение звука приостановлено: проверь заряд и температуру.");return;}
     startAudio(uri,m);
    });
   }catch(Exception e){ui.runOnUiThread(()->{
    if(!canceled&&uiAlive())ui.recordTask("Звук не извлечён");
    finish(canceled?"Извлечение звука остановлено":"Не удалось прочитать звуковую дорожку.");
   });}
  },"eye-audio-inspect").start();
 }
 void startAudio(Uri uri,AudioMetadata m){
  File job=file;
  ui.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  ui.msg("Извлекаю звук в M4A…");progress("Экспорт звука");
  try{
   EditedMediaItem audio=new EditedMediaItem.Builder(MediaItem.fromUri(uri)).setRemoveVideo(true).build();
   tr=new Transformer.Builder(ui).setAudioMimeType(MimeTypes.AUDIO_AAC).addListener(new Transformer.Listener(){
    @Override public void onError(Composition c,ExportResult r,ExportException e){
     if(file!=job||!busy)return;
     if(!canceled&&uiAlive())ui.recordTask("Звук не извлечён");
     finish(canceled?"Извлечение звука остановлено":"Экспорт M4A не удался · "+e.getErrorCodeName());
    }
    @Override public void onCompleted(Composition c,ExportResult r){
     if(file!=job||!busy)return;
     tr=null;ui.msg("Проверяю AAC и длину звука…");progress("Проверка звука");
     new Thread(()->publishAudio(job,m.lengthUs()),"eye-audio-verify").start();
    }
   }).build();
   tr.start(audio,file.getAbsolutePath());tick();
  }catch(Exception e){
   if(uiAlive())ui.recordTask("Звук не извлечён");
   finish("Кодирование M4A недоступно для этого видео.");
  }
 }
 void publishAudio(File job,long expected){
  ContentResolver cr=ui.getContentResolver();Uri dst=null;
  try{
   AudioMetadata out=AudioMetadata.read(ui,Uri.fromFile(job));
   if(canceled||!AudioOutputChecks.matches(expected,out.lengthUs(),out.tracks(),out.audioTracks(),out.mime(),out.sample()))throw new IOException();
   progressOnMain("Сохранение звука");
   String name="ANDRIK_AUDIO_"+System.currentTimeMillis()+"_"+UUID.randomUUID().toString().substring(0,8)+".m4a";
   ContentValues v=new ContentValues();
   v.put(MediaStore.MediaColumns.DISPLAY_NAME,name);v.put(MediaStore.MediaColumns.RELATIVE_PATH,"Music/ANDRIK");
   v.put(MediaStore.MediaColumns.MIME_TYPE,"audio/mp4");v.put(MediaStore.MediaColumns.IS_PENDING,1);
   dst=cr.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),v);if(dst==null)throw new IOException();
   try(InputStream in=new FileInputStream(job);OutputStream copy=cr.openOutputStream(dst)){
    if(copy==null)throw new IOException();
    byte[] b=new byte[128*1024];long n=0;int len;
    while((len=in.read(b))!=-1){if(canceled)throw new IOException();copy.write(b,0,len);n+=len;}
    if(n!=job.length())throw new IOException();
   }
   AudioMetadata saved=AudioMetadata.read(ui,dst);
   if(!AudioOutputChecks.matches(expected,saved.lengthUs(),saved.tracks(),saved.audioTracks(),saved.mime(),saved.sample()))throw new IOException();
   synchronized(publication){
    if(canceled)throw new IOException();
    v.clear();v.put(MediaStore.MediaColumns.IS_PENDING,0);if(cr.update(dst,v,null,null)!=1)throw new IOException();
    committed=true;
   }
   Uri result=dst;
   ui.runOnUiThread(()->{
    if(uiAlive()){ui.lastAudio=result;ui.recordTask("Звук M4A сохранён");}
    finish("Звук сохранён ✓ Music/ANDRIK/"+name+"\nAAC · аудио без видео · "+String.format(Locale.ROOT,"%.2f",out.lengthUs()/1_000_000.)+" с.\nИсходник не изменён.");
   });
  }catch(Exception e){
   if(dst!=null)try{cr.delete(dst,null,null);}catch(Exception ignored){}
   ui.runOnUiThread(()->{
    if(!canceled&&uiAlive())ui.recordTask("Звук не извлечён");
    finish(canceled?"Извлечение звука остановлено":"Проверка или сохранение M4A не прошли. Исходник не изменён.");
   });
  }
 }
 boolean tooHot(){
  PowerManager pm=ui.getSystemService(PowerManager.class);
  return pm!=null&&pm.getCurrentThermalStatus()>=PowerManager.THERMAL_STATUS_SEVERE;
 }
 void publish(Meta orig,long ms,int targetW,int targetH,boolean expectAudio,java.util.function.Consumer<Uri> completion){
  publish(orig,ms,targetW,targetH,expectAudio,completion,null,null);
 }
 private void publish(Meta orig,long ms,int targetW,int targetH,boolean expectAudio,java.util.function.Consumer<Uri> completion,TimelineExport project,ExportNumbers numbers){
  ContentResolver cr=ui.getContentResolver();Uri dst=null;
  final boolean selfTest=test;
  String error="Не удалось прочитать параметры готового MP4";
  try{
   Meta m=new Meta(ui,Uri.fromFile(file));
   if(selfTest)android.util.Log.i("EyeSelfTest","META "+m);
   if(m.w!=targetW||m.h!=targetH){
    error="Размер результата: "+m.w+" × "+m.h+". Ожидалось "+targetW+" × "+targetH;
    throw new IOException();
   }
   if(m.ms<=0||ms<=0||Math.abs(m.ms-ms)>350){
    error=String.format(Locale.ROOT,"Длительность результата %.2f с, ожидалось %.2f с",m.ms/1000.,ms/1000.);
    throw new IOException();
   }
   if(m.audio!=expectAudio){
    error=expectAudio?"В готовом ролике не найдена звуковая дорожка":"В результате неожиданно появилась звуковая дорожка";
    throw new IOException();
   }
   if(project!=null){
    error="Не удалось подтвердить дорожку проекта";
    verifyTimelineAudio(Uri.fromFile(file),project);
    if(project.fastCut()!=null){
     error="Не удалось подтвердить точность границ копии. Используй обычный экспорт";
     FastTrim.verify(ui,Uri.fromFile(file),m,project.fastCut());
    }
   }
   if(canceled)throw new IOException();
   final String agentName=agentOutputName;
   String name=agentName!=null?agentName:(selfTest?"ANDRIK_SELFTEST_":project==null?"ANDRIK_":"ANDRIK_MONTAGE_")+System.currentTimeMillis()+"_"+UUID.randomUUID().toString().substring(0,8)+".mp4";
   ContentValues v=new ContentValues();
   v.put(MediaStore.MediaColumns.DISPLAY_NAME,name);
   v.put(MediaStore.MediaColumns.RELATIVE_PATH,"Movies/ANDRIK");
   v.put(MediaStore.MediaColumns.MIME_TYPE,"video/mp4");
   v.put(MediaStore.MediaColumns.IS_PENDING,1);
   progressOnMain("Сохранение в Movies/ANDRIK");
   error="Android не создал файл в Movies/ANDRIK";
   dst=cr.insert(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),v);
   if(dst==null)throw new IOException();
   error="Не удалось полностью записать MP4 в Movies/ANDRIK";
   try(InputStream in=new FileInputStream(file);OutputStream out=cr.openOutputStream(dst)){
    if(out==null)throw new IOException();
    byte[] buffer=new byte[128*1024];long copied=0;int n;
    while((n=in.read(buffer))!=-1){if(canceled)throw new IOException();out.write(buffer,0,n);copied+=n;}
    if(copied!=file.length())throw new IOException();
   }
   if(project!=null){
    error="Не удалось проверить готовую копию в Movies/ANDRIK";
    Meta saved=new Meta(ui,dst);
    if(!FilmChecks.exportMatches(saved.w,saved.h,targetW,targetH,saved.ms,ms,saved.audio,expectAudio))throw new IOException();
    verifyTimelineAudio(dst,project);
    if(project.fastCut()!=null)FastTrim.verify(ui,dst,saved,project.fastCut());
   }
   if(agentName!=null){
    error="Копия EYE Agent не прошла проверку перед сохранением";
    Meta saved=new Meta(ui,dst);
    if(!FilmChecks.exportMatches(saved.w,saved.h,targetW,targetH,saved.ms,ms,saved.audio,expectAudio))throw new IOException();
    var audio=AudioMetadata.read(ui,dst);
    if(audio.audioTracks()!=(expectAudio?1:0)||expectAudio&&!audio.sample())throw new IOException();
   }
   error="Android не подтвердил сохранение MP4 в Movies/ANDRIK";
   synchronized(publication){
    if(canceled)throw new IOException();
    v.clear();v.put(MediaStore.MediaColumns.IS_PENDING,0);if(cr.update(dst,v,null,null)!=1)throw new IOException();
    committed=true;
   }
   if(selfTest){
    error="Тестовый MP4 сохранился, но не открылся из Movies/ANDRIK";
    Meta saved=new Meta(ui,dst);
    if(!FilmChecks.exportMatches(saved.w,saved.h,targetW,targetH,saved.ms,ms,saved.audio,expectAudio))throw new IOException();
    error="Тестовый MP4 проверен, но Android не удалил тестовую копию "+name;
    if(cr.delete(dst,null,null)!=1)throw new IOException();
    dst=null;
    android.util.Log.i("EyeSelfTest","VIDEO_PASS");
    ui.runOnUiThread(()->finish(ocrOk?"✓ Команды, OCR и сохранение Shorts со звуком проверены":"Команды и сохранение видео проверены. Ошибка OCR."));
    return;
   }
   long bytes=file.length();
   Uri result=dst;ui.runOnUiThread(()->{
    if(uiAlive())ui.recordTask(project==null?"Готовый ролик сохранён":"Проект монтажа сохранён");
    String details;
    if(project==null){
     details="\nДо: "+orig+"\nПосле: "+m+(m.audio?"\nЗвуковая дорожка проверена на наличие, не на побайтовое совпадение.":orig.audio?"\nЗвук убран только из экспортированной копии.":"");
    }else{
     String measured=(project.fastCut()!=null?"\nДорожки скопированы без перекодирования.":"")+"\nРазмер MP4: "+ExportTuning.mb(bytes);
     if(numbers.averageVideoBps()>0)measured+=" · видео "+ExportTuning.mbps(numbers.averageVideoBps())+" в среднем";
     String average=ExportTuning.averageFps(numbers.frames(),numbers.durationMs());
     if(average!=null)measured+=" · ≈ "+average+" в среднем";
     details="\nКлипов: "+project.clipCount()+" · "+m+measured+(project.replacement()?"\nЗвук заменён"+(project.plan().loopMusic()?" · дорожка повторена.":"."):m.audio?"\nЗвук клипов сохранён там, где он включён." :project.studioEffect()?"":"\nБез звука.")+(project.studioEffect()?"\nЗвуковой эффект добавлен.":"")+"\nИсходники не изменены.";
    }
    finish(agentName==null?"Готово ✓  Movies/ANDRIK/"+name+details:"MP4 сохранён. EYE Agent проверяет результат…");
    if(uiAlive()){if(agentName==null)ui.showVideoResult(result,m.ms);if(completion!=null)completion.accept(result);}
   });
  }catch(Exception e){
   if(dst!=null)try{cr.delete(dst,null,null);}catch(Exception ignored){}
   String reason=error;
   ui.runOnUiThread(()->{if(!canceled&&!selfTest&&uiAlive())ui.recordTask(reason);finish(canceled?"Остановлено":reason+". Исходник не изменён.");});
  }
 }
 private void verifyTimelineAudio(Uri uri,TimelineExport project)throws Exception{
  AudioMetadata a=AudioMetadata.read(ui,uri);
  TimelinePolicy.Plan plan=project.plan();
  if(!TimelinePolicy.audioReadback(plan.expectedAudio(),(project.replacement()||project.studioEffect()),a.audioTracks(),a.mime(),a.sample(),
   a.lengthUs(),plan.durationMs()))throw new IOException();
 }
 boolean uiAlive(){return !ui.isDestroyed()&&!ui.isFinishing();}
 void stop(){
  synchronized(publication){if(!committed)canceled=true;}
  if(tr!=null){try{tr.cancel();}finally{finish("Экспорт остановлен");}}
  else if(crossfadeRender!=null)finish("Экспорт остановлен");
 }
 void progress(String stage){if(uiAlive()&&ui.exportProgress!=null)ui.exportProgress.phase(stage);}
 void progressOnMain(String stage){
  final File job=file;
  ui.runOnUiThread(()->{if(file==job&&busy&&!canceled)progress(stage);});
 }
 void finish(String s){
  agentOutputName=null;
  if(crossfadeRender!=null){crossfadeRender.close();crossfadeRender=null;}
  if(ui.exportProgress!=null)ui.exportProgress.clear();
  if(test)android.util.Log.i("EyeSelfTest",s);test=false;tr=null;busy=false;audioExport=false;if(file!=null)file.delete();file=null;ui.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);ui.msg(s);
 }
}
