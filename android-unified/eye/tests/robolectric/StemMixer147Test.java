package com.andrikmetal.eyelocal;
import android.app.*;
import android.content.*;
import android.database.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34,qualifiers="w393dp-h850dp-xhdpi")
public class StemMixer147Test {
 static Context app(){return RuntimeEnvironment.getApplication();}
 @Before public void clear(){app().getSharedPreferences("studioStemMixer147",0).edit().clear().commit();}
 static View find(View v,String tag){if(tag.contentEquals(v.getContentDescription()==null?"":v.getContentDescription())||
   v instanceof TextView t&&tag.contentEquals(t.getText()))return v;
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){View hit=find(g.getChildAt(i),tag);if(hit!=null)return hit;}return null;}
 static void idleUntil(java.util.function.BooleanSupplier ready)throws Exception{long stop=System.nanoTime()+12_000_000_000L;
  do{shadowOf(Looper.getMainLooper()).idle();if(ready.getAsBoolean())return;Thread.sleep(25);}while(System.nanoTime()<stop);fail("Expected mixer state");}
 static File source(Context c,int index,int rate,int secs)throws Exception{
  long n=(long)rate*secs;File raw=File.createTempFile("stem-fixture",".pcm",c.getCacheDir());
  try(DataOutputStream d=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(raw)))){
   for(int f=0;f<n;f++){float env=(float)(.13+.25*Math.pow(Math.sin(f/(double)rate*(3+index)),2));
    d.writeFloat((float)(env*Math.sin(f*2*Math.PI*180/rate)));}}
  File wav=File.createTempFile("studio-fixture",".wav",c.getCacheDir());
  MasterFormats.write(raw,wav,rate,rate,1,n,1,MasterFormats.Format.WAV24,false,()->false);raw.delete();return wav;
 }
 static class FilesProvider extends ContentProvider{
  final File dir,source;File saved;boolean published;FilesProvider(File d,File s){dir=d;source=s;}
  public boolean onCreate(){return true;}
  public Cursor query(Uri u,String[] p,String w,String[] a,String o){MatrixCursor m=new MatrixCursor(new String[]{"_display_name"});m.addRow(new Object[]{"Партия.wav"});return m;}
  public String getType(Uri u){return "audio/wav";}
  public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
   return ParcelFileDescriptor.open(source!=null?source:saved,"r".equals(mode)?ParcelFileDescriptor.MODE_READ_ONLY:
     ParcelFileDescriptor.MODE_READ_WRITE|ParcelFileDescriptor.MODE_CREATE|ParcelFileDescriptor.MODE_TRUNCATE);}
  public Uri insert(Uri u,ContentValues v){try{saved=File.createTempFile("mixed-",".wav",dir);}catch(IOException e){throw new RuntimeException(e);}return Uri.withAppendedPath(u,"615");}
  public int update(Uri u,ContentValues v,String s,String[] a){published=v.getAsInteger("is_pending")==0;return 1;}
  public int delete(Uri u,String s,String[] a){if(saved!=null)saved.delete();return 1;}
 }
 static void register(FilesProvider p,String auth){var info=new android.content.pm.ProviderInfo();info.authority=auth;info.exported=true;p.attachInfo(app(),info);
  ShadowContentResolver.registerProviderInternal(auth,p);}
 @Test public void safImportGainSoloMuteExportAndReopen()throws Exception{
  File original=source(app(),0,48000,1);byte[] before=java.nio.file.Files.readAllBytes(original.toPath());
  register(new FilesProvider(app().getCacheDir(),original),"andrik.mixer.fixture");
  var media=new FilesProvider(app().getCacheDir(),null);register(media,"media");
  try(var page=Robolectric.buildActivity(StemMixerActivity.class).setup()){
   var a=page.get();View root=a.getWindow().getDecorView();find(root,"Открыть монтажный стол").performClick();find(root,"Информация о разделении и модели").performClick();ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick();org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();find(root,"Добавить файл: Гитара").performClick();
   var req=shadowOf(a).getNextStartedActivityForResult();assertEquals("audio/*",req.intent.getType());
   a.onActivityResult(req.requestCode,Activity.RESULT_OK,new Intent().setData(Uri.parse("content://andrik.mixer.fixture/sample")));
   idleUntil(()->find(root,"Соло: Гитара")!=null);find(root,"Соло: Гитара").performClick();assertTrue(find(root,"Соло: Гитара").isSelected());
   find(root,"Заглушить: Гитара").performClick();assertTrue(new StemSession(app()).load()[1].mute());
   find(root,"Заглушить: Гитара").performClick();
   SeekBar f=(SeekBar)find(root,"Громкость: Гитара");assertEquals(48,f.getProgress());
   // Keyboard/d-pad drives the same fromUser branch as dragging.
   f.onKeyDown(KeyEvent.KEYCODE_DPAD_RIGHT,new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT));
   assertTrue(new StemSession(app()).load()[1].db()>0);
   find(root,"Экспорт микса · WAV").performClick();ShadowAlertDialog.getLatestAlertDialog().getButton(-1).performClick();
   idleUntil(()->find(root,"WAV сохранён: Music/ANDRIK Studio/MASTERING")!=null);assertTrue(media.published);
   try(FileInputStream in=new FileInputStream(media.saved)){var info=MasterWav.read(in,(rate,channels,left,right)->{},()->false);
    assertEquals(44100,info.rate());assertEquals(44100,info.frames());assertEquals(2,info.channels());assertEquals(24,info.bits());}
   assertArrayEquals(before,java.nio.file.Files.readAllBytes(original.toPath()));
  }try(var second=Robolectric.buildActivity(StemMixerActivity.class).setup()){assertNotNull(find(second.get().getWindow().getDecorView(),"Соло: Гитара"));}
 }
 @Test public void separationRequiresConfirmationAndUsesSystemPicker(){
  try(var page=Robolectric.buildActivity(StemMixerActivity.class).setup()){
   var a=page.get();var root=a.getWindow().getDecorView();find(root,"Разделить MP3 / WAV  ·  ИИ").performClick();
   var dialog=ShadowAlertDialog.getLatestAlertDialog();assertNotNull(dialog);assertNull(shadowOf(a).getNextStartedActivityForResult());
   find(dialog.getWindow().getDecorView(),"Точный · 4 партии   /   SCNet").performClick();
   dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();shadowOf(Looper.getMainLooper()).idle();var req=shadowOf(a).getNextStartedActivityForResult();
   assertEquals(Intent.ACTION_OPEN_DOCUMENT,req.intent.getAction());assertEquals(18,req.requestCode);assertEquals("audio/*",req.intent.getType());
  }
 }
 @Test public void actualSamplesUseSoloOnlyForAuditionAndKeepIndependentGains()throws Exception{
  File[] files=new File[6];for(int i=0;i<2;i++){
   files[i]=File.createTempFile("stem-test",".pcm",app().getCacheDir());try(DataOutputStream d=new DataOutputStream(new FileOutputStream(files[i]))){
    for(int k=0;k<(i==0?1028:1024);k++){d.writeFloat(i==0?.1f:.2f);d.writeFloat(i==0?.03f:.05f);}}}
  var levels=new StemMix.Levels(new float[]{0,6,0,0,0,0},new boolean[6],1);
  try(var play=new StemMix.Reader(files,1023);var render=new StemMix.Reader(files,1023)){
   float[] p=new float[2048],r=new float[2048];assertEquals(5,play.read(p,levels,true));assertEquals(5,render.read(r,levels,false));
   assertEquals(.2*Math.pow(10,.3),p[0],.000001);assertEquals(.1+p[0],r[0],.000001);assertEquals(0,p[2],.000001);
   assertEquals(.03,r[3],.000001);assertEquals(0,render.read(r,levels,false));}
  boolean[] soloMuted=new boolean[6];soloMuted[1]=true;
  var auditionMuted=new StemMix.Levels(new float[6],soloMuted,1);assertEquals(1,auditionMuted.gain(1,true),0);assertEquals(0,auditionMuted.gain(1,false),0);
  boolean[] m=new boolean[6];m[0]=true;try(var x=new StemMix.Reader(files,0)){float[] r=new float[2048];x.read(r,new StemMix.Levels(new float[6],m,-1),false);assertEquals(.2,r[0],.000001);}
 }
 @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) public void studioConsoleDrawsWithRealWaves()throws Exception{
  StemSession session=new StemSession(app());for(int i:new int[]{0,1,2,3}){
   File wav=source(app(),i,44100,i==1?4:7);session.loadLane(i,Uri.fromFile(wav),()->false,t->{});wav.delete();}
  session.setGain(1,3);
  try(var page=Robolectric.buildActivity(StemMixerActivity.class).setup()){
   View root=page.get().getWindow().getDecorView();
   // Compact inspector follows the selected waveform instead of displaying six long channel strips.
   find(root,"Волна и перемотка: Гитара").performClick();find(root,"Соло: Гитара").performClick();
   find(root,"Точный диапазон").performClick();AlertDialog range=ShadowAlertDialog.getLatestAlertDialog();
   ((EditText)find(range.getWindow().getDecorView(),"Начало диапазона")).setText("1");
   ((EditText)find(range.getWindow().getDecorView(),"Конец диапазона")).setText("3");
   range.getButton(-1).performClick();
   find(root,"Затухание в диапазоне").performClick();
   root.measure(View.MeasureSpec.makeMeasureSpec(786,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1700,View.MeasureSpec.EXACTLY));root.layout(0,0,786,1700);
   View ruler=find(root,"Шкала времени");View wave=find(root,"Волна и перемотка: Гитара");
   int[] rx=new int[2],wx=new int[2];ruler.getLocationOnScreen(rx);wave.getLocationOnScreen(wx);
   assertEquals(rx[0],wx[0]);assertEquals(ruler.getWidth(),wave.getWidth());
   Bitmap bm=Bitmap.createBitmap(786,1700,Bitmap.Config.ARGB_8888);root.draw(new Canvas(bm));assertTrue(find(root,"Снять Solo").isShown());
   String path=System.getenv("ANDRIK_MIXER_SCREENSHOT");if(path!=null&&!path.isBlank())try(OutputStream out=new FileOutputStream(path)){
    assertTrue(bm.compress(Bitmap.CompressFormat.PNG,100,out));}bm.recycle();
  }
 }
}
