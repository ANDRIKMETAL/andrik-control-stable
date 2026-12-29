// Run with Node 22.13+ and no network. Use actual SQL against an in-memory D1 stand-in.
const { test } = require('node:test');
const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { join } = require('node:path');
const { DatabaseSync } = require('node:sqlite');

const source = readFileSync(join(__dirname,'../../_worker.js'),'utf8').replace('export default {','const worker = {');
const load = new Function('Date','send','fetch',source+`
ensurePushAutomationSchema=ensureSiteMetricsSchema=ensureCommentsV4Schema=ensureControlV1Schema=ensurePlatformAnalyticsSchema=async()=>{};
sendOwnerPush=send;
recordSystemLog=async()=>{};
return {maybeSendDailyOwnerSummary, getBratislavaSummaryWindow, getBratislavaCompletedSummaryWindow,
  getBratislavaSummaryWindowByKeyR271, getBratislavaClock, dailyOwnerSummarySlot,
  youtubeDutyStateR1501, recordYoutubeObservedLikeBatchR469, collectDailyOwnerSummaryFallback,
  handleControlHome, handleDailySummaryArchiveDayR442, getSiteWindowMetrics, completedYoutubeMetrics,
  recoverOneSignalRetriesR1505, setPushState, queueSummaryAtSix, classifySiteTrafficR932, buildDailyOwnerSummaryLines, parseDailySummaryMessageMetrics, sumYoutubeUnsubscriberHistoryDeltas};
`);
function setup() {
  let now=Date.parse('2026-12-14T05:00:00Z');
  class Clock extends Date {
    constructor(...args){ super(...(args.length ? args : [now])); }
    static now(){return now;}
  }
  const db=new DatabaseSync(':memory:');
  db.exec(`
    CREATE TABLE push_state(key TEXT PRIMARY KEY, value TEXT, updated_at TEXT);
    CREATE TABLE push_history(id TEXT,type TEXT,source TEXT,status TEXT,details_json TEXT,created_at TEXT,
      message TEXT,title TEXT,video_id TEXT,video_title TEXT,audience TEXT,url TEXT,onesignal_id TEXT);
    CREATE TABLE push_subscribers(status TEXT,source TEXT,city TEXT,region TEXT,country TEXT,created_at TEXT,last_seen_at TEXT);
    CREATE TABLE comments(status TEXT,created_at TEXT);
    CREATE TABLE release_history(video_id TEXT,published_at TEXT);
    CREATE TABLE platform_snapshots(platform TEXT,metrics_json TEXT,created_at TEXT);
    CREATE TABLE site_visit_events(visitor_hash TEXT,traffic_class TEXT,city TEXT,created_at TEXT,
      event_type TEXT DEFAULT 'visit',country TEXT DEFAULT 'SK',region TEXT DEFAULT '',traffic_reason TEXT DEFAULT '',
      acquisition_source TEXT DEFAULT 'direct',acquisition_medium TEXT DEFAULT '',referrer_host TEXT DEFAULT '');
    INSERT INTO site_visit_events(visitor_hash,traffic_class,city,created_at) VALUES
      ('early','human','Before','2026-12-13 04:59:59'),
      ('a','human','Bratislava','2026-12-13 05:00:00'),
      ('a','human','Bratislava','2026-12-14 04:59:59'),
      ('b','human','Ashburn','2026-12-14 04:59:59'),
      ('bot','technical','Bratislava','2026-12-13 12:00:00'),
      ('robot','TECHNICAL','Robot','2026-12-13 12:00:00'),
      ('legacy','','Ashburn','2026-12-14 02:00:00'),
      ('late','human','After','2026-12-14 05:00:00');
    INSERT INTO site_visit_events(visitor_hash,traffic_class,city,created_at,traffic_reason) VALUES
      ('mislabelled','human','Hosting','2026-12-13 12:00:00','verified-bot');
    INSERT INTO site_visit_events(visitor_hash,traffic_class,city,created_at,event_type) VALUES
      ('click','human','Only link','2026-12-13 12:00:00','youtube-open');
    INSERT INTO push_subscribers(status,source,city,region,country,created_at,last_seen_at) VALUES
      ('active','web','Push only','','SK','2026-12-13 12:00:00','2026-12-13 12:00:00');
    INSERT INTO platform_snapshots VALUES
      ('google-analytics','{"today":{"activeUsers":900,"screenPageViews":5000}}','2026-12-14 04:54:00'),
      ('youtube','{"views":900}','2026-12-13 03:00:00'),
      ('youtube','{"views":1100}','2026-12-13 05:00:00'),
      ('youtube','{"views":1131}','2026-12-14 04:59:00'),
      ('youtube','{"views":1500}','2026-12-14 05:00:00'),
      ('youtube','{"views":2000}','2026-12-14 05:02:00');
    INSERT INTO comments VALUES ('pending','2026-12-13 01:00:00'), ('pending','2026-12-13 16:00:00');
  `);
  const binding={prepare(sql) {
    const stmt=db.prepare(sql);
    let params=[];
    return {
      bind(...args) {
        params=sql.includes('?1') ? [Object.fromEntries(args.map((a,i)=>['?'+(i+1),a]))] : args;
        return this;
      },
      async first(){return stmt.get(...params)||null;},
      async all(){return {results:stmt.all(...params)};},
      async run(){return {meta:stmt.run(...params)};}
    };
  }};
  const sent=[];
  const env={COMMENTS_DB:binding,ADMIN_KEY:'test-owner'};
  const api=load(Clock,async (e,p)=>{sent.push(p);return {ok:true};},()=>{throw Error('Network disabled');});
  const request=path=>new Request('https://control.test/'+path,{headers:{'x-admin-key':env.ADMIN_KEY}});
  return {api,env,db,binding,sent,request,at:t=>{now=Date.parse(t);}};
}
test('Only the 06:00 local hour is eligible, including summer and delayed ticks',async()=>{
  const {api,env,binding,at,sent}=setup();
  for(const [date,offset] of [['2026-12-14',1],['2026-07-14',2]]) {
    for(let i=0;i<24;i++){
      at(date+'T'+String(i).padStart(2,'0')+':00:00Z');
      const duty=await api.youtubeDutyStateR1501(binding);
      assert.equal(duty.summaryDue,i+offset===6);
      if(!duty.summaryDue)assert.equal((await api.maybeSendDailyOwnerSummary(env)).skipped,true);
    }
  }
  assert.equal(sent.length,0);
});
test('Closed period and archive span exactly 24 elapsed hours across both clock changes',()=>{
  const {api,at}=setup();
  for(const key of ['2026-03-29','2026-10-25','2027-01-01']){
    at(key+'T05:07:00Z');
    const period=api.getBratislavaCompletedSummaryWindow();
    const archived=api.getBratislavaSummaryWindowByKeyR271(period.key);
    assert.deepEqual(archived,period);
    assert.equal(Date.parse(period.endAt)-Date.parse(period.startAt),86400000);
    assert.equal(api.getBratislavaClock(new Date(period.endAt)).hour,6);
    assert.equal(api.getBratislavaSummaryWindow().startAt,period.endAt);
    assert.equal(api.getBratislavaSummaryWindow(new Date(Date.parse(period.endAt)-1)).key,period.key);
  }
});
test('Concurrent triggers send one complete human-only report with bounded YouTube counters',async()=>{
  const {api,env,binding,at,sent,request,db}=setup();
  const insert=db.prepare('INSERT INTO push_history(id,type,source,status,details_json,created_at,title,onesignal_id) VALUES (?,?,?,?,?,?,?,?)');
  const add=(id,type,delta,stamp,status='sent',provider=id,title='')=>insert.run(id,type,'YouTube',status,JSON.stringify({delta}),stamp,title,provider);
  add('old','youtube-unsubscriber',-9,'2026-12-13 04:59:59');
  add('gain','youtube-subscriber-count',3,'2026-12-13 05:00:00');
  add('loss1','youtube-unsubscriber',-2,'2026-12-13 05:00:00');
  add('repeat','youtube-unsubscriber',-2,'2026-12-13 06:00:00','sent','loss1');
  add('loss2','youtube-unsubscriber',-1,'2026-12-14 04:59:59');
  add('failed','youtube-unsubscriber',-7,'2026-12-13 18:00:00','failed');
  add('next','youtube-unsubscriber',-8,'2026-12-14 05:00:00');
  for(const [i,likes] of [10,11,10,11].entries()){
    const data=await api.recordYoutubeObservedLikeBatchR469(binding,[{videoId:'video01',likes}],'2026-12-13T12:0'+i+':00Z');
    if(i===3)assert.equal(data.likes,1);
  }
  const window=api.getBratislavaCompletedSummaryWindow();
  // A pre-cutoff entry in the live cache must not mask final visits.
  const token=(window.startAt+'|'+window.endAt).replace(/[^0-9A-Za-z]+/g,'-');
  await api.setPushState(binding,'d1-cache:site-people-r1702:'+token,
    JSON.stringify({...window,users:1234,views:4567}));
  at('2026-12-14T05:06:00Z');
  await Promise.all([1,2,3].map(()=>api.maybeSendDailyOwnerSummary(env)));
  assert.equal(sent.length,1);
  const event=sent[0], {metrics,cities}=event.history.details;
  assert.equal(metrics.partial,false,event.history.details.collectionError);
  assert.match(event.title,/24 часа/);
  assert.equal(metrics.windowKey,'2026-12-13');
  assert.equal(metrics.windowStartAt,window.startAt);
  assert.equal(metrics.windowEndAt,window.endAt);
  assert.equal(metrics.youtubeViewDelta,31);
  assert.equal(metrics.youtubeLikes,1);
  assert.equal(metrics.youtubeSubscribers,3);
  assert.equal(metrics.youtubeUnsubscribers,3);
  assert.match(event.message,/🔻 3 отписки \(зафикс\.\)/u);
  assert.match(event.message,/👤 \+3 подписчика/u);
  assert.equal(metrics.siteUsers,2);
  assert.equal(metrics.siteViews,3);
  assert.equal(metrics.pendingComments,1);
  assert.deepEqual(cities.map(r=>[r.city,r.opens]),[['Bratislava',2],['Ashburn',1]]);
  assert.equal(cities[0].trafficSources[0].events,2);
  assert.equal((await api.youtubeDutyStateR1501(binding)).summaryDue,false);
  for(const stamp of ['05:30','16:00','16:55','22:59']){
    at('2026-12-14T'+stamp+':00Z');
    await api.maybeSendDailyOwnerSummary(env);
  }
  assert.equal(sent.length,1);
  const key=window.key;
  await api.setPushState(binding,'youtube-exact-day-r467:'+key,JSON.stringify({day:key,views:9999,likes:800}));
  const id=new URL(event.url).searchParams.get('summarySnapshot');
  const reports=[
    await api.handleControlHome(request('home?source=push&window='+key+'&snapshot='+id),env),
    await api.handleDailySummaryArchiveDayR442(request('archive?window='+key),env)
  ];
  for(const report of reports){
    const value=await report.json();
    assert.equal(report.status,200);
    assert.equal(value.periodHours,24);
    assert.equal(value.summary.websiteUsers,2);
    assert.equal(value.summary.websiteViews,3);
    assert.equal(value.summary.youtubeViewDelta,31);
    assert.equal(value.summary.youtubeLikes,1);
    assert.equal(value.summary.youtubeUnsubscribers,3);
    assert.deepEqual(value.cityActivity.map(row=>row.city),['Bratislava','Ashburn']);
    assert.equal(value.siteVerification.technicalViews,4);
  }
});
test('A provider success with a lost marker cannot be sent again',async()=>{
  const {api,env,db,sent}=setup();
  db.exec("INSERT INTO push_history(id,type,source,status,created_at) VALUES ('1','daily-summary','central-cron','sent','2026-12-14 05:00:00')");
  assert.equal((await api.maybeSendDailyOwnerSummary(env)).reason,'slot-already-sent');
  assert.equal(sent.length,0);
});
test('The fallback and open counters also ignore technical traffic',async()=>{
  const {api,env,binding}=setup();
  const window=api.getBratislavaCompletedSummaryWindow();
  const m=await api.collectDailyOwnerSummaryFallback(env,window,'offline');
  assert.equal(m.siteUsers,2);
  assert.equal(m.siteViews,3);
  assert.equal(m.partial,true);
  assert.equal(m.youtubeUnsubscribers,0);
  const open=await api.getSiteWindowMetrics(binding,window.startAt);
  assert.equal(open.users,3);
  assert.equal(open.views,4);
});
test('The two-minute scheduler catches 06:00 without waiting for a maintenance job',async()=>{
  const {api,env,sent}=setup();
  const promises=[];
  const ctx={waitUntil(task){promises.push(task);}};
  await api.queueSummaryAtSix(env,ctx,new Date('2026-12-14T04:58:00Z'));
  await api.queueSummaryAtSix(env,ctx,new Date('2026-12-14T05:00:00Z'));
  await api.queueSummaryAtSix(env,ctx,new Date('2026-12-14T16:00:00Z'));
  assert.equal(promises.length,1);
  await Promise.all(promises);
  assert.equal(sent.length,1);
});
test('Stale evening retries expire without a notification',async()=>{
  const {api,env,db,binding,at}=setup();
  at('2026-12-14T16:00:00Z');
  const item={payload:{idempotency_key:'test'},createdAt:Date.parse('2026-12-14T15:52:00Z'),
    history:{type:'daily-summary',source:'central-cron',details:{localDate:'2026-12-14',summarySlot:'17'}}};
  await api.setPushState(binding,'onesignal-retry-r1505:test',JSON.stringify(item));
  const result=await api.recoverOneSignalRetriesR1505({...env,ONESIGNAL_APP_ID:'offline',ONESIGNAL_APP_API_KEY:'offline'});
  assert.equal(result.attempted,0);
  assert.equal(db.prepare("SELECT COUNT(*) AS n FROM push_state WHERE key='onesignal-retry-r1505:test'").get().n,0);
});
test('Spring and autumn hourly like changes use the same elapsed time as visits',async()=>{
  const {api,binding,at}=setup();
  for(const date of ['2026-03-29','2026-10-25']){
    at(date+'T05:08:00Z');
    const window=api.getBratislavaCompletedSummaryWindow();
    const start=Date.parse(window.startAt);
    for(const [i,t] of [-180,-30,10,1400,1440].entries()){
      await api.recordYoutubeObservedLikeBatchR469(binding,[{videoId:'video01',likes:i+10}],
        new Date(start+t*60000).toISOString());
    }
    const result=await api.completedYoutubeMetrics(binding,window,null,null,{results:[]});
    assert.equal(result.likes,2);
    assert.equal(result.partial,true);
  }
});

