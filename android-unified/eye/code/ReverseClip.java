package com.andrikmetal.eyelocal;

import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.media.MediaMuxer;
import android.net.Uri;
import android.opengl.*;
import android.view.Surface;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

/** Generates a private silent AVC proxy, without editing the original or buffering the entire clip. */
final class ReverseClip {
 record Copy(File file,Uri uri,Film.Meta meta){}
 static synchronized Copy render(Context context,Uri input,long from,long to,
   BooleanSupplier cancel,IntConsumer progress)throws Exception{
  int frames=ReverseClipPolicy.count(from,to);
  check(cancel);
  File root=StudioPhotoProvider.reverseRoot(context);
  if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Недоступна папка обратных клипов.");
  File[] files=root.listFiles();
  if(files==null)throw new IOException("Недоступна папка обратных клипов.");
  for(File f:files)if(f.getName().endsWith(".partial"))f.delete();
  var original=new Film.Meta(context,input);
  if(to>original.ms)throw new IOException("Конец отрезка выходит за пределы видео.");
  var size=ReverseClipPolicy.size(original.w,original.h);
  long required=ReverseClipPolicy.requiredFreeBytes(size,from,to);
  if(root.getUsableSpace()<required)
   throw new IOException("Не хватает места для обратной копии. Нужно примерно "+((required+999_999)/1_000_000)+" МБ свободного места.");
  var temp=File.createTempFile("reverse-", ".partial",root);
  File result=null;
  boolean published=false;
  try(MediaMetadataRetriever retriever=new MediaMetadataRetriever()){
   retriever.setDataSource(context,input);
   encode(retriever,temp,size,frames,from,to,cancel,progress);
   check(cancel);
   String name=UUID.randomUUID().toString().replace("-","")+".mp4";
   result=new File(root,name);
   if(temp.length()<1024||!temp.renameTo(result))throw new IOException("Не удалось сохранить обратную копию.");
   Uri uri=StudioPhotoProvider.reverseUri(context,name);
   Film.Meta meta=new Film.Meta(context,uri);
   if(meta.w!=size.width()||meta.h!=size.height()||meta.audio||Math.abs(meta.ms-(to-from))>2)
    throw new IOException("Проверка обратной копии не прошла.");
   check(cancel);published=true;return new Copy(result,uri,meta);
  }finally{
   temp.delete();
   if(!published&&result!=null)result.delete();
  }
 }
 private static void encode(MediaMetadataRetriever r,File output,ReverseClipPolicy.Size size,int frames,long from,long to,
   BooleanSupplier cancel,IntConsumer progress)throws Exception{
  MediaCodec encoder=null;
  Surface surface=null;
  MediaMuxer muxer=null;
  boolean running=false;
  try{
   var format=MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC,size.width(),size.height());
   format.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
   format.setInteger(MediaFormat.KEY_BIT_RATE,ReverseClipPolicy.bitRate(size));
   format.setInteger(MediaFormat.KEY_FRAME_RATE,ReverseClipPolicy.FPS);
   format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1);
   format.setInteger(MediaFormat.KEY_MAX_B_FRAMES,0);
   encoder=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
   encoder.configure(format,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);
   surface=encoder.createInputSurface();
   encoder.start();running=true;
   muxer=new MediaMuxer(output.getAbsolutePath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
   var drain=new Drain(encoder,muxer);
   try(var gl=new FrameSurface(surface,size)){
    int lastPercent=-1;
    for(int i=0;i<frames;i++){
     check(cancel);
     if(i%ReverseClipPolicy.FPS==0&&output.getUsableSpace()<ReverseClipPolicy.FREE_FLOOR)
      throw new IOException("Во время обратной обработки закончилось место. Исходник не изменён.");
     Bitmap frame=r.getScaledFrameAtTime(ReverseClipPolicy.sourceUs(from,to,i),MediaMetadataRetriever.OPTION_CLOSEST,size.width(),size.height());
     if(frame==null)throw new IOException("Телефон не смог прочитать один из кадров отрезка.");
     try{gl.draw(frame,ReverseClipPolicy.outputUs(i));}finally{frame.recycle();}
     drain.read(false,cancel);
     int percent=(int)(i*100L/frames);
     if(percent!=lastPercent){lastPercent=percent;progress.accept(percent);}
    }
    encoder.signalEndOfInputStream();
    drain.read(true,cancel);
    if(drain.frames!=frames)throw new IOException("Не все кадры обратной копии записались.");
    // MPEG-4 muxing supports an explicit end timestamp on a final zero-size sample.
    // Avoid an inferred final frame extending the clip past its original end.
    var duration=new MediaCodec.BufferInfo();
    duration.set(0,0,(to-from)*1000,MediaCodec.BUFFER_FLAG_END_OF_STREAM);
    muxer.writeSampleData(drain.track,ByteBuffer.allocate(0),duration);
    muxer.stop();progress.accept(100);
   }
  }finally{
   if(encoder!=null){
    if(running)try{encoder.stop();}catch(RuntimeException ignored){}
    try{encoder.release();}catch(RuntimeException ignored){}
   }
   if(surface!=null)surface.release();
   if(muxer!=null)try{muxer.release();}catch(RuntimeException ignored){}
  }
 }
 private static void check(BooleanSupplier cancel)throws IOException{
  if(cancel.getAsBoolean()||Thread.currentThread().isInterrupted())throw new IOException("Обратный ход остановлен.");
 }
 private static final class Drain{
  final MediaCodec codec;
  final MediaMuxer muxer;
  final MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
  int track=-1,frames;
  long last=-1;
  Drain(MediaCodec codec,MediaMuxer muxer){this.codec=codec;this.muxer=muxer;}
  void read(boolean end,BooleanSupplier cancel)throws Exception{
   long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
   while(true){
    check(cancel);
    int index=codec.dequeueOutputBuffer(info,end?10_000:0);
    if(index==MediaCodec.INFO_TRY_AGAIN_LATER){
     if(!end)return;
     if(System.nanoTime()>deadline)throw new IOException("Кодек не завершил обратную копию.");
    }else if(index==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
     if(track>=0)throw new IOException("Кодек неожиданно сменил формат.");
     track=muxer.addTrack(codec.getOutputFormat());muxer.start();
    }else if(index>=0){
     boolean eos=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;
     try{
      if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
       ByteBuffer buffer=codec.getOutputBuffer(index);
       if(track<0||buffer==null||info.presentationTimeUs<=last)throw new IOException("Кодек нарушил порядок кадров.");
       buffer.position(info.offset).limit(info.offset+info.size);
       muxer.writeSampleData(track,buffer,info);last=info.presentationTimeUs;frames++;
      }
     }finally{codec.releaseOutputBuffer(index,false);}
     if(eos)return;
    }
   }
  }
 }
 private static final class FrameSurface implements AutoCloseable{
  EGLDisplay display=EGL14.EGL_NO_DISPLAY;
  EGLContext context=EGL14.EGL_NO_CONTEXT;
  EGLSurface window=EGL14.EGL_NO_SURFACE;
  final int w,h;
  int program,vertex,fragment,texture,position,uv;
  final FloatBuffer corners=ByteBuffer.allocateDirect(64).order(ByteOrder.nativeOrder()).asFloatBuffer();
  FrameSurface(Surface output,ReverseClipPolicy.Size size)throws IOException{
   w=size.width();h=size.height();
   try{
    display=EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
    int[] n=new int[1];
    if(display==EGL14.EGL_NO_DISPLAY||!EGL14.eglInitialize(display,new int[2],0,new int[2],0))
     throw new IOException("Не удалось запустить видеорендер.");
    EGLConfig[] config=new EGLConfig[1];
    int[] attr={EGL14.EGL_RED_SIZE,8,EGL14.EGL_GREEN_SIZE,8,EGL14.EGL_BLUE_SIZE,8,
     EGL14.EGL_RENDERABLE_TYPE,EGL14.EGL_OPENGL_ES2_BIT,EGL14.EGL_SURFACE_TYPE,EGL14.EGL_WINDOW_BIT,
     0x3142,1,EGL14.EGL_NONE}; // EGL_RECORDABLE_ANDROID
    if(!EGL14.eglChooseConfig(display,attr,0,config,0,1,n,0)||n[0]!=1)
     throw new IOException("Нет подходящего видеорендера.");
    context=EGL14.eglCreateContext(display,config[0],EGL14.EGL_NO_CONTEXT,new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION,2,EGL14.EGL_NONE},0);
    window=EGL14.eglCreateWindowSurface(display,config[0],output,new int[]{EGL14.EGL_NONE},0);
    if(context==EGL14.EGL_NO_CONTEXT||window==EGL14.EGL_NO_SURFACE||!EGL14.eglMakeCurrent(display,window,window,context))
     throw new IOException("Не удалось открыть поверхность видеокодека.");
    vertex=shader(GLES20.GL_VERTEX_SHADER,"attribute vec2 p;attribute vec2 a;varying vec2 v;void main(){v=a;gl_Position=vec4(p,0.,1.);}");
    fragment=shader(GLES20.GL_FRAGMENT_SHADER,"precision mediump float;uniform sampler2D s;varying vec2 v;void main(){gl_FragColor=texture2D(s,v);}");
    program=GLES20.glCreateProgram();GLES20.glAttachShader(program,vertex);GLES20.glAttachShader(program,fragment);GLES20.glLinkProgram(program);
    GLES20.glGetProgramiv(program,GLES20.GL_LINK_STATUS,n,0);
    if(n[0]==0)throw new IOException("Не удалось настроить видеорендер.");
    GLES20.glUseProgram(program);position=GLES20.glGetAttribLocation(program,"p");uv=GLES20.glGetAttribLocation(program,"a");
    GLES20.glUniform1i(GLES20.glGetUniformLocation(program,"s"),0);
    GLES20.glGenTextures(1,n,0);texture=n[0];GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture);
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_CLAMP_TO_EDGE);
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_CLAMP_TO_EDGE);
    corners.put(new float[]{-1,-1,0,1, 1,-1,1,1, -1,1,0,0, 1,1,1,0});corners.position(0);
    GLES20.glEnableVertexAttribArray(position);GLES20.glVertexAttribPointer(position,2,GLES20.GL_FLOAT,false,16,corners);
    corners.position(2);GLES20.glEnableVertexAttribArray(uv);GLES20.glVertexAttribPointer(uv,2,GLES20.GL_FLOAT,false,16,corners);
    GLES20.glViewport(0,0,w,h);
   }catch(IOException|RuntimeException ex){close();throw ex;}
  }
  private static int shader(int type,String source)throws IOException{
   int id=GLES20.glCreateShader(type);
   GLES20.glShaderSource(id,source);GLES20.glCompileShader(id);
   int[] status=new int[1];GLES20.glGetShaderiv(id,GLES20.GL_COMPILE_STATUS,status,0);
   if(status[0]==0){GLES20.glDeleteShader(id);throw new IOException("Видеошейдер не загрузился.");}
   return id;
  }
  void draw(Bitmap frame,long timeUs)throws IOException{
   GLUtils.texImage2D(GLES20.GL_TEXTURE_2D,0,frame,0);
   GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);
   if(GLES20.glGetError()!=GLES20.GL_NO_ERROR||!EGLExt.eglPresentationTimeANDROID(display,window,timeUs*1000)
    ||!EGL14.eglSwapBuffers(display,window))throw new IOException("Не удалось записать кадр обратной копии.");
  }
  @Override public void close(){
   if(display==EGL14.EGL_NO_DISPLAY)return;
   if(context!=EGL14.EGL_NO_CONTEXT&&window!=EGL14.EGL_NO_SURFACE&&EGL14.eglGetCurrentContext().equals(context)){
    if(texture!=0)GLES20.glDeleteTextures(1,new int[]{texture},0);
    if(program!=0)GLES20.glDeleteProgram(program);
    if(vertex!=0)GLES20.glDeleteShader(vertex);
    if(fragment!=0)GLES20.glDeleteShader(fragment);
   }
   EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT);
   if(window!=EGL14.EGL_NO_SURFACE)EGL14.eglDestroySurface(display,window);
   if(context!=EGL14.EGL_NO_CONTEXT)EGL14.eglDestroyContext(display,context);
   EGL14.eglReleaseThread();EGL14.eglTerminate(display);
  }
 }
}
