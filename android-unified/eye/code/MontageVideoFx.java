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

import java.util.List;

/** A single dimension-preserving Media3 GPU pass per selected video FX preset. */
@UnstableApi
final class MontageVideoFx implements GlEffect {
 private final int mode, intensity;
 private MontageVideoFx(int mode,int intensity){this.mode=mode;this.intensity=intensity;}
 static List<Effect> effects(int mode,int intensity){
  int validated=MontageVideoFxPolicy.safeMode(mode);
  if(validated==MontageVideoFxPolicy.NONE)return List.of();
  return List.of(new MontageVideoFx(validated,MontageVideoFxPolicy.safeIntensity(intensity)));
 }
 @Override public BaseGlShaderProgram toGlShaderProgram(Context context,boolean useHdr) throws VideoFrameProcessingException {
  return new Pass(useHdr,mode,intensity);
 }
 private static final class Pass extends BaseGlShaderProgram {
  private final GlProgram program;
  private final boolean withTexel,withTime;
  private final float[] texel={1f,1f};
  Pass(boolean hdr,int mode,int intensity)throws VideoFrameProcessingException{
   super(hdr,1);
   withTexel=MontageVideoFxPolicy.usesTexel(mode);withTime=MontageVideoFxPolicy.usesTime(mode);
   try{
    program=new GlProgram(MontageVideoFxShader.VERTEX,MontageVideoFxShader.fragment(mode));
   }catch(GlUtil.GlException failure){throw new VideoFrameProcessingException(failure);}
   program.setBufferAttribute("aPosition",GlUtil.getNormalizedCoordinateBounds(),GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE);
   program.setFloatUniform("uAmount",MontageVideoFxPolicy.amount(mode,intensity));
  }
  @Override public Size configure(int width,int height){
   if(withTexel){texel[0]=1f/Math.max(1,width);texel[1]=1f/Math.max(1,height);program.setFloatsUniform("uTexel",texel);}
   return new Size(width,height);
  }
  @Override public void drawFrame(int texture,long timeUs)throws VideoFrameProcessingException{
   try{
    program.use();program.setSamplerTexIdUniform("uInput",texture,0);
    if(withTime)program.setFloatUniform("uTime",MontageVideoFxPolicy.seconds(timeUs));
    program.bindAttributesAndUniforms();GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);
    GlUtil.checkGlError();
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
}
