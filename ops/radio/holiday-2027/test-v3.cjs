const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict'),{performance}=require('node:perf_hooks');
let clock=Date.parse('2026-12-31T12:00:00+01:00'),cpu=56,load=2.1,marker=false;
class MockDate extends Date {static now(){return clock}}
const state={transportHealthy:true,publisherRunning:true,current:{type:'track'},clipPrepCurrentR1634:null};
const context=vm.createContext({Buffer,Date:MockDate,Math,Number,existsSync:()=>marker,state,vpsPressureR1528:()=>({cpu,load}),liveMusicClipBuildR1528:false,filmPlaying:false,stationHandoffActiveR804:false,stationInsertR802:()=>false});
const f=vm.runInContext(fs.readFileSync(__dirname+'/overlay-v3.js','utf8')+'\nholidayOverlayR2027',context);
const M=()=>Buffer.alloc(1920*1080*3/2,126),base=M(),a=M(),master={armed:true,actualVideoFramesR1160K:0};
function draw(ms,frames){clock+=ms;master.actualVideoFramesR1160K+=frames;base.copy(a);f.apply(a,master,clock);return !a.equals(base)}
assert(draw(0,0));assert.equal(f.status().mode,'full');
for(let y=20;y<245;y++)assert(a.subarray(y*1920+1720,y*1920+1918).equals(base.subarray(y*1920+1720,y*1920+1918)));
assert(draw(40,1));assert.equal(f.status().drawn,2);
cpu=90;state.clipPrepCurrentR1634={title:'test'};assert(draw(2000,50));assert.equal(f.status().mode,'lite');
context.filmPlaying=true;state.current.type='clip';assert(draw(2000,50));assert.equal(f.status().mode,'lite');assert(draw(40,1));
assert(draw(2000,25));assert(!draw(2000,25));assert.equal(f.status().reason,'cadence-protection');
assert(draw(2000,50));assert.equal(f.status().mode,'lite');
let z=M();f.apply(z,{...master,transitionPassThroughR1147:true},clock);assert(z.equals(base));
marker=true;assert(!draw(2000,50));assert.equal(f.status().reason,'disabled');
marker=false;state.transportHealthy=false;assert(!draw(2000,50));assert.equal(f.status().reason,'transport');
state.transportHealthy=true;cpu=56;state.clipPrepCurrentR1634=null;assert(draw(2000,50));assert.equal(f.status().mode,'full');
const iterations=2500;let start=performance.now();for(let i=0;i<iterations;i++){clock+=40;master.actualVideoFramesR1160K++;f.apply(a,master,clock)}let full=(performance.now()-start)*1000/iterations;
cpu=91;clock+=2000;master.actualVideoFramesR1160K+=50;f.apply(a,master,clock);start=performance.now();for(let i=0;i<iterations;i++){clock+=40;master.actualVideoFramesR1160K++;f.apply(a,master,clock)}let lite=(performance.now()-start)*1000/iterations;
console.log('BENCHMARK',JSON.stringify({fullMicrosPerFrame:full,liteMicrosPerFrame:lite}));assert(full<3000&&lite<3000);
clock=Date.parse('2027-01-02T00:00:00+01:00');base.copy(a);f.apply(a,master,clock);assert(a.equals(base));assert(!f.status().enabled);
console.log('PASS: visible badge+snow on clips and prep; exact QR area; pressure adaptation; cadence fail-safe; transitions; expiry');
