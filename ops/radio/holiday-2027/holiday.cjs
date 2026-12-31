'use strict';
const fs=require('node:fs');
const W=1920,H=1080,Y=W*H,C=Y/4,N=Y+C*2, B=160,X=1552,TOP=28;
const badge=fs.readFileSync(__dirname+'/badge.yuv');
if(badge.length!==B*B*3/2)throw new Error('badge size');
const seed=(i)=>{let x=(i+1)>>>0;x=Math.imul(x^(x>>>16),0x7feb352d);x=Math.imul(x^(x>>>15),0x846ca68b);return ((x^(x>>>16))>>>0)/4294967296;};
// Only the sparse snow pixels and small static badge are changed.
function paint(frame,n){
 if(!Buffer.isBuffer(frame)||frame.length!==N)return frame;
 for(let row=0;row<B;row++)badge.copy(frame,(TOP+row)*W+X,row*B,(row+1)*B);
 for(let plane=0;plane<2;plane++)for(let row=0;row<B/2;row++){
  const src=B*B+plane*B*B/4+row*B/2, dst=Y+plane*C+(TOP/2+row)*(W/2)+X/2;
  badge.copy(frame,dst,src,src+B/2);
 }
 for(let i=0;i<54;i++){
  const x0=24+seed(i*3)*1872,y0=seed(i*3+1)*810,speed=.7+seed(i*3+2)*1.1;
  const x=(x0+Math.sin(n*.013+i)*14)|0, y=18+((y0+n*speed)%800)|0;
  if(x<8||x>=W-8||y<8||y>=H-8||(x>=X-8&&y<=206))continue;
  const r=i%9===0?4:i%3===0?3:2, light=204+(i%4)*8;
  for(let dy=-r;dy<=r;dy++)for(let dx=-r;dx<=r;dx++){
   if(Math.abs(dx)+Math.abs(dy)>r)continue;
   const p=(y+dy)*W+x+dx;
   frame[p]=((frame[p]*2+light*3)/5)|0;
  }
 }
 return frame;
}
module.exports={paint,N,W,H};
