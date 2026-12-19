package com.andrikmetal.eyelocal;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;

public final class DuplicateFinderPolicyTest {
 private static int assertions;
 private static final LegacyInventoryPolicy.Target TARGET=LegacyInventoryPolicy.Target.INPUT;
 private static final String PREFIX=TARGET.documentId()+"/";
 private static final DuplicateFinderPolicy.Limits TEST=new DuplicateFinderPolicy.Limits(30,20,20,120,4,3);
 private static final Runnable KEEP_GOING=()->{};
 private static void eq(Object expected,Object actual){
  assertions++;
  if(!java.util.Objects.equals(expected,actual))throw new AssertionError("case "+assertions+": expected "+expected+"; got "+actual);
 }
 private static boolean add(DuplicateFinderPolicy p,String name,long size){return p.add(PREFIX+name,name,"video/mp4",size);}
 private static InputStream bytes(String value){return new ByteArrayInputStream(value.getBytes(StandardCharsets.US_ASCII));}

 private static void exact(){
  var p=new DuplicateFinderPolicy(TARGET,TEST);
  add(p,"a",2);add(p,"б\u202e",2);add(p,"c",2);add(p,"d",2);add(p,"singleton",4);
  add(p,"empty1",0);add(p,"empty2",0);add(p,"unknown",-1);add(p,"too-big",21);
  p.add(PREFIX+"deeper","dir",LegacyInventoryPolicy.DIRECTORY_MIME,10);
  p.add(PREFIX+"deeper/a","nested","video/mp4",2);
  p.add("primary:ANDRIK/OUTPUT/not-in-scope","outside","video/mp4",2);
  add(p,"a",2); // Repeated cursor row is not a second file.
  Map<String,String> fixtures=Map.of("a","AA","б\u202e","AA","c","BB","d","AA","empty1","","empty2","");
  List<String> opened=new ArrayList<>();
  var s=p.scan(id->{
   if(!id.startsWith(PREFIX))throw new AssertionError("wrong folder opened");
   String leaf=id.substring(PREFIX.length());
   if(!fixtures.containsKey(leaf))throw new AssertionError("unscannable or singleton opened");
   opened.add(leaf);return bytes(fixtures.get(leaf));
  },KEEP_GOING);
  eq(TARGET,s.target());eq(13,s.scannedRows());eq(9,s.filesSeen());eq(6,s.hashedFiles());
  eq(2,s.groupCount());eq(3,s.duplicateCopies());eq(1,s.skippedUnknownSize());eq(1,s.skippedLarge());
  eq(0,s.skippedHashLimit());eq(0,s.skippedCompareLimit());eq(0,s.readFailures());
  eq(0,s.changedOrUnconfirmed());eq(4,s.ignoredRows());eq(2,s.invalidRows());
  eq(false,s.rowsTruncated());eq(16L,s.bytesRead());eq(true,s.partial());eq(0,s.omittedGroupCount());
  eq(List.of("empty1","empty2"),s.groups().get(0).names());
  eq(List.of("a","б","d"),s.groups().get(1).names());
  eq(2L,s.groups().get(1).bytesPerFile());eq(3,s.groups().get(1).fileCount());
  eq(12,opened.size());
  try{s.groups().get(0).names().clear();throw new AssertionError("mutable review names");}
  catch(UnsupportedOperationException expected){assertions++;}
 }

 private static void noFalsePositive(){
  var p=new DuplicateFinderPolicy(TARGET,TEST);
  add(p,"a",2);add(p,"b",2);
  Map<String,Integer> opens=new HashMap<>();
  var s=p.scan(id->bytes(opens.merge(id,1,Integer::sum)==1?"AA":"BB"),KEEP_GOING);
  // Both streams are equal in pass two but changed after fingerprinting; never display as confirmed.
  eq(2,s.hashedFiles());eq(0,s.groupCount());eq(1,s.changedOrUnconfirmed());eq(true,s.partial());
  var unequal=new DuplicateFinderPolicy(TARGET,TEST);
  add(unequal,"a",2);add(unequal,"b",2);
  opens.clear();
  var u=unequal.scan(id->bytes(opens.merge(id,1,Integer::sum)==1||id.endsWith("/a")?"AA":"AB"),KEEP_GOING);
  eq(0,u.groupCount());eq(1,u.changedOrUnconfirmed());
 }

