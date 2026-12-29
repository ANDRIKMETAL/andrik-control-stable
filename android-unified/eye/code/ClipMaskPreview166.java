package com.andrikmetal.eyelocal;
/** CPU mask preview, same normalized shape/feather as the exported GL pass. */
final class ClipMaskPreview166 {
 private ClipMaskPreview166(){}
 static int blackAlpha(ClipMask.Settings s,float u,float v,float width,float height){
  if(!s.active())return 0;
  float side=Math.max(1f,Math.min(width,height));
  float dx=Math.abs((u-s.x()/100f)*width/side),dy=Math.abs((v-s.y()/100f)*height/side);
  float dist=s.shape()==ClipMask.CIRCLE?(float)Math.sqrt(dx*dx+dy*dy):Math.max(dx,dy/.62f);
  float radius=s.size()/200f,feather=Math.max(1f/side,s.feather()/100f);
  float inner=Math.max(0f,radius-feather);
  float t=Math.max(0f,Math.min(1f,(dist-inner)/(radius-inner)));
  float shade=t*t*(3-2*t);
  return Math.round(255f*(s.invert()?1f-shade:shade));
 }
}
