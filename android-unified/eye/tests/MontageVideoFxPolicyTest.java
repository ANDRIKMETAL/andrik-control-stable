package com.andrikmetal.eyelocal;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;

final class MontageVideoFxPolicyTest {
 public static void main(String[] args)throws Exception{
  var names=MontageVideoFxPolicy.names();var groups=MontageVideoFxPolicy.groups();
  check(names.length==26&&groups.length==4,"catalogue counts");
  check(MontageVideoFxPolicy.NOIR==1&&MontageVideoFxPolicy.LIGHT_LEAK==25,"stable preset bounds");
  check(MontageVideoFxPolicy.safeMode(-1)==0&&MontageVideoFxPolicy.safeMode(100)==0,"invalid preset fallback");
  check(MontageVideoFxPolicy.safeIntensity(0)==1&&MontageVideoFxPolicy.safeIntensity(4)==3,"strength clamp");
  check(MontageVideoFxPolicy.amount(0,3)==0,"off strength");
  names[4]="MUTATED";check(!MontageVideoFxPolicy.name(4).equals(names[4]),"defensive copy");
  HashSet<Integer> covered=new HashSet<>();
  for(int n=0;n<groups.length;n++){
   for(int mode:MontageVideoFxPolicy.modesForGroup(n)){
    check(covered.add(mode),"group duplicates");
    check(groups[n].equals(MontageVideoFxPolicy.group(mode)),"group round-trip");
   }
  }
  check(covered.size()==names.length,"every preset listed once");
  check(MontageVideoFxPolicy.seconds(119_500_000L)==119.5f&&MontageVideoFxPolicy.seconds(120_000_000L)==0f
      &&MontageVideoFxPolicy.seconds(-500_000L)==119.5f,"bounded seamless animation clock");
  HashSet<String> shaders=new HashSet<>();
  Path dump=args.length==1?Path.of(args[0]):null;
  if(dump!=null){Files.createDirectories(dump);Files.writeString(dump.resolve("v.glsl"),MontageVideoFxShader.VERTEX);}
  for(int n=1;n<names.length;n++){
   String shader=MontageVideoFxShader.fragment(n);
   check(shaders.add(shader),"no identical effect bodies");
   check(shader.contains("gl_FragColor")&&shader.contains("inputColor.a"),"alpha preserved");
   check(shader.contains("uniform vec2 uTexel")==MontageVideoFxPolicy.usesTexel(n),"texel ABI");
   check(shader.contains("uniform float uTime")==MontageVideoFxPolicy.usesTime(n),"timestamp ABI");
   check(MontageVideoFxPolicy.amount(n,1)<MontageVideoFxPolicy.amount(n,2)&&MontageVideoFxPolicy.amount(n,2)<MontageVideoFxPolicy.amount(n,3),"all intensities adjust each effect");
   if(dump!=null)Files.writeString(dump.resolve("f"+n+".glsl"),shader);
  }
  System.out.println("MontageVideoFxPolicyTest passed: 25 unique video presets");
 }
 private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
}
