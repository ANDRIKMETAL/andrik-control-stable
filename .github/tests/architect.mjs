// node --test .github/tests/architect.mjs
import {test} from 'node:test';
import assert from 'node:assert/strict';
import {WorldState} from '../../assets/worlds-core-r1306.js';
import {attachGrowth} from '../../assets/lyra-growth-r1449.js';
import {blocksHint} from '../../assets/architect.js';

const game = saved => attachGrowth(new WorldState(5, saved), {saved,saveKey:'andrik-world-5-r1306',storage:null});
const save = s => JSON.parse(JSON.stringify(s.snapshot()));
function ticks(s, count, input = {}) {
 for (let i=0; i<count; i++) s.update(1/60, input);
}
function walk(s,x,z) {
 for (let i=0; i<480; i++) {
  const dx=x-s.p.x, dz=z-s.p.z, d=Math.hypot(dx,dz);
  if (d<.5) {
   ticks(s,20);
   return;
  }
  s.update(1/60,{x:dx/d,z:dz/d,run:true,facingYaw:0});
 }
 assert.fail('Could not reach '+[x,z]+' from '+[s.p.x,s.p.z]);
}
function jump(s,x,z) {
 s.action('jump');
 ticks(s,21,{z:1,run:true});
 s.action('jump');
 walk(s,x,z);
 ticks(s,45);
 assert.ok(s.p.grounded && Math.abs(s.p.z-z)<1, 'missed jump to '+z);
}

test('standing still on all three starting platforms is safe',()=>{
 const s=game();
 for (let zone=0;zone<3;zone++) {
  s.load(zone);
  ticks(s,60*30);
  assert.equal(s.p.hp,100);
  assert.equal(s.events.some(e=>e.type==='hurt'||e.type==='respawn'),false);
  assert.deepEqual(s.flags,[]);
 }
});

test('wrong notes are harmless, the bridge is solid only once played, and partial melodies resume',()=>{
 let s=game();
 assert.equal(s.throwables.nearby,null);
 walk(s,4.8,2.8);
 assert.deepEqual(s.flags,[]);
 assert.equal(s.p.hp,100);
 assert.ok(s.switches[0].bridge.gone);
 walk(s,0,5.4);
 assert.deepEqual(s.flags,[0]);
 assert.equal(s.switches[0].bridge.gone,false);
 walk(s,0,24);
 walk(s,-4.8,30.8);
 walk(s,4.8,30.8);
 assert.equal(s.blocks.step,1);
 s=game(save(s));
 assert.equal(blocksHint(s),'✓  →  ○');
 assert.equal(s.navigationObjective.symbol,2);
 walk(s,0,33.4);
 walk(s,0,52);
 walk(s,0,61.4);
 walk(s,-4.8,58.8);
 walk(s,4.8,58.8);
 assert.ok(s.exitOpen);
 assert.equal(s.crystals,12);
 assert.ok(s.switches.every(q=>!q.bridge.gone));
 walk(s,0,61.4);
 walk(s,0,76);
 assert.equal(s.events.some(e=>e.text==='Возврат на платформу'),false);
 s.action('contextC');
 assert.equal(s.zone,1);
 assert.equal(s.checkpoint,1);
});

test('an unfinished bridge has no invisible floor, falling returns to a safe spot',()=>{
 const s=game();
 walk(s,4.8,7.3);
 walk(s,0,7.3);
 assert.ok(s.switches[0].bridge.gone);
 ticks(s,22,{z:1,run:true});
 assert.ok(!s.p.grounded);
 ticks(s,45);
 assert.ok(s.p.z<8 && s.p.grounded);
 assert.ok(s.events.some(e=>e.text==='Возврат на платформу'));
 assert.equal(s.p.hp,100);
});

test('the jump route reaches the next checkpoint without fighting',()=>{
 const s=game();
 s.load(1);
 walk(s,0,5);
 walk(s,6.5,6.8);
 jump(s,6.5,12.9);
 jump(s,6.5,20.9);
 jump(s,6.5,28.9);
 jump(s,6.5,35);
 walk(s,-2,43);
 jump(s,-2,49);
 walk(s,1,51);
 jump(s,2,57);
 walk(s,2,59);
 jump(s,2,66);
 walk(s,0,69);
 assert.equal(s.p.hp,100);
 assert.equal(s.living.length,2);
 assert.deepEqual(s.flags,[0,1,3]);
 assert.ok(s.exitOpen);
 assert.equal(s.events.some(e=>e.text==='Возврат на платформу'),false);
 s.action('contextC');
 assert.equal(s.zone,2);
 assert.equal(s.checkpoint,2);
});

