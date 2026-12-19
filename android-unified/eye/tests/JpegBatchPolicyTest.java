package com.andrikmetal.eyelocal;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class JpegBatchPolicyTest {
 static int n;
 static void expect(boolean v){n++;if(!v)throw new AssertionError();}
 static void reject(List<String> f){
  boolean failed=false;
  try{JpegBatchPolicy.accept(f,s->s.startsWith("local:"));}catch(IllegalArgumentException ex){failed=true;}
  expect(failed);
 }
 public static void main(String[] args){
  expect(JpegBatchPolicy.accept(List.of("local:b","local:a","local:b"),s->true).equals(List.of("local:b","local:a")));
  expect(JpegBatchPolicy.accept(Collections.nCopies(12,"local:a"),s->true).equals(List.of("local:a")));
  reject(Collections.nCopies(13,"local:a"));
  reject(List.of());reject(List.of("local:a","cloud:b"));reject(Arrays.asList("local:a",null));
  System.out.println("JPEG BATCH POLICY PASS "+n);
 }
}
