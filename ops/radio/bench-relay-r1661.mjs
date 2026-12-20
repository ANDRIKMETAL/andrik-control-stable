// Compare the real 1080p relay through local Linux pipes. No network.
// node ops/radio/bench-relay-r1661.mjs /path/to/old-server.mjs 750 [fixture.mkv audio.s16]
// Optional fixture: 750 frames of 1080p25 and 30s of stereo PCM at 44.1 kHz.
// It adds a decoder and the production master encoder, writing TS to a hash.
import assert from 'node:assert/strict';
import {spawn} from 'node:child_process';
import {readFileSync,openSync,closeSync,statSync} from 'node:fs';
import {once} from 'node:events';
import {createHash} from 'node:crypto';
import {performance, PerformanceObserver} from 'node:perf_hooks';
const src=readFileSync(process.argv[2]||new URL('./server.mjs',import.meta.url),'utf8');
const frames=Number(process.argv[3]||500);
const fixture=process.argv[4];
const pcm=fixture?process.argv[5]:null;
const size=1920*1080*3/2;
assert(Number.isInteger(frames)&&frames>0&&frames<=5000);
const first=src.indexOf('function detachVideoFrameRelayR816(');
const end=src.indexOf('function stopMasterAudioGapBridgeR824(',first);
assert(first>0&&end>first);
const master={lastFrame:null};
const state={};
const {attach,detach}=new Function('publisher','state','VIDEO_FRAME_BYTES_R816',
    'const VIDEO_FPS=25,normalVideoOwnerGenerationR1160E=0,stopping=false;'+
    'function armMp3CinematicReleaseTargetR1148D(){} function diagRecordR802(){}'+
    src.slice(first,end)+';return {attach:attachVideoFrameRelayR816,detach:detachVideoFrameRelayR816}')(
  {__r1085AudioMaster:master},state,size);
let gcCount=0,gcMs=0;
const observer=new PerformanceObserver(entries=>{
  for(const entry of entries.getEntries()){gcCount++;gcMs+=entry.duration;}
});
observer.observe({entryTypes:['gc']});
function publisherArgs(){
  const start=src.indexOf('function h264EncoderArgsR721(');
  const end=src.indexOf('\n}',start)+2;
  const raw=src.indexOf("'-thread_queue_size',String(VIDEO_INPUT_QUEUE_PACKETS_R732),'-fflags','+genpts+discardcorrupt','-f','rawvideo'");
  const to=src.indexOf('...outputArgsR792',raw);
  assert.ok(start>0&&end>start&&raw>0&&to>raw);
  const constants=['VIDEO_FPS','VIDEO_GOP','VIDEO_BITRATE','AUDIO_BITRATE','AUDIO_SAMPLE_RATE',
    'VIDEO_INPUT_QUEUE_PACKETS_R732','AUDIO_INPUT_QUEUE_PACKETS_R732'].map(name=>{
    const line=src.split('\n').find(x=>x.startsWith('const '+name+' = '));
    assert.ok(line,name);
    return line.split(';')[0]+';';
  });
  const args=new Function([...constants,'const DIRECT_YOUTUBE_MASTER_R1335=true;',src.slice(start,end),
    'return [',src.slice(raw,to),']'].join('\n'))();
  return ['-v','error','-progress','pipe:5',...args.map(x=>x==='pipe:4'?'pipe:0':x),'-f','mpegts','-mpegts_flags','+resend_headers','pipe:1'];
}
const encoder=fixture?publisherArgs():[];
const audioFd=fixture?openSync(pcm,'r'):null;
const srcPipe=spawn('ffmpeg',['-hide_banner','-v','error','-re',
  ...(fixture?['-threads','1','-i',fixture]:['-f','lavfi','-i','color=c=red:s=1920x1080:r=25']),
  '-map','0:v','-frames:v',String(frames),'-threads','1','-c:v','rawvideo','-pix_fmt','yuv420p','-f','rawvideo','pipe:1'],
  {stdio:['ignore','pipe','inherit']});
const dst=fixture?spawn('ffmpeg',encoder,{stdio:['pipe','pipe','inherit',audioFd,'ignore','pipe']}):
  spawn('wc',['-c'],{stdio:['pipe','pipe','inherit']});
let length='',progress='',submitted=0,audio=0;
const hash=createHash('sha256');
if(fixture){
  dst.stdout.on('data',x=>hash.update(x));
  dst.stdio[5].on('data',x=>progress+=x);
  // Independent PCM input: demux probing must not stall video during startup.
  closeSync(audioFd);
  audio=statSync(pcm).size;
  assert.equal(audio,frames*44100*4/25);
}else dst.stdout.on('data',x=>length+=x);
const received=once(dst,'close');
const sink=dst.stdin;
const write=sink.write.bind(sink);
sink.write=buf=>{master.lastFrame=buf;submitted+=buf.length;return write(buf);};
const started=performance.now(),usage=process.cpuUsage();
const relay=attach(srcPipe,sink,'normal-visual');
const [code]=await once(srcPipe,'close');
assert.equal(code,0);
while(relay.waitingDrain)await once(sink,'drain');
sink.end();
assert.equal((await received)[0],0);
const cpu=process.cpuUsage(usage),wall=performance.now()-started;
observer.disconnect();
const final=detach(srcPipe);
assert.deepEqual(final,{frames,dropped:0});
assert.equal(submitted,size*frames);
if(fixture){
  assert.equal(audio,frames*44100*4/25);
  assert.equal(Number([...progress.matchAll(/^frame=(\d+)/gm)].at(-1)?.[1]),frames);
}else assert.equal(Number(length),submitted);
const ms=(cpu.user+cpu.system)/1000;
console.log(JSON.stringify({version:src.includes('R1661-CONTINUITY')?'r1661':'base',frames,bytes:submitted,
  ...(fixture?{audio,encodedSha256:hash.digest('hex')}:{}),
  cpuMs:ms,wallMs:Math.round(wall),corePct:+(100*ms/wall).toFixed(2),gcCount,gcMs:+gcMs.toFixed(2),
  maxRssMiB:+(process.resourceUsage().maxRSS/1024).toFixed(1)}));
