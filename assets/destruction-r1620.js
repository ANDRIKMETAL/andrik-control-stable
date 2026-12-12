import * as T from './vendor/three-r170.module.min.js';
import {blocked} from './portrait-core-r1295.js?v=r1472';

const themes={
 city:{name:'Бетонная баррикада',en:'Concrete barricade',color:0x626e80,accent:0xe6a04c,kind:'concrete'},
 portrait:{name:'Зеркальная перегородка',en:'Mirror partition',color:0x729ba5,accent:0xb6edff,kind:'glass'},
 ruins:{name:'Руническая кладка',en:'Rune masonry',color:0x9a714c,accent:0xf9bd68,kind:'stone'},
 2:{name:'Доски причала',en:'Dock planks',color:0x477f83,accent:0x9be5cb,kind:'wood'},
 3:{name:'Панель ангара',en:'Hangar bulkhead',color:0x556c92,accent:0x64bef5,kind:'metal'},
 4:{name:'Повреждённая кладка',en:'Cracked clocktower stone',color:0x807075,accent:0xf4ca75,kind:'stone'},
 5:{name:'Стена из блоков',en:'Block wall',color:0x7759a2,accent:0xf688e7,kind:'blocks'}
};
const attacks={attack:[3.15,30,.12],slash:[3.55,32,.05],punch:[2.0,12,.25],backfist:[2.75,22,.35],kick:[3.4,28,.15],scream:[8,70,.5],palm:[4,48,.25],airKick:[3.5,35,.12],airCleave:[3.6,38,.10],meteor:[3.5,55,-1],rage:[3.6,48,-1]};
const MAX_HP=60, dist=(a,b)=>Math.hypot(a.x-b.x,a.z-b.z);
const finite=v=>Number.isFinite(v);
const touch=()=>globalThis.matchMedia?.('(pointer:coarse)').matches??false;
const calm=()=>globalThis.matchMedia?.('(prefers-reduced-motion: reduce)').matches??false;
const copyPosition=p=>({x:p.x,y:p.y,z:p.z});

function makeProps(s,type,theme){
 if(s.isCity&&s.zone===3)return [];
 const floors=s.geo.platforms.filter(f=>!f.objectTop&&!f.fragile&&!f.bridge&&!f.refuge&&!f.weaponCrate&&!f.arena&&f.w>=4.8&&f.d>=4.6);
 if(!floors.length)return [];
 // Canonical spawn floor: never use the player's reloaded position for prop identity or placement.
 const first=floors[0];
 const street=typeof type==='string',length=s.geo.length||45;
 const tiledFinal=street&&s.zone===4&&!s.isCity;
 const candidates=tiledFinal?[[floors[5],.15,7.75],[floors[14],.10,13.8],[floors[25],.15,26.15]]:street&&first.d>=15?
  [[first,2.65,5.25],[first,-3.6,Math.min(first.z+first.d*.33,length*.21)],[floors.find(f=>f.z>17&&f.d>=6)||first,4.7,Math.min(length*.47,first.z+first.d*.18)]]:
  [[first,type===4?-1.05:Math.min(2.7,first.w/2-1.05),type===4?1.1:first.z+Math.min(2.7,first.d/2-1.0)],
   [floors[Math.min(4,floors.length-1)],-1.35,null],[floors[Math.min(9,floors.length-1)],1.35,null]];
 // Keep props clear of switches, hazards with permanent walls, and the central path.
 const fixed=[...(s.switches||[]),...(s.cityItems||[]),...(s.shrines||[]),...(s.loot||[]),...(s.exit?[s.exit]:[])];
 const rows=[];
 candidates.forEach(([f,offset,z],i)=>{
  if(!f)return;
  const x=street&&first.d>=15&&!tiledFinal?offset:f.x+offset;
  z=z??f.z-.9;
  const wide=i===0||theme.kind==='glass',w=wide?1.84:1.52,d=wide?.48:.73,height=theme.kind==='glass'?1.82:1.40;
  if(Math.abs(x-f.x)+w/2>f.w/2-.08||Math.abs(z-f.z)+d/2>f.d/2-.08)return;
  if(fixed.some(q=>dist(q,{x,z})<1.6&&Math.abs((q.y??q.h??f.h)-f.h)<1.9))return;
  if(rows.some(q=>dist(q,{x,z})<2.1&&Math.abs(q.y-f.h)<1.8))return;
  const collider={x,z,w,d,base:f.h,h:f.h+height,fractureR1620:true};
  const overlaps=s.geo.walls.some(b=>!b.towerRing&&Math.abs(b.x-x)<(b.w+w)/2+.14&&Math.abs(b.z-z)<(b.d+d)/2+.14&&b.h>f.h+.15&&(b.base??0)<collider.h);
  if(overlaps)return;
  rows.push({id:`${s.zone}:${i}`,x,z,y:f.h,footprint:f,w,d,height,collider,hp:MAX_HP,claimed:false});
 });
 return rows;
}