 private static void shortExtraAndIo(){
  var p=new DuplicateFinderPolicy(TARGET,TEST);
  add(p,"short",2);add(p,"extra",2);add(p,"denied",2);
  int[] closed={0};
  var s=p.scan(id->{
   if(id.endsWith("denied"))throw new IOException("provider error containing private details");
   byte[] input=(id.endsWith("short")?"A":"AAA").getBytes(StandardCharsets.US_ASCII);
   return new ByteArrayInputStream(input){
    @Override public void close()throws IOException{closed[0]++;super.close();}
   };
  },KEEP_GOING);
  eq(2,closed[0]);eq(0,s.hashedFiles());eq(0,s.groupCount());
  eq(2,s.changedOrUnconfirmed());eq(1,s.readFailures());eq(4L,s.bytesRead());
 }

 private static void boundWork(){
  var p=new DuplicateFinderPolicy(TARGET,new DuplicateFinderPolicy.Limits(3,3,10,8,2,2));
  add(p,"a",3);add(p,"b",3);add(p,"c",3);
  eq(false,add(p,"row4",3));
  var s=p.scan(id->bytes("123"),KEEP_GOING);
  eq(true,s.rowsTruncated());eq(3,s.scannedRows());eq(2,s.hashedFiles());
  eq(1,s.skippedHashLimit());eq(1,s.skippedCompareLimit());eq(6L,s.bytesRead());eq(0,s.groupCount());
  var edge=new DuplicateFinderPolicy(TARGET,new DuplicateFinderPolicy.Limits(2,2,3,14,1,2));
  add(edge,"a",3);add(edge,"b",3);
  var e=edge.scan(id->bytes("123"),KEEP_GOING);
  eq(false,e.rowsTruncated());eq(1,e.groupCount());eq(12L,e.bytesRead());eq(false,e.partial());
  var full=new DuplicateFinderPolicy(TARGET,new DuplicateFinderPolicy.Limits(8,8,5,120,1,2));
  add(full,"z",0);add(full,"z2",0);add(full,"a",1);add(full,"b",1);add(full,"c",1);
  var f=full.scan(id->bytes(id.substring(PREFIX.length()).startsWith("z")?"":"a"),KEEP_GOING);
  eq(2,f.groupCount());eq(3,f.duplicateCopies());eq(1,f.groups().size());eq(1,f.omittedGroupCount());
  eq(0,f.groups().get(0).omittedNames());
  var names=new DuplicateFinderPolicy(TARGET,new DuplicateFinderPolicy.Limits(8,8,5,120,1,2));
  add(names,"a",1);add(names,"b",1);add(names,"c",1);
  eq(1,names.scan(id->bytes("x"),KEEP_GOING).groups().get(0).omittedNames());
 }

 private static void cancelAndZeroRead(){
  var p=new DuplicateFinderPolicy(TARGET,TEST);
  add(p,"a",5);add(p,"b",5);
  int[] opened={0};int[] closed={0};
  try{
   p.scan(id->{opened[0]++;return new ByteArrayInputStream(new byte[5]){
    @Override public void close() throws IOException{closed[0]++;super.close();}
   };},()->{if(opened[0]>0)throw new CancellationException();});
   throw new AssertionError("Cancellation not propagated");
  }catch(CancellationException expected){assertions++;}
  eq(1,opened[0]);eq(1,closed[0]);
  var zero=new DuplicateFinderPolicy(TARGET,TEST);
  add(zero,"a",2);add(zero,"b",2);
  var same=zero.scan(id->new InputStream(){
   final InputStream inner=bytes("AA");
   @Override public int read(byte[] b,int off,int len){return 0;}
   @Override public int read()throws IOException{return inner.read();}
   @Override public void close()throws IOException{inner.close();}
  },KEEP_GOING);
  eq(1,same.groupCount());eq(8L,same.bytesRead());
 }

 public static void main(String[] args){
  exact();noFalsePositive();shortExtraAndIo();boundWork();cancelAndZeroRead();
  System.out.println("DUPLICATE FINDER HOST PASS: "+assertions+" assertions (source-only)");
 }
}
