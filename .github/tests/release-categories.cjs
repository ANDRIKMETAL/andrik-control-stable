const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');

const src = fs.readFileSync('_worker.js','utf8').replace('export default {','const worker={');
const singleKey = 'singles/tishina_vnutri.mp3';
const albumKey = 'albums/vne-imen/05-tishina-vnutri.mp3';
const control = '/api/control/music/category';
const makeTrack = (key,title,uploaded,track) => ({
  key, size: 1024, uploaded: new Date(uploaded), customMetadata: {title,track}
});

function fixture(){
  const route = new Function(src + `
    coversArchiveIndexR1176=async()=>({
      size:1234, uploaded:new Date('2026-03-01'), tracks:[
        {track:1,title:'Кавер',uncompressedSize:1024},
        {track:2,title:'Кавер 2',uncompressedSize:2048}
      ]
    });
    return routeApi;
  `)();
  const objects = [
    makeTrack(singleKey,'Тишина внутри','2026-11-12T03:10:12.290Z'),
    makeTrack('singles/vechnost.mp3','Вечность','2026-12-13'),
    makeTrack(albumKey,'Тишина внутри','2026-12-21','5'),
    makeTrack('covers/solo.mp3','Отдельный кавер','2026-10-10')
  ];
  let stored,revision=0;
  const bucket = {
    async list({prefix}){ return {objects:objects.filter(o=>o.key.startsWith(prefix))}; },
    async head(key){ return key.endsWith('.zip') && key.startsWith('albums/vne-imen/') ? {size:2048} : null; },
    async get(key){
      assert.equal(key,'control/release-category-removals.json');
      return stored ? {etag:String(revision),json:async()=>JSON.parse(stored)} : null;
    },
    async put(key,value,{onlyIf}){
      assert.equal(key,'control/release-category-removals.json');
      if(revision ? onlyIf.etagMatches!==String(revision) : onlyIf.get('if-none-match')!=='*')return null;
      stored=value;
      return {etag:String(++revision)};
    }
  };
  const env = {MUSIC_BUCKET:bucket,ADMIN_KEY:'test'};
  async function send(path,body,headers={'x-admin-key':'test'},status=200){
    const req = new Request('https://control.andrikmetal.com'+path,{
      method:body?'POST':'GET',headers:{'content-type':'application/json',...headers},
      body:body?JSON.stringify(body):undefined
    });
    const res = await route(req,env,{});
    const data = await res.json();
    assert.equal(res.status,status,JSON.stringify(data).slice(0,200));
    return data;
  }
  return {
    send,bucket,objects,
    singles:async()=> (await send('/api/music/singles',null,{})).tracks,
    album:async()=> (await send('/api/music/albums/status',null,{})).albums.find(a=>a.slug==='vne-imen'),
    covers:async()=> (await send('/api/music/covers-archive',null,{})).tracks,
    category:async slug=> (await send(control+'?category='+slug)).tracks,
    save:async (category,{key,version},hidden,status)=>send(control,{category,key,version,hidden},undefined,status)
  };
}

test('removing a single leaves its album version and ZIP intact, and can be undone',async()=>{
  const {category,singles,album,save} = fixture();
  const song=(await category('singles')).find(t=>t.key===singleKey);
  assert.equal(song.hidden,true);
  assert.equal((await singles()).some(t=>t.key===singleKey),false);
  const a=await album();
  assert.equal(a.tracks[0].key,albumKey);
  assert.equal(a.zip.exists,true);
  await save('singles',song,false);
  assert((await singles()).some(t=>t.key===singleKey));
  const track=(await category('vne-imen'))[0];
  await save('vne-imen',track,true);
  const empty=await album();
  assert.equal(empty.trackCount,0);
  assert.equal(empty.removedTrackCount,1);
  assert.equal(empty.totalBytes,0);
  assert.deepEqual(empty.zip,a.zip);
  assert((await singles()).some(t=>t.key===singleKey));
  await save('vne-imen',track,false);
  assert.deepEqual(await album(),a);
});
test('auth, same origin, valid category, exact membership and version required',async()=>{
  const {category,send,save,objects,singles}=fixture();
  const song=(await category('singles')).find(t=>t.key===singleKey);
  const edit={...song,category:'singles',hidden:false};
  await send(control+'?category=singles',null,{},401);
  await send(control,edit,{},401);
  await send(control,edit,{'x-admin-key':'test',origin:'https://example.org'},403);
  await send(control,edit,{'x-admin-key':'test','content-type':'text/plain'},415);
  await send(control,{...edit,hidden:'false'},undefined,400);
  await save('__proto__',song,false,400);
  await save('covers',song,false,409);
  await save('vne-imen',song,false,409);
  objects[0].uploaded=new Date('2026-12-22');
  await save('singles',song,true,409);
  assert((await singles()).some(t=>t.key===singleKey));
});
test('cover archive track numbers remain stable, separate cover MP3s also toggle',async()=>{
  const {category,covers,save,singles}=fixture();
  const tracks=await category('covers');
  assert.equal(tracks.length,3);
  const first=tracks.find(t=>t.track==='1');
  await save('covers',first,true);
  assert.deepEqual((await covers()).map(x=>x.track),[2]);
  const loose=tracks.find(t=>t.key==='covers/solo.mp3');
  await save('covers',loose,true);
  assert(!(await singles()).some(t=>t.key===loose.key));
  await save('covers',first,false);
  assert.deepEqual((await covers()).map(x=>x.track),[1,2]);
  assert(!(await singles()).some(t=>t.key===loose.key));
});
test('a concurrent edit cannot overwrite a newer category list',async()=>{
  const {category,save,bucket}=fixture();
  const song=(await category('singles')).find(t=>t.key===singleKey);
  bucket.put=async()=>null;
  await save('singles',song,false,409);
  assert((await category('singles')).find(t=>t.key===singleKey).hidden);
});
