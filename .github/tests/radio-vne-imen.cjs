// Offline Worker integration tests. Run with node --test .github/tests/radio-vne-imen.cjs
const test = require('node:test');
const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { join } = require('node:path');
const read = file => readFileSync(join(__dirname, '../..', file));
const source = read('_worker.js').toString().replace('export default {', 'const worker = {');
const routeApi = new Function('fetch', source + '\nreturn routeApi;')(() => assert.fail('Unexpected network request'));

const slot = 'vne-imen';
const coverPath = '/assets/vne-imen-cover.webp';
const cover = read(coverPath);
const custom = read('assets/vne-imen-poster.webp');
const video = read('assets/vne-imen-loop.mp4');
const bg = '/api/control/radio-backgrounds-r1211?slot=' + slot;
const loop = '/api/control/radio-album-loops-r1442?slot=' + slot;
const imageUrl = '/api/media/radio-background-r1211?slot=' + slot;
const videoUrl = '/api/media/radio-album-loop-r1442?slot=' + slot;
const settings = '/api/control/radio-visual-settings-r1442';
const imageUpload = {method:'PUT', type:'image/webp', body:custom};
const videoUpload = {method:'PUT', type:'video/mp4', body:video};
const setting = data => ({method:'PUT', type:'application/json', body:JSON.stringify(data)});
const choose = (kind,albumSlot=slot) => setting({album:{slot:albumSlot,kind}});
const bytes = async res => Buffer.from(await res.arrayBuffer());

function fixture() {
  const files = new Map(), rows = new Map();
  let rev = 0;
  const env = {
    ADMIN_KEY: 'test',
    ASSETS: { async fetch(req) {
      const path = new URL(req.url).pathname;
      assert.ok([coverPath, '/assets/no-one-to-become-cover-r1513.webp'].includes(path));
      return new Response(req.method === 'HEAD' ? null : read(path));
    }},
    MUSIC_BUCKET: {
      async head(key) { return files.get(key)?.meta || null; },
      async get(key, {range} = {}) {
        const file = files.get(key);
        if (!file) return null;
        const body = range ? file.body.subarray(range.offset, range.offset + range.length) : file.body;
        return {...file.meta, body, json:async () => JSON.parse(body)};
      },
      async put(key, value, metadata) {
        const body = Buffer.from(value);
        const meta = {...metadata, key, size:body.length, httpEtag:'"test-' + ++rev + '"', uploaded:new Date()};
        files.set(key, {meta, body});
        return meta;
      },
      async delete(key) { files.delete(key); }
    },
    COMMENTS_DB: { prepare(sql) {
      return {bind(...args) { return {
        async all() {
          assert.match(sql, /SELECT key,value FROM push_state WHERE key IN/i);
          return {results:args.filter(k => rows.has(k)).map(key => ({key,value:rows.get(key)}))};
        },
        async run() {
          assert.match(sql, /INSERT INTO push_state/i);
          rows.set(args[0],args[1]);
        }
      }; }};
    }}
  };
  async function send(path, {method='GET', type, body, headers={}, owner=path.startsWith('/api/control/')} = {}, expected=200) {
    const h = new Headers(headers);
    if (owner) h.set('x-admin-key','test');
    if (type) h.set('content-type',type);
    const req = new Request('https://' + (owner ? 'control.' : '') + 'andrikmetal.com' + path, {method,headers:h,body});
    const res = await routeApi(req, env, {});
    assert.equal(res.status, expected, method + ' ' + path + ' returned ' + res.status);
    return res;
  }
  const json = async (...args) => (await send(...args)).json();
  return {send, json, publicSettings:() => json('/api/radio/visual-settings-r1442')};
}

test('the seventh image defaults to the album cover, accepts an override and restores the cover on delete', async () => {
  const {send,json} = fixture();
  const original = await json(bg);
  assert.equal(original.source,'album-cover');
  assert.equal(original.publicUrl,coverPath);
  assert.equal(original.key,'radio/album-backgrounds/vne-imen.img');
  assert.equal(original.size,cover.length);
  async function checkImage(expected, etag) {
    const head = await send(imageUrl, {method:'HEAD'});
    assert.equal(head.body,null);
    assert.equal(head.headers.get('x-andrik-radio-background-slot'),slot);
    assert.equal(head.headers.get('content-type'),'image/webp');
    assert.equal(head.headers.get('content-length'),String(expected.length));
    assert.equal(head.headers.get('etag'),etag);
    const res = await send(imageUrl);
    assert.equal(res.headers.get('etag'),etag);
    assert.deepEqual(await bytes(res),expected);
  }
  await checkImage(cover,original.etag);
  const uploaded = await json(bg,imageUpload);
  assert.equal(uploaded.publicUrl,imageUrl);
  assert.notEqual(uploaded.etag,original.etag);
  await checkImage(custom,uploaded.etag);
  assert.equal((await json(bg,{method:'DELETE'})).deleted,true);
  assert.deepEqual(await json(bg),original);
  await checkImage(cover,original.etag);
});