test('Hosting signal is not a city ban and requires a low bot score',()=>{
 const {api}=setup();
 const request=(city,asOrganization,score)=>({headers:new Request('https://example.test',{headers:{'user-agent':'Mozilla/5.0 (Windows NT 10.0) Chrome/141.0'}}).headers,cf:{city,asOrganization,botManagement:{score}}});
 assert.equal(api.classifySiteTrafficR932(request('Kent','Amazon Web Services',22)).trafficReason,'hosting-bot-score');
 assert.equal(api.classifySiteTrafficR932(request('Kent','Amazon Web Services',65)).trafficClass,'human');
 assert.equal(api.classifySiteTrafficR932(request('Kent','Local ISP',22)).trafficClass,'human');
});
test('Archive recalculates website fields without overwriting the sent YouTube snapshot',async()=>{
 const {api,env,binding,request}=setup();
 const window=api.getBratislavaCompletedSummaryWindow();
 await api.setPushState(binding,'daily-owner-summary-window:'+window.key,JSON.stringify({
  windowKey:window.key,metrics:{siteUsers:54,siteViews:108,youtubeViewDelta:31,youtubeLikes:8,periodHours:24},
  cities:[{city:'Push only',visitors:54}],sentAt:window.endAt
 }));
 const report=await (await api.handleDailySummaryArchiveDayR442(request('archive?window='+window.key),env)).json();
 assert.equal(report.summary.websiteUsers,2);
 assert.equal(report.summary.websiteViews,3);
 assert.equal(report.summary.youtubeViewDelta,31);
 assert.equal(report.summary.youtubeLikes,8);
 assert.deepEqual(report.cityActivity.map(x=>x.city),['Bratislava','Ashburn']);
});

