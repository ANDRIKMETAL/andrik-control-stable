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
  assert.equal(filmSlot(Date.parse('2026-12-14T07:02:00Z')),'2026-12-14-08');
  assert.equal(filmSlot(Date.parse('2026-07-14T18:01:00Z')),'2026-07-14-20');
  assert.equal(filmSlot(Date.parse('2026-12-14T07:45:00Z')),'');
  const filmPath=preparedClipPathR742(clipCachePathR691(awakening));
  const args=clipPreparedFeederArgsR742(filmPath,{duration:4200,showPreview:true});
  assert.equal(args[args.indexOf('-vf')+1],'format=yuv420p');
  const graph=preparedClipFilterComplexR742('title','ticker',{stationInsert:true,duration:4200});
  assert.doesNotMatch(graph,/drawtext|drawbox|overlay/);
  // Exercise both the portrait ticker and the main video graph on real frames.
  const source=['-v','error','-f','lavfi','-i','color=blue:s=1920x1080:r=25:d=0.4'];
  const run=args=>execFileSyncForTest('ffmpeg',[...source,...args,'-frames:v','2','-f','md5','-'],{encoding:'utf8'});
  assert.equal(run(['-filter_complex',graph,'-map','[outv]']),run(['-vf','format=yuv420p']));
  const portrait=tiktokVideoFilterR1303();
  filmPlaying=true;
  ensureTikTokSafeTickerR1305();
  assert.equal(run(['-vf',portrait]),run(['-vf',portrait.replace(/drawtext=.*?,scale=/,'scale=')]));
  filmPlaying=false;
  ensureTikTokSafeTickerR1305();
  const relay={active:true,r1123:true,lastWriteNs:process.hrtime.bigint(),frames:100};
  const child={__r816VideoRelay:relay};
  const exit=new Promise(resolve=>setTimeout(()=>resolve('complete'),25));
  assert.equal(await waitForClipEnd(exit,child,5,120,awakening,false),'complete');
  assert.equal(state.lastClipExtended.frames,100);
  relay.active=false;
  await assert.rejects(waitForClipEnd(new Promise(()=>{}),child,5,120,awakening,false),/timeout/);
  const clip=i=>prepareClip({title:'Video '+i,key:i+'.mp4',url:'https://example.com/'+i+'.mp4'});
  library=Array.from({length:37},(_,i)=>({type:'track',title:'Song '+i,url:'https://example.com/'+i+'.mp3'}));
  clipLibrary=Array.from({length:7},(_,i)=>clip(i));
  preparedClipReadyNowR742=()=>true;
  const slotTime=Date.parse('2026-12-14T07:02:00Z');
  lastFilmSlot=filmDue(slotTime);
  assert.equal(lastFilmSlot,'2026-12-14-08');
  assert.equal(filmDue(slotTime),'');
  assert.equal(filmDue(slotTime+12*3600000),'2026-12-14-20');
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
  console.log('Rotation, catalogue removal, film slots and filters passed');
}
