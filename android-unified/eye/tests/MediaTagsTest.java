package com.andrikmetal.eyelocal;
import java.util.List;
import java.util.Set;

final class MediaTagsTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 static void reject(String value){
  try{MediaTags.parse(value);throw new AssertionError("Unexpected success");}catch(IllegalArgumentException expected){}
 }
 public static void main(String[] args){
  var tags=MediaTags.parse(" Лира,  Поезд; крупный  план \nлира, ПОЛЁТ, полет");
  check(tags.equals(List.of("Лира","Поезд","крупный план","ПОЛЁТ")));
  check(MediaTags.read(MediaTags.encode(tags)).equals(tags));
  check(MediaTags.parse(" , \n ; ").isEmpty());
  reject("a,b,c,d,e,f,g,h,i");
  reject("a".repeat(29));
  reject("Лира\u202e");
  check(MediaTags.identity("content://local/file",3,1)!=null);
  check(!MediaTags.identity("content://local/file",3,1).equals(MediaTags.identity("content://local/file",3,2)));
  check(!MediaTags.identity("content://local/file",3,1).equals(MediaTags.identity("content://local/file",4,1)));
  check(MediaTags.identity("content://local/file",0,1)==null&&MediaTags.identity("content://local/file",1,-1)==null);
  var a=new MediaLibraryOrder.Item<>("a","Клип one.mp4",9,2,tags);
  var b=new MediaLibraryOrder.Item<>("b","Лира поезд.mp4",9,1,List.<String>of());
  var all=List.of(a,b);
  var sort=MediaLibraryOrder.Sort.RECENT;
  check(MediaLibraryOrder.filter(all,"one пое",sort,false,Set.of(),MediaTags.Filter.TAGGED,MediaLibraryOrder.Item::value).equals(List.of(a)));
  check(MediaLibraryOrder.filter(all,"#поезд",sort,false,Set.of(),MediaTags.Filter.ALL,MediaLibraryOrder.Item::value).equals(List.of(a)));
  check(MediaLibraryOrder.filter(all,"#Крупный план",sort,false,Set.of(),MediaTags.Filter.ALL,MediaLibraryOrder.Item::value).equals(List.of(a)));
  check(MediaLibraryOrder.filter(all,"поезд",sort,true,Set.of("b"),MediaTags.Filter.ALL,MediaLibraryOrder.Item::value).equals(List.of(b)));
  check(MediaLibraryOrder.filter(all,"",sort,false,Set.of(),MediaTags.Filter.UNTAGGED,MediaLibraryOrder.Item::value).equals(List.of(b)));
  System.out.println("MEDIA TAGS PASS");
 }
}
