package com.andrikmetal.eyelocal;

import java.util.List;

public final class LegacyInventoryPolicyTest {
 private static int assertions;
 private static void eq(Object expected,Object actual){
  assertions++;
  if(!java.util.Objects.equals(expected,actual))
   throw new AssertionError("case "+assertions+": expected "+expected+"; got "+actual);
 }
 static void targets(){
  eq(7,LegacyInventoryPolicy.Target.values().length);
  for(String p:List.of("ANDRIK/INPUT","ANDRIK/OUTPUT","ANDRIK/VIDEO","ANDRIK/AUDIO","ANDRIK/PHOTO","Movies/ANDRIK","Pictures/ANDRIK")){
   LegacyInventoryPolicy.Target t=LegacyInventoryPolicy.target("primary:"+p);
   eq(p,t.path());eq("primary:"+p,t.documentId());
  }
  for(String p:List.of("","primary:","primary:ANDRIK","primary:Movies","primary:Pictures","primary:Android/data",
    "primary:ANDRIK/INPUT/another","primary:ANDRIK/input","primary:ANDRIK/INPUT/","primary:/ANDRIK/INPUT",
    "ABCD-0123:Movies/ANDRIK","home:Documents/ANDRIK","primary:Movies/OTHER","primary:Movies/ANDRIK?foo=x",
    "primary:Movies%2FANDRIK","primary:Movies/ANDRIK#bar")){
   eq(null,LegacyInventoryPolicy.target(p));
  }
  eq(null,LegacyInventoryPolicy.target(null));
 }
 static void uriGate(){
  String prefix="content://com.android.externalstorage.documents/tree/";
  for(LegacyInventoryPolicy.Target target:LegacyInventoryPolicy.Target.values()){
   eq(target,LegacyInventoryPolicy.targetTreeUri(prefix+target.documentId().replace(":","%3A").replace("/","%2F")));
  }
  String v=prefix+"primary%3AANDRIK%2FINPUT";
  for(String wrong:List.of("",v+"/",v+"?x=1",v+"#fragment",v+"/document/primary%3AANDRIK%2FINPUT",
    "file:///storage/emulated/0/ANDRIK/INPUT",
    "content://other.provider/tree/primary%3AANDRIK%2FINPUT",
    "content://example@com.android.externalstorage.documents/tree/primary%3AANDRIK%2FINPUT",
    prefix+"secondary%3AANDRIK%2FINPUT",prefix+"primary%3AANDRIK",prefix+"primary%3A",
    prefix+"primary%3AAndroid%2Fdata",prefix+"primary%3AANDRIK%2FINPUT%2Fchild",
    prefix+"primary%3AANDRIK%2FINPUT%2F..",prefix+"primary%253AANDRIK%252FINPUT",
    prefix+"primary%3AANDRIK/INPUT",prefix+"primary%3AANDRIK%2fINPUT")){
   eq(null,LegacyInventoryPolicy.targetTreeUri(wrong));
  }
  eq(null,LegacyInventoryPolicy.targetTreeUri(null));
 }
 static void directChildren(){
  LegacyInventoryPolicy.Target t=LegacyInventoryPolicy.Target.INPUT;
  eq(true,LegacyInventoryPolicy.directChild(t,"primary:ANDRIK/INPUT/ролик №1.mp4"));
  eq(true,LegacyInventoryPolicy.directChild(t,"primary:ANDRIK/INPUT/a..b.jpg"));
  for(String id:List.of("primary:ANDRIK/INPUT","primary:ANDRIK/INPUT/","primary:ANDRIK/INPUT/.",
    "primary:ANDRIK/INPUT/..","primary:ANDRIK/INPUT/dir/a.mp4","primary:ANDRIK/INPUT/../OUTPUT/a.mp4",
    "primary:ANDRIK/INPUT/dir\\a.mp4","primary:ANDRIK/INPUT/a\0.mp4","ABCD:ANDRIK/INPUT/a.mp4",
    "primary:ANDRIK/INPUTS/a.mp4","primary:ANDRIK/OUTPUT/a.mp4","primary:ANDRIK/INPUT/"+"x".repeat(1_025))){
   eq(false,LegacyInventoryPolicy.directChild(t,id));
  }
  eq(false,LegacyInventoryPolicy.directChild(null,"primary:ANDRIK/INPUT/a.mp4"));
  eq(false,LegacyInventoryPolicy.directChild(t,null));
 }
 static void display(){
  eq("Без названия",LegacyInventoryPolicy.safeDisplay(null));
  eq("Без названия",LegacyInventoryPolicy.safeDisplay(" \t\u202e \ud800"));
  eq("кадр.mp4",LegacyInventoryPolicy.safeDisplay("ка\nдр.\u202emp4"));
  eq("ab",LegacyInventoryPolicy.safeDisplay("a/\\b"));
  eq("🎥".repeat(120)+"…",LegacyInventoryPolicy.safeDisplay("🎥".repeat(121)));
 }
 static void cleanInventory(){
  var t=LegacyInventoryPolicy.Target.VIDEO;
  var a=new LegacyInventoryPolicy.Accumulator(t);
  String p=t.documentId()+"/";
  a.add(p+"new.mp4","новый.mp4","video/mp4",10,500);
  a.add(p+"old.wav","старый.wav","audio/wav",-7,100);
  a.add(p+"b.png","B.png","image/png",5,0);
  a.add(p+"a.png","A.png","IMAGE/PNG",0,0);
  a.add(p+"unknown.zip",null,"application/octet-stream",6,40);
  a.add(p+"new.mp4","second row","video/mp4",10,600);
  a.add(p+"subfolder","Каталог",LegacyInventoryPolicy.DIRECTORY_MIME,42,900);
  a.add(p+"subfolder/a.mp4","a.mp4","video/mp4",42,900);
  a.add("primary:ANDRIK/OUTPUT/file.jpg","file.jpg","image/jpeg",42,900);
  a.add(null,"provider missing id","video/mp4",42,900);
  a.add(p+"provider-missing-mime","invalid",null,42,900);
  var s=a.finish();
  eq(t,s.target());eq(11,s.scannedRows());eq(5,s.fileCount());eq(1,s.videoCount());
  eq(1,s.audioCount());eq(2,s.imageCount());eq(1,s.otherCount());
  eq(21L,s.knownBytes());eq(1,s.unknownSizeCount());eq(6,s.ignoredRows());eq(false,s.truncated());
  eq(false,s.knownBytesSaturated());
  eq(List.of("новый.mp4","старый.wav","Без названия","A.png","B.png"),s.preview().stream().map(LegacyInventoryPolicy.Entry::name).toList());
  eq(-1L,s.preview().get(1).bytes());
  eq(-1L,s.preview().get(3).modifiedMs());
  try{s.preview().clear();throw new AssertionError("mutable preview");}
  catch(UnsupportedOperationException expected){assertions++;}
 }
 static void bounds(){
  var t=LegacyInventoryPolicy.Target.PICTURES;
  var a=new LegacyInventoryPolicy.Accumulator(t);
  String p=t.documentId()+"/";
  for(int i=0;i<LegacyInventoryPolicy.MAX_ROWS;i++)
   eq(true,a.add(p+i,i+".png","image/png",i==0?Long.MAX_VALUE:1,i));
  eq(false,a.finish().truncated());
  eq(false,a.add(p+"overflow","extra","image/png",3,10_000));
  var s=a.finish();
  eq(true,s.truncated());eq(true,s.knownBytesSaturated());eq(Long.MAX_VALUE,s.knownBytes());
  eq(LegacyInventoryPolicy.MAX_ROWS,s.fileCount());
  eq(LegacyInventoryPolicy.MAX_ROWS,s.scannedRows());
  eq(LegacyInventoryPolicy.MAX_PREVIEW,s.preview().size());
  eq((LegacyInventoryPolicy.MAX_ROWS-1)+".png",s.preview().get(0).name());
 }
 public static void main(String[] args){
  targets();uriGate();directChildren();display();cleanInventory();bounds();
  System.out.println("LEGACY INVENTORY HOST PASS: "+assertions+" assertions (source-only)");
 }
}
