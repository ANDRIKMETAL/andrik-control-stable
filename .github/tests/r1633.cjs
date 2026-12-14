const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const src=fs.readFileSync('_worker.js','utf8');
const read=(a,b)=>{const start=src.indexOf(a),end=src.indexOf(b,start+a.length);assert(start>=0&&end>start);return src.slice(start,end)};
test('R1633 healthy public health probes do not write; stale subscribers or releases still rescue',async()=>{
 const tasks=[];let claims=0,runs=0;
 let duty={summaryDue:false,switches:{},fastAge:1,subscriberAge:1,releaseAge:1};
 const health=new Function('requireDb','youtubeDutyStateR1501','claimHealthWakeupR1501','runPushAutomationRescueWithHeartbeatR924','isAndrikGuardHealthProbe','buildAndrikHealthSnapshot','json','JSON_HEADERS',
 read('async function handlePublicHealth(', 'async function handleControlObservability(')+';return handlePublicHealth')(
  ()=>({}),async()=>duty,async()=>{claims++;return true},async()=>{runs++},()=>false,async()=>({status:'ok'}),d=>d,{});
 const call=async()=>{await health({}, {COMMENTS_DB:{},CRON_SECRET:'test'}, {waitUntil:p=>tasks.push(p)});await Promise.all(tasks.splice(0))};
 await call();assert.equal(claims,0);
 duty={...duty,subscriberAge:19};await call();assert.equal(claims,1);
 duty={...duty,subscriberAge:1,releaseAge:5};await call();assert.equal(claims,2);assert.equal(runs,2);
 duty={...duty,switches:{releases:false}};await call();assert.equal(claims,2);
});
test('R1633 only changed or sufficiently spaced YouTube identity snapshots write',async()=>{
 let old={configured:true,channelId:'a',handle:'@andrikmetal',title:'ANDRIK',views:100,subscribers:10,hiddenSubscribers:false,videos:3,likesTotal:5,commentsTotal:2,trackedVideos:3,channelUrl:'https://example.com',studio:{summary:{views:1}}};
 let age=60_000,writes=0;
 const db={prepare:()=>({first:async()=>({metrics_json:JSON.stringify(old),created_at:new Date(Date.now()-age).toISOString()})})};
 const merge=new Function('ensurePlatformAnalyticsSchema','parseSnapshotMetrics','cleanPlainText','d1UtcTimestampMsR638','savePlatformSnapshot',
 read('async function mergeYoutubeIdentityIntoLatestSnapshot(', 'function mergeYoutubeStudioSafeR1026(')+';return mergeYoutubeIdentityIntoLatestSnapshot')(
 async()=>{},row=>JSON.parse(row.metrics_json),(v,n)=>String(v).slice(0,n),Date.parse,async(_db,_p,value)=>{writes++;old=value;age=0});
 await merge(db,{});assert.equal(writes,0);
 assert.equal((await merge(db,{views:101})).views,101);assert.equal(writes,0);
 age=360_000;await merge(db,{views:101});assert.equal(writes,1);
 await merge(db,{subscribers:11});assert.equal(writes,2);
 await merge(db,{subscribers:10});assert.equal(writes,3);
});
test('R1633 site retention limits old rows and does not run without claim',async()=>{
 let changes=0,queries=0;
 const trim=new Function('setPushStatePacedR1501',read('async function maybeTrimSiteVisitEventsR638(', 'async function getSiteLiveMetrics(')+';return maybeTrimSiteVisitEventsR638')(async()=>({meta:{changes}}));
 const db={prepare:sql=>{queries++;assert.match(sql,/local_date < date\('now','-35 days'\)/);assert.match(sql,/LIMIT 100/);return {run:async()=>({meta:{changes:100}})}}};
 assert.equal((await trim(db)).skipped,true);assert.equal(queries,0);
 changes=1;assert.equal((await trim(db)).changes,100);assert.equal(queries,1);
});
test('R1633 status requests share cache and manual refresh forces a new request',async()=>{
 const html=fs.readFileSync('radio-control-admin.html','utf8');
 const start=html.indexOf('<script id="r956-queue-prefetch">')+'<script id="r956-queue-prefetch">'.length;
 const end=html.indexOf('</script>',start);assert(start>32&&end>start);
 let calls=0;const window={};const storage={getItem:()=>''};
 new Function('window','localStorage','sessionStorage','fetch',html.slice(start,end))(window,storage,storage,async()=>({ok:true,json:async()=>({ok:true,serial:++calls})}));
 const [a,b]=await Promise.all([window.AndrikRadioStatusR1633(),window.AndrikRadioStatusR1633()]);assert.equal(a.serial,b.serial);assert.equal(calls,1);
 await window.AndrikRadioStatusR1633();assert.equal(calls,1);
 await window.AndrikRadioStatusR1633(true);assert.equal(calls,2);
});
