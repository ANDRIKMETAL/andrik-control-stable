package com.andrikmetal.eyelocal;
import java.io.*;
import java.nio.file.*;
import java.util.function.BooleanSupplier;

/** Only verified local weights; no network access. */
final class ScnetModelStore {
 private ScnetModelStore(){}
 @FunctionalInterface interface Progress {void bytes(long n);}
 static File path(File filesDir){return new File(new File(filesDir,"andrik-models"),"scnet-int8.onnx");}
 static File ensure(File path,BooleanSupplier cancel,Progress progress)throws IOException{
  if(!ScnetSeparator.validModel(path,cancel))
   throw new IOException("Модель SCNet отсутствует или повреждена. Импортируй scnet.int8.onnx в меню «Модели разделения».");
  if(progress!=null)progress.bytes(ScnetSeparator.MODEL_SIZE);return path;
 }
 static synchronized void importModel(File target,InputStream input,BooleanSupplier cancel,Progress progress)throws IOException{
  File parent=target.getParentFile();
  if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("Не удалось создать папку модели.");
  if(parent.getUsableSpace()<ScnetSeparator.MODEL_SIZE+4L*1024*1024)throw new IOException("Недостаточно места для модели.");
  File tmp=File.createTempFile("scnet-import-",".part",parent);
  try{
   long count=0,last=0;
   try(OutputStream out=new BufferedOutputStream(new FileOutputStream(tmp),65536)){
    byte[] b=new byte[65536];int n;while((n=input.read(b))!=-1){ScnetSeparator.check(cancel);count+=n;if(count>ScnetSeparator.MODEL_SIZE)throw new IOException("Неверный размер модели.");
     out.write(b,0,n);if(progress!=null&&count-last>524288){progress.bytes(count);last=count;}}
   }
   if(!ScnetSeparator.validModel(tmp,cancel))throw new IOException("Модель не прошла проверку размера и SHA-256.");
   ScnetSeparator.check(cancel);Files.move(tmp.toPath(),target.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
   if(progress!=null)progress.bytes(ScnetSeparator.MODEL_SIZE);
  }finally{tmp.delete();}
 }
}