export function installDestruction(s,type,data){
 const theme=themes[type];
 if(!theme)throw Error('Missing world destruction theme');
 const memory=new Map();
 let rows=[],geo,changed=false;
 function importSave(value){
  memory.clear();
  if(value?.version!==1||!Array.isArray(value.props))return;
  for(const entry of value.props.slice(0,20)){
   if(!Array.isArray(entry)||typeof entry[0]!=='string'||!/^[0-4]:[0-2]$/.test(entry[0])||!finite(entry[1]))continue;
   const hp=Math.max(0,Math.min(MAX_HP,Math.round(entry[1])));
   memory.set(entry[0],{hp,claimed:hp===0&&entry[2]===true});
  }
 }
 function replace(){
  geo=s.geo;
  for(let i=geo.walls.length-1;i>=0;i--)if(geo.walls[i].fractureR1620)geo.walls.splice(i,1);
  rows=makeProps(s,type,theme);
  for(const q of rows){Object.assign(q,memory.get(q.id));if(q.hp>0)geo.walls.push(q.collider);}
 }
 function sync(){if(geo!==s.geo)replace();return rows;}
 importSave(data);sync();
 const base={load:s.load.bind(s),restore:s.restore.bind(s),attackHit:s.attackHit.bind(s),snapshot:s.snapshot.bind(s),update:s.update.bind(s)};
 s.load=function(...args){const result=base.load(...args);sync();return result;};
 s.restore=function(data){importSave(data?.destructionR1620);geo=null;const result=base.restore(data);sync();return result;};
 s.snapshot=function(){return {...base.snapshot(),destructionR1620:{version:1,props:[...memory].map(([id,q])=>[id,q.hp,q.claimed])}};};
 const impact=new WeakMap();
 function hit(q,damage,p){
  q.hp=Math.max(0,q.hp-damage);
  memory.set(q.id,{hp:q.hp,claimed:false});
  changed=true;
  if(q.hp===0){
   const at=s.geo.walls.indexOf(q.collider);
   if(at>=0)s.geo.walls.splice(at,1);
   q.impulse={x:q.x-p.x,z:q.z-p.z};
   s.emit('fractureBrokenR1620',{x:q.x,y:q.y,z:q.z,id:q.id});
  }
 }
 s.attackHit=function(){
  const a=s.attack,p=s.p;
  // Let the original hit resolve against still-intact cover. The next hit can pass through.
  const result=base.attackHit();
  if(!a||s.attack!==a||s.dead||s.won||s.finale||s.vehicleActive||s.race?.mounted)return result;
  const spec=attacks[a.kind];if(!spec)return result;
  let struck=impact.get(a);
  if(!struck){struck=new Set();impact.set(a,struck);}
  const [radius,damage,cone]=spec;
  const spin=a.spin||a.bladeSpin||cone===-1;
  for(const q of sync()){
   if(q.hp<=0||struck.has(q.id)||p.y>q.y+q.height+.85||p.y+1.6<q.y)continue;
   const dx=q.x-p.x,dz=q.z-p.z,len=Math.hypot(dx,dz);
   if(len>radius+(spin?.65:.35)||(!spin&&(dx*Math.sin(p.yaw)+dz*Math.cos(p.yaw))/Math.max(.01,len)<cone))continue;
   if(blocked(p,q,s.geo.walls.filter(w=>w!==q.collider)))continue;
   struck.add(q.id);hit(q,damage,p);
  }
  return result;
 };
 s.update=function(...args){
  const result=base.update(...args);
  if(!s.dead&&!s.won&&!s.finale&&!s.vehicleActive&&!s.race?.mounted){
   const p=s.p;
   for(const q of sync()){
    if(q.hp||q.claimed||Math.abs(q.y-p.y)>1.2||dist(q,p)>1.12)continue;
    q.claimed=true;memory.set(q.id,{hp:0,claimed:true});changed=true;
    s.crystals+=2;p.energy=Math.min(100,p.energy+12);
    s.emit('notice',{text:globalThis.window?.AndrikI18n?.locale==='en'?'Salvage · +2 crystals · +12 energy':'Обломки · +2 кристалла · +12 энергии'});
   }
  }
  return result;
 };
 return {s,theme,sync,takeDirty(){const d=changed;changed=false;return d;}};
}

