package com.andrikmetal.eyelocal;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Locale;

final class MotionTextReveal {
 private MotionTextReveal(){}
 /** Up to 18 texture uploads per title; each step is a complete text boundary. */
 static int[] boundaries(String text,boolean byWord){
  int cap=byWord?10:18;
  ArrayList<Integer> end=new ArrayList<>();
  if(byWord){
   for(int at=0;at<text.length();){
    int cp=text.codePointAt(at);
    if(Character.isWhitespace(cp)){
     if(at>0&&!Character.isWhitespace(text.codePointBefore(at)))end.add(at);
    }
    at+=Character.charCount(cp);
   }
  }else{
   BreakIterator it=BreakIterator.getCharacterInstance(Locale.ROOT);
   it.setText(text);
   for(int at=it.first(),next=it.next();next!=BreakIterator.DONE;at=next,next=it.next()){
    if(!Character.isWhitespace(text.codePointAt(at)))end.add(next);
   }
  }
  if(end.isEmpty()||end.get(end.size()-1)!=text.length())end.add(text.length());
  int steps=Math.min(cap,end.size());
  int[] out=new int[steps+1];
  for(int n=1;n<=steps;n++)out[n]=end.get((end.size()*n+steps-1)/steps-1);
  return out;
 }
}
