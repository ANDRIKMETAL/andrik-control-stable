const test=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const vm=require('node:vm');
const source=fs.readFileSync('ops/radio/server.mjs','utf8');
const start=source.indexOf('function musicClipPhaseR1638(){');
const end=source.indexOf('\nconst MUSIC_CLIP_ACTIVE_PRIME_MS_R1300',start);
assert.ok(start>=0&&end>start);
const fn=source.slice(start,end);
function phase(raw){
  const ctx={MUSIC_CLIP_SYNC_FILE_R1638:'/etc/andrik-radio/clip-sync-ms',MUSIC_CLIP_AUDIO_PRIME_MS_R1135:1050,readFileSync:()=>{if(raw===null)throw Error('missing');return raw;}};
  return JSON.parse(JSON.stringify(vm.runInNewContext(fn+'\nmusicClipPhaseR1638()',ctx)));
}
test('R1639 preserves default 1330ms',()=>assert.deepEqual(phase(null),{supported:true,maxMs:2000,stepMs:10,advanceMs:1330,primeMs:670}));
test('R1639 allows 0..2000 in 10ms increments',()=>{for(let n=0;n<=2000;n+=10){const p=phase(String(n));assert.equal(p.advanceMs,n);assert.equal(p.primeMs,2000-n);}});
test('R1639 rejects invalid and out-of-range values',()=>{for(const n of ['-10','2001','2010','835','NaN','', '2.0'])assert.equal(phase(n).advanceMs,1330);});
