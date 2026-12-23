package com.andrikmetal.eyelocal;
import java.io.*;
import java.net.*;
import java.util.function.BooleanSupplier;

/** Download public fixed model bytes only; no song is transmitted. */
final class ScnetModelStore {
 private ScnetModelStore(){}
 @FunctionalInterface interface Progress {void bytes(long n);}
 static File path(File filesDir){return new File(new File(filesDir,"andrik-models"),"scnet-int8.onnx");}
 static File ensure(File path,BooleanSupplier cancel,Progress progress)throws IOException{
  if(ScnetSeparator.validModel(path,cancel))return path;
  File parent=path.getParentFile();if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("Не удалось создать папку модели.");
  if(parent.getUsableSpace()<ScnetSeparator.MODEL_SIZE+100L*1024*1024)throw new IOException("Недостаточно места для модели.");
  File tmp=File.createTempFile("scnet-download-",".part",parent);HttpURLConnection c=null;
  try{
   URL url=new URL(ScnetSeparator.URL);
   for(int redirects=0;;redirects++){
    checkHttps(url);ScnetSeparator.check(cancel);
    c=(HttpURLConnection)url.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(20000);c.setReadTimeout(15000);c.setRequestProperty("Accept-Encoding","identity");
    int code=c.getResponseCode();
    if(code>=300&&code<400){String loc=c.getHeaderField("Location");if(loc==null||redirects>=5)throw new IOException("Слишком много перенаправлений.");URL next=new URL(url,loc);c.disconnect();c=null;url=next;continue;}
    if(code!=200)throw new IOException("Модель недоступна, код "+code+".");break;
   }
   long count=0,last=0;
   try(InputStream in=new BufferedInputStream(c.getInputStream());OutputStream out=new BufferedOutputStream(new FileOutputStream(tmp),65536)){
    byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){ScnetSeparator.check(cancel);count+=n;if(count>ScnetSeparator.MODEL_SIZE)throw new IOException("Неверный размер модели.");out.write(b,0,n);if(count-last>524288){progress.bytes(count);last=count;}}
   }
   if(!ScnetSeparator.validModel(tmp,cancel))throw new IOException("Скачанная модель не прошла проверку SHA-256.");
   ScnetSeparator.check(cancel);java.nio.file.Files.move(tmp.toPath(),path.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING,java.nio.file.StandardCopyOption.ATOMIC_MOVE);
   progress.bytes(ScnetSeparator.MODEL_SIZE);return path;
  }finally{if(c!=null)c.disconnect();tmp.delete();}
 }
 private static void checkHttps(URL url)throws IOException{
  String h=url.getHost().toLowerCase(java.util.Locale.ROOT);
  if(!url.getProtocol().equals("https")||!(h.equals("huggingface.co")||h.endsWith(".huggingface.co")||h.endsWith(".hf.co")))throw new IOException("Неподдерживаемый источник модели.");
 }
}
