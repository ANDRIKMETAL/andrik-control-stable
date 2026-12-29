package com.andrikmetal.eyelocal;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class MediaLibraryOrder {
 enum Sort{ RECENT, NAME, SIZE }
 record Item<T>(String key,String name,long bytes,long modified,T value){}
 static <T> List<Item<T>> filter(List<Item<T>> items,String query,Sort sort,boolean favoriteOnly,Set<String> favorites){
  return filter(items,query,sort,favoriteOnly,favorites,MediaTags.Filter.ALL,i->List.of());
 }
 static <T> List<Item<T>> filter(List<Item<T>> items,String query,Sort sort,boolean favoriteOnly,Set<String> favorites,
                                MediaTags.Filter tagFilter,java.util.function.Function<Item<T>,List<String>> findTags){
  String text=MediaTags.searchText(query).strip();
  String exact=text.startsWith("#")?text.substring(1).strip().replaceAll(" +"," "):null;
  String[] words=text.split("\\s+");
  Comparator<Item<T>> names=Comparator.<Item<T>,String>comparing(i->normalize(i.name())).thenComparing(Item::key);
  Comparator<Item<T>> order=switch(sort){
   case RECENT->Comparator.<Item<T>>comparingLong(i->Math.max(-1,i.modified())).reversed().thenComparing(names);
   case SIZE->Comparator.<Item<T>>comparingLong(i->Math.max(-1,i.bytes())).reversed().thenComparing(names);
   case NAME->names;
  };
  ArrayList<Item<T>> result=new ArrayList<>();
  outer:for(Item<T> item:items){
   if(favoriteOnly&&!favorites.contains(item.key()))continue;
   List<String> tags=findTags.apply(item);
   if((tagFilter==MediaTags.Filter.TAGGED&&tags.isEmpty())||(tagFilter==MediaTags.Filter.UNTAGGED&&!tags.isEmpty()))continue;
   String name=MediaTags.searchText(item.name());
   List<String> normalizedTags=tags.stream().map(MediaTags::searchText).collect(java.util.stream.Collectors.toUnmodifiableList());
   if(exact!=null){
    if(exact.isEmpty()||!normalizedTags.contains(exact))continue;
   }else for(String word:words)
    if(!name.contains(word)&&normalizedTags.stream().noneMatch(tag->tag.contains(word)))continue outer;
   result.add(item);
  }
  result.sort(order);return result;
 }
 static boolean validPath(String path){
  if(path==null||path.isEmpty()||path.length()>2048)return false;
  for(String piece:path.split("/",-1))
   if(piece.isEmpty()||piece.equals(".")||piece.equals("..")||piece.indexOf(0)>=0)return false;
  return true;
 }
 static boolean direct(String folder,String document){
  if(folder==null||document==null||!document.startsWith(folder+"/"))return false;
  String leaf=document.substring(folder.length()+1);
  return leaf.indexOf('/')<0&&validPath(leaf);
 }
 private static String normalize(String s){return Normalizer.normalize(s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);}
}
