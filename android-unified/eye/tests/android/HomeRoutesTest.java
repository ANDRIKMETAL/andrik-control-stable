package com.andrikmetal.eyelocal;

// JVM check against an SDK android.jar. The routing decision is pure and never creates an Activity.
public final class HomeRoutesTest {
 public static void main(String[] args) {
  int count=0;
  for(String key:new String[]{"studio","shorts","video","ocr","capcut","settings"}){
   if(!key.equals(Home.section("andrikeye://open/"+key)))throw new AssertionError(key);
   count++;
  }
  for(String invalid:new String[]{null,"","andrikeye://open/","andrikeye://open/unknown","andrikeye://open/video/",
    "andrikeye://other/ocr","andrikeye://open/%6fcr","andrikeye://open/ocr?command=run","andrikeye://open/ocr#run",
    "andrikeye://open:443/studio","andrikeye://user@open/studio","andrikeye://open/../capcut","ANDRIKEYE://open/ocr",
    "file:///open/ocr","andrikeye://open/ocr\n","andrikeye://open/settings?","andrikeye://open/shorts#"}){
   if(!Home.section(invalid).isEmpty())throw new AssertionError(invalid);
   count++;
  }
  for(String[] pair:new String[][]{{"studio",""},{"shorts","video-master"},{"video","video-master"},{"ocr","files"},{"capcut","screen"},{"settings","settings"},{"",""},{"remote",""},{"assistant",""},{null,""}}){
   if(!pair[1].equals(Home.destination(pair[0])))throw new AssertionError(pair[0]);
   count++;
  }
  java.util.Set<Integer> pickCodes=new java.util.HashSet<>(java.util.List.of(10,11,12,18,20));
  for(String name:new String[]{"PICK_CLIP_FOLDER","PICK_LEGACY_FOLDER","PICK_DUPLICATE_FOLDER","PICK_SCENE","PICK_PREVIEW","PICK_MONTAGE","PICK_MONTAGE_MUSIC"}){
   try {
    var code=Home.class.getDeclaredField(name);
    code.setAccessible(true);
    if(!pickCodes.add(code.getInt(null)))throw new AssertionError("duplicate picker request code: "+name);
    count++;
   }catch(ReflectiveOperationException e){throw new AssertionError(name,e);}
  }
  System.out.println("HOME ROUTES PASS "+count);
 }
}
