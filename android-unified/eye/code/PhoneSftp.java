package com.andrikmetal.eyelocal;

import com.jcraft.jsch.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;
import java.io.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** One authenticated SFTP channel. No exec, forwarding, or interactive shell. */
final class PhoneSftp implements AutoCloseable {
 private final JSch ssh=new JSch();
 private volatile Session session;
 private volatile ChannelSftp files;
 private volatile boolean closed;
 private volatile String observed="";
 String fingerprint(){return observed;}
 boolean online(){return !closed&&files!=null&&files.isConnected()&&session.isConnected();}
 static String fingerprint(byte[] raw){
  try{return "SHA256:"+Base64.getEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(raw));}
  catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
 }
 void connect(String host,int port,String login,String expected,byte[] secret,byte[] key)throws Exception{
  try {
   ssh.setHostKeyRepository(new HostKeyRepository(){
    public int check(String address,byte[] raw){
     observed=fingerprint(raw);
     if(expected.isEmpty())return NOT_INCLUDED;
     return expected.equals(observed)?OK:CHANGED;
    }
    public String getKnownHostsRepositoryID(){return "Honor 90";}
    public HostKey[] getHostKey(){return new HostKey[0];}
    public HostKey[] getHostKey(String a,String b){return new HostKey[0];}
    public void add(HostKey k,UserInfo u){throw new UnsupportedOperationException();}
    public void remove(String a,String b){throw new UnsupportedOperationException();}
    public void remove(String a,String b,byte[] c){throw new UnsupportedOperationException();}
   });
   Session s=ssh.getSession(login,host,port);
   session=s;
   s.setConfig("StrictHostKeyChecking","yes");
   s.setConfig("PreferredAuthentications",key==null?"password":"publickey");
   s.setConfig("MaxAuthTries","1");
   if(key==null)s.setPassword(secret.clone());
   else ssh.addIdentity("Honor90",key,null,secret);
   if(closed)throw new IOException();
   s.connect(15000);
   if(closed||expected.isEmpty()||!expected.equals(observed))throw new IOException();
   s.setTimeout(30000);
   s.setServerAliveInterval(15000);
   s.setServerAliveCountMax(2);
   ChannelSftp ch=(ChannelSftp)s.openChannel("sftp");
   ch.connect(12000);
   ch.cd("/INPUT");
   if(closed||!"/INPUT".equals(ch.pwd()))throw new IOException();
   files=ch;
  }finally{
   Arrays.fill(secret,(byte)0);
   if(key!=null)Arrays.fill(key,(byte)0);
   ssh.removeAllIdentity();
   if(files==null||closed)close();
  }
 }
 String upload(InputStream input,String suffix)throws Exception{
  ChannelSftp ch=files;
  if(!online()||!suffix.matches("[a-z0-9]{1,10}"))throw new IOException();
  String name="HONOR_"+UUID.randomUUID()+"."+suffix;
  String temp="/INPUT/."+name+".part";
  try{
   ch.put(input,temp,ChannelSftp.OVERWRITE);
   if(ch.stat(temp).getSize()<=0)throw new IOException();
   ch.rename(temp,"/INPUT/"+name);
   return name;
  }catch(Exception e){
   try{ch.rm(temp);}catch(Exception ignored){}
   throw e;
  }
 }
 private static final int LIST_FILE_LIMIT=300, LIST_ROW_LIMIT=2400;
 private static final int SFTP_SIZE_FLAG=0x1, SFTP_TIME_FLAG=0x8;
 record RemoteFile(String name,long size,long modifiedSeconds){}
 record RemoteListing(List<RemoteFile> files,boolean truncated){}
 private static RemoteFile inputEntry(String name,SftpATTRS attrs){
  if(!VpsReadPolicy.nameAllowed(name)||attrs==null||!attrs.isReg()||(attrs.getFlags()&SFTP_SIZE_FLAG)==0||attrs.getSize()<0)return null;
  long modified=(attrs.getFlags()&SFTP_TIME_FLAG)==0?-1L:Integer.toUnsignedLong(attrs.getMTime());
  return new RemoteFile(name,attrs.getSize(),modified);
 }
 private ChannelSftp inputChannel(BooleanSupplier canceled)throws Exception{
  VpsReadPolicy.check(canceled);
  ChannelSftp ch=files;
  if(!online()||ch==null)throw new IOException("Подключение закрыто.");
  if(!ch.lstat("/INPUT").isDir()||!"/INPUT".equals(ch.realpath("/INPUT")))throw new IOException("Папка /INPUT недоступна.");
  VpsReadPolicy.check(canceled);return ch;
 }
 synchronized RemoteListing listInput(BooleanSupplier canceled)throws Exception{
  ChannelSftp ch=inputChannel(canceled);
  ArrayList<RemoteFile> found=new ArrayList<>();HashSet<String> seen=new HashSet<>();
  int[] count={0};boolean[] more={false};
  ch.ls("/INPUT",entry->{
   if(VpsReadPolicy.stopped(canceled))return ChannelSftp.LsEntrySelector.BREAK;
   if(++count[0]>LIST_ROW_LIMIT){more[0]=true;return ChannelSftp.LsEntrySelector.BREAK;}
   RemoteFile item=inputEntry(entry.getFilename(),entry.getAttrs());
   if(item==null||!seen.add(item.name()))return ChannelSftp.LsEntrySelector.CONTINUE;
   if(found.size()>=LIST_FILE_LIMIT){more[0]=true;return ChannelSftp.LsEntrySelector.BREAK;}
   found.add(item);return ChannelSftp.LsEntrySelector.CONTINUE;
  });
  VpsReadPolicy.check(canceled);
  found.sort(Comparator.comparingLong(RemoteFile::modifiedSeconds).reversed().thenComparing(RemoteFile::name));
  return new RemoteListing(List.copyOf(found),more[0]);
 }
 synchronized long downloadInput(RemoteFile file,OutputStream output,BooleanSupplier canceled,LongConsumer progress)throws Exception{
  if(file==null||!VpsReadPolicy.nameAllowed(file.name())||file.size()<0||file.size()>VpsReadPolicy.MAX_BYTES||output==null)
   throw new IOException("Файл недоступен для загрузки.");
  ChannelSftp ch=inputChannel(canceled);
  String path="/INPUT/"+file.name();
  if(!file.equals(inputEntry(file.name(),ch.lstat(path))))throw new IOException("Файл изменился. Обнови список.");
  VpsReadPolicy.check(canceled);long total;
  try(InputStream input=ch.get(path)){total=VpsReadPolicy.copy(input,output,file.size(),canceled,progress);}
  VpsReadPolicy.check(canceled);
  if(!file.equals(inputEntry(file.name(),ch.lstat(path))))throw new IOException("Файл изменился во время загрузки.");
  VpsReadPolicy.check(canceled);return total;
 }
 public void close(){
  closed=true;
  Session s=session;
  if(s!=null)s.disconnect();
 }
}
