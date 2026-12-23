package com.andrikmetal.eyelocal;

import android.app.Activity;
import android.content.*;
import android.content.pm.ProviderInfo;
import android.database.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.file.Files;
import java.util.function.BooleanSupplier;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowContentResolver;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w393dp-h760dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class StudioConsoleTest {
 static <T extends View>T find(View root,Class<T> cls,String match){
  if(cls.isInstance(root)&&(match==null||match.contentEquals(root.getContentDescription()==null?"":root.getContentDescription())
    ||root instanceof TextView t&&match.contentEquals(t.getText())))return cls.cast(root);
  if(root instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){T hit=find(g.getChildAt(i),cls,match);if(hit!=null)return hit;}
  return null;
 }
 static void click(View root,String text){Button b=find(root,Button.class,text);assertNotNull(text,b);b.performClick();}
 static boolean touch(View v,int act,float x,float y){MotionEvent m=MotionEvent.obtain(0,0,act,x,y,0);try{return v.onTouchEvent(m);}finally{m.recycle();}}
 static void ready(BooleanSupplier condition)throws Exception{
  long start=System.nanoTime();while(!condition.getAsBoolean()&&(System.nanoTime()-start)<25e9){shadowOf(Looper.getMainLooper()).idle();Thread.sleep(10);}
  assertTrue("Worker didn't finish",condition.getAsBoolean());
 }
 static void layout(View v,int w,int h){
  v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(Math.max(0,h),h<0?View.MeasureSpec.UNSPECIFIED:View.MeasureSpec.EXACTLY));
  v.layout(0,0,w,h<0?v.getMeasuredHeight():h);
 }
 static Bitmap snapshot(View v){Bitmap b=Bitmap.createBitmap(v.getWidth(),v.getHeight(),Bitmap.Config.ARGB_8888);v.draw(new Canvas(b));return b;}
 static void writePng(View v,String name)throws Exception{
  String out=System.getenv("ANDRIK_SCREENSHOT_DIR");File folder=out==null?new File("build/reports/studio"):new File(out);
  if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException("Unable to create screenshot directory");
  try(var stream=new FileOutputStream(new File(folder,name))){Bitmap b=snapshot(v);assertTrue(b.compress(Bitmap.CompressFormat.PNG,95,stream));b.recycle();}
 }
 static class FilesProvider extends ContentProvider {
  final File file;final boolean publish; boolean pending,published;
  FilesProvider(Context c,String authority,File file,boolean publish){
   this.file=file;this.publish=publish;ProviderInfo info=new ProviderInfo();info.authority=authority;info.exported=false;
   attachInfo(c,info);ShadowContentResolver.registerProviderInternal(authority,this);
  }
  public boolean onCreate(){return true;}
  public Cursor query(Uri u,String[] p,String w,String[] a,String o){var m=new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME});m.addRow(new Object[]{file.getName()});return m;}
  public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
   return ParcelFileDescriptor.open(file,mode.contains("w")&&publish?ParcelFileDescriptor.MODE_READ_WRITE|ParcelFileDescriptor.MODE_CREATE|ParcelFileDescriptor.MODE_TRUNCATE:ParcelFileDescriptor.MODE_READ_ONLY);
  }
  public String getType(Uri u){return "audio/wav";}
  public Uri insert(Uri u,ContentValues v){if(!publish)throw new UnsupportedOperationException();pending=Integer.valueOf(1).equals(v.getAsInteger(MediaStore.Audio.Media.IS_PENDING));return ContentUris.withAppendedId(u,12);}
  public int update(Uri u,ContentValues v,String q,String[] a){published=pending&&Integer.valueOf(0).equals(v.getAsInteger(MediaStore.Audio.Media.IS_PENDING));return 1;}
  public int delete(Uri u,String q,String[] a){return publish&&file.delete()?1:0;}
 }
 @Test public void actualStudioControlsPreviewThenExportSameWavAndPersist()throws Exception{
  Context app=RuntimeEnvironment.getApplication();var prefs=app.getSharedPreferences("andrik_mastering",Context.MODE_PRIVATE);
  prefs.edit().clear().putInt("slot",12).apply();
  File wav=new File(app.getCacheDir(),"Аудиотест.wav"), exported=new File(app.getCacheDir(),"exported.wav");
  int rate=44100,n=rate;
  try(var out=new DataOutputStream(new FileOutputStream(wav))){
   out.writeBytes("RIFF");out.writeInt(Integer.reverseBytes(36+2*n));out.writeBytes("WAVEfmt ");out.writeInt(Integer.reverseBytes(16));
   out.writeShort(Short.reverseBytes((short)1));out.writeShort(Short.reverseBytes((short)1));out.writeInt(Integer.reverseBytes(rate));out.writeInt(Integer.reverseBytes(rate*2));
   out.writeShort(Short.reverseBytes((short)2));out.writeShort(Short.reverseBytes((short)16));out.writeBytes("data");out.writeInt(Integer.reverseBytes(2*n));
   for(int f=0;f<n;f++)out.writeShort(Short.reverseBytes((short)(4000*Math.sin(2*Math.PI*1000*f/rate)+1500*Math.sin(2*Math.PI*80*f/rate))));
  }
  byte[] original=Files.readAllBytes(wav.toPath());new FilesProvider(app,"andrik.eq.test",wav,false);
  FilesProvider media=new FilesProvider(app,"media",exported,true);
  try(var page=Robolectric.buildActivity(MasteringActivity.class).setup()){
   var screen=page.get();View root=screen.getWindow().getDecorView();
   click(root,"Выбрать трек");int req=shadowOf(screen).getNextStartedActivityForResult().requestCode;
   screen.onActivityResult(req,Activity.RESULT_OK,new Intent().setData(Uri.parse("content://andrik.eq.test/input")));
   ready(()->{TextView s=find(root,TextView.class,"Анализ готов: "+wav.getName());return s!=null;});
   click(root,"Профи");
   StudioEqPanel eq=find(root,StudioEqPanel.class,null);assertTrue(eq.isShown());
   int w=Home.px(screen,360);layout(eq,w,-1);snapshot(eq).recycle();
   View bank=find(eq,View.class,"Передаточная кривая и 10 фейдеров. Точная настройка ползунком ниже.");
   float left=Home.px(screen,21),step=(bank.getWidth()-left-Home.px(screen,5))/10f;
   float x=left+5.5f*step,top=Home.px(screen,84),bottom=bank.getHeight()-Home.px(screen,21);
   assertTrue(touch(bank,MotionEvent.ACTION_DOWN,x,top+.25f*(bottom-top)));
   touch(bank,MotionEvent.ACTION_UP,x,top+.25f*(bottom-top));assertEquals(3,MasterDsp.Graphic.gain(eq.state(),5),.01);
   for(String label:new String[]{"Бас","Середина","Верх"}){
    View knob=find(eq,SeekBar.class,label+", усиление");assertTrue(knob.isShown());
    int move=Home.px(screen,label.equals("Бас")?20:label.equals("Середина")?10:-10);
    touch(knob,MotionEvent.ACTION_DOWN,30,50);touch(knob,MotionEvent.ACTION_MOVE,30,50-move);touch(knob,MotionEvent.ACTION_UP,30,50-move);
   }
   assertEquals(2,MasterDsp.Graphic.gain(eq.state(),10),.01);
   assertFalse("Hide legacy number inputs on entry",find(root,EditText.class,"Частота, Гц").isShown());
   // Verify bypass keeps saved fader positions; three tone controls remain independent.
   click(eq,"10 полос · вкл");assertTrue((eq.state()&MasterDsp.Graphic.BYPASS)!=0);click(eq,"10 полос · выкл");
   writePng(eq,"ANDRIK-147-EQ.png");
   find(root,CheckBox.class,"Двухпроходная нормализация").setChecked(false);
   click(root,"+  Сохранение профиля");click(root,"Сохранить настройки профиля");
   var saved=MasterPresets.decode(prefs.getString("profile.12",null),null);assertNotNull(saved);assertEquals(eq.state(),saved.dsp().studio());
   assertEquals(4,saved.dsp().bassDb(),.01);assertEquals(-2,saved.dsp().trebleDb(),.01);assertFalse(saved.normalize());
   click(root,"Прослушать текущую обработку");
   ready(()->find(root,TextView.class,"Обработанная версия готова к сравнению.")!=null);
   var compareField=MasteringActivity.class.getDeclaredField("compareFile");compareField.setAccessible(true);
   File preview=(File)compareField.get(screen);assertTrue(preview.isFile());
   byte[] rendered=Files.readAllBytes(preview.toPath());double[] energy={0};int[] index={0};
   try(var in=new ByteArrayInputStream(rendered)){
    MasterWav.read(in,(r,ch,l,rt)->{if(index[0]++>n/2)energy[0]+=l*Math.sin(2*Math.PI*1000*(index[0]-1)/rate);},()->false);
   }
   assertEquals(5,20*Math.log10((energy[0]*4/n)/(4000d/32768)),.12);
   click(root,"Экспорт MP3, WAV или FLAC");click(root,"Экспортировать выбранный трек");
   ready(()->find(root,TextView.class,"Файл экспортирован.")!=null);
   assertTrue(media.published);assertArrayEquals(rendered,Files.readAllBytes(exported.toPath()));assertArrayEquals(original,Files.readAllBytes(wav.toPath()));
  }finally{wav.delete();exported.delete();prefs.edit().clear().apply();}
 }
}
