#include <jni.h>
#include <stdint.h>
#include <lame.h>

static lame_t ctx(jlong n) { return (lame_t)(intptr_t)n; }

JNIEXPORT jlong JNICALL Java_com_andrikmetal_eyelocal_TrackMp3_open
  (JNIEnv *env, jclass type, jint input_rate, jint channels, jint bitrate) {
 (void)env; (void)type;
 if (input_rate<8000 || input_rate>192000 || (channels!=1 && channels!=2) ||
     (bitrate!=128 && bitrate!=192 && bitrate!=256 && bitrate!=320)) return 0;
 lame_t p=lame_init();
 if(!p) return 0;
 int rate=input_rate<32000?44100:(input_rate>48000?48000:input_rate);
 if(rate!=32000 && rate!=44100 && rate!=48000) rate=44100;
 if(lame_set_in_samplerate(p,input_rate)<0 || lame_set_out_samplerate(p,rate)<0 ||
    lame_set_num_channels(p,channels)<0 || lame_set_mode(p,channels==1?MONO:JOINT_STEREO)<0 ||
    lame_set_VBR(p,vbr_off)<0 || lame_set_brate(p,bitrate)<0 || lame_set_quality(p,2)<0 ||
    lame_set_bWriteVbrTag(p,1)<0) { lame_close(p);return 0; }
 lame_set_write_id3tag_automatic(p,0);
 if(
    lame_init_params(p)<0 || lame_get_brate(p)!=bitrate) {
  lame_close(p);return 0;
 }
 return (jlong)(intptr_t)p;
}

JNIEXPORT jint JNICALL Java_com_andrikmetal_eyelocal_TrackMp3_push
  (JNIEnv *env,jclass type,jlong handle,jfloatArray samples,jint frames,jint channels,jbyteArray bytes) {
 (void)type;
 if(!handle||!samples||!bytes||frames<=0||(channels!=1&&channels!=2)||
    frames>(*env)->GetArrayLength(env,samples)/channels) return -1;
 jfloat *input=(*env)->GetFloatArrayElements(env,samples,0);
 if(!input)return -1;
 jbyte *out=(*env)->GetByteArrayElements(env,bytes,0);
 if(!out){(*env)->ReleaseFloatArrayElements(env,samples,input,JNI_ABORT);return -1;}
 int capacity=(*env)->GetArrayLength(env,bytes);
 int n=channels==1?lame_encode_buffer_ieee_float(ctx(handle),input,input,frames,(unsigned char*)out,capacity)
                  :lame_encode_buffer_interleaved_ieee_float(ctx(handle),input,frames,(unsigned char*)out,capacity);
 (*env)->ReleaseFloatArrayElements(env,samples,input,JNI_ABORT);
 (*env)->ReleaseByteArrayElements(env,bytes,out,n<0?JNI_ABORT:0);
 return n;
}

JNIEXPORT jint JNICALL Java_com_andrikmetal_eyelocal_TrackMp3_finish
  (JNIEnv *env,jclass type,jlong handle,jbyteArray bytes,jboolean tag) {
 (void)type;
 if(!handle||!bytes)return -1;
 jbyte *out=(*env)->GetByteArrayElements(env,bytes,0);
 if(!out)return -1;
 int capacity=(*env)->GetArrayLength(env,bytes);
 int n=tag?(int)lame_get_lametag_frame(ctx(handle),(unsigned char*)out,(size_t)capacity):
           lame_encode_flush(ctx(handle),(unsigned char*)out,capacity);
 (*env)->ReleaseByteArrayElements(env,bytes,out,(n<0||n>capacity)?JNI_ABORT:0);
 return n;
}

JNIEXPORT void JNICALL Java_com_andrikmetal_eyelocal_TrackMp3_close
 (JNIEnv *env,jclass type,jlong handle) {(void)env;(void)type;if(handle)lame_close(ctx(handle));}
