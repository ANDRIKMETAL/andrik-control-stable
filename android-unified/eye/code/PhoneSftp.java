package com.andrikmetal.eyelocal;

import com.jcraft.jsch.*;
import java.util.*;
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
 public void close(){
  closed=true;
  Session s=session;
  if(s!=null)s.disconnect();
 }
}
