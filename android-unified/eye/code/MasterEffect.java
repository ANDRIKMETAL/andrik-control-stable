package com.andrikmetal.eyelocal;

import android.content.Context;
import android.opengl.GLES20;
import androidx.media3.common.VideoFrameProcessingException;
import androidx.media3.common.util.GlProgram;
import androidx.media3.common.util.GlUtil;
import androidx.media3.common.util.Size;
import androidx.media3.effect.BaseGlShaderProgram;
import androidx.media3.effect.GlEffect;
import androidx.media3.effect.GlShaderProgram;

/** Same-size SDR frame transform; no change to framing or pixels outside the region. */
final class MasterEffect implements GlEffect {
 final MasterPolicy.Region region;
 final MasterPolicy.Window colorWhen;
 final int look;
 MasterEffect(MasterPolicy.Region region,MasterPolicy.Window colorWhen,int look){
  this.region=region;this.colorWhen=colorWhen;this.look=look;
 }
 static final String FRAGMENT="""
  precision mediump float;
  varying vec2 uv;
  uniform sampler2D uFrame;
  uniform vec4 uBox;
  uniform float uBlur;
  uniform float uLook;
  void main(){
    vec4 c=texture2D(uFrame,uv);
    if(uBlur>0.5 && uv.x>=uBox.x && uv.x<=uBox.z && uv.y>=uBox.y && uv.y<=uBox.w){
      vec2 lo=uBox.xy, hi=uBox.zw;
      vec2 extent=hi-lo;
      vec4 total=vec4(0.0);
      for(int y=-2;y<=2;y++)for(int x=-2;x<=2;x++){
        vec2 p=clamp(uv+vec2(float(x),float(y))*extent*0.16,lo,hi);
        total+=texture2D(uFrame,p);
      }
      vec2 edge=min(uv-lo,hi-uv)/extent;
      c=mix(c,total*0.04,smoothstep(0.0,0.07,min(edge.x,edge.y)));
    }
    if(uLook>0.5 && uLook<1.5)c.rgb=clamp(c.rgb+0.045,0.0,1.0);
    if(uLook>1.5 && uLook<2.5)c.rgb=clamp((c.rgb-0.5)*1.13+0.5,0.0,1.0);
    if(uLook>2.5)c.rgb=clamp(c.rgb*vec3(1.06,1.00,0.94),0.0,1.0);
    gl_FragColor=c;
  }
  """;
 @Override public GlShaderProgram toGlShaderProgram(Context context,boolean useHdr)throws VideoFrameProcessingException{
  if(useHdr)throw new VideoFrameProcessingException("Video Master: HDR filter requires SDR input");
  return new Program();
 }
 private final class Program extends BaseGlShaderProgram {
  final GlProgram p;
  Program()throws VideoFrameProcessingException{
   super(false,1);
   try{
    p=new GlProgram(CornerBlur.VERTEX,FRAGMENT);
    p.setBufferAttribute("aPosition",GlUtil.getNormalizedCoordinateBounds(),4);
   }catch(GlUtil.GlException e){throw new VideoFrameProcessingException(e);}
  }
  @Override public Size configure(int w,int h){return new Size(w,h);}
  @Override public void drawFrame(int texture,long timeUs)throws VideoFrameProcessingException{
   try{
    p.use();
    p.setSamplerTexIdUniform("uFrame",texture,0);
    p.setFloatUniform("uBlur",region==null?0f:1f);
    p.setFloatsUniform("uBox",region==null?new float[]{0f,0f,1f,1f}:new float[]{region.left(),1-region.bottom(),region.right(),1-region.top()});
    long timeMs=timeUs/1000L;
    p.setFloatUniform("uLook",colorWhen!=null&&timeMs>=colorWhen.start()&&timeMs<colorWhen.end()?look:0);
    p.bindAttributesAndUniforms();
    GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);
    GlUtil.checkGlError();
   }catch(GlUtil.GlException e){throw new VideoFrameProcessingException(e,timeUs);}
  }
  @Override public void release()throws VideoFrameProcessingException{
   try{super.release();}finally{try{p.delete();}catch(GlUtil.GlException e){throw new VideoFrameProcessingException(e);}}
  }
 }
}
