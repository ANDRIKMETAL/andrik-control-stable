const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const src=fs.readFileSync(require.resolve('../../_worker.js'),'utf8');
const serve=new Function('radioAgentAuthorizedR627','getMusicBucketR314',
  src.slice(src.indexOf('async function radioAwakening('),src.indexOf('async function awakeningDelivery('))+
  'return radioAwakening;')((req)=>req.allowed,env=>env.bucket);
test('Only authorized DELETE removes the exact pinned film and nothing else',async()=>{
  const target={key:'temporary-exports/movie.bin',size:3525139545,etag:'verified',customMetadata:{sha256:'62dd063d5ee3a32d5ea747e8db5c9fe282e4e2b71f670bf3d32737668d69a5e1'}};
  const other={...target,key:'temporary-exports/other.bin',customMetadata:{sha256:'other'}};
  const items=new Map([[target.key,target],[other.key,other]]);
  const bucket={list:async({prefix})=>{assert.equal(prefix,'temporary-exports/');return {objects:[...items.values()]};},head:async key=>items.get(key),delete:async key=>{assert.equal(key,target.key);items.delete(key);}};
  assert.equal((await serve({method:'DELETE'},{bucket})).status,401);
  assert.equal((await serve({allowed:true,method:'GET'},{bucket})).status,410);
  assert.equal(items.size,2);
  assert.deepEqual(await (await serve({allowed:true,method:'DELETE'},{bucket})).json(),{ok:true,deleted:1,bytes:3525139545,remaining:0});
  assert.equal(items.size,1);
  assert.deepEqual(await (await serve({allowed:true,method:'DELETE'},{bucket})).json(),{ok:true,deleted:0,bytes:0,remaining:0});
});
