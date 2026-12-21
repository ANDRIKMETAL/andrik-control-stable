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
  const seventh = [
    ["01-bezdna-eto-ty.mp3", "Бездна это ты"],
    ["02-ne-sotvori-sebe-kumira.mp3", "Не сотвори себе кумира"],
    ["03-poka-ne-prishla-mysl.mp3", "Пока не пришла мысль"],
    ["04-bezmolvnyy-svet.mp3", "Безмолвный свет"],
    ["05-tishina-vnutri.mp3", "Тишина внутри"],
    ["06-shakti-plamya-i-sut.mp3", "Шакти — Пламя и суть"],
    ["07-zhivi-seychas.mp3", "Живи сейчас"],
    ["08-zdes-i-seychas.mp3", "Здесь и сейчас"],
    ["09-ne-derzhi-nebo.mp3", "Не держи небо"],
    ["10-om-ya-okean.mp3", "ОМ (Я — ОКЕАН)"],
    ["11-nothing-to-become.mp3", "Nothing To Become"]
  ];
  for (const [file,title] of seventh) {
    const key='albums/vne-imen/'+file;
    const track=prepareTrack({key,title,album:'Вне имён',url:'https://music.andrikmetal.com/'+key},'album');
    assert.equal(radioBackgroundSlotForItemR1211(track),'vne-imen',title);
    assert.equal(radioBackgroundSlotForItemR1211({...track,album:''}),'vne-imen');
  }
  for(const key of ['singles/tishina_vnutri.mp3','covers/another.mp3','albums/extended/another.mp3']){
    assert.equal(radioBackgroundSlotForItemR1211({key,title:'Тишина внутри',album:'Вне имён'}),'extras');
  }
  assert.equal(radioBackgroundSlotForItemR1211({album:'Вне имен'}),'vne-imen');
  assert.equal(radioBackgroundSlotForItemR1211({pickerAlbum:'vne-imen'}),'vne-imen');
  assert.equal(radioBackgroundSlotForItemR1211({key:'albums/no-one-to-become/01.mp3'}),'no-one-to-become');
  assert.equal(radioBackgroundSlotForItemR1211({type:'clip',album:'Вне имён'}),'');
  assert.deepEqual(RADIO_BACKGROUND_SLOTS_R1211,[...RADIO_STUDIO_ALBUM_SLOTS_R1321,'extras']);
  assert.equal(RADIO_STUDIO_ALBUM_SLOTS_R1321.at(-1),'vne-imen');
  assert.equal(RADIO_STUDIO_COVER_URLS_R1321['vne-imen'],'https://andrikmetal.com/assets/vne-imen-cover.webp');
  assert(isAlbumLoopR1456('album-loop-r1442-vne-imen.mp4'));
  assert(isAlbumLoopR1456('album-loop-r1473-vne-imen-0123456789abcdef.mp4'));
  assert(isStudioAlbumBedR1321('studio-bed-r1321-vne-imen.mp4'));
  assert(isPreparedAlbumBedR1277('album-background-video-r1227-vne-imen.mp4'));
  console.log('Вне имён: all 11 tracks, aliases, loops, studio, and separate extras passed');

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
  for(const mix of [{mp3:2,clips:2},{mp3:1,clips:5},{mp3:10,clips:1},{mp3:1,clips:1}]){
    rotationActiveR1640=mix;tracksSinceVideo=0;clipsInBlockR1640=0;
    library=Array.from({length:37},(_,i)=>({type:'track',title:'Song '+i,url:'https://example.com/'+i+'.mp3'}));
    clipLibrary=Array.from({length:7},(_,i)=>clip(i));
    clipBagR1451=[];clipKnownIdsR1456=new Set();playedCycleSongsR1456.clear();
    recentTrackIdsR726.length=0;recentSongKeysR1451.length=0;lastSongKeyR1451='';lastClipIdentityR726='';
    queue=[];queueIndex=0;
    const tracksSeen=new Set(),clipsSeen=new Set();
    for(let i=0;i<300;i++){
      if(queueIndex>=queue.length){queue=rebalanceClipRotationR905(buildQueue());queueIndex=0;}
      sanitizeBoundaryQueueR1469();fixAdjacentSongsR1451(queue,queueIndex);
      const item=queue[queueIndex++],expected=i%(mix.mp3+mix.clips)<mix.mp3?'track':'clip';
      assert.equal(item?.type,expected,JSON.stringify(mix)+' position '+i);
      const bag=item.type==='clip'?clipsSeen:tracksSeen;
      assert(!bag.has(item.title),'Repeated '+item.title);
      bag.add(item.title);
      if(bag.size===(item.type==='clip'?7:37))bag.clear();
      if(item.type==='clip'){rememberSongR1451(item);commitPlayedClipR1456(item);}else rememberTrackR726(item);
    }
  }
  assert(validRotationMixR1640({mp3:1,clips:5}));
  assert(!validRotationMixR1640({mp3:0,clips:1}));
  assert(!validRotationMixR1640({mp3:2,clips:6}));
  assert(!validRotationMixR1640({mp3:3.5,clips:1}));
  const requested={mp3:3,clips:2};
  rotationActiveR1640={mp3:1,clips:1};tracksSinceVideo=0;clipsInBlockR1640=0;
  playedCycleSongsR1456.clear();clipBagR1451=[];clipKnownIdsR1456=new Set();
  const announced=library[3],manual={...library[4],__manualPriorityNextR1155:true};
  queue=[announced,manual];queueIndex=0;
  const readDesired=desiredRotationMixR1640;desiredRotationMixR1640=()=>requested;
  assert.equal(applyRotationAtBoundaryR1640(),true);
  assert.deepEqual(rotationActiveR1640,requested);
  assert.equal(queue[0],announced);assert.equal(queue[1],manual);
  assert.equal(applyRotationAtBoundaryR1640(),false);
  desiredRotationMixR1640=readDesired;
  console.log('R1640: 1200 additional cadence/no-repeat checks and boundary owner picks passed');
}
