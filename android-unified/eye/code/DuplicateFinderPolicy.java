package com.andrikmetal.eyelocal;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Local duplicate comparison policy. Provides only bounded, human-reviewable snapshots. */
final class DuplicateFinderPolicy {
 static final int BUFFER_BYTES=64*1024;
 static final Limits DEFAULT=new Limits(1_000,200,256L*1024*1024,1024L*1024*1024+1024,20,8);

 record Limits(int rows,int hashedFiles,long fileBytes,long totalReadBytes,int reviewGroups,int namesPerGroup) {
  Limits {
   if(rows<1||hashedFiles<1||fileBytes<0||fileBytes>(Long.MAX_VALUE-2)/2||totalReadBytes<0
       ||reviewGroups<1||namesPerGroup<2)throw new IllegalArgumentException("Invalid duplicate scan limits");
  }
 }
 record Group(long bytesPerFile,int fileCount,List<String> names) {
  Group { names=List.copyOf(names); }
  int omittedNames(){return fileCount-names.size();}
 }
 record Summary(LegacyInventoryPolicy.Target target,int scannedRows,int filesSeen,int hashedFiles,
                int groupCount,int duplicateCopies,int skippedUnknownSize,int skippedLarge,
                int skippedHashLimit,int skippedCompareLimit,int readFailures,int changedOrUnconfirmed,
                int ignoredRows,int invalidRows,boolean rowsTruncated,long bytesRead,List<Group> groups) {
  Summary { groups=List.copyOf(groups); }
  boolean partial(){return rowsTruncated||skippedUnknownSize>0||skippedLarge>0||skippedHashLimit>0
      ||skippedCompareLimit>0||readFailures>0||changedOrUnconfirmed>0||invalidRows>0;}
  int omittedGroupCount(){return groupCount-groups.size();}
 }

 @FunctionalInterface interface ReadFile { InputStream open(String documentId) throws IOException; }

 private record Item(String documentId,String displayName,long size) {}
 private static final class MatchGroup {
  final Item representative;
  final List<String> names=new ArrayList<>();
  int confirmed=1;
  MatchGroup(Item representative){this.representative=representative;names.add(representative.displayName());}
 }
 private static final class Changed extends IOException {
  Changed(){super("Document changed during scan");}
 }
 private static final class Budget {
  private long remaining,used;
  Budget(long limit){remaining=limit;}
  boolean canRead(long bytes){return bytes>=0&&bytes<=remaining;}
  void took(int bytes) throws IOException {
   if(bytes<0||!canRead(bytes))throw new IOException("Read budget exceeded");
   remaining-=bytes;used+=bytes;
  }
 }

 private final LegacyInventoryPolicy.Target target;
 private final Limits limits;
 private final List<Item> items=new ArrayList<>();
 private final Set<String> seen=new HashSet<>();
 private int scanned,ignored,invalid,unknown,large;
 private boolean rowsTruncated;

 DuplicateFinderPolicy(LegacyInventoryPolicy.Target target,Limits limits){
  if(target==null||limits==null)throw new IllegalArgumentException("Expected a recognized shared folder");
  this.target=target;this.limits=limits;
 }

 /** Call only when another provider row actually exists. */
 boolean hasRoom(){
  if(scanned<limits.rows())return true;
  rowsTruncated=true;return false;
 }

 boolean add(String documentId,String name,String mime,long size){
  if(!hasRoom())return false;
  scanned++;
  if(LegacyInventoryPolicy.DIRECTORY_MIME.equalsIgnoreCase(mime)){ignored++;return true;}
  if(mime==null||mime.isBlank()||!LegacyInventoryPolicy.directChild(target,documentId)){
   ignored++;invalid++;return true;
  }
  if(!seen.add(documentId)){ignored++;return true;}
  if(size<0){unknown++;return true;}
  if(size>limits.fileBytes()){large++;return true;}
  items.add(new Item(documentId,LegacyInventoryPolicy.safeDisplay(name),size));return true;
 }

