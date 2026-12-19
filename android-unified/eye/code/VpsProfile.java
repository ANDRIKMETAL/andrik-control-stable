package com.andrikmetal.eyelocal;

import java.util.Locale;

/** Host/key profile bound to the exact user, port, pinned fingerprint and selected document. */
final class VpsProfile {
 final String host,user;
 final int port;
 private VpsProfile(String host,int port,String user){this.host=host;this.port=port;this.user=user;}
 static VpsProfile parse(String rawHost,String rawPort,String rawUser){
  String host=rawHost.trim().toLowerCase(Locale.ROOT);
  String user=rawUser.trim();
  int port;
  try{port=Integer.parseInt(rawPort.trim());}catch(NumberFormatException e){return null;}
  return host.matches("[a-z0-9][a-z0-9.-]{0,251}")&&user.matches("[a-zA-Z0-9_.-]{1,64}")&&port>=1&&port<=65535
   ?new VpsProfile(host,port,user):null;
 }
 String pinName(){return "pin."+host+":"+port;}
 String scope(String document,String pin){return host+"\n"+port+"\n"+user+"\n"+pin+"\n"+document;}
 boolean matches(String stored,String document,String pin){
  return document!=null&&document.startsWith("content://")&&!pin.isEmpty()&&scope(document,pin).equals(stored);
 }
}
