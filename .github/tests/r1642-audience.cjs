const test=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const vm=require('node:vm');
const source=fs.readFileSync('assets/radio-audience-r1502.js','utf8');
const cut=source.indexOf("  streamInput?.addEventListener('change'");
assert.ok(cut>0);
const nodes=new Map();
const document={getElementById(id){if(!nodes.has(id))nodes.set(id,{value:'2026-12-15',textContent:'',getBoundingClientRect:()=>({width:320})});return nodes.get(id)}};
const sandbox={document,window:{innerHeight:740},Intl,Date};
vm.runInNewContext(source.slice(0,cut)+'\nglobalThis.testApi={bucketsFor,draw,range,context,setData(v){data=v;}};\n})();',sandbox);
const {bucketsFor,draw,range,context,setData}=sandbox.testApi;
const ctx={start:Date.parse('2026-12-14T23:00:00Z'),length:1440,points:[
 {minute:25,launches:2,views:354,videoId:'a'},
 {minute:300,launches:0,views:356,videoId:'a'},
 {minute:302,launches:0,views:356,videoId:'a'},
 {minute:350,launches:null,views:null,videoId:'a'},
 {minute:400,launches:0,views:356,videoId:'a'}
]};
const span=(start,end)=>({start,end,width:end-start});
const make=()=>({innerHTML:'',getBoundingClientRect:()=>({width:320})});
test('default full day; daily delta visible, zoomed interval consistent',()=>{
 assert.equal(range(ctx).width,1440);
 assert.equal(bucketsFor(ctx,span(0,1440)).total,2);
 assert.equal(bucketsFor(ctx,span(0,1440)).peak,2);
 assert.equal(bucketsFor(ctx,span(300,660)).total,0);
 assert.equal(bucketsFor(ctx,span(300,660)).peak,0);
 assert.equal(bucketsFor(ctx,span(800,900)).total,null);
});
test('no double counting at window boundary',()=>{
 assert.equal(bucketsFor(ctx,span(0,25)).total,null);
 assert.equal(bucketsFor(ctx,span(25,60)).total,2);
});
test('3D positive bar and visible label, no NaN',()=>{
 const box=make();draw('launches',box,ctx,span(0,1440));
 assert.match(box.innerHTML,/class="r1642-bar"/);
 assert.match(box.innerHTML,/>\+2<\/text>/);
 assert.doesNotMatch(box.innerHTML,/NaN|Infinity/);
});
test('confirmed zero markers and explanation; unknown not synthetic zero',()=>{
 const box=make();draw('launches',box,ctx,span(300,660));
 assert.match(box.innerHTML,/class="r1642-zero"/);
 assert.match(box.innerHTML,/не зафиксировал/);
 assert.doesNotMatch(box.innerHTML,/class="r1642-bar"/);
 draw('launches',box,ctx,span(800,900));
 assert.match(box.innerHTML,/r1156-chart-empty/);
 assert.doesNotMatch(box.innerHTML,/r1642-zero/);
});
test('cumulative flat line, real last value, isolated sample and depth',()=>{
 const box=make();draw('views',box,ctx,span(300,660));
 assert.match(box.innerHTML,/r1642-line-depth/);
 assert.match(box.innerHTML,/class="r1642-latest"[^>]*>356<\/text>/);
 assert.match(box.innerHTML,/одинаковое значение/);
 assert.equal((box.innerHTML.match(/class="viewer-point/g)||[]).length,3);
 assert.doesNotMatch(box.innerHTML,/NaN|Infinity/);
});
test('no artificial line joining separate sessions',()=>{
 const box=make();draw('views',box,{...ctx,points:[{minute:300,views:356,videoId:'a'},{minute:301,views:1,videoId:'b'}]},span(300,360));
 assert.doesNotMatch(box.innerHTML,/r1642-line-depth/);
 assert.equal((box.innerHTML.match(/class="viewer-point/g)||[]).length,2);
});
test('HTML version busting and range labels',()=>{
 const html=fs.readFileSync('radio-youtube-admin.html','utf8');
 assert.match(html,/radio-audience-r1502\.js\?v=r1642/);
 assert.match(html,/radio-audience-r1485\.css\?v=r1642/);
 assert.match(html,/id="r1642LaunchDay"/);
});
