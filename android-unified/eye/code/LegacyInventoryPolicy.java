package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Pure metadata policy for a read-only inventory. No filesystem, URI grants or content access. */
final class LegacyInventoryPolicy {
 static final int MAX_ROWS=2_000, MAX_PREVIEW=25;
 static final String STORAGE_AUTHORITY="com.android.externalstorage.documents";
 static final String DIRECTORY_MIME="vnd.android.document/directory";

 enum Target {
  INPUT("ANDRIK/INPUT"), OUTPUT("ANDRIK/OUTPUT"), VIDEO("ANDRIK/VIDEO"),
  AUDIO("ANDRIK/AUDIO"), PHOTO("ANDRIK/PHOTO"), MOVIES("Movies/ANDRIK"), PICTURES("Pictures/ANDRIK");
  private final String path,docId;
  Target(String path){this.path=path;this.docId="primary:"+path;}
  String path(){return path;}
  String documentId(){return docId;}
 }

 enum Kind { VIDEO, AUDIO, IMAGE, OTHER }
 record Entry(String name,Kind kind,long bytes,long modifiedMs) {}
 record Summary(Target target,int scannedRows,int fileCount,int videoCount,int audioCount,
                int imageCount,int otherCount,long knownBytes,int unknownSizeCount,int ignoredRows,
                boolean truncated,boolean knownBytesSaturated,List<Entry> preview) {
  Summary { preview=List.copyOf(preview); }
 }

 private LegacyInventoryPolicy(){}
 static Target target(String documentId){
  if(documentId==null)return null;
  for(Target t:Target.values())if(t.documentId().equals(documentId))return t;
  return null;
 }

 static Target targetTreeUri(String encoded){
  if(encoded==null)return null;
  String prefix="content://"+STORAGE_AUTHORITY+"/tree/";
  // The seven IDs are ASCII and have only ':' and '/' outside the path segment-safe characters.
  // Android DocumentsContract.buildTreeDocumentUri uses Uri.Builder.appendPath.
  for(Target t:Target.values()){
   if((prefix+t.documentId().replace(":","%3A").replace("/","%2F")).equals(encoded))return t;
  }
  return null;
 }

 static boolean directChild(Target target,String id){
  if(target==null||id==null||id.length()>1_024)return false;
  String prefix=target.documentId()+"/";
  if(!id.startsWith(prefix))return false;
  String leaf=id.substring(prefix.length());
  return !leaf.isEmpty()&&!leaf.equals(".")&&!leaf.equals("..")&&leaf.indexOf('/')<0
      &&leaf.indexOf('\\')<0&&leaf.indexOf(0)<0;
 }

 static String safeDisplay(String raw){
  if(raw==null)return "Без названия";
  StringBuilder out=new StringBuilder(128);
  int seen=0,index=0;
  while(index<raw.length()&&seen<120){
   int ch=raw.codePointAt(index);index+=Character.charCount(ch);seen++;
   int type=Character.getType(ch);
   if(type==Character.CONTROL||type==Character.FORMAT||type==Character.LINE_SEPARATOR||type==Character.PARAGRAPH_SEPARATOR||type==Character.SURROGATE
       ||ch=='/'||ch=='\\')continue;
   out.appendCodePoint(ch);
  }
  String safe=out.toString().strip();
  if(safe.isEmpty())return "Без названия";
  return index<raw.length()?safe+"…":safe;
 }

 static Kind classify(String mime){
  if(mime==null)return Kind.OTHER;
  // Do not infer formats from filenames or read file contents.
  String m=mime.toLowerCase(Locale.ROOT);
  if(m.startsWith("video/"))return Kind.VIDEO;
  if(m.startsWith("audio/"))return Kind.AUDIO;
  if(m.startsWith("image/"))return Kind.IMAGE;
  return Kind.OTHER;
 }

 static final class Accumulator {
  private final Target target;
  private final Set<String> seen=new HashSet<>();
  private final ArrayList<Entry> entries=new ArrayList<>();
  private int scanned,ignored,video,audio,image,other,unknown;
  private long bytes;
  private boolean truncated,saturated;

  Accumulator(Target target){
   if(target==null)throw new IllegalArgumentException("Expected a recognized shared folder");
   this.target=target;
  }

  /** Invoke only after observing another cursor row; marks a truthful partial result at the bound. */
  boolean hasRoom(){
   if(scanned<MAX_ROWS)return true;
   truncated=true;return false;
  }

  boolean add(String documentId,String displayName,String mime,long size,long modifiedMs){
   if(!hasRoom())return false;
   scanned++;
   if(mime==null||mime.isBlank()||DIRECTORY_MIME.equalsIgnoreCase(mime)||!directChild(target,documentId)||!seen.add(documentId)){
    ignored++;return true;
   }
   Kind kind=classify(mime);
   switch(kind){
    case VIDEO -> video++;
    case AUDIO -> audio++;
    case IMAGE -> image++;
    case OTHER -> other++;
   }
   if(size<0){unknown++;size=-1;}
   else if(Long.MAX_VALUE-bytes<size){bytes=Long.MAX_VALUE;saturated=true;}
   else bytes+=size;
   entries.add(new Entry(safeDisplay(displayName),kind,size,modifiedMs>0?modifiedMs:-1));
   return true;
  }

  Summary finish(){
   entries.sort(Comparator.comparingLong(Entry::modifiedMs).reversed().thenComparing(Entry::name));
   return new Summary(target,scanned,entries.size(),video,audio,image,other,bytes,unknown,ignored,truncated,
       saturated,entries.subList(0,Math.min(MAX_PREVIEW,entries.size())));
  }
 }
}
