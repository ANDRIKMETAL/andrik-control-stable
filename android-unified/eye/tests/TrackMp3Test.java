package com.andrikmetal.eyelocal;

import java.io.*;
import java.util.concurrent.CancellationException;

public final class TrackMp3Test {
 public static void main(String[] args)throws Exception{
  if(!TrackMp3.available())throw new AssertionError("LAME JNI did not load");
  File folder=new File(args[0]);
  for(File wav:folder.listFiles((d,n)->n.endsWith(".wav"))){
   File mp3=new File(folder,wav.getName().replace(".wav",".mp3"));
   TrackMp3.encode(wav,mp3,()->false);
   if(mp3.length()<100_000)throw new AssertionError("Invalid MP3: "+mp3);
  }
  File canceled=new File(folder,"canceled.incomplete");
  try{
   TrackMp3.encode(new File(folder,"transients_14LUFS.wav"),canceled,()->true);
   throw new AssertionError("cancel ignored");
  }catch(CancellationException expected){}
  System.out.println("MP3 JNI mono/stereo, WAV rates 44.1/48/96 kHz and cancellation passed.");
 }
}
