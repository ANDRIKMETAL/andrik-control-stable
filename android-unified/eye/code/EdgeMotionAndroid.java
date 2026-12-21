package com.andrikmetal.eyelocal;

import android.content.Context;
import android.opengl.GLES20;

import androidx.media3.common.Effect;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.GlProgram;
import androidx.media3.common.util.GlUtil;
import androidx.media3.common.util.Size;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.BaseGlShaderProgram;
import androidx.media3.effect.GlEffect;
import androidx.media3.transformer.Effects;

import java.util.ArrayList;
import java.util.List;

/** One global picture pass; no changes to frame times, dimensions, or the existing audio chain. */
@UnstableApi
final class EdgeMotionAndroid implements GlEffect {
 static final String VERTEX="""
  attribute vec4 aPosition;
  varying vec2 vUv;
  void main() {
    gl_Position = aPosition;
    vUv = aPosition.xy * 0.5 + 0.5;
  }
  """;
 static final String FRAGMENT="""
  #ifdef GL_FRAGMENT_PRECISION_HIGH
  precision highp float;
  #else
  precision mediump float;
  #endif
  varying vec2 vUv;
  uniform sampler2D uInput;
  uniform vec4 uPose;
  uniform vec4 uVeil;
  uniform vec2 uTexel;
  uniform float uRadius;
  uniform float uAspect;
  uniform float uEnabled;
  vec4 readClamped(vec2 p) { return texture2D(uInput, clamp(p, vec2(0.0), vec2(1.0))); }
  void main() {
    if (uEnabled < 0.5) {
      gl_FragColor = texture2D(uInput, vUv);
      return;
    }
    vec2 delta = (vUv - 0.5 - uPose.yz) / uPose.x;
    vec2 aspectDelta = delta * vec2(uAspect, 1.0);
    float cs = cos(-uPose.w), sn = sin(-uPose.w);
    vec2 rotated = vec2(cs*aspectDelta.x-sn*aspectDelta.y, sn*aspectDelta.x+cs*aspectDelta.y);
    vec2 uv = rotated / vec2(uAspect, 1.0) + 0.5;
    vec4 frame = readClamped(uv);
    if (uRadius > 0.1) {
      vec2 d = uTexel * uRadius;
      frame.rgb = frame.rgb * 0.32 + (readClamped(uv+vec2(d.x,0.0)).rgb + readClamped(uv-vec2(d.x,0.0)).rgb
            + readClamped(uv+vec2(0.0,d.y)).rgb + readClamped(uv-vec2(0.0,d.y)).rgb) * 0.17;
    }
    float inside = step(0.0,uv.x)*step(0.0,uv.y)*step(uv.x,1.0)*step(uv.y,1.0);
    gl_FragColor = vec4(mix(frame.rgb*inside,uVeil.rgb,uVeil.a), mix(1.0,frame.a,inside));
  }
  """;
 private final MontageEdgeMotion.Plan plan;
 private EdgeMotionAndroid(MontageEdgeMotion.Plan plan){this.plan=plan;}
 static Effects append(Effects base,List<Long> durationsMs,List<MontageEdgeMotion.Settings> clips){
  MontageEdgeMotion.Plan plan=MontageEdgeMotion.plan(durationsMs,clips);
  if(!plan.active())return base;
  ArrayList<Effect> filters=new ArrayList<>(base.videoEffects);
  filters.add(new EdgeMotionAndroid(plan));
  return new Effects(base.audioProcessors,filters);
 }
 @Override public BaseGlShaderProgram toGlShaderProgram(Context context,boolean useHdr) throws VideoFrameProcessingException{
  return new Pass(useHdr,plan);
 }
 private static final class Pass extends BaseGlShaderProgram {
  private final GlProgram program;
  private final MontageEdgeMotion.Plan plan;
  private final boolean hdr;
  private final float[] pose={1,0,0,0},veil={0,0,0,0},texel={1,1};
  Pass(boolean hdr,MontageEdgeMotion.Plan plan)throws VideoFrameProcessingException{
   super(hdr,1);this.plan=plan;this.hdr=hdr;
   try{program=new GlProgram(VERTEX,FRAGMENT);}
   catch(GlUtil.GlException failure){throw new VideoFrameProcessingException(failure);}
   program.setBufferAttribute("aPosition",GlUtil.getNormalizedCoordinateBounds(),GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE);
   program.setFloatsUniform("uPose",pose);program.setFloatsUniform("uVeil",veil);
  }
  @Override public Size configure(int width,int height){
   texel[0]=1f/Math.max(1,width);texel[1]=1f/Math.max(1,height);
   program.setFloatsUniform("uTexel",texel);
   program.setFloatUniform("uAspect",Math.max(1,width)/(float)Math.max(1,height));
   return new Size(width,height);
  }
  @Override public void drawFrame(int texture,long timeUs)throws VideoFrameProcessingException{
   var current=plan.at(timeUs);
   pose[0]=current.scale();pose[1]=current.shiftX();pose[2]=current.shiftY();pose[3]=(float)Math.toRadians(current.turnDegrees());
   int tint=current.tint();float boost=hdr?.73f:1f;
   veil[0]=linear((tint>>>16)&255)*boost;veil[1]=linear((tint>>>8)&255)*boost;veil[2]=linear(tint&255)*boost;veil[3]=current.fade();
   try{
    program.use();program.setSamplerTexIdUniform("uInput",texture,0);
    program.setFloatsUniform("uPose",pose);program.setFloatsUniform("uVeil",veil);
    program.setFloatUniform("uRadius",current.radiusPx());program.setFloatUniform("uEnabled",current==MontageEdgeMotion.Pose.IDENTITY?0:1);
    program.bindAttributesAndUniforms();GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);GlUtil.checkGlError();
   }catch(GlUtil.GlException failure){throw new VideoFrameProcessingException(failure,timeUs);}
  }
  @Override public void release()throws VideoFrameProcessingException{
   VideoFrameProcessingException pending=null;
   try{super.release();}catch(VideoFrameProcessingException failure){pending=failure;}
   try{program.delete();}catch(GlUtil.GlException failure){
    if(pending==null)pending=new VideoFrameProcessingException(failure);else pending.addSuppressed(failure);
   }
   if(pending!=null)throw pending;
  }
 }
 private static float linear(int channel){
  double code=channel/255d;
  return (float)(code<=.04045?code/12.92:Math.pow((code+.055)/1.055,2.4));
 }
}
