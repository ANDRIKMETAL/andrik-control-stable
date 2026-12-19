package com.andrikmetal.eyelocal;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Predicate;

final class JpegBatchPolicy {
 static final int LIMIT=12;
 private JpegBatchPolicy(){}
 static boolean validSize(int n){return n>0&&n<=LIMIT;}
 static <T> List<T> accept(List<T> requested,Predicate<T> allowed){
  if(!validSize(requested.size()))throw new IllegalArgumentException("size");
  var accepted=new LinkedHashSet<T>();
  for(T item:requested){
   if(item==null||!allowed.test(item))throw new IllegalArgumentException("source");
   accepted.add(item);
  }
  return List.copyOf(accepted);
 }
}
