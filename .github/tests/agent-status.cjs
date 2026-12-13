// Offline integration checks with Node 22.13+ and a temporary in-memory D1 stand-in.
const { test } = require('node:test');
const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { join } = require('node:path');
const { DatabaseSync } = require('node:sqlite');

const source = readFileSync(join(__dirname, '../../_worker.js'), 'utf8');
const worker = new Function('fetch', source.replace('export default {', 'const worker = {') + `
  return { ...worker, nextGuardSample, sha256HexR627, key:RADIO_REMOTE_R627.agentKey, socialSnapshotReport };
`)(async () => { throw Error('Offline test'); });

const root = 'https://control.andrikmetal.com/api/';
const social = 'control/social-snapshots';
const guard = 'control/agents/guard/status';
function fixture(failSource) {
  const db = new DatabaseSync(':memory:');
  db.exec(`CREATE TABLE platform_snapshots(platform TEXT, created_at TEXT, metrics_json TEXT);
    CREATE TABLE push_state(key TEXT PRIMARY KEY, value TEXT, updated_at TEXT);
    CREATE TABLE andrik_guard_r1531(id INTEGER PRIMARY KEY, token_hash TEXT, report_json TEXT,
                                    sampled_at INTEGER, received_at INTEGER);`);
  const binding = {
    prepare(sql) {
      let args = [];
      return {
        bind(...values) { args = values; return this; },
        async first() {
          if (failSource && args.includes(failSource)) throw Error('simulated D1 failure');
          return db.prepare(sql).get(...args);
        },
        async run() { return {meta:db.prepare(sql).run(...args)}; }
      };
    }
  };
  const env = { ADMIN_KEY:'test-admin', COMMENTS_DB:binding };
  const get = path => worker.fetch(new Request(root + path, {headers:{'x-admin-key':env.ADMIN_KEY}}), env, {});
  const insert = (key, at, json='{}') => db.prepare('INSERT INTO platform_snapshots VALUES (?,?,?)').run(key, at, json);
  return { db, env, get, insert };
}

test('Both agent reports require owner access', async () => {
  const { env } = fixture();
  for (const path of [social,guard,guard.replace('status','broadcast'),'control/agents/watch/status']) {
    const response = await worker.fetch(new Request(root + path), env, {});
    assert.equal(response.status, 401);
  }
});

test('Social handles a failed source, an invalid timestamp and stale data independently', async () => {
  const { get, insert } = fixture('instagram');
  insert('youtube', new Date().toISOString(), '{"studio":{"connected":true}}');
  insert('tiktok-production', 'not-a-date');
  insert('google-analytics', '2020-03-01 10:11:12');
  const response = await get(social);
  assert.equal(response.status, 200);
  const { platforms, issues } = await response.json();
  assert.equal(platforms.length,4);
  const reports = Object.fromEntries(platforms.map(p => [p.platform, p]));
  assert.equal(reports.youtube.problem, undefined);
  assert.equal(reports.tiktok.unavailable, true);
  assert.equal(reports.instagram.unavailable, true);
  assert.equal(reports.site.updatedAt, '2020-03-01T10:11:12.000Z');
  assert.match(reports.site.problem, /48/);
  assert.equal(issues.length, 3);
});

test('TikTok uses the newest saved snapshot and the same 48-hour rule for both checks', async () => {
  for (const key of ['tiktok-production', 'tiktok-sandbox', 'tiktok']) {
    const { env, get, insert } = fixture();
    insert('tiktok', '2021-01-01 00:00:00');
    insert(key, new Date().toISOString());
    insert('instagram', new Date().toISOString(), '{"error":"invalid_grant private-info"}');
    const data = await (await get(social)).json();
    const background = await worker.socialSnapshotReport(env.COMMENTS_DB, data.checkedAt);
    assert.deepEqual(data.platforms, background.platforms);
    assert.deepEqual(data.issues, background.issues);
    assert.equal(data.platforms.find(p=>p.platform === 'tiktok').problem, undefined);
    assert.equal(data.issues.some(i=>i.id==='social-stale-tiktok'), false);
    assert.equal(JSON.stringify(data).includes('private-info'),false);
    assert.equal(data.platforms.find(p=>p.platform==='instagram').problem, undefined);
    assert.match(data.platforms.find(p=>p.platform==='site').problem, /Сохранённых данных нет/);
  }
});

test('A failed TikTok lookup keeps the available fallback and warns only on that platform', async () => {
  const { get, insert } = fixture('tiktok-production');
  for (const key of ['youtube', 'instagram', 'tiktok-sandbox', 'google-analytics']) {
    insert(key, new Date().toISOString(), '{broken');
  }
  const data = await (await get(social)).json();
  assert.equal(data.platforms.find(p=>p.platform==='tiktok').mode,'sandbox');
  assert.deepEqual(data.issues.map(i=>i.id),['social-stale-tiktok']);
  assert.ok(data.platforms.every(p=>p.updatedAt));
});

const runtime = (pid, bytes, frames) => ({
  runtimeMetricsR1160K:{publisherPid:pid,audioBytesSubmitted:bytes,actualVideoFramesSubmitted:frames},
  rtmpsEstablishedConnectionsR792:2, rtmpsExpectedConnectionsR792:2, transportHealthy:true
});
test('Sound and video advance independently. A missing, old or reset sample cannot confirm progress', () => {
  const sample = worker.nextGuardSample;
  const first = sample(null,runtime(7,70,100),0);
  assert.equal(sample(first, runtime(7,72,100),30000).video,'stalled');
  assert.equal(sample(first, runtime(7,72,100),30000).audio,'moving');
  assert.equal(sample(first, runtime(7,70,103),30000).audio,'stalled');
  assert.equal(sample(first, runtime(7,70,103),30000).video,'moving');
  assert.equal(sample(first, runtime(7,70,100),6000).video,'unknown');
  assert.equal(sample(first, runtime(7,5,3),30000).audio,'unknown');
  assert.equal(sample(first, runtime(8,90,120),30000).audio,undefined);
  assert.equal(sample(first, runtime(7,90,120),80000).audio,undefined);
  assert.equal(sample(first, null,30000),null);
});

