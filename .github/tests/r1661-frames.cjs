// Real relay code with smaller frames for exhaustive split/ownership checks.
const {test}=require('node:test');
const assert=require('node:assert/strict');
const {readFileSync}=require('node:fs');
const {EventEmitter}=require('node:events');
const {Readable,Writable}=require('node:stream');
const {once}=require('node:events');
const src=readFileSync(require.resolve('../../ops/radio/server.mjs'),'utf8');
const frames=src.slice(src.indexOf('function detachVideoFrameRelayR816('),
  src.indexOf('function stopMasterAudioGapBridgeR824('));
function fixture(size=257){
  const master={lastFrame:null};
  const factory=new Function('publisher','VIDEO_FRAME_BYTES_R816',[
    'const VIDEO_FPS=25,stopping=false,state={},normalVideoOwnerGenerationR1160E=0;',
    'function armMp3CinematicReleaseTargetR1148D(){} function diagRecordR802(){}',
    frames,
    'return {attach:attachVideoFrameRelayR816,detach:detachVideoFrameRelayR816,writer:rawFrameWriterR1661};'
  ].join('\n'));
  return {master,...factory({__r1085AudioMaster:master},size)};
}
test('fragmented 1080p-style pipe: all chunk boundaries, backpressure and partial EOF',async()=>{
  for(const size of [257,4096]){
    const {master,attach,detach}=fixture(size);
    const input=Buffer.alloc(401*size+19);
    for(let i=0;i<input.length;i++)input[i]=(i*157+(i>>>5))%251;
    const chunks=[];
    for(let i=0;i<input.length;){
      const len=(i*17+83)%(3*size)+1;
      chunks.push(input.subarray(i,i+len));
      i+=len;
    }
    const child={stdout:Readable.from(chunks),exitCode:null,signalCode:null};
    const output=[],buffers=new Set();
    const sink=new Writable({highWaterMark:1,write(buf,_,done){
      assert.equal(buf.length,size);
      master.lastFrame=buf;buffers.add(buf);
      setImmediate(()=>{output.push(Buffer.from(buf));done();});
    }});
    const end=once(child.stdout,'end');
    const relay=attach(child,sink,'normal-visual');
    await end;
    while(relay.waitingDrain)await once(sink,'drain');
    assert.deepEqual(detach(child),{frames:401,dropped:19});
    assert.deepEqual(Buffer.concat(output),input.subarray(0,401*size));
    assert.deepEqual(master.lastFrame,input.subarray(400*size,401*size));
    assert.equal(sink.listenerCount('drain'),0);
    assert.ok(buffers.size<=3,'steady-state reuse, not a new backing store per frame');
  }
});
test('a queued frame, a held frame and an outstanding write cannot be reused',()=>{
  const {master,writer}=fixture(12);
  const sink={writableNeedDrain:false,writableLength:0,write(buf){
    master.lastFrame=buf;
    return !this.writableNeedDrain;
  }};
  const w=writer(sink,master);
  function frame(n){
    const src=Buffer.alloc(16,n);
    assert.equal(w.append(src,3,0,4),null);
    return w.append(src,1,4,8);
  }
  const a=frame(1),b=frame(2),c=frame(3);
  assert.equal(w.write(a),true);
  sink.writableNeedDrain=true;sink.writableLength=24;
  assert.equal(w.write(b),false);
  w.drained();
  const d=frame(4);
  assert.notEqual(d,a);
  sink.writableNeedDrain=false;
  w.drained();
  const e=frame(5);
  assert.notEqual(e,a);
  assert.deepEqual(a,Buffer.alloc(12,1));
  assert.deepEqual(b,Buffer.alloc(12,2));
  sink.writableLength=0;
  w.drained();
  const f=frame(6);
  assert.equal(f,a);
  assert.deepEqual(master.lastFrame,Buffer.alloc(12,2));
  assert.deepEqual(c,Buffer.alloc(12,3));
  assert.deepEqual(d,Buffer.alloc(12,4));
  assert.deepEqual(e,Buffer.alloc(12,5));
  // A station lock keeps outputting BLACK even when a new frame is submitted.
  sink.write=()=>true;
  assert.equal(w.write(c),true);
  assert.notEqual(frame(7),master.lastFrame);
  assert.deepEqual(master.lastFrame,Buffer.alloc(12,2));
});
test('relay changes preserve foreign frames and detach removes pending drain',()=>{
  const {attach,detach,master}=fixture(8);
  const source=Object.assign(new EventEmitter(),{resume(){},pause(){}});
  const old=master.lastFrame=Buffer.alloc(8,90);
  const sink=Object.assign(new EventEmitter(),{writableLength:8,writableNeedDrain:true,write(b){
    master.lastFrame=b;
    return false;
  }});
  const child={stdout:source,signalCode:null,exitCode:null};
  attach(child,sink,'normal-visual');
  source.emit('data',Buffer.alloc(13,1));
  assert.equal(sink.listenerCount('drain'),1);
  assert.deepEqual(detach(child),{frames:1,dropped:5});
  assert.equal(sink.listenerCount('drain'),0);
  assert.equal(source.listenerCount('data'),0);
  sink.emit('drain');
  assert.deepEqual(master.lastFrame,Buffer.alloc(8,1));
  assert.deepEqual(old,Buffer.alloc(8,90));
});
