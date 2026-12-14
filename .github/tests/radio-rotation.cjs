// Run the real queue planner and its playback guards, without starting FFmpeg.
const {test} = require('node:test');
const assert = require('node:assert/strict');
const {readFileSync} = require('node:fs');
const {join} = require('node:path');
const src = readFileSync(join(__dirname,'../../ops/radio/server.mjs'),'utf8');
function slice(start, end) {
  const pos = src.indexOf(start), stop = src.indexOf(end,pos+1);
  assert(pos >= 0 && stop > pos, start);
  return src.slice(pos,stop);
}
const tracks = n => Array.from({length:n},(_,i)=>({type:'track',key:'tracks/'+i+'.mp3',title:'Song '+i}));
const videos = n => Array.from({length:n},(_,i)=>({type:'clip',key:'clips/'+i+'.mp4',title:'Video '+i,sourceType:'r2-video'}));
function simulation(library, clipLibrary) {
  return new Function('library','clipLibrary',`
    const state={},TRACK_HISTORY_LIMIT_R726=30;
    let queue=[],queueIndex=0,seed=23571;
    const Math=Object.create(globalThis.Math);
    Math.random=()=>((seed=seed*16807%2147483647)/2147483647);
    function saveRotationHistoryR1451(){}
    function readCommittedNextR769(){return null;}
    function preparedClipReadyNowR742(item){return !item.pending;}
    function normalClipQueueReadyR764(item){return !item.pending;}
    function prefetchPreparedClipR742(){}
    function firstFutureQueueIndexR1155(){return queueIndex;}
    function stationInsertR802(x){return x?.sourceType==='radio-bumper'||x?.sourceType?.startsWith('radio-special');}
    ${slice('const cleanText =',';\n')};
    ${slice('const recentTrackIdsR726','let previousTrackForPreviewR726')}
    ${slice('function shuffle(items)','function uniqueByUrl')}
    ${slice('function identityText','function saveRotationHistoryR1451')}
    ${slice('function rememberTrackR726','function writeOverlayFileR726')}
    ${slice('function rememberSongR1451','function prepareTrack(')}
    ${slice('function mixTracksAndClipsR691','function normalClipQueueReadyR764')}
    ${slice('function restoreCommittedNextR769','function cleanPreviewTitleR988')}
    ${slice('function inCatalogue(','function runCapture(')}
    ${slice('function rebalanceClipRotationR905','async function radioLoop()')}
    function build(items=buildQueue()){
      queueIndex=0;
      queue=rebalanceClipRotationR905(items);
      return queue;
    }
    function play(){
      sanitizeBoundaryQueueR1469();
      if(skipAlreadyPlayedR1456())throw Error('dropped planned song');
      fixAdjacentSongsR1451(queue,queueIndex);
      const item=queue[queueIndex++];
      if(!item)throw Error('empty queue');
      if(item.type==='clip'){rememberSongR1451(item);commitPlayedClipR1456(item);}
      else rememberTrackR726(item);
      return item;
    }
    return {build,play,state,pending:()=>clipBagR1451.slice(),
      preview:()=>futureQueuePlanR1469(6).map(x=>x.item),
      allowed:queueSongAllowedR1469};
  `)(library,clipLibrary);
}
test('many video rounds per MP3 cycle, including compositions shared with MP3',()=>{
  const video=videos(19), audio=tracks(93);
  const sim=simulation([...audio,...video.map(x=>({...x,type:'track',key:x.key+'.mp3'}))],video);
  const heard=[],sounds=[],formats=new Set();
  let last,position=0;
  for(let n=0;n<160;n++){
    const plan=sim.build(), count=plan.length;
    assert.ok(count>0);
    formats.add(plan.map(x=>x.type[0]).join(''));
    assert.equal(new Set(plan.map(x=>x.title)).size,count);
    assert.deepEqual(sim.preview(),plan.slice(0,6));
    for(let i=0;i<count;i++){
      const x=sim.play();
      assert.equal(x.type,position++%4===3?'clip':'track');
      assert.notEqual(x.title,last);
      last=x.title;
      (x.type==='clip'?heard:sounds).push(x.title);
    }
  }
  for(let i=0;i<heard.length;i+=19){
    const round=heard.slice(i,i+19);
    assert.equal(new Set(round).size,round.length);
    if(i)assert.notEqual(heard[i-1],heard[i]);
  }
  assert.ok(audio.every(x=>sounds.includes(x.title)));
  assert.ok(formats.size>1);
  assert.ok(Math.abs(heard.length*3-sounds.length)<=3,heard.length+'/'+sounds.length);
  console.log(heard.length,'clips /',sounds.length,'tracks');
});
test('pending renders do not block later rounds, retries and newly prepared clips keep their turn',()=>{
  const rows=videos(8);
  rows[2].pending=true;
  const sim=simulation(tracks(70),rows);
  for(let i=0;i<3;i++){
    const plan=sim.build();
    assert.equal(plan.filter(x=>x.type==='clip').length,7);
    assert.equal(sim.pending().length,8);
    plan.forEach(()=>sim.play());
    assert.equal(sim.pending().length,1);
  }
  rows[2].pending=false;
  assert.ok(sim.build().includes(rows[2]));
  assert.ok(sim.build().includes(rows[2]));
});
test('preserves promised first track, manual selections, station inserts and no-video fallback',()=>{
  const audio=tracks(30), video=videos(7);
  const sim=simulation(audio,video);
  sim.state.committedNextTitle=audio[0].title;
  video[0].title=audio[0].title;
  const plan=sim.build([...audio,...video]);
  assert.equal(plan[0],audio[0]);
  assert.ok(!plan.includes(video[0]));
  sim.play();
  assert.ok(!sim.allowed(audio[0]));
  assert.ok(sim.allowed({...audio[0],__manualPriorityNextR1155:true}));
  const station={type:'clip',sourceType:'radio-bumper'};
  assert.ok(sim.allowed(station));
  assert.deepEqual(sim.build([station,...video]),[station,...video]);
  assert.ok(simulation(audio,[]).build().every(x=>x.type==='track'));
});
