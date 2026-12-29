package com.andrikmetal.eyelocal;
import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
public final class Compat166Test {
 public static void main(String[] args)throws Exception{
  for(String s:List.of("", "  \t\n", "\u2003x\u2002", "\u00a0", "\n\r\n", "a\r\nb\r\nc\n", "\n","abc\n\n","🎬 ","Русский текст́")){
   if(!Compat166.strip(s).equals(s.strip())||!Compat166.stripTrailing(s).equals(s.stripTrailing())||Compat166.blank(s)!=s.isBlank()||!Compat166.lines(s).collect(Collectors.toList()).equals(s.lines().collect(Collectors.toList())))throw new AssertionError(s);
  }
  byte[] bytes={1,2,3,4};
  for(int n=0;n<7;n++)if(!Arrays.equals(Compat166.readNBytes(new ByteArrayInputStream(bytes),n),new ByteArrayInputStream(bytes).readNBytes(n)))throw new AssertionError();
  List<Integer> l=List.of(1,2,3).stream().collect(Compat166.immutableList());
  try{l.add(4);throw new AssertionError("mutable");}catch(UnsupportedOperationException ok){}
  System.out.println("COMPAT 166 JAVA PASS");
 }
}
