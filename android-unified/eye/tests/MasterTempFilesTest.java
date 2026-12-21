package com.andrikmetal.eyelocal;

import java.io.File;
import java.nio.file.Files;
import java.util.HashSet;

public final class MasterTempFilesTest {
 public static void main(String[] args)throws Exception{
  File cache=Files.createTempDirectory("master-test-").toFile();
  var created=new HashSet<File>();
  try{
   // Raw, DSP, level, format export and MP3 intermediate all use the same factory.
   for(String ext:new String[]{".pcm",".pcm",".pcm",".wav",".flac",".mp3",".wav",".mp3"}){
    File f=MasterBackend.createTemp(cache,ext);
    if(!created.add(f)||!f.isFile()||!cache.equals(f.getParentFile())||
      !f.getName().startsWith("m-")||!f.getName().endsWith(ext))
     throw new AssertionError("Invalid temp file: "+f);
   }
  }finally{
   for(File f:created)Files.deleteIfExists(f.toPath());
   Files.deleteIfExists(cache.toPath());
  }
  System.out.println("MASTER TEMP FILES PASS 8 allocations");
 }
}
