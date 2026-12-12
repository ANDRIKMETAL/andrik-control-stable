import {blocked} from './portrait-core-r1295.js?v=r1472';
const clamp=(v,lo,hi)=>Math.max(lo,Math.min(hi,v));
const labels={lamp:'столб',bench:'лавка',car:'машина'};
export const parkedId=q=>'car:'+q.x+':'+q.z;
export const lampId=(side,z)=>'lamp:'+side+':'+z;
export const benchId=(side,z)=>'bench:'+side+':'+z;
export const streetFurniture=geo=>{
 const props=[];
 for(const side of [-1,1])for(let z=7;z<geo.length-4;z+=12){
  props.push({id:lampId(side,z),kind:'lamp',side,x:side*7,z,w:.33,d:.33,h:5.8});
  props.push({id:benchId(side,z),kind:'bench',side,x:side*11.6,z:z-3,w:.91,d:2.2,h:1.04});
 }
 return props;
};
const capHits=q=>q.kind==='car'?3:1;
export function installCityScenery(state,data){
 const memory=new Map();
 let zoneGeo=null,rows=[];
 const base={action:state.action.bind(state),snapshot:state.snapshot.bind(state),restore:state.restore.bind(state),load:state.load.bind(state)};
 function sync(){
  if(zoneGeo===state.geo)return rows;
  zoneGeo=state.geo;
  zoneGeo.walls=zoneGeo.walls.filter(w=>!w.streetSceneryR1621);
  rows=[0,1,4].includes(state.zone)?streetFurniture(zoneGeo):[];
  if([0,1].includes(state.zone))for(const car of zoneGeo.props.filter(p=>p.type==='car'))rows.push({id:parkedId(car),kind:'car',x:car.x,z:car.z,w:2.14,d:4.42,h:1.665});
  for(const q of rows){
   q.hits=memory.get(state.zone+'/'+q.id)||[];
   q.colliders=q.kind==='car'?zoneGeo.walls.filter(w=>(w.carBase||w.carRoof)&&Math.abs(w.x-q.x)<.001&&Math.abs(w.z-q.z)<.41):[{x:q.x,z:q.z,w:q.w,d:q.d,h:q.h,streetSceneryR1621:true}];
   q.platforms=q.kind==='car'?zoneGeo.platforms.filter(f=>f.objectTop&&Math.abs(f.x-q.x)<.001&&Math.abs(f.z-q.z)<2):[];
   q.colliders.forEach(w=>{w.streetOriginalH??=w.h;});
   q.platforms.forEach(f=>{f.streetOriginalH??=f.h;});
   if(q.kind!=='car'&&!q.hits.length)zoneGeo.walls.push(...q.colliders);
   applyCollision(q);
  }
  return rows;
 }
 function applyCollision(q){
  if(q.kind==='car'){
   for(const w of q.colliders)w.h=w.streetOriginalH-(w.carRoof?.17:.045)*q.hits.length;
   for(const f of q.platforms)f.h=Math.max(.56,f.streetOriginalH-(Math.abs(f.z-q.z)<1?.17:.09)*q.hits.length);
  }else if(q.hits.length){
   // Collapsed furniture is low rubble and no longer blocks the player.
   const i=state.geo.walls.indexOf(q.colliders[0]);if(i>=0)state.geo.walls.splice(i,1);
  }
 }
 function restoreData(data){
  memory.clear();
  if(data?.version!==1||!Array.isArray(data.items))return;
  for(const item of data.items.slice(0,95)){
   if(!Array.isArray(item))continue;const [key,hits]=item;
   if(typeof key!=='string'||! /^(0|1|4)\/(lamp|bench|car):-?\d{1,2}:\d{1,2}$/.test(key)||!Array.isArray(hits))continue;
   const safe=hits.slice(0,key.includes('/car:')?3:1).filter(h=>Array.isArray(h)&&h.length===2&&h.every(Number.isFinite)).map(([x,z])=>[clamp(x,-1,1),clamp(z,-1,1)]);
   if(safe.length)memory.set(key,safe);
  }
 }
 function target(){
  if(state.dead||state.won||state.finale||state.race?.mounted||state.zone===2||state.zone===3||state.p.down>0||state.attack||state.traversal?.ledge)return null;
  const p=state.p,fx=Math.sin(p.yaw),fz=Math.cos(p.yaw);
  let nearest=null,best=Infinity;
  for(const q of sync()){
   if(q.hits.length>=capHits(q)||p.y<-.3||p.y>q.h+.5)continue;
   const tx=clamp(p.x,q.x-q.w*.49,q.x+q.w*.49),tz=clamp(p.z,q.z-q.d*.49,q.z+q.d*.49),dx=tx-p.x,dz=tz-p.z,d=Math.hypot(dx,dz);
   if(d<.05||d>2.25||(dx*fx+dz*fz)/d<.60||d>=best)continue;
   if(blocked(p,{x:tx,y:Math.min(p.y,q.h-.05),z:tz},state.geo.walls.filter(w=>!q.colliders.includes(w))))continue;
   nearest=q;best=d;
  }
  return nearest;
 }
 state.load=function(...args){const result=base.load(...args);sync();return result;};
 state.restore=function(data){restoreData(data?.citySceneryR1621);zoneGeo=null;const result=base.restore(data);sync();return result;};
 state.snapshot=function(){return {...base.snapshot(),citySceneryR1621:{version:1,items:[...memory].map(([key,hits])=>[key,hits.map(a=>[...a])])}};};
 state.action=function(kind){
  if(kind==='contextC'&&!state.canInteract&&!state.throwables?.held&&!state.throwables?.nearby&&!state.throwables?.pose){
   const q=target();
   if(q){
    const dx=(state.p.x-q.x)/(q.w/2),dz=(state.p.z-q.z)/(q.d/2),d=Math.hypot(dx,dz)||1;
    q.hits=[...q.hits,[dx/d,dz/d]];q.impactAt=state.elapsed;
    memory.set(state.zone+'/'+q.id,q.hits);applyCollision(q);
    state.emit('streetSceneryHitR1621',{x:q.x,y:q.kind==='lamp'?1.1:.6,z:q.z,kind:q.kind});
    return true;
   }
  }
  return base.action(kind);
 };
 const api={sync,get target(){return !state.canInteract&&!state.throwables?.held&&!state.throwables?.nearby?target():null;},label(q){return labels[q.kind];}};
 restoreData(data);sync();
 state.cityScenery=api;
 return api;
}

// Keep the original painted car, wheels and windows. Crumple the vertices of each
// rounded body panel using car-space impact coordinates, not by scaling a proxy.
export function deformCarPanels(panels,hits){
 for(const {mesh,original} of panels){
  const pos=mesh.geometry.attributes.position;
  for(let i=0;i<pos.count;i++){
   const j=i*3,ox=original[j],oy=original[j+1],oz=original[j+2];
   const wx=ox+mesh.position.x,wz=oz+mesh.position.z;
   let dx=0,dy=0,dz=0;
   for(let h=0;h<hits.length;h++){
    const [sx,sz]=hits[h],localized=Math.max(0,Math.min(1,(wx*sx/1.1+wz*sz/2.2)*.82+.24));
    const crease=Math.sin(wx*8.3+wz*6.2+h*.42);
    dx-=sx*localized*(.19+.105*crease);
    dz-=sz*localized*(.31+.17*crease);
    dy-=localized*(.095+Math.abs(crease)*.075)+.039;
   }
   pos.setXYZ(i,ox+dx,oy+dy,oz+dz);
  }
  pos.needsUpdate=true;mesh.geometry.computeVertexNormals();mesh.geometry.computeBoundingSphere();
 }
}
