package com.andrikmetal.eyelocal;

import android.content.Context;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;

/** Reads track metadata and confirms an actual audio sample without decoding the whole file. */
record AudioMetadata(int tracks,int audioTracks,String mime,boolean sample,long lengthUs,int rate,int channels) {
 static AudioMetadata read(Context context,Uri uri)throws Exception{
  java.io.File detached=StudioPhotoProvider.detachedAudio(context,uri);
  if(detached!=null)return detachedWav(detached);
  MediaExtractor source=new MediaExtractor();
  try{
   source.setDataSource(context,uri,null);
   int tracks=source.getTrackCount(),count=0,first=-1;
   long us=0;int rate=0,channels=0;String mime="";
   if(tracks>32)throw new java.io.IOException("Слишком много дорожек");
   for(int i=0;i<tracks;i++){
    MediaFormat f=source.getTrackFormat(i);
    String type=f.getString(MediaFormat.KEY_MIME);
    if(type==null||!type.startsWith("audio/"))continue;
    count++;
    if(first>=0)continue;
    first=i;mime=type;
    if(f.containsKey(MediaFormat.KEY_SAMPLE_RATE))rate=f.getInteger(MediaFormat.KEY_SAMPLE_RATE);
    if(f.containsKey(MediaFormat.KEY_CHANNEL_COUNT))channels=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
    if(f.containsKey(MediaFormat.KEY_DURATION))us=f.getLong(MediaFormat.KEY_DURATION);
   }
   boolean sample=false;
   if(first>=0){
    source.selectTrack(first);
    // Some vendor extractors report zero/unknown sample size until a buffer is read.
    // Probe the same actual packets the decoder uses, skipping empty leading packets.
    try{source.seekTo(0,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);}catch(RuntimeException ignored){}
    var packet=java.nio.ByteBuffer.allocateDirect(1024*1024);
    for(int n=0;n<64&&source.getSampleTime()>=0;n++){
     // Fast path for normal Android extractors; otherwise check the actual data.
     try{if(source.getSampleSize()>0){sample=true;break;}}catch(RuntimeException ignored){}
     packet.clear();int read=source.readSampleData(packet,0);
     if(read>0){sample=true;break;}
     if(read<0||!source.advance())break;
    }
   }
   return new AudioMetadata(tracks,count,mime,sample,us,rate,channels);
  }finally{source.release();}
 }
 /** Private WAV is written by ClipAudioExtract with a canonical 44-byte PCM header.
  * Read it directly so vendor MediaExtractor quirks cannot reject a valid extracted track. */
 static AudioMetadata detachedWav(java.io.File file)throws java.io.IOException{
  byte[] header=new byte[44];
  try(var f=new java.io.RandomAccessFile(file,"r")){f.readFully(header);}
  var h=java.nio.ByteBuffer.wrap(header).order(java.nio.ByteOrder.LITTLE_ENDIAN);
  int riff=h.getInt();long riffSize=Integer.toUnsignedLong(h.getInt());
  int wave=h.getInt(),fmt=h.getInt(),fmtSize=h.getInt(),type=Short.toUnsignedInt(h.getShort()),channels=Short.toUnsignedInt(h.getShort()),
   rate=h.getInt(),byteRate=h.getInt(),align=Short.toUnsignedInt(h.getShort()),bits=Short.toUnsignedInt(h.getShort()),data=h.getInt();
  long bytes=Integer.toUnsignedLong(h.getInt());
  if(riff!=0x46464952||wave!=0x45564157||fmt!=0x20746d66||fmtSize!=16||type!=1||data!=0x61746164||bits!=16
    ||channels<1||channels>2||rate<8000||rate>96000||align!=channels*2||byteRate!=rate*align
    ||bytes<=0||bytes%align!=0||riffSize!=36+bytes||file.length()!=44+bytes)
   throw new java.io.IOException("Повреждён извлечённый WAV.");
  return new AudioMetadata(1,1,"audio/raw",true,bytes/align*1_000_000L/rate,rate,channels);
 }
}
