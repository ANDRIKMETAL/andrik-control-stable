package com.andrikmetal.eyelocal;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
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
 private final TextView message,badge;
 private TextView passwordTitle;
 private final Button login,send,keyButton,disconnect;
 private final Handler timer=new Handler(Looper.getMainLooper());
 private Uri identity;
 private boolean fromTermux;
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
  message=h.line("Вход в папку /INPUT по SFTP. Пароль не сохраняется.",14,Home.SUBTLE);
  host=field("Адрес VPS",prefs.getString("host",""),false);
  port=field("Порт",prefs.getString("port","22"),false);
  port.setInputType(InputType.TYPE_CLASS_NUMBER);
  user=field("Пользователь",prefs.getString("login","andrik-phone"),false);
  secret=field("Пароль пользователя VPS","",true);
  login=add("Подключиться",Home.MAIN_ACTION,()->connect(null));
  send=add("Выбрать файл для отправки",Home.MAIN_ACTION,()->choose(SEND));
  disconnect=add("Отключиться",0xff773149,()->stop("Соединение закрыто."));
  keyButton=add("Войти с ключом SSH",Home.CARD,()->{
   secret.setText("");
   if(identity!=null){resetKey();return;}
   new AlertDialog.Builder(h).setTitle("Где хранится ключ?")
    .setItems(new String[]{"Termux · папка .ssh","Другой файл на телефоне"},(d,index)->{
     fromTermux=index==0;
     choose(KEY);
    }).show();
  });
  h.line("Если сервер принимает только ключи, выбери свой зашифрованный файл OpenSSH на телефоне. Файл .pub не подходит. Пароль от панели OVH здесь не нужен.",13,Home.SUBTLE);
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
  for(View v:new View[]{host,port,user,secret,login,keyButton})v.setEnabled(!busy&&!open);
  login.setVisibility(open?View.GONE:View.VISIBLE);
  send.setVisibility(open?View.VISIBLE:View.GONE);send.setEnabled(!busy);
  disconnect.setVisibility(client!=null?View.VISIBLE:View.GONE);
  badge.setText(open?"VPS подключён":busy?"Подключение…":"VPS отключён");
  badge.setTextColor(open?Home.ACCENT:0xff84e5ff);
 }
 void resetKey(){
  identity=null;passwordTitle.setText("Пароль пользователя VPS");secret.setContentDescription(passwordTitle.getText());keyButton.setText("Войти с ключом SSH");secret.setHint("");
 }
 void stop(String why){
  timer.removeCallbacksAndMessages(null);busy=false;secret.setText("");
  PhoneSftp old=client;client=null;
  if(old!=null)new Thread(old::close).start();
  pendingExport=null;message.setText(why);refresh();
 }
 private void choose(int code){
  Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
  if(code==KEY){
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
  if(client!=null||busy)return;
  String server=host.getText().toString().trim().toLowerCase(Locale.ROOT);
  String name=user.getText().toString().trim();
  int p;
  try{p=Integer.parseInt(port.getText().toString());}catch(Exception e){p=0;}
  if(!server.matches("[a-z0-9][a-z0-9.-]{0,251}")||!name.matches("[a-zA-Z0-9_.-]{1,64}")||p<1||p>65535){
   message.setText("Проверь адрес без http, порт и пользователя.");return;
  }
  if(secret.length()==0){message.setText(identity==null?"Введи пароль VPS.":"Введи парольную фразу ключа.");return;}
  final int number=p;
  String id="pin."+server+":"+p;
  String pin=prefs.getString(id,"");
  if(approved!=null&&!pin.isEmpty()&&!pin.equals(approved))return;
  String expected=approved==null?pin:approved;
  Uri key=identity;
  byte[] pass=secret.getText().toString().getBytes(StandardCharsets.UTF_8);
  PhoneSftp c=new PhoneSftp();client=c;busy=true;refresh();message.setText("Проверяю сервер…");
  new Thread(()->{
   try{
    c.connect(server,number,name,expected,pass,key==null?null:readIdentity(key));
    h.runOnUiThread(()->{
     if(client!=c)return;
     secret.setText("");busy=false;
     prefs.edit().putString("host",server).putString("port",""+number).putString("login",name).putString(id,expected).apply();
     message.setText("Подключено · /INPUT");refresh();watch();
     Uri queued=pendingExport;pendingExport=null;
     if(queued!=null&&"vps".equals(h.activePanel))offerExport(queued);
    });
   }catch(Exception|LinkageError failure){
    c.close();
    h.runOnUiThread(()->{
     if(client!=c)return;
     client=null;busy=false;refresh();
     String seen=c.fingerprint();
     if(!seen.isEmpty()&&expected.isEmpty()&&!h.isFinishing()&&!h.isDestroyed()){
      message.setText("Проверь отпечаток сервера.");
      new AlertDialog.Builder(h).setTitle("Первое подключение")
       .setMessage(server+":"+number+"\n\n"+seen+"\n\nСверь отпечаток ключа сервера с данными администратора VPS. При несовпадении нажми «Отмена».")
       .setPositiveButton("Совпадает",(d,i)->{
        if(server.equalsIgnoreCase(host.getText().toString().trim())&&(""+number).equals(port.getText().toString()))connect(seen);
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
   }finally{Arrays.fill(pass,(byte)0);}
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
   identity=selected;passwordTitle.setText("Парольная фраза ключа");secret.setContentDescription(passwordTitle.getText());keyButton.setText("Вернуться к входу по паролю");secret.setHint("");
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
 void offerExport(Uri selected){
  if(selected==null||!"content".equals(selected.getScheme())||!"media".equals(selected.getAuthority()))return;
  String type;
  try{type=h.getContentResolver().getType(selected);}catch(RuntimeException e){return;}
  if(!"video/mp4".equals(type)){message.setText("Готовый MP4 недоступен.");return;}
  PhoneSftp c=client;
  if(c==null||!c.online()){
   pendingExport=selected;message.setText("Подключись к VPS. Затем приложение спросит, отправить ли готовый ролик.");return;
  }
  if(busy){message.setText("Дождись завершения текущей передачи.");return;}
  new AlertDialog.Builder(h).setTitle("Отправить готовый ролик?")
   .setMessage(host.getText()+" · /INPUT\nФайл будет отправлен отдельной копией.")
   .setPositiveButton("Отправить",(d,i)->upload(c,selected,"mp4")).setNegativeButton("Отмена",null).show();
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
