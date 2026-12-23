package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Lightweight shot composition: faces when available; local movement, colour and shape otherwise.
 * All coordinates refer to the displayed, rotation-corrected source, not the output thumbnail. */
final class ShortsComposition {
 static final int COLS=72, ROWS=40;
 record Image(long ms,int[] rgb,double faceLeft,double faceRight){
  Image { if(rgb!=null&&rgb.length!=COLS*ROWS)throw new IllegalArgumentException("Invalid grid"); }
  boolean hasFace(){return faceRight>faceLeft&&faceLeft>=0&&faceRight<=1;}
 }
 record Plan(long[] times,List<ShortsFraming.View> views,boolean[] cuts){
  ShortsFraming.View at(double ms){
   if(views.isEmpty())return full();
   if(ms<=times[0])return views.get(0);
   int last=times.length-1;if(ms>=times[last])return views.get(last);
   int lo=0,hi=last;while(hi-lo>1){int m=(lo+hi)>>>1;if(times[m]<=ms)lo=m;else hi=m;}
   if(cuts[hi])return ms<(times[lo]+times[hi])*.5?views.get(lo):views.get(hi);
   double f=(ms-times[lo])/(times[hi]-times[lo]);f=f*f*(3-2*f);
   return blend(views.get(lo),views.get(hi),f);
  }
 }
 private record Energy(double[] cols,double amount){}
 private record Pick(double center,double mass){}
 private ShortsComposition(){}
 static ShortsFraming.View full(){return new ShortsFraming.View(.5,1);}
 private static ShortsFraming.View safe(double c,double w){return new ShortsFraming.View(Math.max(w/2,Math.min(1-w/2,c)),w);}
 private static ShortsFraming.View blend(ShortsFraming.View a,ShortsFraming.View b,double f){
  return safe(a.center()+(b.center()-a.center())*f,a.width()+(b.width()-a.width())*f);
 }
 private static int lum(int p){return (54*((p>>>16)&255)+183*((p>>>8)&255)+19*(p&255))>>>8;}
 private static double distance(int a,int b){
  return (Math.abs(((a>>>16)&255)-((b>>>16)&255))+2*Math.abs(((a>>>8)&255)-((b>>>8)&255))+Math.abs((a&255)-(b&255)))*.25;
 }
 /** Differences of coarse spatial blocks suppress moving texture and MPEG noise. */
 static boolean cut(Image a,Image b){
  if(a==null||b==null||a.rgb==null||b.rgb==null)return false;
  double sum=0;int changed=0,blocks=0;int[] ah=new int[16],bh=new int[16];
  for(int y=0;y<ROWS;y+=5)for(int x=0;x<COLS;x+=6){
   double dr=0,dg=0,db=0;
   for(int yy=y;yy<y+5;yy++)for(int xx=x;xx<x+6;xx++){
    int i=yy*COLS+xx,p=a.rgb[i],q=b.rgb[i];
    dr+=((p>>>16)&255)-((q>>>16)&255);dg+=((p>>>8)&255)-((q>>>8)&255);db+=(p&255)-(q&255);
    ah[lum(p)>>4]++;bh[lum(q)>>4]++;
   }
   double d=(Math.abs(dr)+2*Math.abs(dg)+Math.abs(db))/120;
   sum+=d;blocks++;if(d>21)changed++;
  }
  double hd=0;for(int i=0;i<16;i++)hd+=Math.abs(ah[i]-bh[i]);
  hd/=2*COLS*ROWS;
  return sum/blocks>37||sum/blocks>19&&changed>blocks*.32&&hd>.19||sum/blocks>26&&changed>blocks*.47;
 }
 static Plan plan(List<Image> images,double aspect){
  int n=images.size();long[] times=new long[n];boolean[] cuts=new boolean[n];
  ShortsFraming.View[] raw=new ShortsFraming.View[n];
  for(int i=0;i<n;i++){
   Image cur=images.get(i),prev=i==0?null:images.get(i-1);times[i]=cur.ms;
   cuts[i]=cut(prev,cur);
   if(cur.rgb!=null)raw[i]=frame(cur,(cuts[i]||prev==null||cur.ms-prev.ms>1250)?null:prev.rgb,aspect);
  }
  ArrayList<ShortsFraming.View> output=new ArrayList<>(n);
  for(int i=0;i<n;i++){
   Image cur=images.get(i);
   ShortsFraming.View v=raw[i];
   // A decode hole is not a new composition. Bridge small holes only; do not drag a
   // confidently detected subject indefinitely through a genuinely undecodable segment.
   if(v==null){
    int nearest=-1;long dist=2001;
    for(int j=0;j<n;j++)if(raw[j]!=null&&Math.abs(times[i]-times[j])<dist){dist=Math.abs(times[i]-times[j]);nearest=j;}
    v=nearest<0?full():raw[nearest];
   }else if(!cur.hasFace()&&i>0&&i+1<n&&!cuts[i]&&!cuts[i+1]&&raw[i-1]!=null&&raw[i+1]!=null){
    var l=raw[i-1];var r=raw[i+1];
    // Hold size through one bad face/shape sample; modest center smoothing within ONE shot.
    if(Math.abs(l.width()-r.width())<.06&&Math.abs(l.center()-r.center())<.12&&
       Math.abs(v.width()-l.width())>.12) v=blend(l,r,.5);
    else if(Math.abs(l.width()-v.width())<.07&&Math.abs(r.width()-v.width())<.07)
     v=safe(.72*v.center()+.14*l.center()+.14*r.center(),v.width());
   }
   if(!cur.hasFace()&&v.width()<.98&&i>0&&!cuts[i]&&raw[i-1]!=null&&
      times[i]-times[i-1]<1000&&Math.abs(v.center()-raw[i-1].center())>.21){
    double span=Math.max(v.center()+v.width()/2,raw[i-1].center()+raw[i-1].width()/2)-
                Math.min(v.center()-v.width()/2,raw[i-1].center()-raw[i-1].width()/2);
    double square=Math.min(1,1/aspect);
    v=span>square*1.35?full():safe((v.center()+raw[i-1].center())*.5,square);
   }
   output.add(v);
  }
  return new Plan(times,List.copyOf(output),cuts);
 }
 static ShortsFraming.View frame(Image current,int[] previous,double aspect){
  if(!(aspect>ShortsFraming.ASPECT)||current.rgb==null)return full();
  double portrait=Math.min(1,ShortsFraming.ASPECT/aspect), square=Math.min(1,1/aspect);
  if(current.hasFace()){
   double left=current.faceLeft,right=current.faceRight,span=(right-left)*1.13;
   double w=span<=portrait?portrait:span<=square?square:1;
   return safe((left+right)/2,w);
  }
  Energy energy=columns(current.rgb,previous);
  if(energy.amount<.6)return full(); // darkness, uniform blank card, unusable frame
  double[] col=energy.cols;
  double total=0;for(double v:col)total+=v;
  if(total<.001)return full();
  Pick tight=best(col,portrait), middle=best(col,square);
  double left=0,right=0;int outer=(int)(COLS*.26);
  for(int x=0;x<outer;x++){left+=col[x];right+=col[COLS-1-x];}
  left/=total;right/=total;
  // Side highlights, lamps or a waving arm are not sufficient evidence to drop the
  // center of the shot. A genuinely isolated off-center subject still gets a close-up.
  double tightNeed=portrait+(1-portrait)*(.32+.26*Math.min(1,Math.abs(tight.center-.5)/.22));
  if(tight.mass>=Math.min(.96,tightNeed))
   return safe(tight.center,portrait);
  if(middle.mass>=Math.min(.97,square+(1-square)*.30)||Math.min(left,right)<.14)
   return safe(middle.mass>=.87?middle.center:.5+.55*(middle.center-.5),square);
  return full(); // detail/action extends across the shot and no dominant subject fits
 }
 private static Pick best(double[] col,double width){
  if(width>=.9999)return new Pick(.5,1);
  double total=0;for(double v:col)total+=v;double best=-1,bestC=.5,bestMass=0;
  // Sub-column weighting avoids a left bias and keeps the full true field of view.
  double span=col.length*width;
  for(double s=0;;s=Math.min(col.length-span,s+.5)){
   double mass=0,moment=0;
   for(int x=(int)s;x<Math.min(col.length,(int)Math.ceil(s+span));x++){
    double w=Math.max(0,Math.min(x+1,s+span)-Math.max(x,s))*col[x];
    mass+=w;moment+=w*(x+.5);
   }
   double c=(s+span*.5)/col.length;
   double imbalance=mass==0?1:Math.abs(c-moment/mass/col.length);
   double value=mass/total-.055*imbalance-.035*Math.abs(c-.5);
   if(value>best){best=value;bestC=c;bestMass=mass/total;}
   if(s>=col.length-span-.0001)break;
  }
  return new Pick(bestC,bestMass);
 }
 /** Horizontal saliency, suppressing uniform texture and global exposure changes. */
 private static Energy columns(int[] rgb,int[] prev){
  double[] stat=new double[COLS],mot=new double[COLS];int[] lumin=new int[rgb.length];
  int brightness=0,prior=0;
  for(int i=0;i<rgb.length;i++){lumin[i]=lum(rgb[i]);brightness+=lumin[i];if(prev!=null)prior+=lum(prev[i]);}
  double drift=(brightness-prior)/(double)rgb.length;
  for(int y=2;y<ROWS-2;y++){
   double yWeight=1-.70*Math.pow((y-ROWS*.46)/(ROWS*.55),2);
   // Estimate side backgrounds at this height, so a dark costume against a brighter set
   // still contributes even when there are lots of tiny busy edges in a forest or crowd.
   int peripheral=0;for(int e=1;e<=7;e++)peripheral+=lumin[y*COLS+e]+lumin[y*COLS+COLS-e-1];peripheral/=14;
   for(int x=1;x<COLS-1;x++){
    int i=y*COLS+x;
    double small=(distance(rgb[i-1],rgb[i+1])+distance(rgb[i-COLS],rgb[i+COLS]))*.5;
    int a=Math.max(0,x-5),b=Math.min(COLS-1,x+5);
    double shape=distance(rgb[y*COLS+a],rgb[y*COLS+b]);
    double subject=Math.min(80,Math.abs(lumin[i]-peripheral));
    stat[x]+=yWeight*(Math.min(75,small)*.6+Math.min(85,shape)*.38+subject*.38);
    if(prev!=null)mot[x]+=yWeight*Math.min(90,Math.abs(lumin[i]-lum(prev[i])-drift));
   }
  }
  double[] ss=stat.clone(),sm=mot.clone();Arrays.sort(ss);Arrays.sort(sm);
  double motionMid=sm[COLS/2],floor=ss[COLS/4]*.86,motFloor=motionMid*.82;
  double[] col=new double[COLS];double amount=0;
  for(int x=1;x<COLS-1;x++){
   double centrality=1-.33*Math.pow(2*(x+.5)/COLS-1,2);
   double detail=(Math.max(0,stat[x]-floor)+stat[x]*.10)/(ROWS-4);
   double motion=Math.max(0,mot[x]-motFloor)/(ROWS-4);
   // Local changes carry extra weight, but full-frame strobe/camera motion alone does not.
   col[x]=centrality*(detail+1.65*motion);amount+=col[x];
  }
  return new Energy(col,amount/COLS);
 }
}
