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

/** Fixed, explicitly selected top-left mask; not an automatic logo detector. */
final class CornerBlur implements GlEffect {
 static final String VERTEX="""
   attribute vec4 aPosition;
   varying vec2 uv;
   void main() {
     gl_Position = aPosition;
     uv = aPosition.xy * 0.5 + 0.5;
   }
   """;
 static final String FRAGMENT="""
   precision mediump float;
   varying vec2 uv;
   uniform sampler2D uFrame;
   void main() {
     vec4 original = texture2D(uFrame, uv);
     if (uv.x >= 0.19 || uv.y <= 0.88) {
       gl_FragColor = original;
       return;
     }
     vec4 sum = vec4(0.0);
     for (int j = -2; j <= 2; ++j) {
       for (int i = -2; i <= 2; ++i) {
         vec2 p = clamp(uv + vec2(float(i)*0.012, float(j)*0.018),
                        vec2(0.0,0.88), vec2(0.19,1.0));
         sum += texture2D(uFrame, p);
       }
     }
     float blend = (1.0-smoothstep(0.181, 0.19, uv.x)) * smoothstep(0.88, 0.892, uv.y);
     gl_FragColor = mix(original, sum * 0.04, blend);
   }
   """;
 @Override public GlShaderProgram toGlShaderProgram(Context context,boolean useHdr) throws VideoFrameProcessingException {
  if(useHdr)throw new VideoFrameProcessingException("Corner blur supports SDR only");
  return new BlurProgram();
 }
 private static final class BlurProgram extends BaseGlShaderProgram {
  final GlProgram program;
  BlurProgram() throws VideoFrameProcessingException {
   super(false,1);
   try {
    program=new GlProgram(VERTEX,FRAGMENT);
    program.setBufferAttribute("aPosition",GlUtil.getNormalizedCoordinateBounds(),4);
   }catch(GlUtil.GlException e){throw new VideoFrameProcessingException(e);}
  }
  @Override public Size configure(int w,int h){return new Size(w,h);}
  @Override public void drawFrame(int texture,long timeUs) throws VideoFrameProcessingException {
   try {
    program.use();
    program.setSamplerTexIdUniform("uFrame",texture,0);
    program.bindAttributesAndUniforms();
    GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);
    GlUtil.checkGlError();
   }catch(GlUtil.GlException e){throw new VideoFrameProcessingException(e,timeUs);}
  }
  @Override public void release() throws VideoFrameProcessingException {
   try{super.release();}finally{try{program.delete();}catch(GlUtil.GlException e){throw new VideoFrameProcessingException(e);}}
  }
 }
}