test('loop upload, explicit selection, streaming and deletion preserve custom art, other slots and ticker', async () => {
  const {send,json,publicSettings} = fixture();
  const old = url => url.replace(slot,'no-one-to-become');
  await send(old(loop),videoUpload);
  await send(settings,choose('video','no-one-to-become'));
  await send(settings,setting({albumTicker:'scroll'}));
  const before = await publicSettings();
  assert.equal(before.albums['no-one-to-become'].kind,'video');
  assert.equal(before.ticker.albumStyle,'scroll');
  assert.equal(before.albums[slot].kind,'image');
  assert.equal(before.albums[slot].video.exists,false);
  assert.ok(before.albums.extras);
  await send(bg,imageUpload);
  await send(videoUrl,{},404);
  assert.equal((await json(settings,choose('video'),409)).error,'video-not-uploaded');
  const stored = await json(loop,videoUpload);
  assert.equal(stored.url,videoUrl);
  assert.equal(stored.size,video.length);
  assert.equal((await json(loop)).etag,stored.etag);
  assert.equal((await publicSettings()).albums[slot].kind,'image');
  const active = await json(settings,choose('video'));
  assert.equal(active.applies,'next-track');
  assert.equal(active.albums[slot].kind,'video');
  assert.equal(active.albums[slot].video.etag,stored.etag);
  assert.deepEqual(await publicSettings(),active);
  const still = await json(settings,choose('image'));
  assert.equal(still.albums[slot].kind,'image');
  assert.deepEqual(still.albums[slot].video,active.albums[slot].video);
  assert.deepEqual(await json(settings,choose('video')),active);
  const head = await send(videoUrl,{method:'HEAD'});
  assert.equal(head.body,null);
  assert.equal(head.headers.get('content-length'),String(video.length));
  assert.equal(head.headers.get('content-type'),'video/mp4');
  assert.equal(head.headers.get('accept-ranges'),'bytes');
  await send(videoUrl,{headers:{'if-none-match':stored.etag}},304);
  for (const [range,start,end] of [['bytes=8-47',8,48],['bytes=-64',video.length-64,video.length]]) {
    const res = await send(videoUrl,{headers:{range}},206);
    assert.equal(res.headers.get('content-range'),`bytes ${start}-${end-1}/${video.length}`);
    assert.deepEqual(await bytes(res),video.subarray(start,end));
  }
  await send(videoUrl,{headers:{range:'bytes='+video.length+'-'}},416);
  await send(loop,{method:'DELETE'});
  await send(videoUrl,{},404);
  assert.deepEqual(await publicSettings(),before);
  assert.deepEqual(await bytes(await send(imageUrl)),custom);
  assert.deepEqual(await bytes(await send(old(imageUrl))),read('assets/no-one-to-become-cover-r1513.webp'));
  assert.deepEqual(await bytes(await send(old(videoUrl))),video);
});

test('unauthenticated uploads, selections and deletions cannot change the image or loop', async () => {
  const {send,publicSettings} = fixture();
  await send(bg,imageUpload);
  await send(loop,videoUpload);
  const before = await publicSettings();
  for (const [path,opts] of [[bg,imageUpload],[loop,videoUpload],[settings,choose('video')],[bg,{method:'DELETE'}],[loop,{method:'DELETE'}]]) {
    await send(path,{...opts,owner:false},401);
  }
  assert.deepEqual(await publicSettings(),before);
  assert.deepEqual(await bytes(await send(imageUrl)),custom);
  assert.deepEqual(await bytes(await send(videoUrl)),video);
});

test('invalid or out-of-range MP4 duration does not replace the selected video', async () => {
  const {send,json,publicSettings} = fixture();
  await send(loop,videoUpload);
  const before = await json(settings,choose('video'));
  // Change only the duration in this fixture's version-0 mvhd, keeping a valid ftyp.
  const header = video.indexOf('mvhd') + 4;
  assert.ok(header > 4 && video[header] === 0);
  const scale = video.readUInt32BE(header+12);
  for (const ticks of [0,scale-1,16*scale+1]) {
    const body = Buffer.from(video);
    body.writeUInt32BE(ticks,header+16);
    assert.equal((await json(loop,{...videoUpload,body},400)).error,'invalid-loop-duration');
  }
  assert.deepEqual(await publicSettings(),before);
  assert.deepEqual(await bytes(await send(videoUrl)),video);
});
