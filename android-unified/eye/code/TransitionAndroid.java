package com.andrikmetal.eyelocal;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Matrix;
import androidx.media3.common.Effect;
import androidx.media3.common.OverlaySettings;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.Size;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.BitmapOverlay;
import androidx.media3.effect.MatrixTransformation;
import androidx.media3.effect.OverlayEffect;
import androidx.media3.effect.RgbMatrix;
import androidx.media3.effect.StaticOverlaySettings;
import androidx.media3.transformer.Effects;
import java.util.ArrayList;
import java.util.List;

/** Exactly one global clock for preview/export and no video overlap or timing change. */
@UnstableApi
final class TransitionAndroid {
 private static final float[] ID_RGB={1,0,0,0, 0,1,0,0, 0,0,1,0, 0,0,0,1};
 private TransitionAndroid(){}
 static Effects append(Effects base,List<Long> durationsMs,MontageTransitions.Settings settings){
  return append(base,MontageTransitions.plan(durationsMs,settings));
 }
 static Effects append(Effects base,List<Long> durationsMs,List<MontageTransitions.Settings> joins){
  return append(base,MontageTransitions.plan(durationsMs,joins));
 }
 private static Effects append(Effects base,MontageTransitions.Plan plan){
  if(!plan.active())return base;
  ArrayList<Effect> filters=new ArrayList<>(base.videoEffects);
  if(plan.geometry())filters.add(new Geometry(plan));
  if(plan.tint())filters.add(new Veil(plan));
  if(plan.curtain())filters.add(new OverlayEffect(List.of(new Curtain(plan))));
  return new Effects(base.audioProcessors,filters);
 }
 private static final class Geometry implements MatrixTransformation{
  private final MontageTransitions.Plan plan;
  private float aspect=1f;
  Geometry(MontageTransitions.Plan plan){this.plan=plan;}
  @Override public Size configure(int inputWidth,int inputHeight){
   aspect=Math.max(1,inputWidth)/(float)Math.max(1,inputHeight);return new Size(inputWidth,inputHeight);
  }
  @Override public Matrix getMatrix(long timeUs){
   var p=plan.at(timeUs);Matrix matrix=new Matrix();
   if(p==MontageTransitions.Pose.IDENTITY)return matrix;
   if(p.degrees()==0){
    matrix.setValues(new float[]{p.sx(),0,p.tx(),0,p.sy(),p.ty(),0,0,1});
   }else{
    double radians=Math.toRadians(p.degrees());
    float c=(float)Math.cos(radians),s=(float)Math.sin(radians);
    matrix.setValues(new float[]{c*p.sx(),-s*p.sy()/aspect,p.tx(),s*p.sx()*aspect,c*p.sy(),p.ty(),0,0,1});
   }
   return matrix;
  }
 }
 private static final class Veil implements RgbMatrix{
  private final MontageTransitions.Plan plan;
  Veil(MontageTransitions.Plan plan){this.plan=plan;}
  @Override public float[] getMatrix(long timeUs,boolean hdr){
   var p=plan.at(timeUs);float alpha=p.tintAlpha();
   if(alpha==0)return ID_RGB;
   int rgb=p.tint();
   // Media3 works in linear RGB. In HDR, lower the glow of coloured fills rather than using reference-white peaks.
   float light=alpha*(hdr?.68f:1f),gain=1-alpha;
   return new float[]{gain,0,0,0, 0,gain,0,0, 0,0,gain,0,
    linear(Color.red(rgb))*light,linear(Color.green(rgb))*light,linear(Color.blue(rgb))*light,1};
  }
  private static float linear(int channel){
   double code=channel/255d;
   return (float)(code<=.04045?code/12.92:Math.pow((code+.055)/1.055,2.4));
  }
 }
 private static final class Curtain extends BitmapOverlay{
  private static final int STEPS=8192;
  private static final float EXTENT=2.06f;
  private static final OverlaySettings HIDDEN=new StaticOverlaySettings.Builder().setAlphaScale(0).build();
  private final MontageTransitions.Plan plan;
  private Bitmap fill;
  private int width=1,height=1;
  Curtain(MontageTransitions.Plan plan){this.plan=plan;}
  @Override public void configure(Size size){width=Math.max(1,size.getWidth());height=Math.max(1,size.getHeight());lastKey=-1;last=null;}
  @Override public Bitmap getBitmap(long timeUs){
   if(fill==null){fill=Bitmap.createBitmap(2,2,Bitmap.Config.ARGB_8888);fill.eraseColor(Color.BLACK);}
   return fill;
  }
  @Override public OverlaySettings getOverlaySettings(long timeUs){
   var p=plan.at(timeUs);
   if(p.curtainAxis()==0)return HIDDEN;
   // Quantise just below a pixel at normal output sizes; reuse settings on repeated presentation times.
   int step=Math.round((p.curtainPosition()+EXTENT)*STEPS/(2*EXTENT));
   int alpha=Math.round(p.curtainAlpha()*100);
   int key=(p.curtainAxis()*128+alpha)*(STEPS+1)+step;
   if(key==lastKey&&last!=null)return last;
   lastKey=key;
   float x=step*(2*EXTENT/STEPS)-EXTENT;
   last=new StaticOverlaySettings.Builder().setScale(width/2f,height/2f).setAlphaScale(alpha/100f)
    .setBackgroundFrameAnchor(p.curtainAxis()==1?Math.max(-1,Math.min(1,x)):0,
                               p.curtainAxis()==2?Math.max(-1,Math.min(1,x)):0)
    .setOverlayFrameAnchor(p.curtainAxis()==1?offset(x):0,p.curtainAxis()==2?offset(x):0).build();
   return last;
  }
  private int lastKey=-1;
  private OverlaySettings last;
  private static float offset(float x){return Math.max(-1,Math.min(1,Math.max(-1,Math.min(1,x))-x));}
  @Override public void release()throws VideoFrameProcessingException{
   try{super.release();}finally{if(fill!=null)fill.recycle();fill=null;last=null;lastKey=-1;}
  }
 }
}
