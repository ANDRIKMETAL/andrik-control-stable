const test=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const vm=require('node:vm');
const src=fs.readFileSync('ops/radio/server.mjs','utf8');
const start=src.indexOf('const continuityDiagR1643=new Map();'),end=src.indexOf('const stationIntegrityCacheR802',start);
assert(start>=0&&end>start);
function setup(){
 const box={};vm.createContext(box);vm.runInContext(src.slice(start,end)+';globalThis.api={continuityDiagnosticR1643,continuityDiagnosticStatusR1643}',box);
 const records=[];const record=(event,data)=>{records.push({event,data});return {};};
 const emit=(event,data,at,writer=record)=>box.api.continuityDiagnosticR1643(event,data,at,writer);
 return {emit,records,status:()=>JSON.parse(JSON.stringify(box.api.continuityDiagnosticStatusR1643()))};
}
test('short events are coalesced, all occurrences and peaks retained',()=>{
 const t=setup(),event='r1400-master-video-continuity-hold';
 for(let i=0;i<100;i++)t.emit(event,{gapMs:80+i},i*100);
 assert.equal(t.records.length,1);const s=t.status().events[event];assert.equal(s.total,100);assert.equal(s.suppressed,99);assert.equal(s.pending,99);assert.equal(s.peakGapMs,179);
 t.emit(event,{gapMs:90},15000);assert.equal(t.records.length,2);assert.equal(t.records[1].data.coalescedSincePreviousR1643,99);assert.equal(t.status().events[event].pending,0);
});
test('serious gap, hold and fills never suppressed',()=>{
 const t=setup(),e='hold';t.emit(e,{gapMs:80},1000);t.emit(e,{gapMs:250},1001);t.emit(e,{heldMs:250},1002);t.emit(e,{fills:6},1003);assert.equal(t.records.length,4);
});
test('independent counters for holds and recoveries',()=>{
 const t=setup();t.emit('hold',{gapMs:80},0);t.emit('recover',{heldMs:10},1);assert.equal(t.records.length,2);
});
test('failed write does not mark telemetry persisted',()=>{
 const t=setup();t.emit('hold',{gapMs:80},0,()=>null);assert.equal(t.status().events.hold.lastPersisted,null);t.emit('hold',{gapMs:81},1);assert.equal(t.records.length,1);assert.equal(t.status().events.hold.total,2);
});
