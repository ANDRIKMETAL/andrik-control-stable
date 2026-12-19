package com.andrikmetal.eyelocal;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Rect;
import com.googlecode.tesseract.android.TessBaseAPI;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

final class Reader {
 static String read(Context c,Bitmap b)throws Exception {return read(c,b,false);}
 static String read(Context c,Bitmap b,boolean digits)throws Exception {return readResult(c,b,digits).text;}

 static synchronized OcrQuality.Result readResult(Context c,Bitmap input,boolean digits)throws IOException {
  if(input==null||input.isRecycled())throw new IOException("OCR image unavailable");
  Bitmap working=prepare(input);
  try{
   File path=new File(c.getFilesDir(),"ocr304"),td=new File(path,"tessdata");
   if(!td.isDirectory()&&!td.mkdirs())throw new IOException("OCR model directory unavailable");
   copyAsset(c,td,"eng");
   if(!digits)copyAsset(c,td,"rus");

   TessBaseAPI api=new TessBaseAPI();
   try{
    if(!api.init(path.getAbsolutePath()+"/",digits?"eng":"rus+eng"))throw new IOException("OCR init");
    api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT);
    if(digits)api.setVariable("tessedit_char_whitelist","0123456789.,:-");

    OcrQuality.Result normal=recognize(api,working);
    // The v7 engine is tuned for dark text on a light background.
    // Retry once for mostly-dark screenshots if the original result was poor.
    if(!normal.lowConfidence()||!darkBorder(working)||Thread.currentThread().isInterrupted())return normal;
    Bitmap alternate=render(working,working.getWidth(),working.getHeight(),true);
    try{return OcrQuality.choose(normal,recognize(api,alternate));}
    finally{alternate.recycle();}
   }finally{api.end();}
  }finally{if(working!=input)working.recycle();}
 }

 private static void copyAsset(Context c,File td,String lang)throws IOException {
  File dest=new File(td,lang+".traineddata");
  if(dest.isFile()&&dest.length()>0)return;
  File tmp=File.createTempFile(lang+"-", ".tmp",td);
  try{
   try(InputStream in=c.getAssets().open(dest.getName());FileOutputStream os=new FileOutputStream(tmp)){
    if(in.transferTo(os)<=0)throw new IOException("OCR model is empty");
    os.getFD().sync();
   }
   if(!tmp.renameTo(dest))throw new IOException("OCR model install failed");
  }finally{tmp.delete();}
 }

 private static OcrQuality.Result recognize(TessBaseAPI api,Bitmap image){
  api.setImage(image);
  String text=api.getUTF8Text();
  return new OcrQuality.Result(text,text==null||text.isBlank()?0:api.meanConfidence());
 }

 private static Bitmap prepare(Bitmap input)throws IOException{
  int width=input.getWidth(),height=input.getHeight();
  int[] size=OcrQuality.dimensions(width,height);
  if(input.getConfig()==Bitmap.Config.HARDWARE){
   if(size[0]!=width||size[1]!=height)throw new IOException("OCR hardware image exceeds budget");
   Bitmap copy=input.copy(Bitmap.Config.ARGB_8888,false);
   if(copy==null)throw new IOException("OCR pixel conversion failed");
   if(!copy.hasAlpha())return copy;
   try{return render(copy,width,height,false);}
   finally{copy.recycle();}
  }
  if(size[0]==width&&size[1]==height&&input.getConfig()==Bitmap.Config.ARGB_8888&&!input.hasAlpha())return input;
  return render(input,size[0],size[1],false);
 }

 private static Bitmap render(Bitmap src,int width,int height,boolean invert){
  Bitmap out=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
  try {
   // Flatten alpha before passing to the legacy native decoder.
   Canvas canvas=new Canvas(out);
   canvas.drawColor(invert?Color.BLACK:Color.WHITE);
   Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
   if(invert)paint.setColorFilter(new ColorMatrixColorFilter(new float[]{
    -1,0,0,0,255,0,-1,0,0,255,0,0,-1,0,255,0,0,0,1,0}));
   canvas.drawBitmap(src,null,new Rect(0,0,width,height),paint);
   out.setHasAlpha(false);
   return out;
  }catch(RuntimeException e){
   out.recycle();
   throw e;
  }
 }

 private static boolean darkBorder(Bitmap image){
  int w=image.getWidth(),h=image.getHeight(),dark=0;
  for(int i=1;i<=8;i++){
   int x=(int)((long)(w-1)*i/9),y=(int)((long)(h-1)*i/9);
   if(dark(image.getPixel(x,h/10)))dark++;
   if(dark(image.getPixel(x,h-1-h/10)))dark++;
   if(dark(image.getPixel(w/10,y)))dark++;
   if(dark(image.getPixel(w-1-w/10,y)))dark++;
  }
  return dark>=22;
 }
 private static boolean dark(int color){
  return 3*Color.red(color)+6*Color.green(color)+Color.blue(color)<960;
 }
}
