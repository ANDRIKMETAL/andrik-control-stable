package com.andrikmetal.eyelocal;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.os.Bundle;
import androidx.media3.common.Effect;
import androidx.media3.common.OverlaySettings;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.Size;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.BitmapOverlay;
import androidx.media3.effect.OverlayEffect;
import androidx.media3.effect.StaticOverlaySettings;
import androidx.media3.transformer.Effects;
import java.util.ArrayList;
import java.util.List;

@UnstableApi
final class StudioVisualizer extends BitmapOverlay {
 record Settings(boolean enabled,int color,int intensity,long delay,boolean loop,SpectrumPolicy.Spectrum bandData,
                 CreativeAtmosphereSpec.Config atmosphere){
  Settings(boolean enabled,int color,int intensity,long delay,boolean loop,SpectrumPolicy.Spectrum bandData){
   this(enabled,color,intensity,delay,loop,bandData,new CreativeAtmosphereSpec.Config(0,0,1));
  }
  static final Settings DEFAULT=new Settings(false,0xff78eadb,65,0,false,new SpectrumPolicy.Spectrum(new byte[0],0));
  Settings {
   color|=0xff000000;intensity=Math.max(10,Math.min(100,intensity));delay=Math.max(0,Math.min(delay,MontagePolicy.MAX_MS));
   if(bandData==null)bandData=new SpectrumPolicy.Spectrum(new byte[0],0);
   if(atmosphere==null)atmosphere=new CreativeAtmosphereSpec.Config(0,0,1);
  }
  boolean active(){return enabled&&bandData.rows()>0;}
  boolean rendering(){return active()||atmosphere.enabled();}
  Bundle save(){
   Bundle b=new Bundle();b.putBoolean("enabled",enabled);b.putInt("color",color);b.putInt("intensity",intensity);
   b.putInt("visDelay",(int)delay);b.putBoolean("loop",loop);b.putInt("musicMs",bandData.musicMs());
   if(active())b.putString("samples",bandData.encode());
   b.putInt("atmo",atmosphere.mode());b.putInt("atmoColor",atmosphere.color());b.putInt("atmoStrength",atmosphere.strength());b.putInt("atmoSpeed",atmosphere.speed());b.putBoolean("atmoReverse",atmosphere.reverse());
   return b;
  }
  static Settings restore(Bundle b){
   if(b==null)return DEFAULT;
   return new Settings(b.getBoolean("enabled"),b.getInt("color",DEFAULT.color()),b.getInt("intensity",65),
    b.getInt("visDelay"),b.getBoolean("loop"),SpectrumPolicy.decode(b.getString("samples"),b.getInt("musicMs")),
    new CreativeAtmosphereSpec.Config(b.getInt("atmo"),b.getInt("atmoColor"),b.getInt("atmoStrength",1),b.getInt("atmoSpeed",1),b.getBoolean("atmoReverse")));
  }
  Settings timing(long ms){return new Settings(enabled,color,intensity,ms,ms==0,bandData,atmosphere);}
  Settings atmosphere(CreativeAtmosphereSpec.Config config){return new Settings(enabled,color,intensity,delay,loop,bandData,config);}
  Settings noSpectrum(){return DEFAULT.atmosphere(atmosphere);}
 }
 static Effects withEffects(Effects effects,Settings config,long totalMs){
  if(config==null||!config.rendering())return effects;
  ArrayList<Effect> list=new ArrayList<>(effects.videoEffects);
  var overlays=CreativeAtmosphereOverlay.create(config.atmosphere(),totalMs);
  if(!overlays.isEmpty())list.add(new OverlayEffect(overlays));
  if(config.active())list.add(new OverlayEffect(List.of(new StudioVisualizer(config))));
  return new Effects(effects.audioProcessors,list);
 }
 private final Settings settings;
 private final Paint bars=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Bitmap[] frames=new Bitmap[2];
 private final Canvas[] canvases=new Canvas[2];
 private Bitmap empty;
 private int last=-1,slot=0,w,h;
 private static final OverlaySettings LOCATION=new StaticOverlaySettings.Builder().setBackgroundFrameAnchor(0f,-.79f).build();
 private StudioVisualizer(Settings settings){this.settings=settings;bars.setColor(settings.color());}
 @Override public void configure(Size size){
  if(empty==null)empty=Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888);
  int nextW=Math.max(16,Math.min(700,Math.round(size.getWidth()*.48f)));
  int nextH=Math.max(12,Math.min(170,Math.round(size.getHeight()*.11f)));
  if(nextW==w&&nextH==h&&frames[0]!=null)return;
  recycleFrames();w=nextW;h=nextH;last=-1;
  for(int n=0;n<2;n++){frames[n]=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);canvases[n]=new Canvas(frames[n]);}
 }
 @Override public Bitmap getBitmap(long timeUs){
  if(empty==null)empty=Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888);
  long t=timeUs/1000-settings.delay();
  if(t<0||frames[0]==null)return empty;
  if(settings.loop()&&settings.bandData().musicMs()>0)t%=settings.bandData().musicMs();
  int row=(int)(t/SpectrumPolicy.STEP_MS);
  if(row>=settings.bandData().rows())return empty;
  if(last==row)return frames[slot];
  last=row;slot=1-slot;
  Canvas canvas=canvases[slot];canvas.drawColor(Color.TRANSPARENT,PorterDuff.Mode.CLEAR);
  float unit=w/(float)SpectrumPolicy.BANDS;
  for(int b=0;b<SpectrumPolicy.BANDS;b++){
   float sample=settings.bandData().band(row,b)/255f;
   if(sample<=0)continue;
   float peak=Math.max(2,h*sample*settings.intensity()/100f);
   float center=(b+.5f)*unit,dx=unit*.32f;
   canvas.drawRoundRect(center-dx,h-peak,center+dx,h,dx*.32f,dx*.32f,bars);
  }
  return frames[slot];
 }
 @Override public OverlaySettings getOverlaySettings(long ignored){return LOCATION;}
 private void recycleFrames(){for(int i=0;i<2;i++){if(frames[i]!=null)frames[i].recycle();frames[i]=null;canvases[i]=null;}}
 @Override public void release()throws VideoFrameProcessingException{try{super.release();}finally{recycleFrames();if(empty!=null){empty.recycle();empty=null;}}}
}
