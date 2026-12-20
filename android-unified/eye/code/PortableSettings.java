package com.andrikmetal.eyelocal;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;

final class PortableSettings {
 static final int LIMIT=4096, SLOTS=3;
 private static final String MAGIC="ANDRIK-EYE-SETTINGS/1";

 record Snapshot(int seconds,List<String> slots) {
  Snapshot {
   if(seconds<5||seconds>ShortsFraming.MAX_SECONDS||seconds%5!=0||slots.size()!=SLOTS)throw new IllegalArgumentException("Invalid settings");
   slots=List.copyOf(slots);
   for(String command:slots)if(!command.isEmpty()&&!exportable(command))throw new IllegalArgumentException("Invalid scenario");
  }
  int count(){return (int)slots.stream().filter(s->!s.isEmpty()).count();}
 }

 private PortableSettings(){}
 static boolean exportable(String s){
  if(s==null||s.isEmpty()||s.length()>150||!s.equals(s.strip()))return false;
  if(s.codePoints().anyMatch(x->Character.isISOControl(x)||Character.getType(x)==Character.FORMAT||
   Character.getType(x)==Character.SURROGATE||Character.getType(x)==Character.LINE_SEPARATOR||Character.getType(x)==Character.PARAGRAPH_SEPARATOR))return false;
  Brain.Kind k=Brain.parse(s);
  return switch(k){
   case SHORTS,LATEST_CLIP -> Brain.duration(s)>0;
   case OCR,VIDEO,HEALTH -> true;
   default -> false;
  };
 }

 static List<String> mergedSlots(List<String> existing,Snapshot imported){
  if(existing.size()!=SLOTS)throw new IllegalArgumentException("Invalid slots");
  var slots=new ArrayList<>(existing);
  var used=new HashSet<String>();
  for(String value:existing)if(!value.isBlank())used.add(Brain.clean(value));
  for(String value:imported.slots()){
   if(value.isEmpty()||!used.add(Brain.clean(value)))continue;
   for(int i=0;i<slots.size();i++)if(slots.get(i).isBlank()){slots.set(i,value);break;}
  }
  return List.copyOf(slots);
 }

 static byte[] write(Snapshot s){
  StringBuilder out=new StringBuilder(MAGIC).append('\n').append(s.seconds()).append('\n');
  for(String frame:s.slots())out.append(Base64.getEncoder().encodeToString(frame.getBytes(StandardCharsets.UTF_8))).append('\n');
  return out.toString().getBytes(StandardCharsets.US_ASCII);
 }

 static Snapshot read(InputStream input)throws IOException{
  if(input==null)throw new IOException("Empty input");
  ByteArrayOutputStream bytes=new ByteArrayOutputStream();
  byte[] chunk=new byte[512];int size;
  while((size=input.read(chunk))!=-1){
   if(size==0||bytes.size()+size>LIMIT)throw new IOException("Invalid size");
   bytes.write(chunk,0,size);
  }
  try{
   String[] lines=bytes.toString(StandardCharsets.US_ASCII).split("\n",-1);
   if(lines.length!=6||!MAGIC.equals(lines[0])||!lines[1].matches("[0-9]{1,2}")||!lines[5].isEmpty())
    throw new IllegalArgumentException();
   ArrayList<String> decoded=new ArrayList<>(SLOTS);
   for(int i=2;i<5;i++){
    byte[] raw=Base64.getDecoder().decode(lines[i]);
    if(raw.length>600||!Base64.getEncoder().encodeToString(raw).equals(lines[i]))throw new IllegalArgumentException();
    decoded.add(StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
     .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(raw)).toString());
   }
   return new Snapshot(Integer.parseInt(lines[1]),decoded);
  }catch(IllegalArgumentException ex){throw new IOException("Unsupported settings file",ex);}
 }
}
