// Offline playback through the real station/clip relay. Only the final
// publisher, catalogue, and optional network-backed asset caches are stubbed.
import assert from 'node:assert/strict';
import {execFileSync} from 'node:child_process';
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
    execFileSync('ffmpeg',['-hide_banner','-v','error','-f','lavfi','-i','testsrc2=s=1920x1080:r=25:d=8.12',
      '-f','lavfi','-i','sine=frequency=997:sample_rate=44100:duration=8.12','-c:v','libx264','-preset','ultrafast',
      '-pix_fmt','yuv420p','-threads:v','2','-g','50','-c:a','aac','-ac','2',join(dir,'test.mp4')]);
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
    console.log('PASS planned, timed, retry, manual, audio-only and empty queue');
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
    for(const item of [station,clips[0]]){
      const isStation=stationInsertR802(item);
      rotationActiveR1640.clips=isStation?2:1; // keep the input fade identical with and without prearm
      frames=audioBytes=0;
      videoHash=createHash('sha256');pcmHash=createHash('sha256');
      queue[queueIndex]=item;
      assert.equal(await playVideoClipR691(tracks[0],item,null),true,state.lastError);
      const result={type:item.sourceType,frames,audioBytes,videoHash:videoHash.digest('hex'),pcmHash:pcmHash.digest('hex'),
        recovery:!!state.lastClipGuardRecovery,normalStarts,mode:state.videoHandoffMode};
      console.log(JSON.stringify(result));
      assert.equal(frames,203);
      assert.equal(audioBytes,Math.round(8.12*AUDIO_SAMPLE_RATE)*4);
      if(baseline){
        assert.ok(result.recovery);
        assert.equal(result.normalStarts,isStation?1:2);
      }else{
        assert.equal(result.recovery,false);
        assert.equal(result.normalStarts,0);
        assert.match(result.mode,/BLACK-HOLD/);
        if(isStation){
          assert.equal(queue[queueIndex+1],clips[0]);
          assert.equal(tracksSinceVideo,3);
          assert.equal(clipBagR1451.length,3);
        }else{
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
    detachNormalVideoAtBoundaryR752();
  }
}
