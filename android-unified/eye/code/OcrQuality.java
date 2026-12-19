package com.andrikmetal.eyelocal;

final class OcrQuality {
 private static final int MAX_SIDE=3000;
 private static final int MAX_PIXELS=5_000_000;
 private static final int MAX_TEXT=16_384;
 static final int LOW_CONFIDENCE=62;

 static int[] dimensions(int width,int height) {
  if(width<1||height<1)throw new IllegalArgumentException("Invalid image dimensions");
  double scale=Math.min(1.0,Math.min((double)MAX_SIDE/Math.max(width,height),
   Math.sqrt(MAX_PIXELS/((double)width*height))));
  return new int[]{Math.max(1,(int)Math.floor(width*scale)),Math.max(1,(int)Math.floor(height*scale))};
 }

 static final class Result {
  final String text;
  final int confidence;
  Result(String text,int confidence) {
   String clean=text==null?"":text.trim();
   // This is observation data only. Remove controls (except line and tab) such as bidi overrides.
   clean=clean.replaceAll("[\\p{Cc}\\p{Cf}&&[^\\n\\t]]","");
   int length=Math.min(clean.length(),MAX_TEXT);
   if(length<clean.length()&&Character.isHighSurrogate(clean.charAt(length-1)))length--;
   this.text=clean.substring(0,length).trim();
   this.confidence=this.text.isEmpty()?0:Math.max(0,Math.min(100,confidence));
  }
  boolean lowConfidence(){return confidence<LOW_CONFIDENCE;}
 }

 static Result choose(Result normal,Result inverted) {
  if(inverted.text.isEmpty())return normal;
  if(normal.text.isEmpty())return inverted;
  if(inverted.confidence>=normal.confidence+8) {
   long normalText=normal.text.codePoints().filter(Character::isLetterOrDigit).count();
   long invertedText=inverted.text.codePoints().filter(Character::isLetterOrDigit).count();
   if(invertedText>=Math.max(1,normalText/2))return inverted;
  }
  return normal;
 }
}
