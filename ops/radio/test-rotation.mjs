import {readFileSync,writeFileSync,mkdtempSync,rmSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {pathToFileURL} from 'node:url';
import assert from 'node:assert/strict';

// Exercise the real helpers without opening the listener or starting a publisher.
const dir=mkdtempSync(join(tmpdir(),'andrik-radio-'));
process.env.RADIO_CACHE_DIR=dir;
try{
  const path=join(dir,'test.mjs');
  writeFileSync(join(dir,'album-pingpong-r1479.mjs'),'export class AlbumPingPongR1479 {}');
  writeFileSync(join(dir,'visual-controls-r1442.mjs'),'export class VisualControlsR1442 {}');
  const code=readFileSync(new URL('./server.mjs',import.meta.url),'utf8').split('server.listen(PORT,')[0];
  writeFileSync(path,"import {execFileSync as execFileSyncForTest} from 'node:child_process';\n"+code+'\nexport default async function(assert){\n'+checks.toString()+'\nawait checks();}');
  await (await import(pathToFileURL(path))).default(assert);
}finally{rmSync(dir,{recursive:true,force:true});}

async function checks(){
  assert.equal(clipPrepRateR1635({cpu:65,load:3.13}),0.5);
  assert.equal(clipPrepRateR1635({cpu:45,load:1.9}),0.75);
  assert.equal(clipPrepRateR1635({cpu:75,load:3.1}),0.35);
  assert.equal(clipPrepRateR1635({cpu:null,load:1}),0.35);
  assert.equal(musicClipPressureR1634({cpu:64,load:2.51}),'');
  assert.equal(musicClipPressureR1634({cpu:80,load:1.2}),'cpu');
  assert.equal(musicClipPressureR1634({cpu:65,load:4.5}),'load');
  assert.equal(musicClipPressureR1634({cpu:null,load:2.51}),'load');
  assert.equal(musicClipPressureR1634({cpu:null,load:null}),'metrics-unavailable');
  for(const time of ['2026-12-14T07:02:00Z','2026-07-14T18:01:00Z','2026-12-14T07:45:00Z'])assert.equal(filmDue(Date.parse(time)),'');
  const clip=i=>prepareClip({title:'Video '+i,key:i+'.mp4',url:'https://example.com/'+i+'.mp4'});
  library=Array.from({length:37},(_,i)=>({type:'track',title:'Song '+i,url:'https://example.com/'+i+'.mp3'}));
  clipLibrary=Array.from({length:7},(_,i)=>clip(i));
  preparedClipReadyNowR742=()=>true;
  const seen=new Set(),videos=new Set();
  for(let i=0;i<800;i++){
    if(queueIndex>=queue.length){queue=rebalanceClipRotationR905(buildQueue());queueIndex=0;}
    sanitizeBoundaryQueueR1469();
    fixAdjacentSongsR1451(queue,queueIndex);
    const item=queue[queueIndex++];
    assert.equal(item?.type,i%4===3?'clip':'track','position '+i);
    const bag=item.type==='clip'?videos:seen;
    assert(!bag.has(item.title),item.title);
    bag.add(item.title);
    if(bag.size===(item.type==='clip'?7:37))bag.clear();
    if(item.type==='clip'){rememberSongR1451(item);commitPlayedClipR1456(item);}
    else rememberTrackR726(item);
  }
  const removed=clipLibrary.pop();
  queue=[{...removed,__manualPriorityNextR1155:true},library[0]];
  queueIndex=0;
  assert(!queueSongAllowedR1469(queue[0]));
  reconcileQueueWithLibrary();
  assert(!queue.some(x=>x.url===removed.url));
  assert(!futureQueuePlanR1469().some(x=>x.item.url===removed.url));
  clipLibrary=[];queue=rebalanceClipRotationR905(buildQueue());
  assert(queue.length&&queue.every(x=>x.type==='track'));
  console.log('Rotation (800 items), catalogue removal and disabled film passed');
}
