package com.andrikmetal.eyelocal;

/** Expected shape of an Android AAC-in-MP4/M4A export. */
final class AudioOutputChecks {
 static final long MAX_US=600_000_000L;
 static final long MIN_US=350_000L;
 static final long TOLERANCE_US=500_000L;
 private AudioOutputChecks(){}

 static boolean eligibleInput(int audioTracks,boolean sample,long lengthUs){
  return audioTracks==1&&sample&&lengthUs>=MIN_US&&lengthUs<=MAX_US;
 }
 static boolean matches(long expectedUs,long actualUs,int tracks,int audioTracks,String mime,boolean sample){
  return expectedUs>=MIN_US&&expectedUs<=MAX_US&&actualUs>0&&actualUs<=MAX_US+TOLERANCE_US
   &&Math.abs(actualUs-expectedUs)<=TOLERANCE_US&&tracks==1&&audioTracks==1&&"audio/mp4a-latm".equals(mime)&&sample;
 }
}
