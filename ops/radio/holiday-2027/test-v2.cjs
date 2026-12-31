const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const now=Date.parse('2026-12-31T12:00:00+01:00');
let cpu=55,load=2.1,marker=false,clock=now;
class MockDate extends Date {static now(){return clock}}
const state={transportHealthy:true,publisherRunning:true,current:{type:'track'},clipPrepCurrentR1634:null};
const context=vm.createContext({Buffer,Date:MockDate,Math,Number,WeakSet,existsSync:()=>marker,state,vpsPressureR1528:()=>({cpu,load}),liveMusicClipBuildR1528:false,filmPlaying:false,stationHandoffActiveR804:false,stationInsertR802:()=>false});
const f=vm.runInContext(fs.readFileSync(__dirname+'/overlay-v2.js','utf8')+'\nholidayOverlayR2027',context);
const M=()=>Buffer.alloc(1920*1080*3/2,126), base=M(),master={armed:true};
let a=M();f.apply(a,master,clock);assert.notDeepEqual(a,base);assert.equal(f.status().drawn,1);
for(let y=20;y<192;y++)assert(a.subarray(y*1920+1720,y*1920+1918).equals(base.subarray(y*1920+1720,y*1920+1918)));
base.copy(a);clock+=40;f.apply(a,master,clock);assert(!a.equals(base));assert.equal(f.status().drawn,2);
clock+=3000;cpu=90;let c=M();f.apply(c,master,clock);assert(c.equals(base));assert.equal(f.status().reason,'cpu-headroom');
clock+=3000;cpu=55;marker=true;let d=M();f.apply(d,master,clock);assert(d.equals(base));assert.equal(f.status().reason,'disabled');
clock+=3000;marker=false;state.clipPrepCurrentR1634={title:'test'};let e=M();f.apply(e,master,clock);assert(e.equals(base));assert.equal(f.status().reason,'clip-preparation');
clock+=3000;state.clipPrepCurrentR1634=null;let z=M();f.apply(z,{armed:true,transitionPassThroughR1147:true},clock);assert(z.equals(base));
f.apply(z,master,clock);assert(!z.equals(base));assert.equal(f.status().drawn,3);
clock=Date.parse('2027-01-02T00:00:00+01:00');let x=M();f.apply(x,master,clock);assert(x.equals(base));assert(!f.status().enabled);
console.log('holiday tests passed: QR, pressure, expiry, transition, duplicate, no-op');
