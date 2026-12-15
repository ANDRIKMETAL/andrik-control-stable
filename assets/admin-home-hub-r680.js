(()=>{
'use strict';
if(window.__ANDRIK_ADMIN_HUB_R680__)return;
window.__ANDRIK_ADMIN_HUB_R680__=true;
const page=document.querySelector('.control-menu-page');
const globe=document.getElementById('adminHubGlobeR418');
const sphere=document.getElementById('adminHubGlobeSphereR418');
const texture=document.getElementById('adminHubGlobeTextureR418');
const dot=document.getElementById('adminHubGlobeDotR418');
if(globe&&sphere&&texture&&dot){
  // The sphere and SK marker share the same orthographic projection and rotation angle.
  // Earth image: three.js r160 examples/textures/planets/earth_atmos_2048.jpg.
  const RAD=Math.PI/180,TAU=2*Math.PI,SK_LAT=48.67*RAD,SK_LON=19.70*RAD;
  const TILT=18*RAD,ct=Math.cos(TILT),st=Math.sin(TILT),REVOLUTION_MS=26000;
  const started=performance.now();
  const canvas=document.createElement('canvas');canvas.className='andrik-earth-canvas';
  canvas.setAttribute('aria-hidden','true');
  const ctx=canvas.getContext('2d',{alpha:true});
  let raf=0,last=0,source=null,sw=0,sh=0,mesh=null,frame=null,n=0;
  let active=Boolean(page);
  const clamp=(v,a,b)=>Math.max(a,Math.min(b,v));
  const wrap=v=>((v%1)+1)%1;
  dot.style.opacity='0';
  const buildMesh=size=>{
    n=size;canvas.width=n;canvas.height=n;frame=ctx.createImageData(n,n);
    const entries=[];
    for(let py=0;py<n;py++)for(let px=0;px<n;px++){
      const x=2*(px+.5)/n-1,y=1-2*(py+.5)/n,r2=x*x+y*y;
      if(r2>=1)continue;
      const z=Math.sqrt(1-r2);
      const lat=Math.asin(clamp(y*ct+z*st,-1,1));
      const lon=Math.atan2(x,z*ct-y*st);
      const sy=clamp((.5-lat/Math.PI)*(sh-1),0,sh-1);
      const y0=Math.floor(sy),y1=Math.min(sh-1,y0+1),fy=sy-y0;
      const daylight=.49+.67*Math.max(0,-.36*x+.46*y+.81*z);
      const rim=Math.pow(1-z,3)*.65;
      entries.push((py*n+px)*4,lon/TAU+.5,y0*sw*4,y1*sw*4,fy,daylight,rim,clamp((1-Math.sqrt(r2))*n*.5,0,1)*255);
    }
    mesh=new Float32Array(entries);
  };
  const paint=center=>{
    const dst=frame.data,m=mesh,shift=center/TAU;
    for(let i=0;i<m.length;i+=8){
      const o=m[i],u=wrap(m[i+1]+shift)*sw;
      const x0=Math.floor(u),x1=(x0+1)%sw,fx=u-x0,fy=m[i+4];
      const a=m[i+2]+4*x0,b=m[i+2]+4*x1,c=m[i+3]+4*x0,d=m[i+3]+4*x1;
      const light=m[i+5],rim=m[i+6];
      for(let k=0;k<3;k++){
        const top=source[a+k]*(1-fx)+source[b+k]*fx;
        const bottom=source[c+k]*(1-fx)+source[d+k]*fx;
        const raw=top*(1-fy)+bottom*fy;
        // A restrained cool atmosphere, preserving natural terrain and ocean detail.
        dst[o+k]=raw*light+rim*(k===0?16:k===1?101:155)+(k===0?0:k===1?5:9);
      }
      dst[o+3]=m[i+7];
    }
    ctx.putImageData(frame,0,0);
  };
  const marker=(center,w,h)=>{
    const dl=SK_LON-center,cl=Math.cos(SK_LAT),sl=Math.sin(SK_LAT);
    const x=cl*Math.sin(dl),y=sl*ct-cl*Math.cos(dl)*st;
    const z=sl*st+cl*Math.cos(dl)*ct;
    dot.style.opacity=z>.025?String(clamp(z/.16,0,1)):'0';
    if(z>.025){
      dot.style.left=((x+1)*w/2).toFixed(2)+'px';
      dot.style.top=((1-y)*h/2).toFixed(2)+'px';
      dot.classList.toggle('earth-label-left',x>.48);
    }
  };
  let portalPaused=false;
  const draw=now=>{
    raf=0;if(document.hidden||portalPaused||!source||!ctx)return;
    if(!document.body.classList.contains('control-menu-visible')){raf=requestAnimationFrame(draw);return}
    const w=sphere.clientWidth,h=sphere.clientHeight;
    if(w<2||h<2){raf=requestAnimationFrame(draw);return}
    const size=Math.round(clamp(Math.min(w,h)*Math.min(devicePixelRatio||1,2),128,320));
    const resized=size!==n;
    if(resized)buildMesh(size);
    if(resized||now-last>=42||!sphere.classList.contains('earth-render-ready')){
      last=now;
      const center=12*RAD+((now-started)%REVOLUTION_MS)/REVOLUTION_MS*TAU;
      paint(center);marker(center,w,h);
      if(!canvas.isConnected)texture.append(canvas);
      sphere.classList.add('earth-render-ready');
    }
    raf=requestAnimationFrame(draw);
  };
  const resume=()=>{
    active=Boolean(page);
    if(document.hidden||portalPaused||!active||!source){if(raf)cancelAnimationFrame(raf);raf=0;return}
    if(!raf)raf=requestAnimationFrame(draw);
  };
  const img=new Image();
  img.onload=()=>{
    if(!ctx)return;
    try{
      const map=document.createElement('canvas');sw=img.naturalWidth;sh=img.naturalHeight;
      map.width=sw;map.height=sh;
      const mc=map.getContext('2d',{willReadFrequently:true});mc.drawImage(img,0,0);
      source=mc.getImageData(0,0,sw,sh).data;resume();
    }catch(_){dot.style.opacity='0'}
  };
  img.src='/assets/andrik-earth-atmos-2048-20261215.jpg';
  document.addEventListener('visibilitychange',resume,{passive:true});
  new MutationObserver(resume).observe(document.body,{attributes:true,attributeFilter:['class']});
  if('ResizeObserver'in window)new ResizeObserver(resume).observe(sphere);
  window.addEventListener('andrik:planet-pause',()=>{portalPaused=true;resume()});
  window.addEventListener('andrik:planet-resume',()=>{portalPaused=false;resume()});
  window.addEventListener('pageshow',()=>{portalPaused=false;resume()},{passive:true});
}
if(!page)return;
const sideUrls={google:'/analytics-admin.html?page=google&source=admin-hub-swipe&v=55.00-r420',youtube:'/youtube-admin.html?source=admin-hub-swipe&v=55.00-r680'};
const warmSides=()=>{
if(window.__ANDRIK_HUB_SIDE_WARM_R680__)return;window.__ANDRIK_HUB_SIDE_WARM_R680__=true;
Promise.allSettled(Object.values(sideUrls).map(url=>fetch(url,{method:'GET',credentials:'same-origin',cache:'force-cache',priority:'low'}).then(r=>r.ok?r.text():''))).catch(()=>{});
};
if('requestIdleCallback'in window)requestIdleCallback(warmSides,{timeout:900});else setTimeout(warmSides,260);
let gesture=null,navigating=false;
const formInteractive=target=>Boolean(target?.closest?.('a,button,input,textarea,select,label,[contenteditable="true"]'));
let suppressClickUntil=0;
page.addEventListener('pointerdown',e=>{
if(navigating||e.isPrimary===false||(e.pointerType==='mouse'&&e.button!==0)||formInteractive(e.target))return;
gesture={id:e.pointerId,x:e.clientX,y:e.clientY,lastX:e.clientX,lastY:e.clientY,t:performance.now(),axis:''};
},true);
page.addEventListener('pointermove',e=>{
if(!gesture||gesture.id!==e.pointerId)return;
gesture.lastX=e.clientX;gesture.lastY=e.clientY;
const dx=e.clientX-gesture.x,dy=e.clientY-gesture.y,ax=Math.abs(dx),ay=Math.abs(dy);
if(!gesture.axis&&Math.max(ax,ay)>12)gesture.axis=ax>ay*1.18?'x':'y';
if(gesture.axis==='x')e.preventDefault();
},{passive:false,capture:true});
page.addEventListener('pointerup',e=>{
if(!gesture||gesture.id!==e.pointerId)return;
const dx=(e.clientX??gesture.lastX)-gesture.x,dy=(e.clientY??gesture.lastY)-gesture.y;
const elapsed=Math.max(1,performance.now()-gesture.t),velocity=Math.abs(dx)/elapsed;
const valid=gesture.axis==='x'&&Math.abs(dx)>=Math.max(64,innerWidth*.16)&&Math.abs(dx)>Math.abs(dy)*1.18&&(velocity>.16||Math.abs(dx)>92);
gesture=null;
if(!valid||navigating)return;
suppressClickUntil=performance.now()+700;
navigating=true;
const url=dx>0?sideUrls.google:sideUrls.youtube;
location.assign(url);
},true);
page.addEventListener('pointercancel',()=>{gesture=null},true);
window.addEventListener('pageshow',()=>{gesture=null;navigating=false;suppressClickUntil=0},{passive:true});
page.addEventListener('click',e=>{if(performance.now()<suppressClickUntil){e.preventDefault();e.stopImmediatePropagation();}},true);
})();
