package com.andrikmetal.eyelocal;

import android.graphics.*;
import android.text.Layout;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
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
import java.util.List;

/** Shared composition-time title renderer for Media3 preview and export. */
@UnstableApi
final class TimedTitleOverlay extends BitmapOverlay {
 private static final float[] ANCHORS={-.71f,0f,.71f};
 private static final OverlaySettings[] POS={
  new StaticOverlaySettings.Builder().setBackgroundFrameAnchor(0f,ANCHORS[0]).build(),
  new StaticOverlaySettings.Builder().build(),
  new StaticOverlaySettings.Builder().setBackgroundFrameAnchor(0f,ANCHORS[2]).build()
 };
 private final List<TitleTrackPolicy.Cue> cues;
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final TextPaint text=new TextPaint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
 private final Typeface black=Typeface.create("sans-serif-black",Typeface.NORMAL);
 private Bitmap clear,art;
 private Canvas canvas;
 private TitleTrackPolicy.Cue drawn;
 private int[] boundaries;
 private int renderedThrough=-1;
 private int frameWidth=720,frameHeight=1280;
 TimedTitleOverlay(List<TitleTrackPolicy.Cue> cues){this.cues=List.copyOf(cues);}
 static Effects effects(List<TitleTrackPolicy.Cue> cues){
  if(cues.isEmpty())return Effects.EMPTY;
  TimedTitleOverlay title=new TimedTitleOverlay(cues);
  List<TextureOverlay> layers=cues.stream().anyMatch(c->c.motion()==TitleMotion.SWEEP)
    ?List.of(title,new MotionSweepOverlay(title)):List.of(title);
  return new Effects(List.of(),List.<Effect>of(new OverlayEffect(layers)));
 }
 @Override public void configure(Size videoSize){
  if(videoSize.getWidth()==frameWidth&&videoSize.getHeight()==frameHeight)return;
  recycle();
  frameWidth=videoSize.getWidth();frameHeight=videoSize.getHeight();
 }
 TitleTrackPolicy.Cue active(long timeUs){return TitleTrackPolicy.active(cues,timeUs);}
 @Override public Bitmap getBitmap(long timeUs){
  TitleTrackPolicy.Cue cue=active(timeUs);
  if(cue==null){
   if(clear==null)clear=Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888);
   return clear;
  }
  if(cue!=drawn){
   drawn=cue;
   boundaries=TitleMotion.needsReveal(cue.motion())?MotionTextReveal.boundaries(cue.text(),cue.motion()==TitleMotion.WORD_REVEAL):null;
   renderedThrough=-1;
  }
  int through=boundaries==null?cue.text().length():boundaries[TitleMotion.revealStep(cue,timeUs,boundaries.length-1)];
  if(through!=renderedThrough){
   render(cue,through);
   renderedThrough=through;
  }
  return art;
 }
 @Override public OverlaySettings getOverlaySettings(long timeUs){
  TitleTrackPolicy.Cue cue=active(timeUs);
  if(cue==null)return POS[1];
  TitleMotion.Pose p=TitleMotion.pose(cue,timeUs);
  float x=p.x(),y=ANCHORS[cue.position()]+p.y();
  if(art!=null&&cue==drawn){
   x=inside(x,art.getWidth()/(float)frameWidth*p.scale());
   y=inside(y,art.getHeight()/(float)frameHeight*p.scale());
  }
  if(p.alpha()==1&&p.scale()==1&&x==0&&y==ANCHORS[cue.position()])return POS[cue.position()];
  return new StaticOverlaySettings.Builder().setBackgroundFrameAnchor(x,y)
   .setScale(p.scale(),p.scale()).setAlphaScale(p.alpha()).build();
 }
 private static float inside(float center,float radius){
  float room=Math.max(0,.985f-radius);
  return Math.max(-room,Math.min(room,center));
 }
 float sweepY(TitleTrackPolicy.Cue cue){
  float height=art!=null&&cue==drawn?art.getHeight()/(float)frameHeight:0f;
  return inside(ANCHORS[cue.position()],height)+height-Math.max(.008f,3f/frameHeight);
 }
 private void render(TitleTrackPolicy.Cue cue,int through){
  int shortEdge=Math.max(16,Math.min(frameWidth,frameHeight));
  int style=cue.motion(),accent=TitleMotion.color(cue.color());
  boolean decorated=cue.look()==0,glass=decorated&&style==TitleMotion.GLASS_CARD,end=decorated&&style==TitleMotion.END_CARD;
  int width=Math.max(2,Math.round(frameWidth*(end?.82f:.88f)));
  int pad=Math.max(2,Math.round(shortEdge*(end?.038f:glass?.028f:.022f)));
  int line=Math.max(1,Math.round(shortEdge*.008f)),textWidth=Math.max(1,width-2*pad);
  text.setColor(SubtitleStyles.ink(cue.look(),accent));
  text.setTypeface(end&&cue.font()==0?black:SubtitleStyles.font(cue.font()));
  text.clearShadowLayer();
  if(cue.look()==2||cue.look()==3)text.setShadowLayer(Math.max(2,shortEdge*.008f),0,Math.max(1,shortEdge*.004f),0xff000000);
  text.setTextSize(Math.max(8,shortEdge*(end?.062f:.051f)));
  // A transparent suffix has the original controls, BiDi order and metrics.
  // Revealing the prefix does not reflow RTL/mixed text or move the already visible glyphs.
  CharSequence contents=cue.text();
  if(through<contents.length()){
   SpannableString partial=new SpannableString(contents);
   partial.setSpan(new ForegroundColorSpan(Color.TRANSPARENT),through,contents.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
   contents=partial;
  }
  StaticLayout layout=StaticLayout.Builder.obtain(contents,0,contents.length(),text,textWidth)
   .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(true).setEllipsize(TextUtils.TruncateAt.END)
   .setMaxLines(3).build();
  int height=layout.getHeight()+2*pad;
  if(art==null||art.getWidth()!=width||art.getHeight()!=height){
   if(art!=null)art.recycle();
   art=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
   canvas=new Canvas(art);
  }else art.eraseColor(Color.TRANSPARENT);
  if(glass||end){
   paint.setAlpha(255);
   paint.setShader(new LinearGradient(0,0,width,height,
    glass?new int[]{0xd7213b4e,0x85131c30}:new int[]{0xf719273f,0xfa0b1020},null,Shader.TileMode.CLAMP));
   canvas.drawRoundRect(0,0,width,height,pad,pad,paint);
   paint.setShader(null);
   paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1,line*.33f));
   paint.setColor(withAlpha(accent,glass?115:190));
   canvas.drawRoundRect(line*.25f,line*.25f,width-line*.25f,height-line*.25f,pad,pad,paint);
   paint.setStyle(Paint.Style.FILL);
  }else{
   paint.setColor(decorated&&style==TitleMotion.GLITCH?0xed151528:SubtitleStyles.panel(cue.look()));
   canvas.drawRoundRect(0,0,width,height,pad,pad,paint);
  }
  paint.setColor(accent);
  if(end){
   canvas.drawRoundRect(width*.12f,pad*.47f,width*.88f,pad*.53f,line,line,paint);
   canvas.drawRoundRect(width*.29f,height-pad*.54f,width*.71f,height-pad*.46f,line,line,paint);
  }else if(decorated&&style==TitleMotion.GLITCH){
   canvas.drawRoundRect(width*.11f,line,width*.43f,line*2,line,line,paint);
   paint.setColor(0xddff527a);
   canvas.drawRoundRect(width*.58f,height-line*2,width*.91f,height-line,line,line,paint);
  }else if(decorated&&style!=TitleMotion.SWEEP)canvas.drawRoundRect(width*.4f,1,width*.6f,1+line,line,line,paint);
  if(through>0){
   canvas.save();canvas.translate(pad,pad);layout.draw(canvas);canvas.restore();
  }
 }
 static int withAlpha(int argb,int alpha){return (argb&0x00ffffff)|(alpha<<24);}
 private void recycle(){
  if(art!=null){art.recycle();art=null;canvas=null;}
  if(clear!=null){clear.recycle();clear=null;}
  drawn=null;boundaries=null;renderedThrough=-1;
 }
 @Override public void release()throws VideoFrameProcessingException{
  try{super.release();}finally{recycle();}
 }
}
