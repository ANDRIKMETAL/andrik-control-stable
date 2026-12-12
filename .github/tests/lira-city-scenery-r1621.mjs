import assert from 'node:assert/strict';
import * as T from '../../assets/vendor/three-r170.module.min.js';
import {CityState} from '../../assets/city-core-r1308.js';
import {installCityScenery,deformCarPanels} from '../../assets/city-scenery-r1621.js';
import {attachGrowth} from '../../assets/lyra-growth-r1449.js?v=r1472';
import {attachProgressR1301} from '../../assets/lira-progress-r1301.js?v=r1472';
import {createABC} from '../../assets/abc-controls-r1308.js';

const make=(saved=null)=>attachGrowth(attachProgressR1301(new CityState(saved),saved,'city'),{saved});
const s=make(),sys=installCityScenery(s);
const abc=createABC(s);
const c=()=>{abc.down('C',100);abc.up('C',110);};
const near=(q)=>Object.assign(s.p,{x:q.x,y:0,z:q.z-q.d/2-1.0,yaw:0,vx:0,vz:0});
assert.equal(sys.sync().filter(q=>q.kind==='car').length,3);
for(const type of ['lamp','bench','car']){
 const q=sys.sync().find(o=>o.kind===type);near(q);
 s.p.yaw=Math.PI;assert.notEqual(sys.target?.id,q.id,'must face the object');
 s.p.yaw=0;assert.equal(sys.target?.id,q.id);
 const energy=s.p.energy,was=q.colliders[0].h;
 c();assert.equal(q.hits.length,1);assert.equal(s.p.energy,energy);
 for(const wall of q.colliders)assert.equal(s.geo.walls.includes(wall),type==='car');
 if(type==='car'){
  assert(q.colliders[0].h<was);c();c();assert.equal(q.hits.length,3);assert.notEqual(sys.target?.id,q.id);
  const a=new T.Mesh(new T.BoxGeometry(2,1,4,4,4,4));
  const original=a.geometry.attributes.position.array.slice();deformCarPanels([{mesh:a,original}],q.hits);
  assert(a.geometry.attributes.position.array.some((v,i)=>Math.abs(v-original[i])>.5));
 }
}
const q=sys.sync().find(o=>o.kind==='bench'&&o.side===-1&&o.z===28);
Object.assign(s.p,{x:-11,y:0,z:30,yaw:Math.PI});
assert(s.canInteract);assert.equal(q.hits.length,0);c();assert.equal(q.hits.length,0);assert(s.cityFlags.includes('key'),'quest actions have priority');
const save=s.snapshot(),next=make(save),nextSys=installCityScenery(next,save.citySceneryR1621);
assert.equal(nextSys.sync().find(q=>q.kind==='lamp').hits.length,1);
assert.equal(nextSys.sync().find(q=>q.kind==='car').hits.length,3);
next.load(3);assert.equal(nextSys.sync().length,0,'race has no extra blockers');
console.log('PASS C breaks furniture and deforms car geometry, quest priority, save/reload and race');
