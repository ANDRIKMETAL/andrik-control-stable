package com.andrikmetal.eyelocal;

public final class VpsProfileTest {
 public static void main(String[] args){
  VpsProfile ep=VpsProfile.parse(" EXAMPLE.test ","22","andrik-phone");
  String uri="content://com.termux.documents/document/fixture", pin="SHA256:fixture";
  String state=ep.scope(uri,pin);
  if(!ep.pinName().equals("pin.example.test:22")||!ep.matches(state,uri,pin))throw new AssertionError("saved profile");
  for(String[] str:new String[][]{{"example2.test","22","andrik-phone"},{"example.test","23","andrik-phone"},{"example.test","22","other"}})
   if(VpsProfile.parse(str[0],str[1],str[2]).matches(state,uri,pin))throw new AssertionError("profile drift");
  if(ep.matches(state,uri,"")||ep.matches(state,uri,pin+"changed")||ep.matches(state,uri+"2",pin)
    ||ep.matches(state,null,pin)||ep.matches("","file:///tmp/fixture",pin))throw new AssertionError("pin or document drift");
  if(VpsProfile.parse("https://example.test","22","andrik-phone")!=null||
    VpsProfile.parse("example.test","65536","andrik-phone")!=null||
    VpsProfile.parse("example.test","22","andrik-phone\nroot")!=null)throw new AssertionError("invalid input");
  System.out.println("VPS PROFILE PASS");
 }
}
