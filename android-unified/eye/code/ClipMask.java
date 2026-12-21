package com.andrikmetal.eyelocal;

import android.content.Context;
import android.opengl.GLES20;
import android.os.Bundle;
import androidx.media3.common.Effect;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.GlProgram;
import androidx.media3.common.util.GlUtil;
import androidx.media3.common.util.Size;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.BaseGlShaderProgram;
import androidx.media3.effect.GlEffect;
import java.util.ArrayList;

/** Keeps part of the composed clip frame; outside is black in the primary video track. */
@UnstableApi
final class ClipMask implements GlEffect {
 static final int CIRCLE=1, RECT=2;
 private static final String KEY="clipMask140";
 record Settings(int shape,int x,int y,int size,int feather,boolean invert) {
  static final Settings NONE=new Settings(0,50,50,70,0,false);
  Settings {
   if(shape!=CIRCLE&&shape!=RECT){shape=0;x=50;y=50;size=70;feather=0;invert=false;}
   else{x=clamp(x,0,100);y=clamp(y,0,100);size=clamp(size,10,100);feather=clamp(feather,0,35);}
  }
  boolean active(){return shape!=0;}
  private static int clamp(int x,int a,int b){return Math.max(a,Math.min(x,b));}
 }
 private final Settings settings;
 private ClipMask(Settings s){settings=s;}
 static void append(ArrayList<Effect> filters,Settings s){if(s.active())filters.add(new ClipMask(s));}
 static void write(Bundle dest,Settings s){
  if(!s.active()){dest.remove(KEY);return;}
  dest.putString(KEY,s.shape()+":"+s.x()+":"+s.y()+":"+s.size()+":"+s.feather()+":"+(s.invert()?1:0));
 }
 static Settings read(Bundle src){
  String raw=src.getString(KEY);
  if(raw==null||raw.length()>36)return Settings.NONE;
  String[] fields=raw.split(":",-1);
  if(fields.length!=6)return Settings.NONE;
  try{
   return new Settings(Integer.parseInt(fields[0]),Integer.parseInt(fields[1]),Integer.parseInt(fields[2]),
    Integer.parseInt(fields[3]),Integer.parseInt(fields[4]),"1".equals(fields[5]));
  }catch(NumberFormatException ex){return Settings.NONE;}
 }
 /** Number of pixels from the center, normalized by the shorter screen side. Shared by GL and Android canvas. */
 static final String GEOMETRY="""
   vec2 d = abs((uv - uCenter) * uAspect);
   float radius = uSize * 0.5;
   float dist = uShape < 1.5 ? length(d) : max(d.x, d.y / 0.62);
   float weight = 1.0 - smoothstep(max(0.0, radius-uFeather), radius, dist);
   return mix(weight, 1.0-weight, uInvert);
  """;
 static final String UNIFORMS="""
   uniform vec2 uCenter;
   uniform vec2 uAspect;
   uniform float uShape;
   uniform float uSize;
   uniform float uFeather;
   uniform float uInvert;
  """;
 static final String FRAGMENT="""
   #ifdef GL_FRAGMENT_PRECISION_HIGH
   precision highp float;
   #else
   precision mediump float;
   #endif
   varying vec2 vUv;
   uniform sampler2D uInput;
  """+UNIFORMS+"float keep(vec2 uv) {\n"+GEOMETRY+"}\n"+"""
   void main() {
    vec4 c = texture2D(uInput, vUv);
    gl_FragColor = vec4(c.rgb * keep(vec2(vUv.x, 1.0-vUv.y)), c.a);
   }
  """;
 @Override public BaseGlShaderProgram toGlShaderProgram(Context context,boolean useHdr)throws VideoFrameProcessingException{
  return new Pass(useHdr,settings);
 }
 private static final class Pass extends BaseGlShaderProgram{
  private final GlProgram program;
  private final Settings settings;
  Pass(boolean hdr,Settings s)throws VideoFrameProcessingException{
   super(hdr,1);settings=s;
   try{program=new GlProgram(MontageVideoFxShader.VERTEX,FRAGMENT);}
   catch(GlUtil.GlException ex){throw new VideoFrameProcessingException(ex);}
   program.setBufferAttribute("aPosition",GlUtil.getNormalizedCoordinateBounds(),GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE);
   program.setFloatsUniform("uCenter",new float[]{s.x()/100f,s.y()/100f});
   program.setFloatUniform("uShape",s.shape());program.setFloatUniform("uSize",s.size()/100f);
   program.setFloatUniform("uInvert",s.invert()?1f:0f);
  }
  @Override public Size configure(int w,int h){
   float side=Math.max(1,Math.min(w,h));
   program.setFloatsUniform("uAspect",new float[]{w/side,h/side});
   program.setFloatUniform("uFeather",Math.max(1f/side,settings.feather()/100f));
   return new Size(w,h);
  }
  @Override public void drawFrame(int texture,long timeUs)throws VideoFrameProcessingException{
   try{
    program.use();program.setSamplerTexIdUniform("uInput",texture,0);
    program.bindAttributesAndUniforms();GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);GlUtil.checkGlError();
   }catch(GlUtil.GlException ex){throw new VideoFrameProcessingException(ex,timeUs);}
  }
  @Override public void release()throws VideoFrameProcessingException{
   VideoFrameProcessingException pending=null;
   try{super.release();}catch(VideoFrameProcessingException ex){pending=ex;}
   try{program.delete();}catch(GlUtil.GlException ex){
    if(pending==null)pending=new VideoFrameProcessingException(ex);else pending.addSuppressed(ex);
   }
   if(pending!=null)throw pending;
  }
 }
}