test('Recorded losses are separate from gains: zero, legacy minus, unknown and fallback',async()=>{
  const {api,env,db}=setup();
  const line=api.buildDailyOwnerSummaryLines({youtubeUnsubscribers:0});
  assert.deepEqual(line,['  YouTube:','🔻 0 отписок (зафикс.)']);
  assert.match(api.buildDailyOwnerSummaryLines({youtubeUnsubscribers:null}).join('\n'),/Отписки: нет данных/);
  assert.deepEqual(api.parseDailySummaryMessageMetrics({message:'YouTube:\n👤 +5 подписчиков\n🔻 2 отписки (зафикс.)'}),{youtubeSubscribers:5,youtubeUnsubscribers:2});
  assert.equal(api.sumYoutubeUnsubscriberHistoryDeltas([{type:'youtube-unsubscriber',title:'🔻 −4 подписчика YouTube'}]),4);
  assert.equal(api.sumYoutubeUnsubscriberHistoryDeltas([{type:'youtube-unsubscriber',title:'unknown'}]),null);
  const row=db.prepare('INSERT INTO push_history(id,type,source,status,details_json,created_at) VALUES (?,?,?,?,?,?)');
  row.run('one','youtube-unsubscriber','YouTube','sent','{"delta":-4}','2026-12-13 05:00:00');
  row.run('gain','youtube-subscriber-count','YouTube','sent','{"delta":2}','2026-12-13 06:00:00');
  const window=api.getBratislavaCompletedSummaryWindow();
  const metrics=await api.collectDailyOwnerSummaryFallback(env,window,'offline');
  assert.equal(metrics.youtubeUnsubscribers,4);
  assert.equal(metrics.youtubeSubscribers,2);
});
