package com.andrikmetal.eyelocal;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import androidx.media3.common.Effect;
import androidx.media3.common.OverlaySettings;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.Size;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.BitmapOverlay;
import androidx.media3.effect.OverlayEffect;
import androidx.media3.effect.StaticOverlaySettings;
import androidx.media3.effect.TextureOverlay;
import androidx.media3.transformer.Effects;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Shared composition-clock overlays. Nothing is written to original media. */
@UnstableApi
final class BrandOverlay {
 private BrandOverlay(){}
 static Effects append(Context app,Effects base,BrandKit.Settings settings,long durationMs)throws IOException{
  if(settings==null||!settings.enabled()||durationMs<=0)return base;
  List<TextureOverlay> layers=new ArrayList<>(2);
  if(settings.cardEnabled())layers.add(new Card(settings,durationMs));
  if(settings.logoEnabled())layers.add(new Logo(settings,decode(app,settings.logo())));
  ArrayList<Effect> all=new ArrayList<>(base.videoEffects);all.add(new OverlayEffect(layers));
  return new Effects(base.audioProcessors,all);
 }
 /** A bounded software decode works with local SAF without copying the original. */
 static Bitmap decode(Context context,android.net.Uri uri)throws IOException{
  if(uri==null||!"content".equals(uri.getScheme()))throw new IOException("Выбери логотип через системное меню «Файлы».");
  try{
   return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.getContentResolver(),uri),(decoder,info,source)->{
    int w=info.getSize().getWidth(),h=info.getSize().getHeight();
    if(w<1||h<1||Math.max(w,h)>16_384||1L*w*h>64_000_000L||info.isAnimated())
     throw new IllegalArgumentException("Логотип слишком большой или анимирован.");
    int longest=Math.max(w,h);
    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
    if(longest>640)decoder.setTargetSize(Math.max(1,Math.round(640f*w/longest)),Math.max(1,Math.round(640f*h/longest)));
   });
  }catch(IOException|RuntimeException ex){
   throw new IOException("Логотип недоступен. Выбери статический PNG, JPG или WebP через «Файлы», либо выключи логотип.",ex);
  }
 }
 private static final class Logo extends BitmapOverlay {
  private final BrandKit.Settings settings;
  private final Bitmap source;
  private Bitmap cached;
  private final OverlaySettings anchor;
  Logo(BrandKit.Settings s,Bitmap source){
   settings=s;this.source=source;
   boolean right=BrandPolicy.right(s.logoPosition()),top=BrandPolicy.top(s.logoPosition());
   float x=right?1f:-1f,y=top?1f:-1f;
   anchor=new StaticOverlaySettings.Builder().setBackgroundFrameAnchor(.92f*x,.9f*y).setOverlayFrameAnchor(x,y).build();
  }
  @Override public void configure(Size size){
   int edge=Math.max(1,Math.min(size.getWidth(),size.getHeight()));
   int longest=Math.max(source.getWidth(),source.getHeight());
   float scale=Math.min(640f,edge*BrandKit.LOGO_SCALES[settings.logoScale()]/100f)/longest;
   int w=Math.max(1,Math.round(source.getWidth()*scale)),h=Math.max(1,Math.round(source.getHeight()*scale));
   if(cached!=null&&cached.getWidth()==w&&cached.getHeight()==h)return;
   if(cached!=null&&cached!=source)cached.recycle();
   cached=Bitmap.createScaledBitmap(source,w,h,true);
  }
  @Override public Bitmap getBitmap(long timeUs){return cached==null?source:cached;}
  @Override public OverlaySettings getOverlaySettings(long timeUs){return anchor;}
  // Keep the bounded template for a player that re-creates its effects after a seek.
  @Override public void release()throws VideoFrameProcessingException{
   try{super.release();}finally{if(cached!=null&&cached!=source)cached.recycle();cached=null;}
  }
 }
 private static final class Card extends BitmapOverlay {
  private final BrandKit.Settings settings;
  private final long total,window;
  private final List<String> start,finish;
  private final OverlaySettings[] alpha=new OverlaySettings[33];
  private Bitmap opening,closing,clear;
  private int frameW=720,frameH=1280;
  Card(BrandKit.Settings s,long durationMs){
   settings=s;
   total=Math.min(600_000,Math.max(0,durationMs))*1000;
   List<String> title=new ArrayList<>();
   if(s.showTitles()&&!Compat166.blank(s.song()))title.add(s.song());
   if(s.showTitles()&&!Compat166.blank(s.album()))title.add(s.album());
   start=s.intro()?List.copyOf(title):List.of();
   if(s.showLinks())title.addAll(s.links());
   finish=s.outro()?List.copyOf(title):List.of();
   window=BrandPolicy.windowUs(durationMs,s.seconds(),!start.isEmpty(),!finish.isEmpty());
   for(int i=0;i<alpha.length;i++)alpha[i]=new StaticOverlaySettings.Builder().setAlphaScale(i/(float)(alpha.length-1)).build();
  }
  @Override public void configure(Size size){
   if(size.getWidth()==frameW&&size.getHeight()==frameH)return;
   recycle();frameW=size.getWidth();frameH=size.getHeight();
  }
  @Override public Bitmap getBitmap(long timeUs){
   int active=slot(timeUs);
   if(active==1){if(opening==null)opening=draw(start);return opening;}
   if(active==2){if(closing==null)closing=draw(finish);return closing;}
   if(clear==null)clear=Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888);
   return clear;
  }
  private int slot(long timeUs){
   if(timeUs<0||timeUs>=total)return 0;
   if(!start.isEmpty()&&timeUs<window)return 1;
   if(!finish.isEmpty()&&timeUs>=total-window)return 2;
   return 0;
  }
  @Override public OverlaySettings getOverlaySettings(long timeUs){
   int active=slot(timeUs);
   float value=active==1?BrandPolicy.alpha(timeUs,0,window):active==2?BrandPolicy.alpha(timeUs,total-window,total):0;
   return alpha[Math.round(value*(alpha.length-1))];
  }
  private Bitmap draw(List<String> labels){
   int edge=Math.max(2,Math.min(frameW,frameH));
   int width=Math.max(1,Math.min(1400,Math.round(frameW*.82f)));
   int padding=Math.max(1,Math.min(width/5,Math.round(edge*.045f))),textW=Math.max(1,width-2*padding);
   List<StaticLayout> blocks=new ArrayList<>(labels.size());
   int height=padding*2;
   int gap=Math.max(1,padding/3);
   for(int i=0;i<labels.size();i++){
    TextPaint paint=new TextPaint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
    paint.setColor(i==0?0xfff6fbff:i==1?0xffd3e2e8:BrandKit.ACCENTS[settings.palette()]);
    paint.setTypeface(Typeface.create(BrandKit.FONT_FAMILIES[settings.font()],i==0?Typeface.BOLD:Typeface.NORMAL));
    paint.setTextSize(Math.max(1,Math.min(64,edge*(i==0?.047f:.031f))));
    String words=labels.get(i);
    StaticLayout block=StaticLayout.Builder.obtain(words,0,words.length(),paint,textW)
     .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(true).setEllipsize(TextUtils.TruncateAt.END)
     .setMaxLines(i==0?2:1).build();
    blocks.add(block);height+=block.getHeight()+(i==0?0:gap);
   }
   Bitmap image=Bitmap.createBitmap(width,Math.max(1,height),Bitmap.Config.ARGB_8888);
   Canvas c=new Canvas(image);
   Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
   float corner=Math.max(1,padding*.55f);
   paint.setShader(new LinearGradient(0,0,width,height,BrandKit.BACKGROUNDS[settings.palette()],0xff0a1220,Shader.TileMode.CLAMP));
   c.drawRoundRect(0,0,width,height,corner,corner,paint);paint.setShader(null);
   paint.setColor(BrandKit.ACCENTS[settings.palette()]);
   float bar=Math.max(1f,edge*.004f);c.drawRoundRect(width*.36f,padding*.3f,width*.64f,padding*.3f+bar,bar,bar,paint);
   c.translate(padding,padding);
   for(var block:blocks){block.draw(c);c.translate(0,block.getHeight()+gap);}
   return image;
  }
  private void recycle(){
   if(opening!=null)opening.recycle();if(closing!=null)closing.recycle();if(clear!=null)clear.recycle();
   opening=closing=clear=null;
  }
  @Override public void release()throws VideoFrameProcessingException{try{super.release();}finally{recycle();}}
 }
}
