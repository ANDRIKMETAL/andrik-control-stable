package com.andrikmetal.eyelocal;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.hardware.biometrics.BiometricPrompt;
import javax.crypto.Cipher;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.Editable;
import android.text.InputFilter;
import android.text.format.Formatter;
import android.view.View;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

final class VpsPanel {
 static final int KEY=501, SEND=502;
 private final Home h;
 private final SharedPreferences prefs;
 private final EditText host,port,user,secret;
 private final TextView message,badge,localCopyLabel;
 private TextView passwordTitle;
 private final Button login,send,keyButton,disconnect,browse,stopRemote,openSaved,checkSaved,editSaved;
 private final ProgressBar readProgress;
 private CancellationSignal remoteWork;
 private AlertDialog remoteDialog;
 private VpsMediaDownload.Result savedCopy;
 private final Handler timer=new Handler(Looper.getMainLooper());
 private Uri identity;
 private boolean fromTermux;
 private int candidateFlags;
 private Button forget,passwordMode,bioOff;
 private CheckBox rememberBio;
 private CancellationSignal biometric;
 private byte[] enrollmentPhrase;
 private static final String TERMUX="com.termux.documents";
 private PhoneSftp client;
 private boolean busy;
 private Uri pendingExport;
 private final Runnable expire=()->stop("Сеанс завершён после 15 минут бездействия.");
 private final Runnable poll=new Runnable(){
  public void run(){
   if(client==null||busy)return;
   if(!client.online()){stop("Связь прервалась. Подключись снова.");return;}
   timer.postDelayed(this,5000);
  }
 };
 VpsPanel(Home home,TextView badge){
  h=home;this.badge=badge;
  prefs=h.getSharedPreferences("privateSftp",Context.MODE_PRIVATE);
  message=h.line("Вход в папку /INPUT по SFTP. Пароль VPS не сохраняется.",14,Home.SUBTLE);
  host=field("Адрес VPS",prefs.getString("host",""),false);
  port=field("Порт",prefs.getString("port","22"),false);
  port.setInputType(InputType.TYPE_CLASS_NUMBER);
  user=field("Пользователь",prefs.getString("login","andrik-phone"),false);
  secret=field("Пароль пользователя VPS","",true);
  rememberBio=new CheckBox(h);
  rememberBio.setText("Разблокировать парольную фразу биометрией");
  rememberBio.setTextColor(Home.SUBTLE);
  rememberBio.setMinimumHeight(Home.px(h,48));
  rememberBio.setFilterTouchesWhenObscured(true);
  h.list.addView(rememberBio,new LinearLayout.LayoutParams(-1,-2));
  login=add("Подключиться",Home.MAIN_ACTION,()->connect(null));
  send=add("Выбрать файл для отправки",Home.MAIN_ACTION,()->choose(SEND));
  browse=add("Файлы на VPS · /INPUT",Home.CARD,this::readFolder);
  readProgress=new ProgressBar(h,null,android.R.attr.progressBarStyleHorizontal);
  readProgress.setMax(100);
  readProgress.setContentDescription("Ход скачивания");
  readProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(Home.ACCENT));
  h.list.addView(readProgress,new LinearLayout.LayoutParams(-1,Home.px(h,10)));
  stopRemote=add("Отменить операцию",Home.CARD,this::cancelRemoteWork);
  localCopyLabel=h.line("",14,Home.SUBTLE);
  checkSaved=add("Проверить в Video Master",Home.MAIN_ACTION,()->useLocalVideo(false));
  editSaved=add("Добавить копию в монтаж",Home.CARD,()->useLocalVideo(true));
  openSaved=add("Открыть скачанную копию",Home.CARD,this::openLocalCopy);
  disconnect=add("Отключиться",0xff773149,()->stop("Соединение закрыто."));
  keyButton=add("Войти с ключом SSH",Home.CARD,()->{
   secret.setText("");

   new AlertDialog.Builder(h).setTitle("Где хранится ключ?")
    .setItems(new String[]{"Termux · папка .ssh","Другой файл на телефоне"},(d,index)->{
     fromTermux=index==0;
     choose(KEY);
    }).show();
  });
  passwordMode=add("Перейти ко входу по паролю VPS",Home.CARD,()->{
   if(busy||client!=null||biometric!=null)return;
   candidateFlags=0;setIdentity(null);refresh();message.setText("Введи пароль пользователя VPS. Сохранённый ключ не удалён.");
  });
  bioOff=add("Отключить вход по биометрии",Home.CARD,()->{
   if(busy||biometric!=null)return;
   clearBio();refresh();message.setText("Биометрия выключена. Выбор SSH-ключа сохранён.");
  });
  forget=add("Забыть сохранённый ключ",Home.CARD,this::forgetKey);
  h.line("Выбирай приватный файл OpenSSH, не .pub. После успешного входа приложение запомнит выбранный файл. Биометрия включается по желанию и защищает только парольную фразу на этом телефоне.",13,Home.SUBTLE);
  restoreSaved();
  String lastCopy=prefs.getString("lastCopyUri",null),lastName=prefs.getString("lastCopyName",null);
  if(lastCopy!=null&&VpsReadPolicy.savedName(lastName))savedCopy=new VpsMediaDownload.Result(Uri.parse(lastCopy),lastName);
  refresh();
 }
 Button add(String title,int color,Runnable fn){
  Button b=Home.button(h,title,color,fn);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=Home.px(h,8);
  h.list.addView(b,lp);return b;
 }
 EditText field(String title,String value,boolean password){
  TextView label=h.line(title,14,Home.SUBTLE);
  if(password)passwordTitle=label;
  EditText e=new EditText(h);e.setSingleLine(true);e.setHint("");e.setContentDescription(title);
  e.setInputType(InputType.TYPE_CLASS_TEXT|(password?InputType.TYPE_TEXT_VARIATION_PASSWORD:InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS));
  e.setSaveEnabled(false);e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
  e.setTextSize(15);e.setBackground(Home.bg(h,Home.CARD));int pad=Home.px(h,12);e.setPadding(pad,pad,pad,pad);
  e.setTextColor(Color.WHITE);e.setText(value);e.setMinHeight(Home.px(h,48));
  h.list.addView(e,new LinearLayout.LayoutParams(-1,-2));return e;
 }
 void refresh(){
  boolean open=client!=null&&client.online();
  for(View v:new View[]{host,port,user,secret,login,keyButton,forget,rememberBio,passwordMode,bioOff})v.setEnabled(!busy&&!open&&biometric==null);
  rememberBio.setVisibility(!open&&identity!=null&&!prefs.contains("bioPhrase")&&VpsBiometric.available(h)?View.VISIBLE:View.GONE);
  bioOff.setVisibility(!open&&prefs.contains("bioPhrase")?View.VISIBLE:View.GONE);
  forget.setVisibility(!open&&(identity!=null||prefs.contains("keyUri"))?View.VISIBLE:View.GONE);
  passwordMode.setVisibility(!open&&identity!=null?View.VISIBLE:View.GONE);
  login.setText(identity==null?"Подключиться по паролю":"Подключиться с ключом");
  h.vpsQuick.setEnabled(!busy&&biometric==null);
  h.vpsQuick.setText(open?"Открыть":busy?"Соединяю…":"Подключить");
  login.setVisibility(open?View.GONE:View.VISIBLE);
  send.setVisibility(open?View.VISIBLE:View.GONE);send.setEnabled(!busy);
  browse.setVisibility(open?View.VISIBLE:View.GONE);browse.setEnabled(!busy);
  stopRemote.setVisibility(remoteWork==null?View.GONE:View.VISIBLE);
  stopRemote.setEnabled(remoteWork!=null&&!remoteWork.isCanceled());
  if(remoteWork==null)readProgress.setVisibility(View.GONE);
  localCopyLabel.setVisibility(savedCopy!=null?View.VISIBLE:View.GONE);
  if(savedCopy!=null)localCopyLabel.setText("Последняя скачанная копия: "+savedCopy.name());
  openSaved.setVisibility(savedCopy!=null?View.VISIBLE:View.GONE);openSaved.setEnabled(!busy);
  boolean video=savedCopy!=null&&VpsReadPolicy.video(savedCopy.name());
  for(Button b:new Button[]{checkSaved,editSaved}){b.setVisibility(video?View.VISIBLE:View.GONE);b.setEnabled(!busy);}
  disconnect.setVisibility(client!=null?View.VISIBLE:View.GONE);
  badge.setText(open?"VPS подключён":busy?"Подключение…":"VPS отключён");
  badge.setTextColor(open?Home.ACCENT:0xff84e5ff);
 }
 private VpsProfile endpoint(){
  return VpsProfile.parse(host.getText().toString(),port.getText().toString(),user.getText().toString());
 }
 private void setIdentity(Uri uri){
  identity=uri;secret.setText("");
  passwordTitle.setText(uri==null?"Пароль пользователя VPS":"Парольная фраза SSH-ключа");
  secret.setContentDescription(passwordTitle.getText());
  keyButton.setText(uri==null?"Выбрать SSH-ключ":"Выбрать другой SSH-ключ");
  rememberBio.setChecked(false);
 }
 private Uri saved(){
  String value=prefs.getString("keyUri","");
  if(value.isEmpty())return null;
  Uri uri=Uri.parse(value);
  if(!"content".equals(uri.getScheme()))return null;
  for(UriPermission permission:h.getContentResolver().getPersistedUriPermissions())
   if(uri.equals(permission.getUri())&&permission.isReadPermission())return uri;
  return null;
 }
 private void restoreSaved(){
  Uri uri=saved();
  VpsProfile ep=endpoint();
  if(uri!=null&&ep!=null&&ep.matches(prefs.getString("keyScope",""),uri.toString(),prefs.getString(ep.pinName(),"")))
   setIdentity(uri);
 }
 private void clearBio(){
  prefs.edit().remove("bioPhrase").remove("bioIv").apply();
  try{VpsBiometric.forget();}catch(Exception ignored){}
 }
 private void forgetKey(){
  new AlertDialog.Builder(h).setTitle("Забыть сохранённый SSH-ключ?")
   .setMessage("Приложение забудет этот выбор и отключит вход по биометрии. Файл ключа и настройки VPS останутся на месте.")
   .setNegativeButton("Отмена",null).setPositiveButton("Забыть",(d,w)->{
    Uri previous=saved();clearBio();
    prefs.edit().remove("keyUri").remove("keyScope").apply();
    releaseGrant(previous);candidateFlags=0;setIdentity(null);
    message.setText("Выбор очищен. Файл ключа не изменён.");refresh();
   }).show();
 }
 private void releaseGrant(Uri previous){
  if(previous==null)return;
  try{h.getContentResolver().releasePersistableUriPermission(previous,Intent.FLAG_GRANT_READ_URI_PERMISSION);}
  catch(SecurityException ignored){}
 }
 private boolean rememberKey(Uri key,VpsProfile ep,String pin){
  Uri previous=saved();
  if(!key.equals(previous)&&candidateFlags!=0){
   try{h.getContentResolver().takePersistableUriPermission(key,Intent.FLAG_GRANT_READ_URI_PERMISSION);}
   catch(SecurityException|IllegalArgumentException ignored){}
  }
  boolean granted=false;
  for(UriPermission permission:h.getContentResolver().getPersistedUriPermissions())
   if(key.equals(permission.getUri())&&permission.isReadPermission()){granted=true;break;}
  if(!granted)return false;
  String scope=ep.scope(key.toString(),pin);
  if(!scope.equals(prefs.getString("keyScope","")))clearBio();
  prefs.edit().putString("keyUri",key.toString()).putString("keyScope",scope).apply();
  // Release only the previous SSH selection, never delete either file.
  if(previous!=null&&!previous.equals(key))releaseGrant(previous);
  return true;
 }
 void quickConnect(){
  if(client!=null&&client.online()){h.showPanel("vps");return;}
  if(busy||biometric!=null)return;
  VpsProfile ep=endpoint();Uri key=saved();
  if(ep==null||key==null){h.showPanel("vps");if(key==null)message.setText("Выбери SSH-ключ один раз и подключись.");return;}
  String pin=prefs.getString(ep.pinName(),"");
  if(!ep.matches(prefs.getString("keyScope",""),key.toString(),pin)){
   h.showPanel("vps");return;
  }
  setIdentity(key);
  if(prefs.contains("bioPhrase")&&VpsBiometric.available(h)){
   try{biometricPrompt(ep,key,pin,null);return;}
   catch(Exception failure){
    clearBio();h.showPanel("vps");message.setText("Биометрия недоступна. Введи фразу SSH-ключа и при желании включи её снова.");refresh();return;
   }
  }
  h.showPanel("vps");message.setText("SSH-ключ уже выбран. Введи его парольную фразу.");refresh();
 }
 void cancelBiometric(){
  CancellationSignal signal=biometric;biometric=null;
  if(signal!=null)signal.cancel();
  if(enrollmentPhrase!=null){Arrays.fill(enrollmentPhrase,(byte)0);enrollmentPhrase=null;}
  refresh();
 }
 private void biometricPrompt(VpsProfile ep,Uri key,String pin,byte[] enrollment)throws Exception{
  if(biometric!=null||h.isFinishing()||h.isDestroyed())throw new IllegalStateException();
  boolean saving=enrollment!=null;
  byte[] iv=saving?null:Base64.getDecoder().decode(prefs.getString("bioIv",""));
  byte[] encrypted=saving?null:Base64.getDecoder().decode(prefs.getString("bioPhrase",""));
  if(!saving&&(iv.length!=12||encrypted.length<17||encrypted.length>8208))throw new IOException();
  Cipher cipher=VpsBiometric.cipher(iv);
  String scope=ep.scope(key.toString(),pin);
  final CancellationSignal operation=new CancellationSignal();
  biometric=operation;enrollmentPhrase=enrollment;refresh();
  try{
   VpsBiometric.prompt(h,saving?"Включить вход на VPS по биометрии":"Подтверди вход на свой VPS",()->{
    if(biometric==operation){cancelBiometric();if(saving)offerPending();}
   })
    .authenticate(new BiometricPrompt.CryptoObject(cipher),operation,h.getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){
     @Override public void onAuthenticationError(int code,CharSequence reason){
      if(biometric!=operation)return;
      cancelBiometric();
      if(saving)offerPending();
      if(!saving&&code!=BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED&&code!=BiometricPrompt.BIOMETRIC_ERROR_CANCELED){
       h.showPanel("vps");message.setText("Биометрия не сработала. Можно ввести фразу SSH-ключа вручную.");
      }
     }
     @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result){
      if(biometric!=operation)return;
      biometric=null;enrollmentPhrase=null;
      try{
       if(!scope.equals(prefs.getString("keyScope",""))||!key.equals(saved()))throw new IOException();
       Cipher authenticated=result.getCryptoObject().getCipher();
       authenticated.updateAAD(scope.getBytes(StandardCharsets.UTF_8));
       if(saving){
        byte[] sealed=authenticated.doFinal(enrollment);
        prefs.edit().putString("bioIv",Base64.getEncoder().encodeToString(authenticated.getIV()))
         .putString("bioPhrase",Base64.getEncoder().encodeToString(sealed)).apply();
        message.setText("Подключено · /INPUT · вход по биометрии включён");
       }else{
        if(busy||client!=null)throw new IOException();
        launch(ep,key,pin,authenticated.doFinal(encrypted),false,true);
       }
      }catch(Exception e){
       clearBio();h.showPanel("vps");message.setText("Вход по биометрии недоступен. Введи фразу вручную.");
      }finally{if(saving)Arrays.fill(enrollment,(byte)0);refresh();if(saving)offerPending();}
     }
    });
  }catch(RuntimeException e){cancelBiometric();throw e;}
 }
 void stop(String why){
  cancelRemoteWork();remoteWork=null;cancelBiometric();timer.removeCallbacksAndMessages(null);busy=false;secret.setText("");
  PhoneSftp old=client;client=null;
  if(old!=null)new Thread(old::close).start();
  pendingExport=null;message.setText(why);refresh();
 }
 private void choose(int code){
  Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
  if(code==KEY){
   i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
   // Termux does not advertise FLAG_LOCAL_ONLY. Restrict its result by authority instead.
   if(fromTermux){
    Uri folder=android.provider.DocumentsContract.buildDocumentUri(TERMUX,"/data/data/com.termux/files/home/.ssh");
    i.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,folder);
   }else i.putExtra(Intent.EXTRA_LOCAL_ONLY,true);
  }
  try{h.startActivityForResult(i,code);}catch(ActivityNotFoundException e){message.setText("Файловый менеджер недоступен.");}
 }
 private byte[] readIdentity(Uri uri)throws IOException{
  try(InputStream in=h.getContentResolver().openInputStream(uri)){
   if(in==null)throw new IOException();
   byte[] raw=in.readNBytes(65537);
   String head=new String(raw,0,Math.min(35,raw.length),StandardCharsets.US_ASCII);
   if(raw.length>65536||!head.startsWith("-----BEGIN OPENSSH PRIVATE KEY-----")){
    Arrays.fill(raw,(byte)0);throw new IOException();
   }
   return raw;
  }
 }
 private void connect(String approved){
  if(client!=null||busy||biometric!=null)return;
  VpsProfile ep=endpoint();
  if(ep==null){message.setText("Проверь адрес без http, порт и пользователя.");return;}
  if(secret.length()==0||secret.length()>2048){message.setText(identity==null?"Введи пароль VPS.":"Введи парольную фразу ключа.");return;}
  String pin=prefs.getString(ep.pinName(),"");
  if(approved!=null&&!pin.isEmpty()&&!pin.equals(approved))return;
  launch(ep,identity,approved==null?pin:approved,secret.getText().toString().getBytes(StandardCharsets.UTF_8),
   identity!=null&&rememberBio.isChecked()&&VpsBiometric.available(h),false);
 }
 private void launch(VpsProfile ep,Uri key,String expected,byte[] pass,boolean enroll,boolean fromQuick){
  PhoneSftp c=new PhoneSftp();client=c;busy=true;refresh();message.setText("Проверяю сервер…");
  new Thread(()->{
   byte[] bioPass=enroll?pass.clone():null;
   boolean posted=false;
   try{
    c.connect(ep.host,ep.port,ep.user,expected,pass,key==null?null:readIdentity(key));
    h.runOnUiThread(()->{
     boolean handingOff=false;
     try{
      if(client!=c||h.isFinishing()||h.isDestroyed())return;
      secret.setText("");busy=false;rememberBio.setChecked(false);
      prefs.edit().putString("host",ep.host).putString("port",""+ep.port).putString("login",ep.user).putString(ep.pinName(),expected).apply();
      boolean remembered=key!=null&&rememberKey(key,ep,expected);
      message.setText(key!=null&&!remembered?"Подключено · /INPUT. Android не сохранил доступ к этому файлу ключа.":"Подключено · /INPUT");
      refresh();watch();
      if(bioPass!=null&&remembered&&h.hasWindowFocus()&&"vps".equals(h.activePanel)){
       try{biometricPrompt(ep,key,expected,bioPass);handingOff=true;}
       catch(Exception ignored){message.setText("Подключено · /INPUT. Биометрия не включилась.");}
      }
      if(!handingOff)offerPending();
     }finally{if(bioPass!=null&&!handingOff)Arrays.fill(bioPass,(byte)0);}
    });
    posted=true;
   }catch(Exception|LinkageError failure){
    c.close();
    h.runOnUiThread(()->{
     if(client!=c||h.isFinishing()||h.isDestroyed())return;
     client=null;busy=false;refresh();
     if(fromQuick)h.showPanel("vps");
     String seen=c.fingerprint();
     if(!seen.isEmpty()&&expected.isEmpty()&&!fromQuick){
      message.setText("Проверь отпечаток сервера.");
      new AlertDialog.Builder(h).setTitle("Первое подключение")
       .setMessage(ep.host+":"+ep.port+"\n\n"+seen+"\n\nСверь отпечаток ключа сервера с данными администратора VPS. При несовпадении нажми «Отмена».")
       .setPositiveButton("Совпадает",(d,i)->{
        VpsProfile now=endpoint();
        if(now!=null&&ep.host.equals(now.host)&&ep.port==now.port&&ep.user.equals(now.user)&&Objects.equals(key,identity))connect(seen);
        else secret.setText("");
       }).setNegativeButton("Отмена",(d,i)->secret.setText("")).setOnCancelListener(d->secret.setText("")).show();
      return;
     }
     secret.setText("");
     String detail=String.valueOf(failure.getMessage());
     if(!seen.isEmpty()&&!expected.equals(seen))message.setText("Отпечаток изменился. Вход заблокирован.");
     else if(detail.contains("Auth fail")||detail.contains("USERAUTH"))message.setText(key==null?"Вход отклонён. Проверь пароль или выбери вход с ключом SSH.":"Сервер отклонил ключ. Проверь пользователя и ключ.");
     else if(failure instanceof com.jcraft.jsch.SftpException)message.setText("Проверь наличие папки /INPUT и права пользователя.");
     else message.setText(key==null?"Проверь адрес, порт и доступность SFTP.":"Проверь файл OpenSSH, парольную фразу и связь с VPS.");
    });
   }finally{
    Arrays.fill(pass,(byte)0);if(bioPass!=null&&!posted)Arrays.fill(bioPass,(byte)0);
   }
  },"sftp-login").start();
 }
 void result(int code,int result,Intent data){
  if(result!=Activity.RESULT_OK||data==null||data.getData()==null||busy)return;
  Uri selected=data.getData();
  if(!"content".equals(selected.getScheme()))return;
  if(code==KEY&&client==null){
   if(fromTermux&&!TERMUX.equals(selected.getAuthority())){
    message.setText("В меню ☰ выбери Termux и найди andrik_phone без .pub.");return;
   }
   candidateFlags=data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION;
   setIdentity(selected);refresh();
   message.setText("Ключ выбран. Введи его парольную фразу.");return;
  }
  PhoneSftp c=client;
  if(code!=SEND||c==null||!c.online()||selected.equals(identity))return;
  String type;
  try{type=h.getContentResolver().getType(selected);}catch(RuntimeException e){message.setText("Нет доступа к файлу.");return;}
  String ext=type==null?null:android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(type);
  if(ext==null||!type.matches("(video|image|audio)/.+")||!ext.matches("[a-z0-9]{1,10}")){
   message.setText("Выбери видео, фото или аудио.");return;
  }
  new AlertDialog.Builder(h).setTitle("Отправить выбранный файл?")
   .setMessage(host.getText()+" · /INPUT\n"+type+" · отдельная копия с новым именем")
   .setPositiveButton("Отправить",(d,i)->upload(c,selected,ext)).setNegativeButton("Отмена",null).show();
 }
 private void offerPending(){
  Uri queued=pendingExport;pendingExport=null;
  if(queued!=null&&"vps".equals(h.activePanel)&&!h.isFinishing()&&!h.isDestroyed())offerExport(queued);
 }
 void offerExport(Uri selected){
  if(selected==null||!"content".equals(selected.getScheme())||!"media".equals(selected.getAuthority()))return;
  String type;
  try{type=h.getContentResolver().getType(selected);}catch(RuntimeException e){return;}
  String ext=switch(type==null?"":type){case "video/mp4"->"mp4";case "audio/mp4"->"m4a";case "audio/mpeg"->"mp3";case "audio/wav","audio/x-wav"->"wav";case "audio/flac"->"flac";default->null;};
  if(ext==null){message.setText("Готовый файл недоступен.");return;}
  PhoneSftp c=client;
  if(c==null||!c.online()){
   pendingExport=selected;message.setText("Подключись к VPS. Затем приложение спросит, отправить ли готовый файл.");return;
  }
  if(busy){message.setText("Дождись завершения текущей передачи.");return;}
  new AlertDialog.Builder(h).setTitle("Отправить готовый файл?")
   .setMessage(host.getText()+" · /INPUT\nФайл будет отправлен отдельной копией.")
   .setPositiveButton("Отправить",(d,i)->upload(c,selected,ext)).setNegativeButton("Отмена",null).show();
 }
 void cancelRemoteWork(){
  if(remoteDialog!=null){AlertDialog old=remoteDialog;remoteDialog=null;old.dismiss();}
  if(remoteWork==null||remoteWork.isCanceled())return;
  remoteWork.cancel();message.setText("Останавливаю…");refresh();
 }
 private boolean vpsVisible(){return !h.isFinishing()&&!h.isDestroyed()&&"vps".equals(h.activePanel);}
 private CancellationSignal beginRead(String notice){
  CancellationSignal token=new CancellationSignal();
  remoteWork=token;busy=true;timer.removeCallbacksAndMessages(null);message.setText(notice);
  refresh();
  return token;
 }
 private boolean endRead(PhoneSftp original,CancellationSignal token,String text){
  if(client!=original||remoteWork!=token||h.isFinishing()||h.isDestroyed())return false;
  remoteWork=null;
  if(!original.online()){stop("Связь прервалась. Подключись снова.");return false;}
  busy=false;message.setText(text);refresh();watch();
  return !token.isCanceled()&&vpsVisible();
 }
 private void readFolder(){
  PhoneSftp original=client;
  if(!vpsVisible()||busy||original==null||!original.online())return;
  CancellationSignal token=beginRead("Читаю папку /INPUT…");
  new Thread(()->{
   PhoneSftp.RemoteListing result=null;
   try{result=original.listInput(token::isCanceled);}catch(Exception|LinkageError unavailable){}
   PhoneSftp.RemoteListing ready=result;
   h.runOnUiThread(()->{
    String message=token.isCanceled()?"Чтение папки отменено.":ready==null?"Не удалось прочитать /INPUT. Проверь доступ к папке.":
     "Файлов в списке: "+ready.files().size()+(ready.truncated()?" · показана часть папки":"")+".";
    if(endRead(original,token,message)&&ready!=null)presentFiles(original,ready);
   });
  },"sftp-list-input").start();
 }
 private String uiFile(PhoneSftp.RemoteFile file){
  return file.name()+"   ·   "+Formatter.formatShortFileSize(h,file.size());
 }
 private void trackDialog(AlertDialog dialog){
  if(remoteDialog!=null)remoteDialog.dismiss();
  remoteDialog=dialog;
  dialog.setOnDismissListener(d->{if(remoteDialog==dialog)remoteDialog=null;});
  dialog.show();
 }
 private void presentFiles(PhoneSftp original,PhoneSftp.RemoteListing listing){
  if(!vpsVisible()||client!=original)return;
  if(listing.files().isEmpty()){
   trackDialog(new AlertDialog.Builder(h).setTitle("VPS · /INPUT")
    .setMessage(listing.truncated()?"В просмотренной части папки нет подходящих файлов.":"Нет обычных файлов для просмотра. Подпапки, скрытые файлы и ссылки не показываются.")
    .setPositiveButton("Закрыть",null).create());return;
  }
  LinearLayout box=new LinearLayout(h);box.setOrientation(LinearLayout.VERTICAL);
  int margin=Home.px(h,16);box.setPadding(margin,0,margin,0);
  TextView info=new TextView(h);info.setText(listing.truncated()?"Показана часть папки. Поиск работает по этому списку.":"Прочитано файлов: "+listing.files().size()+".");
  info.setPadding(0,0,0,Home.px(h,8));box.addView(info);
  EditText query=new EditText(h);query.setSingleLine(true);query.setHint("Поиск по названию");
  query.setContentDescription("Поиск по названию файла VPS");query.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
  box.addView(query);
  ListView rows=new ListView(h);box.addView(rows,new LinearLayout.LayoutParams(-1,Home.px(h,300)));
  ArrayList<PhoneSftp.RemoteFile> filtered=new ArrayList<>(listing.files());
  ArrayAdapter<String> adapter=new ArrayAdapter<>(h,android.R.layout.simple_list_item_1,new ArrayList<>());
  for(var file:filtered)adapter.add(uiFile(file));rows.setAdapter(adapter);
  query.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence a,int b,int c,int d){}
   public void afterTextChanged(Editable e){}
   public void onTextChanged(CharSequence value,int b,int c,int d){
    String find=value.toString().strip().toLowerCase(Locale.ROOT);
    filtered.clear();adapter.setNotifyOnChange(false);adapter.clear();
    for(var file:listing.files())if(file.name().toLowerCase(Locale.ROOT).contains(find)){
     filtered.add(file);adapter.add(uiFile(file));
    }
    adapter.notifyDataSetChanged();
   }
  });
  AlertDialog dialog=new AlertDialog.Builder(h).setTitle("VPS · /INPUT").setView(box).setNegativeButton("Закрыть",null).create();
  if(dialog.getWindow()!=null)dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
  rows.setOnItemClickListener((parent,view,index,id)->{
   if(index<0||index>=filtered.size()||busy||client!=original||!vpsVisible())return;
   var selected=filtered.get(index);dialog.dismiss();confirmCopy(original,selected);
  });
  trackDialog(dialog);
 }
 private void confirmCopy(PhoneSftp original,PhoneSftp.RemoteFile file){
  boolean supported=VpsReadPolicy.mime(file.name())!=null&&file.size()>0&&file.size()<=VpsReadPolicy.MAX_BYTES;
  AlertDialog.Builder box=new AlertDialog.Builder(h).setTitle("Файл на VPS")
   .setMessage(uiFile(file)+"\n\n"+(supported?"Сохранить новую копию в «Загрузки / ANDRIK»? Файл на VPS не изменится.":"Для скачивания доступны видео, музыка и фото из поддерживаемых форматов, до 1 ГиБ."))
   .setNegativeButton(supported?"Отмена":"Закрыть",null);
  if(supported)box.setPositiveButton("Скачать",(d,w)->download(original,file));
  trackDialog(box.create());
 }
 private void download(PhoneSftp original,PhoneSftp.RemoteFile file){
  if(client!=original||busy||!original.online()||!vpsVisible())return;
  CancellationSignal token=beginRead("Скачиваю в «Загрузки / ANDRIK»…");
  readProgress.setProgress(0);readProgress.setVisibility(View.VISIBLE);
  new Thread(()->{
   VpsMediaDownload.Result saved=null;
   final long start=SystemClock.elapsedRealtime();long[] last={0};
   String failure="Не удалось скачать. Обнови список и проверь связь и свободное место.";
   try{
    saved=VpsMediaDownload.save(h.getApplicationContext(),original,file,token,bytes->{
     long now=SystemClock.elapsedRealtime(),elapsed=now-start;
     if(now-last[0]<250&&bytes!=file.size())return;
     last[0]=now;
     int pc=(int)Math.min(100,bytes*100/file.size());
     String speed=elapsed>=1000?" · "+Formatter.formatShortFileSize(h,bytes*1000/elapsed)+"/с":"";
     h.runOnUiThread(()->{
      if(client!=original||remoteWork!=token||token.isCanceled())return;
      message.setText(pc+"% · "+Formatter.formatShortFileSize(h,bytes)+" / "+Formatter.formatShortFileSize(h,file.size())+speed);
      readProgress.setProgress(pc,true);
     });
    });
   }catch(IOException e){if("Не хватает места на телефоне.".equals(e.getMessage()))failure=e.getMessage();}
   catch(Exception|LinkageError ignored){}
   VpsMediaDownload.Result ready=saved;String hint=failure;
   h.runOnUiThread(()->{
    if(client!=original||remoteWork!=token||h.isDestroyed()||h.isFinishing())return;
    if(ready!=null){
     savedCopy=ready;
     prefs.edit().putString("lastCopyUri",ready.uri().toString()).putString("lastCopyName",ready.name()).apply();
    }
    endRead(original,token,ready!=null?"Скачано: Загрузки / ANDRIK / "+ready.name():
     token.isCanceled()?"Скачивание отменено.":hint);
   });
  },"sftp-download-input").start();
 }
 private VpsMediaDownload.Result currentCopy(){
  if(savedCopy==null||busy||!vpsVisible())return null;
  VpsMediaDownload.Result found=VpsMediaDownload.lookup(h,savedCopy.uri());
  if(found!=null&&savedCopy.name().equals(found.name()))return found;
  savedCopy=null;prefs.edit().remove("lastCopyUri").remove("lastCopyName").apply();
  refresh();message.setText("Копия перемещена или недоступна. Её можно скачать заново.");
  return null;
 }
 private void useLocalVideo(boolean edit){
  VpsMediaDownload.Result found=currentCopy();
  if(found!=null&&VpsReadPolicy.video(found.name()))h.openDownloadedClip(found,edit);
 }
 private void openLocalCopy(){
  VpsMediaDownload.Result found=currentCopy();
  if(found==null)return;
  Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(found.uri(),VpsReadPolicy.mime(found.name()))
   .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
  try{h.startActivity(Intent.createChooser(i,"Открыть копию"));}
  catch(ActivityNotFoundException|SecurityException unavailable){message.setText("Копия сохранена в «Загрузки / ANDRIK».");}
 }
 private void watch(){
  timer.removeCallbacksAndMessages(null);timer.postDelayed(expire,900000);timer.postDelayed(poll,5000);
 }
 private void upload(PhoneSftp c,Uri uri,String ext){
  if(client!=c||busy||!c.online())return;
  busy=true;timer.removeCallbacksAndMessages(null);refresh();message.setText("Отправляю…");
  new Thread(()->{
   String text;
   try(InputStream in=h.getContentResolver().openInputStream(uri)){
    if(in==null)throw new IOException();
    text="Отправлено в /INPUT/"+c.upload(in,ext);
   }catch(Exception e){text="Не удалось подтвердить отправку. Проверь /INPUT и свободное место.";}
   String done=text;
   h.runOnUiThread(()->{if(client==c){busy=false;refresh();message.setText(done);watch();}});
  },"sftp-upload").start();
 }
}
