package com.andrikmetal.eyelocal;

import android.content.Context;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import java.io.*;
import java.nio.charset.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Bounded, container-aware metadata transfer. Never mutates an input or fetches linked artwork. */
final class AlbumTags163 {
 private AlbumTags163(){}
 static final int MAX_ART=8*1024*1024,MAX_TAG=16*1024*1024,MAX_TEXT=1024*1024;
 record Edit(String title,String artist,String album,String year,String genre,String track,Uri cover){
  static final Edit KEEP=new Edit(null,null,null,null,null,null,null);
 }
 static final String[] KEYS={"TITLE","ARTIST","ALBUM","DATE","GENRE","TRACKNUMBER","ALBUMARTIST","COMPOSER","COPYRIGHT","DISCNUMBER","ISRC","PUBLISHER","LYRICIST","BPM"};
 static final String[] IDS={"TIT2","TPE1","TALB","TDRC","TCON","TRCK","TPE2","TCOM","TCOP","TPOS","TSRC","TPUB","TEXT","TBPM"};
 static final String[] RIFF={"INAM","IART","IPRD","ICRD","IGNR","ITRK"};
 static final class Data {
  final LinkedHashMap<String,List<String>> values=new LinkedHashMap<>();
  final ArrayList<Picture> pics=new ArrayList<>();
  final ArrayList<Raw> extraFrames=new ArrayList<>();
  int version=4;boolean nativeRead;
  void add(String k,String v){
   if(k==null||v==null||Compat166.blank(v)||Compat166.blank(k)||k.length()>128)return;
   k=switch(Compat166.strip(k).toUpperCase(Locale.ROOT)){
    case "YEAR"->"DATE";case "TRACK","TRACKNUM"->"TRACKNUMBER";case "DISC","DISCNUM"->"DISCNUMBER";
    case "ALBUM ARTIST","ALBUM_ARTIST"->"ALBUMARTIST";case "TOTALTRACKS"->"TRACKTOTAL";default->Compat166.strip(k).toUpperCase(Locale.ROOT);};
   if(technical(k))return;
   var list=values.computeIfAbsent(k,z->new ArrayList<>());if(!list.contains(v))list.add(v);
  }
  String first(String k){var a=values.get(k);return a==null||a.isEmpty()?null:a.get(0);}
  boolean empty(){return values.isEmpty()&&pics.isEmpty()&&extraFrames.isEmpty();}
 }
 record Picture(int type,String mime,String desc,int w,int h,int depth,int colors,byte[] bytes){}
 record Raw(String id,int flags,byte[] bytes){}
 private static boolean technical(String k){
  return k.startsWith("REPLAYGAIN_")||k.startsWith("R128_")||k.equals("ENCODER")||k.equals("ENCODING")||k.equals("ITUNSMPB")||k.equals("ITUNNORM");
 }
 private static String ascii(byte[] b,int at,int len){return new String(b,at,len,StandardCharsets.ISO_8859_1);}
 private static String utf(byte[] b){return new String(b,StandardCharsets.UTF_8);}
 private static byte[] utf(String s){return s.getBytes(StandardCharsets.UTF_8);}
 private static void asc(OutputStream o,String s)throws IOException{o.write(s.getBytes(StandardCharsets.ISO_8859_1));}
 private static IOException invalid(){return new IOException("Повреждённые или неподдерживаемые метаданные. Исходник не изменён.");}
 private static int check(int n,int max)throws IOException{if(n<0||n>max)throw new IOException("Метаданные слишком велики или повреждены.");return n;}
 private static void stop(BooleanSupplier cancel){TrackLoudness.check(cancel);}
 private static byte[] take(InputStream i,int n)throws IOException{byte[] b=new byte[n];new DataInputStream(i).readFully(b);return b;}
 private static int syn(byte[] b,int i)throws IOException{
  int n=0;for(int j=0;j<4;j++){int t=b[i+j]&255;if(t>127)throw invalid();n=(n<<7)|t;}return n;
 }
 private static void sync(OutputStream o,int n)throws IOException{for(int j=3;j>=0;j--)o.write(n>>>(7*j)&127);}
 private static int num(byte[] b,int i){return (b[i]&255)<<24|(b[i+1]&255)<<16|(b[i+2]&255)<<8|(b[i+3]&255);}
 private static long little(DataInputStream d)throws IOException{return Integer.toUnsignedLong(Integer.reverseBytes(d.readInt()));}
 private static void le(DataOutputStream d,int x)throws IOException{d.writeInt(Integer.reverseBytes(x));}
 private static void skip(InputStream i,long n)throws IOException{while(n>0){long k=i.skip(n);if(k==0){if(i.read()<0)throw new EOFException();k=1;}n-=k;}}
 private static int u24(DataInputStream d)throws IOException{return d.readUnsignedByte()<<16|d.readUnsignedShort();}
 private static void len24(DataOutputStream d,int n)throws IOException{check(n,0xffffff);d.writeByte(n>>>16);d.writeShort(n);}
 private static byte[] readBlock(InputStream i,int n,int max)throws IOException{return take(i,check(n,max));}
 private static byte[] pictureBytes(InputStream i)throws IOException{
  byte[] b=Compat166.readNBytes(i,MAX_ART+1);
  if(b.length==0||b.length>MAX_ART)throw new IOException("Обложка должна быть JPEG или PNG не более 8 МиБ.");return b;
 }
 static void checkCover(Context app,Uri u)throws IOException{loadCover(app,u);}
 private static Picture loadCover(Context c,Uri u)throws IOException{
  if(u==null||!"content".equals(u.getScheme()))throw new IOException("Выбери обложку через «Файлы».");
  try(var i=c.getContentResolver().openInputStream(u)){if(i==null)throw invalid();return image(pictureBytes(i),3,"");}
 }
 static Picture image(byte[] b,int type,String desc)throws IOException{
  int w=0,h=0,depth=0,colors=0;String mime;
  if(b.length>=33&&num(b,0)==0x89504e47&&num(b,4)==0x0d0a1a0a&&num(b,8)==13&&ascii(b,12,4).equals("IHDR")){
   w=num(b,16);h=num(b,20);int ct=b[25]&255;int channels=switch(ct){case 0,3->1;case 2->3;case 4->2;case 6->4;default->0;};depth=channels*(b[24]&255);mime="image/png";
  }else if(b.length>=4&&(b[0]&255)==255&&(b[1]&255)==216){
   mime="image/jpeg";int p=2;
   while(p+3<b.length){if((b[p++]&255)!=255)break;int m=b[p++]&255;while(m==255&&p<b.length)m=b[p++]&255;
    if(m==0xda||m==0xd9)break;if(m==1||(m>=0xd0&&m<=0xd7))continue;
    if(p+2>b.length)break;int size=(b[p]&255)<<8|(b[p+1]&255);if(size<2||p+size>b.length)break;
    if((m>=0xc0&&m<=0xcf)&&m!=0xc4&&m!=0xc8&&m!=0xcc&&size>=8){
     h=(b[p+3]&255)<<8|(b[p+4]&255);w=(b[p+5]&255)<<8|(b[p+6]&255);depth=(b[p+2]&255)*(b[p+7]&255);break;
    }p+=size;
   }
  }else throw new IOException("Поддерживаются обложки JPEG и PNG.");
  if(w<=0||h<=0||w>32768||h>32768||depth<1||depth>128)throw new IOException("Повреждённый или слишком большой размер обложки.");
  return new Picture(type,mime,desc,w,h,depth,colors,b);
 }
 static Data from(Context c,Uri source,Edit edits)throws IOException{
  Data d;try(var in=c.getContentResolver().openInputStream(source)){if(in==null)throw invalid();d=parse(in);}
  // M4A, Ogg, ID3v1 and other Android-supported inputs: keep all six common text fields plus front artwork if available.
  try(var m=new MediaMetadataRetriever()){
   m.setDataSource(c,source);
   int[] keys={MediaMetadataRetriever.METADATA_KEY_TITLE,MediaMetadataRetriever.METADATA_KEY_ARTIST,MediaMetadataRetriever.METADATA_KEY_ALBUM,
       MediaMetadataRetriever.METADATA_KEY_DATE,MediaMetadataRetriever.METADATA_KEY_GENRE,MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER,
       MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST,MediaMetadataRetriever.METADATA_KEY_COMPOSER,MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER};
   int[] indexes={0,1,2,3,4,5,6,7,9};
   for(int i=0;i<keys.length;i++){int j=indexes[i];if(j<0||d.first(KEYS[j])!=null)continue;d.add(KEYS[j],m.extractMetadata(keys[i]));}
   if(d.first("DATE")==null)d.add("DATE",m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR));
   if(d.pics.isEmpty()&&(edits==null||edits.cover()==null)){
    byte[] b=m.getEmbeddedPicture();if(b!=null&&b.length>0){check(b.length,MAX_ART);d.pics.add(image(b,3,""));}
   }
  }catch(RuntimeException unavailable){if(!d.nativeRead)throw new IOException("Не удалось прочитать теги источника. Копия не опубликована.",unavailable);}
  return apply(d,edits,edits!=null&&edits.cover!=null?loadCover(c,edits.cover):null);
 }
 static Data apply(Data d,Edit edits,Picture replacement)throws IOException{
  Edit e=edits==null?Edit.KEEP:edits;
  String[] vals={e.title,e.artist,e.album,e.year,e.genre,e.track};
  for(int i=0;i<vals.length;i++)if(vals[i]!=null&&!Compat166.blank(vals[i])){
   String x=Compat166.strip(vals[i]);if(x.length()>1024||x.indexOf(0)>=0)throw new IOException("Проверь длину и символы тегов.");
   d.values.remove(KEYS[i]);d.add(KEYS[i],x);
   if(i==5&&x.indexOf('/')>=0)d.values.remove("TRACKTOTAL");
  }
  if(replacement!=null){d.pics.removeIf(p->p.type()==3||p.type()==0);d.pics.add(0,replacement);}
  return d;
 }
 static Data parse(InputStream src)throws IOException{
  Data d=new Data();DataInputStream i=new DataInputStream(new BufferedInputStream(src,32768));byte[] h=Compat166.readNBytes(i,4);
  if(h.length<4)return d;String magic=ascii(h,0,4);
  if(magic.equals("fLaC")){flacRead(d,i);d.nativeRead=true;}
  else if(magic.startsWith("ID3")){id3Header(d,i,h[3]&255);d.nativeRead=true;}
  else if(magic.equals("RIFF"))wavRead(d,i);
  return d;
 }
 private static void addPic(Data d,Picture p)throws IOException{
  if(d.pics.size()>=16||d.pics.stream().mapToLong(x->x.bytes.length).sum()+p.bytes.length>MAX_TAG)throw invalid();d.pics.add(p);
 }
 private static void flacRead(Data d,DataInputStream i)throws IOException{
  int ct=0,total=0;
  while(true){if(++ct>4096)throw invalid();int tag=i.readUnsignedByte(),n=u24(i),t=tag&127;
   if(t==4||t==6){total+=n;check(total,MAX_TAG);byte[] block=take(i,n);var a=new DataInputStream(new ByteArrayInputStream(block));
    if(t==4){skip(a,little(a));long count=little(a);if(count>65536)throw invalid();
     for(long j=0;j<count;j++){long len=little(a);if(len>MAX_TEXT)throw invalid();String entry=utf(take(a,(int)len));
      int eq=entry.indexOf('=');if(eq>0)d.add(entry.substring(0,eq),entry.substring(eq+1));}
    }else{
     int type=a.readInt();String mime=utf(readBlock(a,a.readInt(),1024));
     String desc=utf(readBlock(a,a.readInt(),MAX_TEXT));int w=a.readInt(),h=a.readInt(),depth=a.readInt(),colors=a.readInt();
     byte[] bytes=readBlock(a,a.readInt(),MAX_ART);if(mime.equals("-->"))throw new IOException("Обложка по внешней ссылке не загружается.");
     addPic(d,new Picture(type,mime,desc,w,h,depth,colors,bytes));
    }
   }else skip(i,n);
   if((tag&128)!=0)break;
  }
 }
 private static void wavRead(Data d,DataInputStream i)throws IOException{
  long left=little(i)-4;if(!ascii(take(i,4),0,4).equals("WAVE"))return;d.nativeRead=true;int ct=0,total=0;
  while(left>=8){if(++ct>65536)throw invalid();String kind=ascii(take(i,4),0,4);long n=little(i);if(n+(n&1)>left-8)throw invalid();
   if(kind.equals("LIST")||kind.equalsIgnoreCase("id3 ")){
    if(n>MAX_TAG||(total+=n)>MAX_TAG)throw invalid();byte[] b=take(i,(int)n);
    if(kind.equals("LIST")&&b.length>=4&&ascii(b,0,4).equals("INFO")){
     var a=new DataInputStream(new ByteArrayInputStream(b,4,b.length-4));
     while(a.available()>=8){String id=ascii(take(a,4),0,4);long sz=little(a);if(sz>a.available())throw invalid();
      byte[] v=take(a,(int)sz);if((sz&1)!=0)skip(a,1);int idx=Arrays.asList(RIFF).indexOf(id);if(idx>=0)d.add(KEYS[idx],utf(v).replace("\u0000",""));}
    }else if(kind.equalsIgnoreCase("id3 ")&&b.length>=10&&ascii(b,0,3).equals("ID3")){
     id3Header(d,new DataInputStream(new ByteArrayInputStream(b,4,b.length-4)),b[3]&255);
    }
   }else skip(i,n);if((n&1)!=0)skip(i,1);left-=8+n+(n&1);
  }
 }
 private static void id3Header(Data d,DataInputStream i,int v)throws IOException{
  i.readUnsignedByte();int fl=i.readUnsignedByte();int n=syn(take(i,4),0);byte[] tag=readBlock(i,n,MAX_TAG);
  if(v!=3&&v!=4)throw new IOException("Поддерживаются ID3v2.3 и ID3v2.4; исходник не изменён.");
  d.version=v;if((fl&128)!=0&&v==3)tag=unsync(tag);int p=0;
  if((fl&64)!=0){if(tag.length<4)throw invalid();p=v==4?syn(tag,0):num(tag,0)+4;if(p<4||p>tag.length)throw invalid();}
  int frames=0;
  while(p+10<=tag.length&&tag[p]!=0){
   if(++frames>4096)throw invalid();String id=ascii(tag,p,4);if(!id.matches("[A-Z0-9]{4}"))throw invalid();
   int size=v==4?syn(tag,p+4):num(tag,p+4);int f=(tag[p+8]&255)<<8|(tag[p+9]&255);p+=10;
   if(size<0||size>tag.length-p)throw invalid();byte[] b=Arrays.copyOfRange(tag,p,p+size);p+=size;
   if(v==4&&((f&2)!=0||(fl&128)!=0)){b=unsync(b);f&=~2;}
   if(v==4&&(f&1)!=0){if(b.length<4)throw invalid();b=Arrays.copyOfRange(b,4,b.length);f&=~1;}
   if((f&255)!=0)throw new IOException("ID3 содержит специальные флаги, которые нельзя безопасно перенести.");
   int idx=Arrays.asList(IDS).indexOf(id);if(id.equals("TYER"))idx=3;
   if(b.length==0)continue;
   if(idx>=0){String str=decode(b,1,b.length,b[0]&255);for(String part:str.split("\u0000"))d.add(KEYS[idx],part);}
   else if(id.equals("TXXX")){
    int enc=b[0]&255,end=term(b,1,enc),next=end+width(enc);if(next>b.length)throw invalid();
    String key=decode(b,1,end,enc);String value=decode(b,next,b.length,enc);if(!technical(key.toUpperCase(Locale.ROOT)))d.add(key,value);
   }else if(id.equals("COMM")||id.equals("USLT")){
    if(b.length<5)throw invalid();int enc=b[0]&255,end=term(b,4,enc),next=end+width(enc);if(next>b.length)throw invalid();
    String description=decode(b,4,end,enc);String val=decode(b,next,b.length,enc);
    if(!technical(description.toUpperCase(Locale.ROOT)))d.add(id.equals("COMM")?"COMMENT":"LYRICS",val);
   }else if(id.equals("APIC")){
    int mimeEnd=term(b,1,0);if(mimeEnd+2>=b.length)throw invalid();String mime=ascii(b,1,mimeEnd-1);
    if(mime.equals("-->"))throw new IOException("Обложка по внешней ссылке не загружается.");
    int enc=b[0]&255,type=b[mimeEnd+1]&255,end=term(b,mimeEnd+2,enc),at=end+width(enc);
    if(at>=b.length)throw invalid();int len=check(b.length-at,MAX_ART);String desc=decode(b,mimeEnd+2,end,enc);
    byte[] img=Arrays.copyOfRange(b,at,at+len);
    Picture parsed;try{parsed=image(img,type,desc);}catch(IOException unsupported){
     if(!mime.startsWith("image/"))throw unsupported;
     parsed=new Picture(type,mime,desc,0,0,0,0,img);
    }addPic(d,parsed);
   }else if(!Set.of("SEEK","ASPI","MLLT","TLEN","ETCO","RVA2","RVAD","EQUA","EQU2","TSSE","TENC","PRIV","CHAP","CTOC","SYTC").contains(id)){
    d.extraFrames.add(new Raw(id,f,b));
   }
  }
 }
 private static byte[] unsync(byte[] b){var o=new ByteArrayOutputStream(b.length);for(int i=0;i<b.length;i++){o.write(b[i]);if((b[i]&255)==255&&i+1<b.length&&b[i+1]==0)i++;}return o.toByteArray();}
 private static int width(int e){return e==1||e==2?2:1;}
 private static int term(byte[] b,int start,int e){int w=width(e);for(int i=start;i+w<=b.length;i+=w)if(b[i]==0&&(w==1||b[i+1]==0))return i;return b.length;}
 private static String decode(byte[] b,int s,int e,int enc)throws IOException{
  if(s<0||e<s||e>b.length)throw invalid();Charset cs=switch(enc){case 0->StandardCharsets.ISO_8859_1;case 1->StandardCharsets.UTF_16;case 2->StandardCharsets.UTF_16BE;case 3->StandardCharsets.UTF_8;default->throw invalid();};
  String v=new String(b,s,e-s,cs);int n=v.length();while(n>0&&v.charAt(n-1)==0)n--;return v.substring(0,n);
 }
 private static void frame(DataOutputStream o,int v,String id,int flags,byte[] b)throws IOException{
  asc(o,id);if(v==4)sync(o,b.length);else o.writeInt(b.length);o.writeShort(flags);o.write(b);
 }
 private static byte[] textBytes(String s,int v){return s.getBytes(v==4?StandardCharsets.UTF_8:StandardCharsets.UTF_16);}
 private static byte[] id3(Data d)throws IOException{
  int v=d.version;var body=new ByteArrayOutputStream();var o=new DataOutputStream(body);int enc=v==4?3:1;
  for(var entry:d.values.entrySet()){
   int pos=Arrays.asList(KEYS).indexOf(entry.getKey());String id=pos<0?"TXXX":IDS[pos];if(pos==3&&v==3)id="TYER";
   var values=entry.getValue();
   for(String val:values){var f=new ByteArrayOutputStream();f.write(enc);
    if(entry.getKey().equals("COMMENT")||entry.getKey().equals("LYRICS")){
     id=entry.getKey().equals("COMMENT")?"COMM":"USLT";asc(f,"und");if(enc==1){f.write(0xfe);f.write(0xff);}f.write(new byte[width(enc)]);
    }else if(pos<0){f.write(textBytes(entry.getKey(),v));f.write(new byte[width(enc)]);}
    f.write(textBytes(val,v));frame(o,v,id,0,f.toByteArray());
   }
  }
  for(var x:d.extraFrames)frame(o,v,x.id,x.flags,x.bytes);
  for(var p:d.pics){
   int picEnc=p.desc.isEmpty()?0:enc;
   var f=new ByteArrayOutputStream();f.write(picEnc);asc(f,p.mime);f.write(0);f.write(p.type);
   if(!p.desc.isEmpty())f.write(textBytes(p.desc,v));f.write(new byte[width(picEnc)]);f.write(p.bytes);
   frame(o,v,"APIC",0,f.toByteArray());
  }
  check(body.size(),MAX_TAG);var tag=new ByteArrayOutputStream();asc(tag,"ID3");tag.write(v);tag.write(0);tag.write(0);sync(tag,body.size());body.writeTo(tag);return tag.toByteArray();
 }
 private static byte[] comments(Data d)throws IOException{
  var buf=new ByteArrayOutputStream();var w=new DataOutputStream(buf);
  byte[] v=utf("ANDRIK Album Master");le(w,v.length);w.write(v);
  int n=d.values.values().stream().mapToInt(List::size).sum();le(w,n);
  for(var e:d.values.entrySet())for(String s:e.getValue()){
   String key=e.getKey();if(!key.chars().allMatch(c->c>=32&&c<=125&&c!='='))throw invalid();
   byte[] b=utf(key+"="+s);check(b.length,MAX_TEXT);le(w,b.length);w.write(b);
  }check(buf.size(),MAX_TAG);return buf.toByteArray();
 }
 private static byte[] pictureBlock(Picture p)throws IOException{
  var buf=new ByteArrayOutputStream();var w=new DataOutputStream(buf);
  byte[] mime=utf(p.mime),desc=utf(p.desc);w.writeInt(p.type);w.writeInt(mime.length);w.write(mime);
  w.writeInt(desc.length);w.write(desc);w.writeInt(p.w);w.writeInt(p.h);w.writeInt(p.depth);w.writeInt(p.colors);w.writeInt(p.bytes.length);w.write(p.bytes);return buf.toByteArray();
 }
 private static void block(DataOutputStream o,int t,byte[] b)throws IOException{o.writeByte(t);len24(o,b.length);o.write(b);}
 private static void copy(InputStream i,OutputStream o,BooleanSupplier c)throws IOException{
  byte[] b=new byte[65536];int n;while((n=i.read(b))!=-1){stop(c);o.write(b,0,n);}
 }
 private static void copy(InputStream i,OutputStream o,long n,BooleanSupplier c)throws IOException{
  byte[] b=new byte[65536];while(n>0){stop(c);int k=i.read(b,0,(int)Math.min(n,b.length));if(k<0)throw new EOFException();o.write(b,0,k);n-=k;}
 }
 static void write(File input,File dest,MasterBackend.Format fmt,Data d,BooleanSupplier cancel)throws IOException{
  if(input.getCanonicalFile().equals(dest.getCanonicalFile()))throw invalid();
  stop(cancel);
  if(fmt==MasterBackend.Format.WAV16||fmt==MasterBackend.Format.WAV24||fmt==MasterBackend.Format.WAV32){wavWrite(input,dest,d,cancel);return;}
  try(var i=new DataInputStream(new BufferedInputStream(new FileInputStream(input),65536));var o=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(dest),65536))){
   if(fmt==MasterBackend.Format.MP3){o.write(id3(d));i.mark(10);byte[] h=Compat166.readNBytes(i,10);
    if(h.length==10&&ascii(h,0,3).equals("ID3"))skip(i,syn(h,6)+((h[3]==4&&(h[5]&16)!=0)?10:0));else i.reset();
   }else if(fmt==MasterBackend.Format.FLAC){
    if(!ascii(take(i,4),0,4).equals("fLaC"))throw invalid();asc(o,"fLaC");int t=i.readUnsignedByte(),n=u24(i);
    if((t&127)!=0||n!=34)throw invalid();block(o,0,take(i,n));
    while((t&128)==0){t=i.readUnsignedByte();n=u24(i);int kind=t&127;if(kind!=1&&kind!=4&&kind!=6)throw invalid();skip(i,n);}
    block(o,d.pics.isEmpty()?0x84:4,comments(d));
    for(int j=0;j<d.pics.size();j++)block(o,j+1==d.pics.size()?0x86:6,pictureBlock(d.pics.get(j)));
   }else throw invalid();
   copy(i,o,cancel);
  }
 }
 private static void chunk(DataOutputStream o,String id,byte[] b)throws IOException{asc(o,id);le(o,b.length);o.write(b);if((b.length&1)!=0)o.write(0);}
 private static void wavWrite(File input,File dest,Data d,BooleanSupplier c)throws IOException{
  try(var i=new DataInputStream(new BufferedInputStream(new FileInputStream(input),65536));var o=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(dest),65536))){
   if(!ascii(take(i,4),0,4).equals("RIFF"))throw invalid();long left=little(i)-4;
   if(!ascii(take(i,4),0,4).equals("WAVE"))throw invalid();asc(o,"RIFF");le(o,0);asc(o,"WAVE");
   while(left>=8){stop(c);String kind=ascii(take(i,4),0,4);long sz=little(i);long n=sz+(sz&1);if(n>left-8)throw invalid();
    if(kind.equals("LIST")||kind.equalsIgnoreCase("id3 "))skip(i,n);else{asc(o,kind);le(o,(int)sz);copy(i,o,n,c);}left-=8+n;
   }
   if(left!=0)throw invalid();var info=new ByteArrayOutputStream();var w=new DataOutputStream(info);asc(w,"INFO");
   for(int j=0;j<RIFF.length;j++){String val=d.first(KEYS[j]);if(val!=null)chunk(w,RIFF[j],utf(val+"\u0000"));}
   if(info.size()>4)chunk(o,"LIST",info.toByteArray());
   chunk(o,"id3 ",id3(d));
  }
  long size=dest.length()-8;if(size>0xffffffffL)throw new IOException("С обложкой WAV превысил 4 ГБ.");
  try(var out=new RandomAccessFile(dest,"rw")){out.seek(4);out.writeInt(Integer.reverseBytes((int)size));}
 }
 static void verify(InputStream in,Data expected)throws IOException{
  Data a=parse(in);
  for(var e:expected.values.entrySet())if(!Objects.equals(a.values.get(e.getKey()),e.getValue()))throw new IOException("Не подтверждён тег "+e.getKey()+". Копия не опубликована.");
  if(a.pics.size()!=expected.pics.size())throw new IOException("Не подтверждена обложка. Копия не опубликована.");
  for(int j=0;j<a.pics.size();j++)if(!Arrays.equals(a.pics.get(j).bytes,expected.pics.get(j).bytes))
   throw new IOException("Сохранённая обложка не совпадает. Копия не опубликована.");
 }
}
