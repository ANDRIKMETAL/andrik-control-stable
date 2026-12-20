package com.andrikmetal.eyelocal;

import java.util.List;

public final class BrandPolicyTest {
 public static void main(String[] args) {
  check(BrandPolicy.clean("  ANDRIK \n ALBUM\u2028  ","x".length()*72).equals("ANDRIK   ALBUM"));
  check(BrandPolicy.clean("A\uD83D\uDD25B",2).equals("A"));
  check(BrandPolicy.links(" a \nb \na\nc\nd").equals(List.of("a","b","c")));
  check(BrandPolicy.links("https://example.com/"+"x".repeat(75)).get(0).length()==BrandPolicy.LINK_LIMIT);
  check(BrandPolicy.windowUs(1500,3,true,true)==750_000);
  check(BrandPolicy.windowUs(2000,7,false,true)==2_000_000);
  check(BrandPolicy.windowUs(10000,0,true,true)==1_000_000);
  check(BrandPolicy.windowUs(10000,99,false,true)==7_000_000);
  check(BrandPolicy.alpha(100_000,100_000,700_000)==0);
  check(BrandPolicy.alpha(400_000,100_000,700_000)==1);
  check(BrandPolicy.alpha(700_000,100_000,700_000)==0);
  check(BrandPolicy.alpha(200_000,100_000,700_000)==.5f);
  for(int n=0;n<4;n++){
   check(BrandPolicy.right(n)==((n&1)!=0));
   check(BrandPolicy.top(n)==(n<2));
  }
  System.out.println("BRAND KIT policy: OK");
 }
 static void check(boolean value){if(!value)throw new AssertionError();}
}
