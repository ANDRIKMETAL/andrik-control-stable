// Offline playback through the real station/clip relay. Only the final
// publisher, catalogue, and optional network-backed asset caches are stubbed.
import assert from 'node:assert/strict';
import {spawn} from 'node:child_process';
import {once} from 'node:events';
import {mkdtempSync, writeFileSync, readFileSync, rmSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {pathToFileURL} from 'node:url';
import {Writable} from 'node:stream';

const dir=mkdtempSync(join(tmpdir(),'andrik-continuity-'));
process.env.RADIO_CACHE_DIR=dir;
const baseline=process.argv.includes('--baseline');
const real=process.argv.includes('--ffmpeg');
try {
  const script=join(dir,'fixture.mjs');
  writeFileSync(join(dir,'album-pingpong-r1479.mjs'),'export class AlbumPingPongR1479 { pause(){} resume(){} }');
  writeFileSync(join(dir,'visual-controls-r1442.mjs'),'export class VisualControlsR1442 { tickerEnabled=true }');
  const src=readFileSync(process.env.RADIO_TEST_SOURCE||new URL('./server.mjs',import.meta.url),'utf8');
  const [code,tail]=src.split('server.listen(PORT,');
  assert(tail);
  const waitChild=tail.slice(tail.indexOf('function waitChildExit('),tail.indexOf('async function shutdown('));
  writeFileSync(script, code+'\n'+waitChild+'\nexport default '+checks.toString());
  if(real){
    const generator=spawn('ffmpeg',['-hide_banner','-v','error','-f','lavfi','-i','testsrc2=s=1920x1080:r=25:d=8.12',
      '-f','lavfi','-i','sine=frequency=997:sample_rate=44100:duration=8.12','-c:v','libx264','-preset','ultrafast',
      '-pix_fmt','yuv420p','-threads:v','2','-g','50','-c:a','aac','-ac','2',join(dir,'test.mp4')],{stdio:'inherit'});
    assert.equal((await once(generator,'close'))[0],0);
  }
  await (await import(pathToFileURL(script))).default(assert,Writable,real,baseline);
}finally{
  rmSync(dir,{recursive:true,force:true});
}

async function checks(assert,Writable,real,baseline){
  const station={type:'clip',key:'radio/clips/radio-bumper-1.mp4',sourceType:'radio-bumper',title:'Station',url:'station'};
  const timed={...station,sourceType:'radio-special-60',title:'Hourly'};
  const clips=[1,2,3].map(i=>({title:'Video '+i,type:'clip',key:'clip'+i+'.mp4',url:'clip'+i,sourceType:'r2-video'}));
  const tracks=Array.from({length:15},(_,i)=>({type:'track',title:'Song '+i,url:'song'+i,key:'song'+i+'.mp3'}));
  let normalStarts=0;
  ensureNormalVideoFeederR721=async()=>{normalStarts++;return true;};
  ensureNextTrackReadyR712=async()=>true;
  normalClipQueueReadyR764=()=>true;
  preparedClipReadyNowR742=()=>CACHE_DIR+'/test.mp4';
  preparedClipValidR742=()=>true;
  prefetchPreparedClipR742=()=>{};
  readMusicClipBoundaryR1525=async()=>({duration:8.12,hasAudio:true});
  musicClipPhaseR1638=()=>({advanceMs:830,primeMs:1170});
  function reset(){
    library=tracks;
    clipLibrary=clips;
    rotationActiveR1640={mp3:3,clips:1};
    tracksSinceVideo=3;clipsInBlockR1640=0;
    clipBagR1451=clips.map(primaryIdentity);
    clipKnownIdsR1456=new Set(clipBagR1451);
    playedCycleSongsR1456.clear();
    recentSongKeysR1451.length=0;lastSongKeyR1451='';
    queue=[tracks[0],station];queueIndex=1;
    state.lastClipGuardRecovery=null;normalStarts=0;
  }
  reset();
  if(!baseline){
    const first=continueVideoQueueR1661(station);
    assert.equal(first.type,'clip');
    assert.equal(queue[queueIndex],station);
    assert.equal(queue[queueIndex+1],first);
    assert.equal(continueVideoQueueR1661(station),first,'retry does not shuffle again');
    assert.equal(tracksSinceVideo,3);
    assert.equal(clipBagR1451.length,3);
    reset();
    queueIndex=queue.length;
    const after=continueVideoQueueR1661(timed);
    assert.equal(after.type,'clip');
    assert.equal(queue[queueIndex],after,'timed insert must not consume the next song');
    reset();
    const picked={...tracks[2],__manualPriorityNextR1155:true};
    queue.push(picked);
    assert.equal(continueVideoQueueR1661(station),picked);
    assert.equal(queue.length,3);
    reset();
    clipLibrary=[];
    assert.equal(continueVideoQueueR1661(station).type,'track');
    reset();
    library=[];
    assert.equal(continueVideoQueueR1661(station),null);
    await ensureVideoSourceAfterClipR745(null);
    assert.equal(normalStarts,1);
    assert.ok(state.lastClipGuardRecovery,'real source recovery must still raise WATCH');
    reset();
    const ready=preparedClipReadyNowR742;
    preparedClipReadyNowR742=()=>null;
    queue=[clips[0]];queueIndex=0;
    const cycle=state.cycle;
    const guardCount=insertRecoveryCountR749;
    assert.equal(await playVideoClipR691(station,clips[0],null),false);
    assert.equal(insertRecoveryCountR749,guardCount+1);
    assert.ok(state.lastInsertRecoveryAt,'a broken insert must still reach WATCH');
    assert.equal(clipBagR1451.length,3,'failed media cannot consume a clip');
    assert.equal(state.cycle,cycle,'no new batch on pre-commit failure');
    assert.equal(queue[0],clips[0],'failed clip available for retry');
    assert.equal(playedCycleSongsR1456.size,0);
    preparedClipReadyNowR742=ready;
    reset();
    stopping=true;
    assert.equal(continueVideoQueueR1661(station),null);
    assert.equal(state.cycle,cycle);
    stopping=false;
    console.log('PASS planned, timed, retry, manual, audio-only, empty, missing clip and shutdown');
    // At every possible mix and phase the new successor must match the next
    // real scheduler turn, including handoffs in the middle of a clip group.
    let turns=0;
    for(let mp3=1;mp3<=10;mp3++)for(let count=1;count<=5;count++){
      for(let pos=0;pos<mp3+count;pos++){
        for(const owner of [station,timed]){
          reset();
          rotationActiveR1640={mp3,clips:count};
          tracksSinceVideo=Math.min(pos,mp3);clipsInBlockR1640=Math.max(0,pos-mp3);
          if(owner===timed)queueIndex=queue.length;
          const before=state.cycle;
          const successor=continueVideoQueueR1661(owner);
          assert.equal(successor.type,pos>=mp3?'clip':'track');
          assert.equal(state.cycle,before+1);
          if(owner===station)queueIndex++;
          sanitizeBoundaryQueueR1469();
          fixAdjacentSongsR1451(queue,queueIndex);
          assert.equal(queue[queueIndex],successor);
          assert.equal(skipAlreadyPlayedR1456(),false);
          assert.equal(clipBagR1451.length,3);
          assert.equal(playedCycleSongsR1456.size,0);
          turns++;
        }
      }
    }
    console.log('PASS',turns,'station boundaries across all 50 allowed rotations');
    reset();
  }
  if(!real)return;
  // Simulate backpressure with an asynchronous sink. The bridge's silence and
  // black frames are counted separately from each insert's output.
  const master={audioBytes:0,videoFrames:0,targetAudioLeadSec:2};
  let frames=0,audioBytes=0,videoHash,pcmHash;
  const audio=new Writable({write(buf,_,cb){
    master.audioBytes+=buf.length;
    if(!state.audioGapBridgeActive){audioBytes+=buf.length;pcmHash.update(buf);}
    cb();
  }});
  const video=new Writable({highWaterMark:65536,write(buf,_,cb){
    assert.equal(buf.length,VIDEO_FRAME_BYTES_R816);
    master.videoFrames++;master.lastFrame=buf;
    if(master.externalPacedVideoR1123&&!videoFeeder){frames++;videoHash.update(buf);}
    setImmediate(cb);
  }});
  publisher={pid:12345,exitCode:null,stdio:[null,null,null,audio,video],__r1085AudioMaster:master};
  const keepAlive=setInterval(()=>{},1000);
  try{
    for(const item of [station,clips[0],timed]){
      const isStation=stationInsertR802(item);
      rotationActiveR1640.clips=item===station?2:1; // identical fade with and without prearm
      frames=audioBytes=0;
      videoHash=createHash('sha256');pcmHash=createHash('sha256');
      if(item===timed){
        // A scheduled hourly insert plays between items, outside the queue.
        // One track has been heard, so its real successor is another MP3.
        // The mocked MP3 feeder does not advance clocks. Start this separate
        // case on an aligned audio/video boundary as after a finished MP3.
        stopMasterAudioGapBridgeR824('independent timed case');
        detachNormalVideoAtBoundaryR752();
        master.videoFrames=25*120;
        master.audioBytes=120*AUDIO_SAMPLE_RATE*4;
        state.lastClipGuardRecovery=null;
        tracksSinceVideo=1;
        clipToTrackBoundaryPendingR753=null;
        queue=[tracks[0]];queueIndex=1;
      }else queue[queueIndex]=item;
      assert.equal(await playVideoClipR691(tracks[0],item,null),true,state.lastError);
      const result={type:item.sourceType,frames,audioBytes,videoHash:videoHash.digest('hex'),pcmHash:pcmHash.digest('hex'),
        recovery:!!state.lastClipGuardRecovery,normalStarts,mode:state.videoHandoffMode};
      console.log(JSON.stringify(result));
      assert.equal(frames,203);
      assert.equal(audioBytes,Math.round(8.12*AUDIO_SAMPLE_RATE)*4);
      if(baseline){
        assert.ok(result.recovery);
        assert.equal(result.normalStarts,item===station?1:item===timed?3:2);
      }else{
        assert.equal(result.recovery,false);
        assert.equal(result.normalStarts,0);
        if(item===timed){
          assert.equal(queue[queueIndex].type,'track');
          assert.equal(tracksSinceVideo,1);
          assert.equal(clipToTrackBoundaryPendingR753.identity,primaryIdentity(queue[queueIndex]));
          assert.match(result.mode,/BLACK/);
        }else if(isStation){
          assert.match(result.mode,/VIDEO-TO-VIDEO-BLACK-HOLD/);
          assert.equal(queue[queueIndex+1],clips[0]);
          assert.equal(tracksSinceVideo,3);
          assert.equal(clipBagR1451.length,3);
        }else{
          assert.match(result.mode,/CLIP-TO-MP3-BLACK-HOLD/);
          assert.equal(tracksSinceVideo,0);
          assert(!clipBagR1451.includes(primaryIdentity(item)));
          assert.equal(queue[queueIndex+1].type,'track');
          assert.equal(clipToTrackBoundaryPendingR753.identity,primaryIdentity(queue[queueIndex+1]));
        }
      }
      queueIndex++;
      queue.length=queueIndex;
    }
  }finally{
    stopping=true;clearInterval(keepAlive);
    stopMasterAudioGapBridgeR824('test');
    await clearInsertPrearmR1069('test');
    await clearStationBlackPrearmR1145('test');
    detachNormalVideoAtBoundaryR752();
  }
}
