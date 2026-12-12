const assert=require('node:assert/strict');
const fs=require('node:fs'),vm=require('node:vm');
const source=fs.readFileSync(process.argv[2]||require('node:path').resolve(__dirname,'../../_worker.js'),'utf8');
const read=(a,b)=>source.slice(source.indexOf(a),source.indexOf(b,source.indexOf(a)+a.length));
const pick=vm.runInNewContext(read('function pickYoutubeLikeWorkR1617','async function loadYoutubeLikeBaselinesR1617')+';pickYoutubeLikeWorkR1617');
const sample=Array.from({length:24},(_,i)=>({videoId:String(i),likes:100}));
const baseline=new Map(sample.map(item=>['like-count:'+item.videoId,{countValue:100,lastSeenAt:'2026-12-11'}]));
assert.equal(pick(sample,baseline).length,0);
sample[23].likes++;assert.equal(pick(sample,baseline)[0].videoId,'23');
sample[9].likes++;sample[3].likes++;baseline.get('like-count:23').lastSeenAt='2026-12-01';assert.equal(pick(sample,baseline).map(x=>x.videoId).join(','),'23,3');
sample[6].likes=99;sample[7].likes=NaN;assert.ok(pick(sample,baseline).every(x=>!['6','7'].includes(x.videoId)));
const load=vm.runInNewContext(read('async function loadYoutubeLikeBaselinesR1617','async function handleFastYoutubeEngagementCoreR1495')+';loadYoutubeLikeBaselinesR1617');
(async()=>{
 let calls=0;
 const {DatabaseSync}=require('node:sqlite');const sqlite=new DatabaseSync(':memory:');
 sqlite.exec('CREATE TABLE youtube_event_seen(event_key text primary key,count_value integer,last_seen_at text)');
 const put=sqlite.prepare('INSERT INTO youtube_event_seen VALUES(?,?,?)');
 for(const [key,row] of baseline)put.run(key,row.countValue,row.lastSeenAt);
 const db={prepare(sql){calls++;return {bind(...args){return {all(){return {results:sqlite.prepare(sql).all(...args)}}}}}}};
 const rows=await load(db,sample);
 assert.equal(rows.size,24);assert.equal(calls,1);assert.equal(rows.get('like-count:23').countValue,100);
 let offsetWrites=0,broken=true;const fetchLikes=vm.runInNewContext(read('async function fetchFastYoutubeLikesR333','async function fetchYoutubeCommentSweepTargetsR953')+';fetchFastYoutubeLikesR333',{loadFastYoutubeVideoIdsR333:async()=>sample.map(x=>x.videoId),getPushState:async()=>null,setPushState:async()=>{offsetWrites++},youtubeApiJson:async()=>{if(broken)throw new Error('YouTube temporarily unavailable');return {data:{items:[]}}}});
 await assert.rejects(fetchLikes({},db),/temporarily/);assert.equal(offsetWrites,0);
 broken=false;await fetchLikes({},db);assert.equal(offsetWrites,1);
 console.log('PASS: unchanged and decreased counts; increase at end of batch; oldest-first 2-item cap; one D1 batch query; cursor unchanged on upstream error.');
})().catch(e=>{console.error(e);process.exit(1)});
if(source.includes('function unavailableYoutubeCommentTargetR1618')){
 const sandbox={
  youtubeApiJson:async (env,endpoint,{videoId})=>{
   if(videoId==='archive')throw Object.assign(new Error('The video, post, or channel identified by the <code>videoId</code> parameter cannot be found.'),{youtubeHttpStatus:404,youtubeReasons:['videoNotFound']});
   if(videoId==='quota')throw Object.assign(new Error('Quota exhausted'),{youtubeHttpStatus:403,youtubeReasons:['quotaExceeded']});
   if(videoId==='closed')throw Object.assign(new Error('Comments disabled'),{youtubeHttpStatus:403,youtubeReasons:['commentsDisabled']});
   return {data:{items:[{snippet:{topLevelComment:{id:'valid-comment',authorChannelId:'external'}}}]}};
  },parseYoutubeCommentItem:x=>x||{},fetchYoutubeThreadReplies:async()=>({items:[]}),
  uniqueYoutubeComments:x=>x,cleanPlainText:(value,max)=>String(value||'').slice(0,max)
 };
 const fetchComments=vm.runInNewContext(read('function unavailableYoutubeCommentTargetR1618','async function fetchYoutubeRecentSubscribers')+';fetchYoutubeCommentsForVideos',sandbox);
 (async()=>{
  const results=await fetchComments({},['archive','clip','quota','closed'].map(videoId=>({videoId})), 'owner');
  assert.equal(results.items.map(x=>x.id).join(','),'valid-comment');
  assert.equal(results.warnings.length,1);assert.match(results.warnings[0],/Quota/);
  assert.equal(results.unavailableTargets.map(x=>x.reason).join(','),'video-not-found,comments-disabled');
  console.log('PASS: an unavailable live video does not hide a valid clip comment; genuine quota errors remain warnings.');
 })().catch(e=>{console.error(e);process.exit(1)});
}