export function createDestructionView(system){
 const {s,theme}=system, root=new T.Group();
 root.name='Breakable environment';
 const box=new T.BoxGeometry(1,1,1),shard=new T.TetrahedronGeometry(.63),gem=new T.OctahedronGeometry(.29);
 const surface=new T.MeshStandardMaterial({color:theme.color,roughness:theme.kind==='glass'?.24:.74,metalness:['glass','metal'].includes(theme.kind)?.56:.16});
 const edge=new T.MeshStandardMaterial({color:theme.accent,roughness:.55,metalness:.18,emissive:theme.accent,emissiveIntensity:.23});
 const seam=new T.MeshStandardMaterial({color:0x17121c,roughness:.88});
 const loot=new T.MeshStandardMaterial({color:0x52e6f4,emissive:0x35d5eb,emissiveIntensity:1.05,roughness:.23,metalness:.25});
 const objects=new Map(), fragments=[];
 let built=null,lastParent=null;
 const piece=(parent,g,m,x,y,z,w=1,h=1,d=1)=>{
  const o=new T.Mesh(g,m);o.position.set(x,y,z);o.scale.set(w,h,d);parent.add(o);return o;
 };
 function build(q){
  const whole=new T.Group(),damage=new T.Group();whole.position.set(q.x,q.y,q.z);whole.name='Fracture-'+q.id;
  const long=['wood','metal'].includes(theme.kind);
  const nx=theme.kind==='glass'?3:long?1:3,ny=theme.kind==='glass'?2:theme.kind==='wood'?5:3;
  const tw=q.w/nx,th=q.height/ny;
  for(let i=0;i<ny;i++)for(let j=0;j<nx;j++){
   const o=piece(whole,box,(i+j===2&&theme.kind==='blocks')?edge:surface,(j+.5-nx/2)*tw,(i+.5)*th,0,tw-.022,th-.026,q.d);
   o.castShadow=!touch();o.receiveShadow=true;
  }
  for(const side of [-1,1]){
   piece(whole,box,edge,0,.24,side*(q.d/2+.009),q.w*.88,.04,.034);
   const diag=piece(whole,box,edge,.10,q.height*.57,side*(q.d/2+.01),.68,.041,.027);diag.rotation.z=side*-.66;
   for(let i=0;i<3;i++){
    const line=piece(damage,box,seam,(i-1)*.19,q.height*(.64-i*.15),side*(q.d/2+.018),.35,.055,.032);
    line.rotation.z=(i%2?.83:-.69)*side;
   }
  }
  whole.add(damage);root.add(whole);
  const crystal=piece(root,gem,loot,q.x,q.y+.34,q.z);
  objects.set(q.id,{whole,damage,crystal,hp:q.hp});
 }
 function fragment(q){
  const limited=touch()||calm(),count=calm()?4:limited?8:16,cap=limited?24:56;
  while(fragments.length+count>cap){const f=fragments.shift();root.remove(f.o);}
  const force=q.impulse||{x:0,z:0},length=Math.hypot(force.x,force.z)||1;
  for(let i=0;i<count;i++){
   const angle=i*2.399963, speed=1.6+(i%5)*.51, size=.13+(i%4)*.06;
   const o=piece(root,theme.kind==='glass'?shard:box,i%5===0?edge:surface,q.x+Math.sin(angle)*q.w*.37,q.y+.22+(i%5)*q.height*.16,q.z+Math.cos(angle)*q.d*.42,size*(theme.kind==='wood'?2.8:1),size,size*.65);
   fragments.push({o,vx:Math.sin(angle)*speed+force.x/length*1.7,vy:1.5+(i%7)*.53,vz:Math.cos(angle)*speed+force.z/length*1.7,size,spin:angle,life:1.15+(i%4)*.16});
  }
 }
 return {
  update(parent,dt){
   const rows=system.sync();
   if(built!==rows||parent!==lastParent){
    root.clear();objects.clear();fragments.length=0;parent.add(root);
    for(const q of rows)build(q);
    built=rows;lastParent=parent;
   }
   for(const q of rows){
    const o=objects.get(q.id);
    if(o.hp>0&&q.hp===0)fragment(q);
    o.hp=q.hp;o.whole.visible=q.hp>0;o.damage.visible=q.hp>0&&q.hp<MAX_HP;
    o.crystal.visible=q.hp===0&&!q.claimed;
    if(o.crystal.visible){o.crystal.rotation.y+=dt*2;o.crystal.position.y=q.y+.46+.11*Math.sin(s.elapsed*4+q.x);}
   }
   for(let i=fragments.length-1;i>=0;i--){
    const f=fragments[i],p=f.o.position,oldY=p.y;
    f.life-=dt;if(f.life<=0){root.remove(f.o);fragments.splice(i,1);continue;}
    p.x+=dt*f.vx;p.z+=dt*f.vz;f.vy-=dt*12;p.y+=dt*f.vy;
    if(f.vy<0){
     let floor=-Infinity;
     for(const b of s.geo.platforms)if(!b.objectTop&&oldY>=b.h+f.size-.06&&Math.abs(p.x-b.x)<b.w/2&&Math.abs(p.z-b.z)<b.d/2)floor=Math.max(floor,b.h);
     if(p.y<floor+f.size){p.y=floor+f.size;f.vx*=.68;f.vz*=.68;f.vy=Math.abs(f.vy)*.34;}
    }
    f.o.rotation.x+=dt*(2+Math.sin(f.spin)*3);f.o.rotation.z+=dt*Math.cos(f.spin)*5;
   }
  },
  label(){
   const p=s.p;
   const q=system.sync().find(q=>q.hp>0&&dist(q,p)<4&&Math.abs(p.y-q.y)<1.7);
   if(!q||s.vehicleActive||s.race?.mounted)return '';
   return globalThis.window?.AndrikI18n?.locale==='en'?`${theme.en} · F / B to break`:`${theme.name} · F / B ломает`;
  },
  dispose(){root.removeFromParent();root.clear();fragments.length=0;objects.clear();[box,shard,gem,surface,edge,seam,loot].forEach(r=>r.dispose());}
 };
}
