const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const local=path.join(__dirname,'../../radio-observability-r1236.js');
const source=fs.readFileSync(fs.existsSync(local)?local:path.join(__dirname,'../../assets/radio-observability-r1236.js'),'utf8');
const core=source.slice(source.indexOf('function diagnosticSeverityR1703'),source.indexOf('function redact('));
const {diagnosticSeverityR1703:severity,fpsSampleR1703:fps,pictureHoldR1703:hold}=new Function('const txt=v=>String(v??"").trim();'+core+';return {diagnosticSeverityR1703,fpsSampleR1703,pictureHoldR1703};')();
const queue='[in#1/s16le @ 0x123] Thread message queue blocking; consider raising the thread_queue_size option (current value: 96)';
test('Queue warning and error-change mirror are not failures',()=>{
 assert.equal(severity({event:'ffmpeg-error',line:queue,rtmps:2}),'queue-warning');
 assert.equal(severity({event:'agent-incident',snapshot:{reason:'error-change',lastFfmpegLine:queue,lastError:'',service:'active',publisher:true,transportHealthy:true}}),'queue-warning');
});
test('Actual errors and restarts are still incidents, even with a queue warning in the snapshot',()=>{
 assert.equal(severity({event:'agent-incident',snapshot:{reason:'publisher-pid-changed',lastFfmpegLine:queue}}),'incident');
 assert.equal(severity({event:'ffmpeg-error',line:queue,transportHealthy:false}),'incident');
 assert.equal(severity({event:'agent-incident',snapshot:{reason:'error-change',lastFfmpegLine:queue,lastError:'No progress'}}),'incident');
 assert.equal(severity({event:'ffmpeg-error',line:'Broken pipe'}),'incident');
 assert.equal(severity({event:'tiktok-r1305-schedule-reconcile'}),'normal');
});
test('Recent source hold is not a transport outage; old holds no longer change the badge',()=>{
 const at='2026-12-21T05:11:29.907Z';
 const event='r1400-master-video-continuity-hold';
 const runtime={continuityDiagnosticR1643:{events:{[event]:{lastAt:at,last:{gapMs:84},peakGapMs:524}}}};
 assert.equal(severity({event}),'picture-warning');
 assert.deepEqual(hold(runtime,Date.parse(at)+1000),{at:Date.parse(at),gapMs:84,peakGapMs:524});
 assert.equal(hold(runtime,Date.parse(at)+76000),null);
 assert.equal(hold({},Date.parse(at)),null);
});
test('Absent FPS is not zero; a real zero is still valid',()=>{
 const sample={publisherPid:123,at:'2026-12-21T05:11:31.540Z'};
 assert.equal(fps({...sample,inputFps:null}),null);
 assert.equal(fps({...sample,inputFps:''}),null);
 assert.equal(fps({...sample,inputFps:undefined}),null);
 assert.equal(fps({...sample,inputFps:0}).fps,0);
 assert.equal(fps({...sample,inputFps:24.83}).fps,24.83);
});
