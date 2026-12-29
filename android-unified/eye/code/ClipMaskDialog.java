package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Edit a mask against the current source frame without mutating the draft until Apply. */
final class ClipMaskDialog {
 private ClipMaskDialog(){}
 static void show(Home home,Uri uri,long at,int turn,float ratio,boolean crop,ClipMask.Settings initial,
                  Consumer<ClipMask.Settings> apply){
  int pad=MontageUi.dp(home,14);
  LinearLayout body=MontageUi.column(home);body.setPadding(pad,0,pad,pad);
  ScrollView scroll=new ScrollView(home);scroll.addView(body);
  var state=new ClipMask.Settings[]{initial};
  Frame frame=new Frame(home,turn,ratio,crop);frame.state=initial;
  body.addView(frame,new LinearLayout.LayoutParams(-1,MontageUi.dp(home,180)));
  TextView info=MontageUi.label(body,"Кадр под указателем · чёрный фон за маской",13,MontageUi.SUB);
  RadioGroup shapes=new RadioGroup(home);
  String[] names={"Без маски","Круг","Прямоугольник"};
  for(int n=0;n<names.length;n++){
   RadioButton b=new RadioButton(home);b.setId(View.generateViewId());b.setText(names[n]);b.setTextColor(MontageUi.INK);
   b.setMinHeight(MontageUi.dp(home,48));shapes.addView(b);
  }
  body.addView(shapes);shapes.check(shapes.getChildAt(initial.shape()).getId());
  final int[] shape={initial.shape()};
  final int[] values={initial.x(),initial.y(),initial.size(),initial.feather()};
  CheckBox invert=new CheckBox(home);invert.setText("Инвертировать маску");invert.setTextColor(MontageUi.INK);invert.setChecked(initial.invert());
  invert.setMinHeight(MontageUi.dp(home,48));body.addView(invert);
  LinearLayout controls=MontageUi.column(home);body.addView(controls);
  Runnable update=()->{
   state[0]=new ClipMask.Settings(shape[0],values[0],values[1],values[2],values[3],invert.isChecked());
   frame.state=state[0];frame.invalidate();
   controls.setVisibility(state[0].active()?View.VISIBLE:View.GONE);
   invert.setVisibility(state[0].active()?View.VISIBLE:View.GONE);
  };
  String[] labels={"Положение по горизонтали","Положение по вертикали","Размер","Мягкость края"};
  for(int i=0;i<values.length;i++){
   final int index=i;
   slider(controls,labels[i],i==2?10:0,i==3?35:100,values[i],n->{values[index]=n;update.run();});
  }
  shapes.setOnCheckedChangeListener((group,id)->{
   for(int i=0;i<shapes.getChildCount();i++)if(shapes.getChildAt(i).getId()==id){shape[0]=i;break;}
   update.run();
  });
  invert.setOnCheckedChangeListener((b,on)->update.run());update.run();
  AlertDialog dialog=new AlertDialog.Builder(home).setTitle("Маска клипа")
   .setView(scroll).setNegativeButton("Отмена",null)
   .setPositiveButton("Применить",(d,w)->apply.accept(state[0])).show();
  new Thread(()->{
   Bitmap picture=null;
   try(MediaMetadataRetriever r=new MediaMetadataRetriever()){
    r.setDataSource(home,uri);
    int w=Integer.parseInt(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
    int h=Integer.parseInt(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
    String rotation=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
    if("90".equals(rotation)||"270".equals(rotation)){int tmp=w;w=h;h=tmp;}
    float scale=Math.min(1f,480f/Math.max(w,h));
    picture=r.getScaledFrameAtTime(at*1000L,MediaMetadataRetriever.OPTION_CLOSEST,
     Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)));
   }catch(Exception ignored){}
   Bitmap decoded=picture;
   home.runOnUiThread(()->{
    if(!dialog.isShowing()){if(decoded!=null)decoded.recycle();return;}
    if(decoded==null){info.setText("Кадр недоступен. Маску можно проверить в предпросмотре проекта.");return;}
    frame.bitmap=decoded;frame.invalidate();
   });
  },"eye-mask-frame").start();
 }
 private static void slider(LinearLayout body,String name,int min,int max,int value,IntConsumer change){
  Context c=body.getContext();
  TextView label=MontageUi.label(body,name+" · "+value+"%",14,MontageUi.SUB);
  SeekBar bar=new SeekBar(c);bar.setMin(min);bar.setMax(max);bar.setProgress(value);
  bar.setMinHeight(MontageUi.dp(c,42));bar.setContentDescription(name);body.addView(bar);
  bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   @Override public void onProgressChanged(SeekBar s,int n,boolean user){label.setText(name+" · "+n+"%");change.accept(n);}
   @Override public void onStartTrackingTouch(SeekBar s){}
   @Override public void onStopTrackingTouch(SeekBar s){}
  });
 }
 private static final class Frame extends View {
  private final int turn;
  private final float ratio;
  private final boolean crop;
  private final Paint image=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
  private final Paint shade=new Paint();
  private Bitmap shadeBitmap;
  private ClipMask.Settings shadeState;
  private int shadeW,shadeH;
  private final int[] shadePixels=new int[480*480];
  private void updateShade(float w,float h){
   float factor=Math.min(1f,480f/Math.max(w,h));
   int bw=Math.max(1,Math.round(w*factor)),bh=Math.max(1,Math.round(h*factor));
   if(state.equals(shadeState)&&shadeW==bw&&shadeH==bh&&shadeBitmap!=null)return;
   if(shadeBitmap==null||shadeW!=bw||shadeH!=bh){
    if(shadeBitmap!=null)shadeBitmap.recycle();
    shadeBitmap=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888);
   }
   for(int y=0;y<bh;y++)for(int x=0;x<bw;x++)
    shadePixels[y*bw+x]=ClipMaskPreview166.blackAlpha(state,(x+.5f)/bw,(y+.5f)/bh,w,h)<<24;
   shadeBitmap.setPixels(shadePixels,0,bw,0,0,bw,bh);
   shadeW=bw;shadeH=bh;shadeState=state;
  }
  @Override protected void onDetachedFromWindow(){
   super.onDetachedFromWindow();if(shadeBitmap!=null){shadeBitmap.recycle();shadeBitmap=null;}
   if(bitmap!=null){bitmap.recycle();bitmap=null;}
  }
  Bitmap bitmap;
  ClipMask.Settings state=ClipMask.Settings.NONE;
  Frame(Context c,int turn,float ratio,boolean crop){
   super(c);this.turn=turn;this.ratio=ratio;this.crop=crop;
   setContentDescription("Предпросмотр маски кадра");
  }
  @Override protected void onDraw(Canvas c){
   super.onDraw(c);c.drawColor(MontageUi.PAGE);
   float w=Math.min(getWidth(),getHeight()*ratio);
   if(w<=0)return;
   float h=w/ratio;
   c.save();c.translate((getWidth()-w)/2f,(getHeight()-h)/2f);
   c.clipRect(0,0,w,h);c.drawColor(0xff000000);
   if(bitmap!=null){
    c.save();c.translate(w/2,h/2);c.rotate(90f*turn);
    float bw=bitmap.getWidth(),bh=bitmap.getHeight();
    float sx=(turn%2==0?w:h)/bw,sy=(turn%2==0?h:w)/bh;
    float scale=crop?Math.max(sx,sy):Math.min(sx,sy);
    float hw=scale*bw/2,hh=scale*bh/2;
    c.drawBitmap(bitmap,null,new RectF(-hw,-hh,hw,hh),image);c.restore();
   }
   if(state.active()){
    updateShade(w,h);
    shade.setFilterBitmap(true);
    c.drawBitmap(shadeBitmap,null,new RectF(0,0,w,h),shade);
   }
   c.restore();
  }
 }
}
