package com.andrikmetal.eyelocal;

import android.graphics.*;
import androidx.media3.common.OverlaySettings;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.Size;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.BitmapOverlay;
import androidx.media3.effect.StaticOverlaySettings;
import androidx.media3.effect.TextureOverlay;
import java.util.List;
import java.util.Random;

/** One resolution-capped procedural texture per active atmosphere, animated by Media3's GPU. */
@UnstableApi
final class CreativeAtmosphereOverlay extends BitmapOverlay {
 private static final int MAX_TEXTURE_SIDE=672;
 private final CreativeAtmosphereSpec.Config config;
 private Bitmap art;
 private int frameWidth=720,frameHeight=1280,rasterWidth,rasterHeight;
 private CreativeAtmosphereOverlay(CreativeAtmosphereSpec.Config config){this.config=config;}
 static List<TextureOverlay> create(CreativeAtmosphereSpec.Config config){
  return create(config,0);
 }
 static List<TextureOverlay> create(CreativeAtmosphereSpec.Config config,long durationMs){
  if(config==null||!config.enabled())return List.of();
  if(CreativeAtmosphereSpec.timer(config.mode()))
   return config.mode()==CreativeAtmosphereSpec.COUNTDOWN&&durationMs<=0?List.of():List.of(new TimelineTimer(config,durationMs));
  CreativeAtmosphereOverlay base=new CreativeAtmosphereOverlay(config);
  return config.mode()==CreativeAtmosphereSpec.VHS?List.of(base,new VhsTracking(config)):List.of(base);
 }
 @Override public void configure(Size size){
  int w=Math.max(1,size.getWidth()),h=Math.max(1,size.getHeight());
  if(w!=frameWidth||h!=frameHeight){
   recycle();frameWidth=w;frameHeight=h;
  }
 }
 @Override public Bitmap getBitmap(long timeUs){
  if(art!=null)return art;
  int longSide=Math.max(frameWidth,frameHeight);
  double shrink=Math.min(1d,MAX_TEXTURE_SIDE/(double)longSide);
  rasterWidth=Math.max(1,(int)Math.round(frameWidth*shrink));
  rasterHeight=Math.max(1,(int)Math.round(frameHeight*shrink));
  boolean icon=config.mode()==CreativeAtmosphereSpec.EYE;
  int shortEdge=Math.min(rasterWidth,rasterHeight);
  int width=icon?Math.max(1,Math.round(shortEdge*.39f)):config.mode()==CreativeAtmosphereSpec.ALBUM?shortEdge:rasterWidth;
  int height=icon?Math.max(1,Math.round(shortEdge*.23f)):config.mode()==CreativeAtmosphereSpec.ALBUM?shortEdge:rasterHeight;
  art=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
  Canvas canvas=new Canvas(art);
  switch(config.mode()){
   case CreativeAtmosphereSpec.EYE->eye(canvas,width,height);
   case CreativeAtmosphereSpec.PARTICLES->particles(canvas,width,height);
   case CreativeAtmosphereSpec.HAZE->haze(canvas,width,height);
   case CreativeAtmosphereSpec.ENERGY->energy(canvas,width,height);
   case CreativeAtmosphereSpec.VHS->vhs(canvas,width,height);
   case CreativeAtmosphereSpec.ALBUM->album(canvas,width,height);
   default->{}
  }
  return art;
 }
 @Override public OverlaySettings getOverlaySettings(long timeUs){
  CreativeAtmosphereSpec.Pose p=CreativeAtmosphereSpec.pose(config,timeUs);
  // HDR calls settings before the first texture request, so compute the same raster dimensions here.
  double shrink=Math.min(1d,MAX_TEXTURE_SIDE/(double)Math.max(frameWidth,frameHeight));
  int rw=rasterWidth>0?rasterWidth:Math.max(1,(int)Math.round(frameWidth*shrink));
  int rh=rasterHeight>0?rasterHeight:Math.max(1,(int)Math.round(frameHeight*shrink));
  float scaleX=p.zoom()*frameWidth/rw,scaleY=p.zoom()*frameHeight/rh;
  if(config.mode()==CreativeAtmosphereSpec.ALBUM){float scale=p.zoom()*Math.min(scaleX,scaleY)*.80f;scaleX=scale;scaleY=scale;}
  return new StaticOverlaySettings.Builder().setBackgroundFrameAnchor(p.x(),p.y()).setAlphaScale(p.alpha())
   .setScale(scaleX,scaleY).setRotationDegrees(p.rotation()).build();
 }
 private int color(int alpha){return CreativeAtmosphereSpec.color(config,alpha);}
 private void eye(Canvas c,int w,int h){
  float x=w*.5f,y=h*.5f,r=Math.min(w*.18f,h*.27f);
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  glow(c,p,x,y,h*.49f,color(105),color(0));
  Path outline=new Path();
  outline.moveTo(w*.07f,y);
  outline.cubicTo(w*.28f,h*.16f,w*.72f,h*.16f,w*.93f,y);
  outline.cubicTo(w*.72f,h*.84f,w*.28f,h*.84f,w*.07f,y);
  outline.close();
  p.setColor(color(55));c.drawPath(outline,p);
  c.save();c.clipPath(outline);
  glow(c,p,x,y,r*1.32f,color(225),color(0));
  p.setColor(color(248));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,r*.14f));
  c.drawCircle(x,y,r,p);
  p.setColor(color(165));p.setStrokeWidth(Math.max(1,r*.065f));c.drawCircle(x,y,r*.75f,p);
  p.setStyle(Paint.Style.FILL);p.setColor(0xe5111424);c.drawCircle(x,y,r*.44f,p);
  p.setColor(0xddffffff);c.drawCircle(x-r*.23f,y-r*.25f,Math.max(1,r*.14f),p);
  c.restore();
  p.setStyle(Paint.Style.STROKE);p.setColor(color(70));p.setStrokeWidth(Math.max(1,h*.07f));c.drawPath(outline,p);
  p.setColor(color(246));p.setStrokeWidth(Math.max(1,h*.022f));c.drawPath(outline,p);
 }
 private void particles(Canvas c,int w,int h){
  Random rand=new Random(0x71dc589L);
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);float s=Math.min(w,h);
  for(int n=0;n<85;n++){
   float nx=.08f+.84f*rand.nextFloat(),ny=.08f+.84f*rand.nextFloat(),seed=rand.nextFloat();
   if(nx>.27f&&nx<.73f&&ny>.28f&&ny<.76f&&seed<.92f)continue;
   float x=nx*w,y=ny*h,r=Math.max(.7f,s*(.0011f+seed*.005f));
   if(seed>.72f)glow(c,p,x,y,r*3.1f,color(155),color(0));
   p.setColor(color((int)(76+seed*179)));c.drawCircle(x,y,r,p);
   if(seed>.93f){
    p.setColor(color(140));p.setStrokeWidth(Math.max(.75f,r*.42f));
    c.drawLine(x-r*2.1f,y,x+r*2.1f,y,p);c.drawLine(x,y-r*2.1f,x,y+r*2.1f,p);
   }
  }
 }
 private void haze(Canvas c,int w,int h){
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);float s=Math.min(w,h);
  float[][] spots={{.17f,.20f,.22f},{.33f,.21f,.19f},{.49f,.17f,.13f},{.81f,.32f,.21f},
   {.24f,.75f,.19f},{.43f,.78f,.21f},{.69f,.81f,.17f},{.83f,.77f,.19f}};
  for(int i=0;i<spots.length;i++){
   float[] spot=spots[i];
   float x=spot[0]*w,y=spot[1]*h;
   float r=Math.min(spot[2]*s,Math.min(Math.min(x,w-x),Math.min(y,h-y))*.92f);
   if(r<1)continue;
   glow(c,p,x,y,r,color(65+i%3*13),color(0));
   glow(c,p,x+r*.23f,y-r*.16f,r*.73f,color(31),color(0));
  }
 }
 private void energy(Canvas c,int w,int h){
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);float s=Math.min(w,h);
  p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);
  for(int edge=0;edge<2;edge++)for(int n=0;n<4;n++){
   float top=.09f+n*.04f, bottom=.91f-n*.04f;
   Path wave=new Path();
   if(edge==0){
    wave.moveTo(w*.08f,h*top);
    wave.cubicTo(w*.20f,h*(top+.08f),w*.25f,h*(top+.03f),w*(.36f+n*.02f),h*(top+.15f));
   }else{
    wave.moveTo(w*.92f,h*bottom);
    wave.cubicTo(w*.80f,h*(bottom-.08f),w*.75f,h*(bottom-.03f),w*(.64f-n*.02f),h*(bottom-.15f));
   }
   p.setColor(color(43-n*5));p.setStrokeWidth(Math.max(1,s*.017f));c.drawPath(wave,p);
   p.setColor(color(207-n*27));p.setStrokeWidth(Math.max(.8f,s*.0032f));c.drawPath(wave,p);
  }
 }
 private void album(Canvas c,int w,int h){
  float x=w*.5f,y=h*.5f,r=Math.min(w,h)*.43f;
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  p.setStyle(Paint.Style.STROKE);
  for(int n=0;n<12;n++){
   float size=r*(1f-n*.051f);
   p.setColor(color(n%3==0?130:68));
   p.setStrokeWidth(Math.max(.7f,r*(n%3==0?.02f:.006f)));
   c.drawCircle(x,y,size,p);
  }
  p.setStrokeWidth(Math.max(1,r*.026f));p.setColor(color(235));p.setStrokeCap(Paint.Cap.ROUND);
  c.drawArc(x-r,y-r,x+r,y+r,22,50,false,p);c.drawArc(x-r,y-r,x+r,y+r,204,29,false,p);
  p.setStyle(Paint.Style.FILL);p.setColor(color(218));c.drawCircle(x,y,r*.024f,p);
 }
 private void vhs(Canvas c,int w,int h){
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  int spacing=Math.max(3,Math.round(h*.008f));
  for(int y=0;y<h;y+=spacing){
   p.setColor((y/spacing)%4==0?0x60301936:0x50201a32);
   c.drawRect(0,y,w,y+1,p);
  }
  p.setShader(new LinearGradient(0,0,w,0,
   new int[]{0x88fa466d,0x04fa466d,0x00000000,0x0529eee9,0x9a29eee9},
   new float[]{0f,.045f,.50f,.955f,1f},Shader.TileMode.CLAMP));
  p.setAlpha(255);c.drawRect(0,0,w,h,p);p.setShader(null);
  Random random=new Random(2119);
  for(int n=0;n<105;n++){
   int x=random.nextInt(w),y=random.nextInt(h);
   float length=Math.min(w-x,Math.max(1,w*.023f*random.nextFloat()));
   p.setColor(n%5==1?color(96):0x60e5e9fb);
   c.drawRect(x,y,x+length,y+1,p);
  }
 }
 /** Moving VCR tracking seam; fixed thin layer with no frame-by-frame bitmap updates. */
 private static final class VhsTracking extends BitmapOverlay{
  private final CreativeAtmosphereSpec.Config config;
  private Bitmap line;
  private float scale=1;
  VhsTracking(CreativeAtmosphereSpec.Config config){this.config=config;}
  @Override public void configure(Size size){
   int width=Math.max(1,Math.min(MAX_TEXTURE_SIDE,size.getWidth()));
   int height=Math.max(3,Math.round(width*.012f));
   scale=size.getWidth()/(float)width;
   if(line==null||line.getWidth()!=width){
    if(line!=null)line.recycle();
    line=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
    Canvas c=new Canvas(line);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setShader(new LinearGradient(0,0,0,height,
     new int[]{0x00ffffff,CreativeAtmosphereSpec.color(config,120),0xf2ffffff,0x44ffffff,0x00ffffff},
     new float[]{0f,.31f,.43f,.64f,1f},Shader.TileMode.CLAMP));
    c.drawRect(0,0,width,height,p);
    p.setShader(null);p.setColor(0x71ffc4db);
    c.drawRect(width*.12f,height*.58f,width*.48f,height*.75f,p);
    p.setColor(0x7dbcfbf9);c.drawRect(width*.62f,height*.34f,width*.96f,height*.57f,p);
   }
  }
  @Override public Bitmap getBitmap(long timeUs){
   if(line==null)configure(new Size(720,1280));
   return line;
  }
  @Override public OverlaySettings getOverlaySettings(long timeUs){
   return new StaticOverlaySettings.Builder().setScale(scale,scale)
    .setBackgroundFrameAnchor(0,CreativeAtmosphereSpec.trackingY(CreativeAtmosphereSpec.phaseTime(config,timeUs)))
    .setAlphaScale(CreativeAtmosphereSpec.trackingAlpha(config,CreativeAtmosphereSpec.phaseTime(config,timeUs))).build();
  }
  @Override public void release()throws VideoFrameProcessingException{
   try{super.release();}finally{if(line!=null){line.recycle();line=null;}}
  }
 }
 /** Composition time, never wall-clock; mutable bitmap's generation id changes only on a second tick. */
 private static final class TimelineTimer extends BitmapOverlay{
  private final CreativeAtmosphereSpec.Config config;
  private final long durationMs;
  private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
  private final Typeface digits=Typeface.create("monospace",Typeface.BOLD);
  private Bitmap card;
  private Canvas canvas;
  private int width=128,height=42;
  private long drawn=-1;
  private OverlaySettings settings;
  TimelineTimer(CreativeAtmosphereSpec.Config config,long durationMs){
   this.config=config;this.durationMs=Math.max(0,durationMs);
  }
  @Override public void configure(Size size){
   int shortSide=Math.max(1,Math.min(size.getWidth(),size.getHeight()));
   width=Math.max(2,Math.min(296,Math.round(shortSide*.26f)));
   height=Math.max(2,Math.min(96,Math.round(shortSide*.096f)));
   float sx=Math.max(1,shortSide*.26f/width),sy=Math.max(1,shortSide*.096f/height);
   var pose=CreativeAtmosphereSpec.pose(config,0);
   settings=new StaticOverlaySettings.Builder().setBackgroundFrameAnchor(pose.x(),pose.y())
    .setScale(sx,sy).setAlphaScale(pose.alpha()).build();
   if(card!=null&&(card.getWidth()!=width||card.getHeight()!=height))recycle();
  }
  @Override public Bitmap getBitmap(long timeUs){
   if(card==null){card=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);canvas=new Canvas(card);}
   long seconds=CreativeAtmosphereSpec.timerSeconds(config,timeUs,durationMs);
   if(seconds==drawn)return card;
   card.eraseColor(Color.TRANSPARENT);drawn=seconds;
   p.setStyle(Paint.Style.FILL);p.setColor(0xe1101829);
   canvas.drawRoundRect(0,0,width,height,height*.25f,height*.25f,p);
   p.setColor(CreativeAtmosphereSpec.color(config,240));
   canvas.drawRoundRect(width*.087f,height*.20f,width*.113f,height*.80f,height*.09f,height*.09f,p);
   p.setTypeface(digits);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(height*.59f);p.setColor(0xfff7faff);
   char[] value=CreativeAtmosphereSpec.digits(seconds);
   canvas.drawText(value,0,value.length,width*.56f,height*.5f-(p.ascent()+p.descent())*.5f,p);
   return card;
  }
  @Override public OverlaySettings getOverlaySettings(long timeUs){
   if(settings==null)configure(new Size(720,1280));
   return settings;
  }
  private void recycle(){
   if(card!=null){card.recycle();card=null;canvas=null;}
   drawn=-1;
  }
  @Override public void release()throws VideoFrameProcessingException{try{super.release();}finally{recycle();}}
 }
 private static void glow(Canvas c,Paint p,float x,float y,float radius,int mid,int clear){
  if(radius<1)return;
  p.setAlpha(255);
  p.setShader(new RadialGradient(x,y,radius,new int[]{mid,clear},null,Shader.TileMode.CLAMP));
  c.drawCircle(x,y,radius,p);p.setShader(null);
 }
 private void recycle(){
  if(art!=null){art.recycle();art=null;}
  rasterWidth=0;rasterHeight=0;
 }
 @Override public void release()throws VideoFrameProcessingException{
  try{super.release();}finally{recycle();}
 }
}
