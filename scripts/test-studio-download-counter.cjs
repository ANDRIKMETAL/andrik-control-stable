const assert=require('node:assert/strict');
const fs=require('node:fs'),vm=require('node:vm');
const {DatabaseSync}=require('node:sqlite');
const {test}=require('node:test');
const src=fs.readFileSync(require('node:path').join(__dirname,'../_worker.js'),'utf8');
const code=src.slice(src.indexOf('const STUDIO_RELEASE_164='),src.indexOf('\nexport default {',src.indexOf('const STUDIO_RELEASE_164=')));
const db=new DatabaseSync(':memory:');
db.exec('CREATE TABLE push_state(key TEXT PRIMARY KEY, value TEXT NOT NULL, updated_at TEXT)');
const realD1={prepare(sql){return {bind(...args){return {async run(){return db.prepare(sql).run(...args)},async first(){return db.prepare(sql).get(...args)||null}}}}}};
class FixedLengthStreamMock {
  constructor(expected){let seen=0; const t=new TransformStream({transform(chunk,c){seen+=chunk.byteLength;if(seen>expected)throw new Error('overflow');c.enqueue(chunk)},flush(){if(seen!==expected)throw new Error('truncated')}});this.readable=t.readable;this.writable=t.writable;}
}
const sandbox={Object,Number,Response,Request,Headers,FixedLengthStream:FixedLengthStreamMock,getMusicBucketR314:e=>e.MUSIC_BUCKET,getPushState:(d,key)=>d.prepare('SELECT value FROM push_state WHERE key=?').bind(key).first(),json:(v,status=200)=>Response.json(v,{status,headers:{'cache-control':'no-store'}})};
vm.createContext(sandbox);vm.runInContext(code+';globalThis.f={recordStudioDownload,studioDownloadCount,studioDownload164,STUDIO_RELEASE_164,STUDIO_RELEASE_165,STUDIO_RELEASE_166}',sandbox);
const {recordStudioDownload,studioDownloadCount,studioDownload164,STUDIO_RELEASE_164,STUDIO_RELEASE_165,STUDIO_RELEASE_166}=sandbox.f;
const apk='ANDRIK-STUDIO-164-BETA.apk',zip='ANDRIK-STUDIO-164-licenses.zip',url=new URL('https://example.test/api/studio-download/164/'+apk);
function streamOf(size,truncate=0){let remainder=size-truncate;return new ReadableStream({pull(c){if(!remainder){c.close();return}let n=Math.min(remainder,65536);remainder-=n;c.enqueue(new Uint8Array(n))}})}
let bad=false,truncated=false;
const bucket={async head(k){const [_,v,f]=k.split('/'),e=(v==='166'?STUDIO_RELEASE_166:v==='165'?STUDIO_RELEASE_165:STUDIO_RELEASE_164)[f];return {size:e.size,customMetadata:{sha256:bad?'bad':e.sha}}},async get(k){const h=await this.head(k);return {...h,body:streamOf(h.size,truncated?1:0)}}};
const env={COMMENTS_DB:realD1,MUSIC_BUCKET:bucket};
const ctx=()=>({tasks:[],waitUntil(p){this.tasks.push(p)}});
const getCount=async(e=env)=>{const r=await studioDownloadCount(new Request('https://example.test/counter'),e);return {status:r.status,...await r.json()}};
async function drain(response){let size=0;for await(const chunk of response.body)size+=chunk.byteLength;return size}
test('initial count is honest zero, missing DB unavailable, read-only API',async()=>{
 assert.deepEqual(await getCount(),{status:200,ok:true,count:0,metric:'complete-apk-transfers'});
 assert.equal((await getCount({})).status,503);
 assert.equal((await studioDownloadCount(new Request('https://example.test/counter',{method:'POST'}),env)).status,405);
});
test('simultaneous increments are atomic and preserve unrelated keys',async()=>{
 db.prepare("INSERT INTO push_state VALUES ('unrelated','42',datetime('now'))").run();
 await Promise.all(Array.from({length:50},()=>recordStudioDownload(env)));
 assert.equal((await getCount()).count,50);
 assert.equal(db.prepare("SELECT value FROM push_state WHERE key='unrelated'").get().value,'42');
});
test('HEAD and license downloads do not count',async()=>{
 let c=ctx(),r=await studioDownload164(new Request(url,{method:'HEAD'}),env,url,apk,c);
 assert.equal(r.status,200);assert.equal(r.body,null);assert.equal(c.tasks.length,0);assert.equal(r.headers.get('cache-control'),'no-store');
 r=await studioDownload164(new Request(url),env,url,zip,c);
 assert.equal(await drain(r),STUDIO_RELEASE_164[zip].size);
 assert.equal((await getCount()).count,50);
});
test('full APK streamed at exact length and increments once after EOF',async()=>{
 let c=ctx(),r=await studioDownload164(new Request(url),env,url,apk,c);
 assert.equal(r.status,200);assert.equal(c.tasks.length,1);assert.equal((await getCount()).count,50);
 assert.equal(r.headers.get('content-length'),String(STUDIO_RELEASE_164[apk].size));
 assert.equal(await drain(r),STUDIO_RELEASE_164[apk].size);await Promise.all(c.tasks);
 assert.equal((await getCount()).count,51);
});
test('cancelled transfer and truncated body never increment',async()=>{
 let c=ctx(),r=await studioDownload164(new Request(url),env,url,apk,c);
 const reader=r.body.getReader();await reader.read();await reader.cancel();await Promise.all(c.tasks);assert.equal((await getCount()).count,51);
 truncated=true;c=ctx();r=await studioDownload164(new Request(url),env,url,apk,c);
 await assert.rejects(drain(r));await Promise.all(c.tasks);truncated=false;assert.equal((await getCount()).count,51);
});
test('prefetch, wrong object metadata and invalid filename excluded',async()=>{
 let c=ctx(),r=await studioDownload164(new Request(url,{headers:{'sec-purpose':'prefetch'}}),env,url,apk,c);
 await r.body.cancel();assert.equal(c.tasks.length,0);
 bad=true;r=await studioDownload164(new Request(url),env,url,apk,c);bad=false;assert.equal(r.status,503);
 r=await studioDownload164(new Request(url),env,url,'../other',c);assert.equal(r.status,404);
 assert.equal((await getCount()).count,51);
});
test('database failure cannot break full APK response',async()=>{
 const d={prepare(){throw new Error('quota')}};let c=ctx(),r=await studioDownload164(new Request(url),{...env,COMMENTS_DB:d},url,apk,c);
 assert.equal(await drain(r),STUDIO_RELEASE_164[apk].size);await Promise.all(c.tasks);assert.equal((await getCount()).count,51);
});
test('existing moderation backend recognizes studio subject and no public write counter endpoint',()=>{
 assert.match(src,/\{ slug: 'andrik-studio', title: 'ANDRIK STUDIO', group: 'general' \}/);
 assert.match(src,/initialStatus = googleAuth\?\.ok \? 'approved' : 'pending'/);
 assert.match(src,/verifyTurnstile\(cleanPlainText\(body.turnstileToken/);
});
test('all four homepages are compact and link to separate localized studio pages',()=>{
 const path=require('node:path');
 for(const lang of ['ru','uk','sk','en']){
  const prefix=lang==='ru'?'':lang+'/',home=fs.readFileSync(path.join(__dirname,'..',prefix,'index.html'),'utf8'),studio=fs.readFileSync(path.join(__dirname,'..',prefix,'studio.html'),'utf8');
  assert.ok(home.includes('href="/'+prefix+'studio.html" data-studio-page'));
  assert.ok(home.includes('data-studio-download-count'));
  assert.ok(!home.includes('data-comments-form'));assert.ok(!home.includes('studio-shot'));
  assert.ok(home.includes('id="radio"'));assert.ok(home.includes('id="discography"'));assert.ok(home.includes('id="game"'));
  assert.ok(studio.includes('name="song" value="andrik-studio"'));assert.ok(studio.includes('data-comments-form'));
  assert.ok(studio.includes('method="post" action="/api/comments"'));assert.ok(studio.includes('data-turnstile-wrap'));
  assert.ok(studio.includes('comments-auth-v52.js'));assert.ok(studio.includes('/'+prefix+'comments.html?song=andrik-studio#page-top'));
  assert.ok(studio.includes('ANDRIK-STUDIO-166-BETA.apk?count=studio-166-compat'));assert.ok(studio.includes('data-studio-download-count'));
  assert.ok(studio.includes('Android 11+'));assert.ok(studio.includes('ANDRIK-STUDIO-165-BETA.apk'));assert.ok(studio.includes('ANDRIK-STUDIO-164-BETA.apk'));
  assert.match(studio,/<details class="studio-changelog" id="studio-changelog">\s*<summary>/);assert.ok(studio.includes('<h3>166 BETA · 1.2</h3>'));assert.ok(!home.includes('studio-changelog'));
 }
});

test('both releases share the counter; 165 reads the exact new R2 key and older version remains available',async()=>{
 const name='ANDRIK-STUDIO-165-BETA.apk',u=new URL('https://example.test/api/studio-download/165/'+name);
 const old=(await getCount()).count;let c=ctx(),r=await studioDownload164(new Request(u),env,u,name,c,'165');
 assert.equal(r.status,200);assert.equal(r.headers.get('x-andrik-sha256'),STUDIO_RELEASE_165[name].sha);
 assert.equal(await drain(r),STUDIO_RELEASE_165[name].size);await Promise.all(c.tasks);
 assert.equal((await getCount()).count,old+1);
 c=ctx();r=await studioDownload164(new Request(url,{method:'HEAD'}),env,url,apk,c);
 assert.equal(r.status,200);assert.equal(c.tasks.length,0);
 r=await studioDownload164(new Request(u),env,u,apk,c,'165');assert.equal(r.status,404);
});

test('166 also shares the aggregate, without counting HEAD or prefetch',async()=>{
 const name='ANDRIK-STUDIO-166-BETA.apk',u=new URL('https://example.test/api/studio-download/166/'+name);
 const old=(await getCount()).count;let c=ctx(),r=await studioDownload164(new Request(u,{method:'HEAD'}),env,u,name,c,'166');
 assert.equal(r.status,200);assert.equal(c.tasks.length,0);
 r=await studioDownload164(new Request(u,{headers:{purpose:'prefetch'}}),env,u,name,c,'166');await r.body.cancel();assert.equal(c.tasks.length,0);
 assert.equal((await getCount()).count,old);
 r=await studioDownload164(new Request(u),env,u,name,c,'166');
 assert.equal(r.headers.get('x-andrik-sha256'),STUDIO_RELEASE_166[name].sha);assert.equal(await drain(r),STUDIO_RELEASE_166[name].size);await Promise.all(c.tasks);
 assert.equal((await getCount()).count,old+1);
});