 Summary scan(ReadFile reader,Runnable check){
  if(reader==null||check==null)throw new IllegalArgumentException("Expected reader and cancellation check");
  check.run();
  Budget budget=new Budget(limits.totalReadBytes());
  byte[] a=new byte[BUFFER_BYTES], b=new byte[BUFFER_BYTES];
  Map<Long,List<Item>> sizes=new TreeMap<>();
  for(Item item:items)sizes.computeIfAbsent(item.size(),unused->new ArrayList<>()).add(item);
  int attempted=0,hashed=0,skippedHash=0,skippedCompare=0,failures=0,unconfirmed=0;
  int groups=0,copies=0;
  List<Group> review=new ArrayList<>();
  for(var bySize:sizes.entrySet()){
   if(bySize.getValue().size()<2)continue;
   Map<String,MatchGroup> matches=new LinkedHashMap<>();
   for(Item item:bySize.getValue()){
    check.run();
    if(attempted>=limits.hashedFiles()||!budget.canRead(item.size()+1)){
     skippedHash++;continue;
    }
    attempted++;
    String fp;
    try{fp=digest(reader,item,a,budget,check);hashed++;}
    catch(Changed e){unconfirmed++;continue;}
    catch(IOException e){failures++;continue;}
    MatchGroup group=matches.get(fp);
    if(group==null){matches.put(fp,new MatchGroup(item));continue;}
    if(!budget.canRead(item.size()*2+2)){skippedCompare++;continue;}
    try{
     // Re-read and compare actual bytes. Digests only select likely matches; they are not results.
     if(exactlySame(reader,group.representative,item,a,b,budget,check,fp)){
      group.confirmed++;
      if(group.names.size()<limits.namesPerGroup())group.names.add(item.displayName());
     }else unconfirmed++;
    }catch(Changed e){unconfirmed++;}
     catch(IOException e){failures++;}
   }
   for(MatchGroup group:matches.values()){
    if(group.confirmed<2)continue;
    groups++;copies+=group.confirmed-1;
    if(review.size()<limits.reviewGroups())review.add(new Group(bySize.getKey(),group.confirmed,group.names));
   }
  }
  check.run();
  return new Summary(target,scanned,seen.size(),hashed,groups,copies,unknown,large,skippedHash,skippedCompare,
      failures,unconfirmed,ignored,invalid,rowsTruncated,budget.used,review);
 }

 private static MessageDigest sha256(){
  try{return MessageDigest.getInstance("SHA-256");}
  catch(NoSuchAlgorithmException e){throw new IllegalStateException("SHA-256 unavailable",e);}
 }

 private static InputStream opened(ReadFile reader,Item item) throws IOException {
  InputStream stream=reader.open(item.documentId());
  if(stream==null)throw new IOException("File unavailable");
  return stream;
 }

 private static String digest(ReadFile reader,Item item,byte[] buffer,Budget budget,Runnable check) throws IOException {
  MessageDigest hash=sha256();
  try(InputStream in=opened(reader,item)){
   for(long remaining=item.size();remaining>0;){
    int n=(int)Math.min(buffer.length,remaining);
    fill(in,buffer,n,budget,check);
    hash.update(buffer,0,n);remaining-=n;
   }
   endOfFile(in,budget,check);
   return Base64.getEncoder().encodeToString(hash.digest());
  }
 }

 private static boolean exactlySame(ReadFile reader,Item a,Item b,byte[] left,byte[] right,
                                    Budget budget,Runnable check,String expectedDigest) throws IOException {
  MessageDigest current=sha256();
  try(InputStream x=opened(reader,a);InputStream y=opened(reader,b)){
   for(long remaining=a.size();remaining>0;){
    int n=(int)Math.min(left.length,remaining);
    fill(x,left,n,budget,check);fill(y,right,n,budget,check);
    for(int i=0;i<n;i++)if(left[i]!=right[i])return false;
    current.update(left,0,n);remaining-=n;
   }
   endOfFile(x,budget,check);endOfFile(y,budget,check);
   // Both equal streams must still match the fingerprint from the first pass.
   return expectedDigest.equals(Base64.getEncoder().encodeToString(current.digest()));
  }
 }

 private static void fill(InputStream in,byte[] buffer,int length,Budget budget,Runnable check) throws IOException {
  for(int off=0;off<length;){
   check.run();
   int asked=length-off;
   if(!budget.canRead(asked))throw new IOException("Read budget exhausted");
   int n=in.read(buffer,off,asked);
   if(n<0)throw new Changed();
   if(n>asked)throw new IOException("Invalid read size");
   if(n==0){
    int one=in.read();
    if(one<0)throw new Changed();
    buffer[off]=(byte)one;n=1;
   }
   budget.took(n);off+=n;
  }
 }

 private static void endOfFile(InputStream in,Budget budget,Runnable check) throws IOException {
  check.run();
  if(!budget.canRead(1))throw new IOException("Read budget exhausted");
  if(in.read()!=-1){budget.took(1);throw new Changed();}
 }
}
