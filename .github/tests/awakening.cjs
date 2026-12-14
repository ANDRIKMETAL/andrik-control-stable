const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const src=fs.readFileSync(require.resolve('../../_worker.js'),'utf8');
const serve=new Function('radioAgentAuthorizedR627','getMusicBucketR314',
  src.slice(src.indexOf('async function radioAwakening('),src.indexOf('async function awakeningDelivery('))+
  'return radioAwakening;')((req)=>req.allowed,env=>env.bucket);
test('Only the paired radio receives the exact private R2 object',async()=>{
  const target={key:'temporary-exports/movie.bin',size:3525139545,etag:'verified',
    customMetadata:{sha256:'62dd063d5ee3a32d5ea747e8db5c9fe282e4e2b71f670bf3d32737668d69a5e1'}};
  const other={...target,customMetadata:{sha256:'other'}};
  let reads=0;
  const bucket={
    list:async({cursor,prefix})=>{
      assert.equal(prefix,'temporary-exports/');
      reads++;
      return cursor?{objects:[target]}:{objects:[other],cursor:'page2',truncated:true};
    },
    get:async(key,{onlyIf})=>{
      assert.equal(key,target.key);
      assert.equal(onlyIf.etagMatches,target.etag);
      return {...target,body:'film'};
    }
  };
  assert.equal((await serve({},{bucket})).status,401);
  assert.equal(reads,0);
  const response=await serve({allowed:true},{bucket});
  assert.equal(await response.text(),'film');
  assert.equal(response.headers.get('cache-control'),'private, no-store');
  assert.equal(reads,2);
  bucket.get=async()=>other;
  assert.equal((await serve({allowed:true},{bucket})).status,409);
  bucket.list=async()=>({objects:[other]});
  assert.equal((await serve({allowed:true},{bucket})).status,404);
});
