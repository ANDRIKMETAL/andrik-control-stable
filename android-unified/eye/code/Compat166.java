package com.andrikmetal.eyelocal;

import java.io.InputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collector;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Java 11 text/stream APIs which Android 11 does not provide. */
final class Compat166 {
 private Compat166(){}
 static boolean blank(String s){return first(s)==s.length();}
 private static int first(String s){
  int i=0;while(i<s.length()){int c=s.codePointAt(i);if(!Character.isWhitespace(c))break;i+=Character.charCount(c);}return i;
 }
 private static int last(String s,int min){
  int i=s.length();while(i>min){int c=s.codePointBefore(i);if(!Character.isWhitespace(c))break;i-=Character.charCount(c);}return i;
 }
 static String strip(String s){int i=first(s);return s.substring(i,last(s,i));}
 static String stripTrailing(String s){return s.substring(0,last(s,0));}
 static Stream<String> lines(String s){
  if(s.isEmpty())return Stream.empty();
  String[] a=s.split("\r\n|\r|\n",-1);
  int n=a.length;if(s.endsWith("\n")||s.endsWith("\r"))n--;
  return Arrays.stream(a,0,n);
 }
 static byte[] readNBytes(InputStream in,int max)throws IOException{
  if(max<0)throw new IllegalArgumentException("negative length");
  byte[] result=new byte[max];int at=0;
  while(at<max){int n=in.read(result,at,max-at);if(n<0)break;if(n==0){int b=in.read();if(b==-1)break;result[at++]=(byte)b;}else at+=n;}
  return at==max?result:Arrays.copyOf(result,at);
 }
 static <T> Collector<T,?,List<T>> immutableList(){
  return Collectors.collectingAndThen(Collectors.toList(),list->{for(T item:list)Objects.requireNonNull(item);return Collections.unmodifiableList(new ArrayList<>(list));});
 }
}