test('the amber branch unlocks a shard only after both guards fall',()=>{
 const s=game();
 s.load(1);
 walk(s,0,5);
 walk(s,-6.5,6);
 walk(s,-6.5,20);
 assert.deepEqual(s.flags,[0]);
 assert.equal(s.living.length,2);
 for(let i=0;i<60*20 && s.living.length;i++) {
  if(!s.attack)s.action('attack');
  ticks(s,1);
 }
 assert.equal(s.living.length,0);
 walk(s,-6.5,20);
 assert.deepEqual(s.flags,[0,2]);
 walk(s,-6.5,36);
 walk(s,-2,43);
 jump(s,-2,49);
 walk(s,1,51);
 jump(s,2,57);
 assert.ok(s.exitOpen);
});

test('a save in the air resumes at the takeoff platform',()=>{
 let s=game();
 s.load(1);
 walk(s,0,5);
 walk(s,6.5,6.8);
 jump(s,6.5,12.9);
 s.action('jump');
 ticks(s,22,{z:1,run:true});
 assert.ok(!s.p.grounded);
 s=game(save(s));
 assert.ok(s.p.grounded);
 assert.ok(Math.abs(s.p.z-12.9)<1);
 assert.equal(s.jumps,2);
});

test('a different shard order survives a reload',()=>{
 let s=game();
 s.load(1);
 for(const id of [3,0,1]) {
  const q=s.switches[id];
  Object.assign(s.p,{x:q.x,z:q.z,y:q.h});
  ticks(s,5);
 }
 assert.ok(s.exitOpen);
 s=game(save(s));
 assert.ok(s.exitOpen);
 assert.deepEqual(s.flags,[0,1,3]);
 assert.equal(s.crystals,12);
});

test('a resonator interrupts the boss only once, victory needs no remaining switches',()=>{
 let s=game();
 s.load(2);
 const e=s.living[0];
 Object.assign(s.p,{x:9,z:27});
 for(let i=0;i<240&&!e.boss1468.action;i++)ticks(s,1);
 assert.ok(e.boss1468.action);
 s.action('contextC');
 assert.equal(e.boss1468.action,null);
 assert.equal(e.worldAction,null);
 assert.equal(e.boss1468.recover,4);
 assert.deepEqual(s.flags,[0]);
 ticks(s,140);
 assert.equal(s.p.hp,100);
 assert.equal(e.boss1468.action,null);
 s=game(save(s));
 assert.ok(!s.nearby);
 assert.ok(!s.exitOpen);
 s.hit(s.living[0],1000);
 assert.ok(s.exitOpen);
 assert.ok(!s.won);
 walk(s,0,46);
 s.action('contextC');
 assert.ok(s.won);
 assert.ok(game(save(s)).won);
});

test('old saves keep chapter progress and boss health without old collisions or enemies',()=>{
 for (let zone=0;zone<3;zone++) {
  const s=game({world:5,version:1,zone,checkpoint:zone,worldLayoutR1457:1,flags:[0,1],p:{x:4,y:3,z:120,hp:84,energy:95},platforms:[{gone:true}],enemies:[{kind:'boss',x:10,z:140,hp:230,max:460}]});
  assert.equal(s.zone,zone);
  assert.equal(s.p.hp,84);
  assert.ok(s.p.z<80);
  assert.deepEqual(s.flags,[0,1]);
  assert.ok(!s.geo.platforms[0].gone);
  if(zone===0)assert.deepEqual(s.switches.map(q=>q.bridge.gone),[false,false,true]);
  if(zone===2)assert.equal(s.living[0].hp,230);
  ticks(s,10);
  assert.ok(s.p.grounded);
 }
});

test('other worlds still load, save and resume at each checkpoint',()=>{
 for(const id of [2,3,4]) {
  for(let i=0;i<3;i++) {
   const s=new WorldState(id);
   s.load(i);
   const r=new WorldState(id,save(s));
   ticks(r,2);
   assert.equal(r.zone,i);
   assert.equal(r.world,id);
   assert.equal(r.switches.length,3);
   assert.ok(r.navigationObjective && r.objective);
  }
 }
});
