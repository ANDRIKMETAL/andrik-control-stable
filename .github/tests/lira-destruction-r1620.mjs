import assert from 'node:assert/strict';
import * as T from '../../assets/vendor/three-r170.module.min.js';
import {installDestruction,createDestructionView} from '../../assets/destruction-r1620.js';
import {move,blocked} from '../../assets/portrait-core-r1295.js?v=r1472';
import {CityState} from '../../assets/city-core-r1308.js';
import {GalleryState} from '../../assets/gallery-duel-r1550.js';
import {RuinsState} from '../../assets/ruins-core-r1295.js';
import {WorldState} from '../../assets/worlds-core-r1306.js';

const make=[
 ['city',()=>new CityState()],['portrait',()=>new GalleryState()],['ruins',()=>new RuinsState()],
 ...[2,3,4,5].map(k=>[k,()=>new WorldState(k)])
];
for(const [id,factory] of make){
 const s=factory(),sys=installDestruction(s,id),view=createDestructionView(sys),environment=new T.Group();
 const q=sys.sync()[0];assert(q,`${id} must have an accessible object in its first zone`);
 const start={x:q.x,y:q.y,z:q.z-1.6},end={...start,z:q.z+.8};
 assert(s.geo.walls.includes(q.collider));
 assert(blocked(start,end,s.geo.walls));
 const p={...start};move(p,0,2.4,s.geo.walls);assert(p.z<q.z,'intact prop blocks the player');
 view.update(environment,.016);
 const render=environment.children[0],model=render.getObjectByName('Fracture-'+q.id);
 assert(model.visible);
 const strike=(kind,extra={})=>{Object.assign(s.p,start,{yaw:0});s.attack={kind,t:.4,duration:.85,...extra};s.attackHit();};
 Object.assign(s.p,start,{yaw:Math.PI});s.attack={kind:'slash',t:.4,duration:.85};s.attackHit();
 assert.equal(q.hp,60,'a hit facing away never breaks cover');
 const high={...start,y:q.y+5};Object.assign(s.p,high,{yaw:0});s.attack={kind:'slash',t:.4,duration:.85};s.attackHit();
 assert.equal(q.hp,60,'a hit on a different floor never breaks cover');
 strike('slash');const hp=q.hp;assert(hp>0&&hp<60);s.attackHit();assert.equal(q.hp,hp,'an attack window does not multiply damage');
 const partial=s.snapshot();const reopened=factory(),opened=installDestruction(reopened,id,partial.destructionR1620);
 assert.equal(opened.sync()[0].hp,hp);
 strike('slash');assert.equal(q.hp,0);assert(!s.geo.walls.includes(q.collider));assert(!blocked(start,end,s.geo.walls));
 const after={...start};move(after,0,2.4,s.geo.walls);assert(after.z>q.z,'broken cover opens passage');
 view.update(environment,.016);assert.equal(model.visible,false);assert(render.children.length>sys.sync().length*2,'break spawns actual 3D meshes');
 for(let i=0;i<200;i++)view.update(environment,.016);
 assert.equal(render.children.length,sys.sync().length*2,'fragments expire');
 const credits=s.crystals;
 Object.assign(s.p,{x:q.x,y:q.y,z:q.z,hp:100,energy:30});s.attack=null;s.update(.016,{});
 assert(q.claimed);assert.equal(s.crystals,credits+2);s.update(.016,{});assert.equal(s.crystals,credits+2);
 const saved=s.snapshot();s.load(1);s.load(0);assert.equal(sys.sync()[0].hp,0);assert(sys.sync()[0].claimed);
 s.restore(saved);assert.equal(sys.sync()[0].hp,0);assert(sys.sync()[0].claimed);
 assert(!s.geo.walls.some(b=>b.fractureR1620&&b.x===q.x&&b.z===q.z));
 view.dispose();assert.equal(environment.children.length,0);
 console.log('PASS',id,'collision, directional damage, fragments, salvage, checkpoint and reload');
}
const s=new CityState(),sys=installDestruction(s,'city');s.load(3);assert.equal(sys.sync().length,0,'race has no extra blockers');