test('Normal radio heartbeat populates GUARD without changing commands, exposing secrets or overriding local evidence', async () => {
  const {db, env, get} = fixture();
  const now = Date.now();
  const report = {sampledAt:now,radioSignal:'not-ready',services:{'andrik-radio.service':'active'}};
  db.prepare('INSERT INTO andrik_guard_r1531 VALUES (1,?,?,?,?)').run('secret',JSON.stringify(report),now,now);
  const agent = {
    lastSeen:new Date(now-31000).toISOString(),
    tokenHash:await worker.sha256HexR627('test-agent'),
    guardSample:worker.nextGuardSample(null,runtime(5,500,700),now-31000)
  };
  db.prepare('INSERT INTO push_state VALUES (?,?,?)').run(worker.key,JSON.stringify(agent),'');
  const poll = new Request(root+'radio-agent-r627/poll',{method:'POST',
    headers:{authorization:'Bearer test-agent'},body:JSON.stringify({status:runtime(5,600,750)})});
  const result = await (await worker.fetch(poll,env,{})).json();
  assert.deepEqual(result, {ok:true,command:null,ticker:null});
  const data = await (await get(guard)).json();
  assert.equal(data.report.radioSignal,'not-ready');
  assert.equal(data.report.media.audio,'moving');
  assert.equal(data.report.media.video,'moving');
  assert.equal(data.report.media.connections,2);
  assert.ok(!JSON.stringify(data).includes(agent.tokenHash));
  agent.guardSample.at = now - 76000;
  db.prepare('UPDATE push_state SET value=? WHERE key=?').run(JSON.stringify(agent),worker.key);
  assert.equal((await (await get(guard)).json()).report.media,null);
});

test('First heartbeat uses only recent observations from the same encoder', () => {
  const now = Date.now();
  const status = {
    ...runtime(42, 44100 * 4 * 30, 25 * 30), publisher:true,
    streamProfileR814:{audio:{sampleRate:44100},video:{fps:25}}
  };
  const point = {publisherPid:42,at:new Date(now - 10000).toISOString(),
    audioSubmittedSeconds:20,videoSubmittedSeconds:20};
  const first = overrides => worker.nextGuardSample(null,{
    ...status,diagnosticsR803:{events:[{...point,...overrides}]}
  },now);
  assert.equal(first({}).audio,'moving');
  assert.equal(first({}).video,'moving');
  assert.equal(first({publisherPid:41}).audio,undefined);
  assert.equal(first({at:new Date(now-60000).toISOString()}).video,undefined);
  assert.equal(first({audioSubmittedSeconds:30}).audio,undefined);
  assert.equal(first({videoSubmittedSeconds:31}).video,undefined);
  const old = first({});
  assert.equal(worker.nextGuardSample(old,status,now+30000).audio,'stalled');
});

test('WATCH reports progress separately from actual level, and discards stale readings', async () => {
  const {db,get} = fixture();
  const now = Date.now();
  const watch = 'control/agents/watch/status';
  db.exec('CREATE TABLE andrik_watch_r1532 AS SELECT * FROM andrik_guard_r1531');
  db.prepare('INSERT INTO andrik_watch_r1532 VALUES (1,?,?,?,?)').run('secret',
    JSON.stringify({sampledAt:now,state:'on-air',audioProbe:{state:'not-configured'}}),now,now);
  const status = {...runtime(9,441000,600),publisher:true};
  const guardSample = worker.nextGuardSample(worker.nextGuardSample(null,runtime(9,500,20),now-30000),status,now);
  const read = async level => {
    status.runtimeMetricsR1160K.audioLevelR1620 = level;
    db.prepare('INSERT OR REPLACE INTO push_state VALUES (?,?,?)').run(worker.key,JSON.stringify({status,guardSample}),'');
    return (await (await get(watch)).json()).report.media;
  };
  assert.equal((await read(null)).audio,'moving');
  assert.equal((await read(null)).level,null);
  assert.equal((await read({at:now,dbfs:-96})).level.dbfs,-96);
  assert.equal((await read({at:now-60000,dbfs:-18})).level,null);
});

test('Level meter measures four seconds of actual stereo PCM without changing the mix', () => {
  const radio = readFileSync(join(__dirname,'../../ops/radio/server.mjs'),'utf8');
  const meter = new Function('AUDIO_SAMPLE_RATE',radio.slice(radio.indexOf('function observeMasterAudioR1620'),radio.indexOf('function startPublisher()')) + '\nreturn observeMasterAudioR1620;')(44100);
  const master = {};
  const frame = Buffer.alloc(44100*4);
  for (let t=0;t<3;t++) meter(master,frame,t*1000);
  assert.equal(master.audioLevel,undefined);
  meter(master,frame,3000);
  assert.deepEqual(master.audioLevel,{at:3000,dbfs:-96});
  for (let i=0;i<44100;i++) frame.writeInt16LE(Math.round(16384*Math.sin(i*2*Math.PI*440/44100)),4*i+2);
  const copy = Buffer.from(frame);
  for(let t=4;t<8;t++) meter(master,frame,t*1000);
  assert.deepEqual(frame,copy);
  assert.equal(master.audioLevel.dbfs,-12);
  meter(master,frame,15000);
  assert.equal(master.audioLevel,null);
});
