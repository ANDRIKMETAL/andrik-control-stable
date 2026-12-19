package com.andrikmetal.eyelocal;

import java.util.List;
import java.util.Set;

public final class MediaLibraryOrderTest {
 public static void main(String[] args){
  var files=List.of(new MediaLibraryOrder.Item<>("a","Лира Крыша.mp4",100,5,"a"),
   new MediaLibraryOrder.Item<>("b","Лира Соло.mp4",200,-1,"b"),
   new MediaLibraryOrder.Item<>("c","Test.mp4",-1,7,"c"));
  var recent=MediaLibraryOrder.filter(files,"",MediaLibraryOrder.Sort.RECENT,false,Set.of());
  check(recent.stream().map(MediaLibraryOrder.Item::key).toList().equals(List.of("c","a","b")));
  var size=MediaLibraryOrder.filter(files,"",MediaLibraryOrder.Sort.SIZE,false,Set.of());
  check(size.stream().map(MediaLibraryOrder.Item::key).toList().equals(List.of("b","a","c")));
  var match=MediaLibraryOrder.filter(files,"КРЫША   лира",MediaLibraryOrder.Sort.NAME,true,Set.of("a"));
  check(match.size()==1&&match.get(0).key().equals("a"));
  check(MediaLibraryOrder.filter(files,"ｔｅｓｔ",MediaLibraryOrder.Sort.NAME,false,Set.of()).size()==1);
  check(MediaLibraryOrder.filter(files,"крыша",MediaLibraryOrder.Sort.NAME,true,Set.of("b")).isEmpty());
  String root="primary:Movies/ANDRIK";
  check(MediaLibraryOrder.direct(root,root+"/clip.mp4"));
  check(!MediaLibraryOrder.direct(root,root+"-other/clip.mp4"));
  check(!MediaLibraryOrder.direct(root,root+"/../clip.mp4"));
  check(!MediaLibraryOrder.direct(root,root+"/sub/clip.mp4"));
  check(!MediaLibraryOrder.direct(root,root+"/.."));
  check(!MediaLibraryOrder.validPath("Movies//ANDRIK"));
  check(!MediaLibraryOrder.validPath("../../"));
  System.out.println("MEDIA LIBRARY POLICY PASS");
 }
 private static void check(boolean ok){if(!ok)throw new AssertionError();}
}
