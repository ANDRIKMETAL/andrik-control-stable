const test=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const vm=require('node:vm');
const source=fs.readFileSync('assets/radio-clip-sync-r1638.js','utf8');
const wait=()=>new Promise(resolve=>setImmediate(resolve));
async function harness(){
 const elements=new Map(),commands=[];
 const q=id=>{if(!elements.has(id))elements.set(id,{textContent:'',value:'',querySelectorAll:()=>[]});return elements.get(id);};
 const el=id=>q(id+'R1638');
 let refresh, lastSeen;
 const state={online:true,agent:{get lastSeen(){return lastSeen;},status:{clipSyncControlR1638:true,publisher:true,transportHealthy:true,
   runtimeMetricsR1160K:{musicClipR1480:{supported:true,maxMs:2000,advanceMs:830}}}}};
 el('clipSyncMsg').textContent='Ожидаю данные VPS.';
 const fetch=async (url, opts)=>{
  if(opts.method==='POST')commands.push(JSON.parse(opts.body));
  return {ok:true,json:async()=>opts.method==='POST'?{ok:true,command:{id:'new'}}:{ok:true,...state}};
 };
 vm.runInNewContext(source,{fetch,document:{getElementById:q},AbortSignal,window:{},setInterval:fn=>{refresh=fn;}});
 await wait();
 return {el,state,phase:state.agent.status.runtimeMetricsR1160K.musicClipR1480,commands,
   fresh:()=>{lastSeen=new Date(Date.now()+1000).toISOString();},refresh};
}
test('reset proposes 1330, explicit Apply transmits a number, fresh matching telemetry confirms',async()=>{
 const h=await harness();
 assert.equal(h.el('clipSyncNumber').value,'830');
 h.el('clipSyncReset').onclick();
 assert.equal(h.el('clipSyncNumber').value,'1330');assert.equal(h.commands.length,0);
 await h.el('clipSyncApply').onclick();
 assert.deepEqual(h.commands,[{action:'clip-sync-r1638',advanceMs:1330}]);
 h.state.result={id:'unrelated',ok:false};
 await h.refresh();
 assert.match(h.el('clipSyncMsg').textContent,/Ожидаю подтверждение/);
 h.phase.advanceMs=1330;h.fresh();await h.refresh();
 assert.match(h.el('clipSyncMsg').textContent,/VPS подтвердил 1330/);
 assert.equal(h.el('clipSyncSaved').textContent,'1330 мс');
});
test('failed write stays visibly failed and preserves selected input',async()=>{
 const h=await harness();
 h.el('clipSyncReset').onclick(); await h.el('clipSyncApply').onclick();
 h.state.result={id:'new',ok:false,output:'read-only file system'};
 await h.refresh();
 assert.match(h.el('clipSyncMsg').textContent,/read-only file system/);
 assert.equal(h.el('clipSyncSaved').textContent,'830 мс');
 assert.equal(h.el('clipSyncNumber').value,'1330');
 assert.equal(h.el('clipSyncApply').disabled,false);
});
