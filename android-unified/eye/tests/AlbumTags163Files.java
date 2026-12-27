package com.andrikmetal.eyelocal;
import java.io.*;import java.nio.file.*;import java.util.*;
/** Round-trip same/cross-container tags and exact artwork from real FFmpeg files. */
public final class AlbumTags163Files {
 public static void main(String[] args)throws Exception{
  File dir=new File(args[0]);byte[] red=Files.readAllBytes(new File(dir,"red.png").toPath()),blue=Files.readAllBytes(new File(dir,"blue.png").toPath());
  var aliases=new AlbumTags163.Data();
  aliases.add("YEAR","2011");aliases.add("DATE","2012");aliases.add("TRACK","1/7");aliases.add("TRACKNUM","2");aliases.add("TOTALTRACKS","7");
  AlbumTags163.apply(aliases,new AlbumTags163.Edit(null,null,null,"2026",null,"5/9",null),null);
  if(!aliases.values.equals(Map.of("DATE",List.of("2026"),"TRACKNUMBER",List.of("5/9"))))throw new AssertionError(aliases.values);
  for(String src:new String[]{"mp3","flac"})for(String dst:new String[]{"mp3","flac","wav"})for(boolean change:new boolean[]{false,true}){
   var d=read(new File(dir,"in."+src));
   if(!"Память".equals(d.first("TITLE"))||!"Old Artist".equals(d.first("ARTIST"))||!"private note".equals(d.first("CUSTOM_NOTE"))||!Arrays.equals(red,d.pics.get(0).bytes()))throw new AssertionError(d.values);
   if(change)AlbumTags163.apply(d,new AlbumTags163.Edit(null,"ANDRIK","Восьмой","2026","Metal","02/09",null),AlbumTags163.image(blue,3,""));else AlbumTags163.apply(d,AlbumTags163.Edit.KEEP,null);
   File out=new File(dir,src+"-"+(change?"edit":"keep")+"."+dst);
   AlbumTags163.write(new File(dir,"base."+dst),out,switch(dst){case "mp3"->MasterBackend.Format.MP3;case "flac"->MasterBackend.Format.FLAC;default->MasterBackend.Format.WAV24;},d,()->false);
   try(var i=new FileInputStream(out)){AlbumTags163.verify(i,d);}
  }
 }
 static AlbumTags163.Data read(File f)throws Exception{try(var i=new FileInputStream(f)){return AlbumTags163.parse(i);}}
}
