package com.andrikmetal.eyelocal;

import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

final class MediaTags {
 static final int MAX_PER_CLIP=8, MAX_TAG_LENGTH=28, MAX_FILES=1000, MAX_INPUT=320;
 enum Filter { ALL, TAGGED, UNTAGGED }
 static String identity(String uri,long size,long modified){
  if(uri==null||!uri.startsWith("content://")||uri.length()>4096||uri.indexOf('|')>=0||size<=0||modified<=0)return null;
  // Include provider identity, size and mtime so a replacement at the same path normally gets fresh tags.
  return "v1|"+size+"|"+modified+"|"+uri;
 }
 static String searchText(String value){
  return Normalizer.normalize(value,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replace('ё','е');
 }
 static List<String> parse(String value){
  if(value==null||value.length()>MAX_INPUT)throw new IllegalArgumentException("Список тегов слишком длинный.");
  LinkedHashMap<String,String> words=new LinkedHashMap<>();
  for(String raw:Normalizer.normalize(value,Normalizer.Form.NFKC).split("[,;\n]+")){
   String name=Compat166.strip(raw).replaceAll(" +"," ");
   if(name.isEmpty())continue;
   if(name.codePointCount(0,name.length())>MAX_TAG_LENGTH||
      name.codePoints().anyMatch(c->Character.isISOControl(c)||Character.getType(c)==Character.FORMAT||
       Character.getType(c)==Character.SURROGATE||c==0x2028||c==0x2029))
    throw new IllegalArgumentException("Тег должен быть не длиннее "+MAX_TAG_LENGTH+" знаков, без управляющих символов.");
   words.putIfAbsent(searchText(name),name);
   if(words.size()>MAX_PER_CLIP)throw new IllegalArgumentException("До "+MAX_PER_CLIP+" тегов на клип.");
  }
  List<String> result=List.copyOf(words.values());
  if(encode(result).length()>MAX_INPUT)throw new IllegalArgumentException("Список тегов слишком длинный.");
  return result;
 }
 static List<String> read(String value){
  try{return parse(value==null?"":value);}catch(IllegalArgumentException ex){return List.of();}
 }
 static String encode(List<String> tags){return String.join(", ",tags);}
}
