/* Run with Node and Playwright's Chromium (CHROMIUM_PATH may override). No external API requests. */
const test=require('node:test'),assert=require('node:assert/strict'),fs=require('node:fs');
const {chromium}=require('playwright');
const pagePath='/radio-youtube-admin.html', asset='/assets/radio-remote-control-r1704.js';
const action='loudness-new-r1098';
let browser;
test.before(async()=>{browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH||undefined,headless:true})});
test.after(async()=>{await browser?.close()});
async function pageFixture(t,mode){
 const page=await browser.newPage({viewport:{width:390,height:844},isMobile:true,hasTouch:true});
 t.after(()=>page.close());let posted=0,polls=0,stamp='',release,seen;
 const gate=new Promise(r=>release=r),sent=new Promise(r=>seen=r);
 const notice=page.locator('#loudnessNotice'),button=page.getByRole('button',{name:'ВЫРОВНЯТЬ ГРОМКОСТЬ ТРЕКОВ'});
 // Unrelated backend actions, credentials and live radio are never touched.
 await page.route('**/*',async r=>{
  const req=r.request(),url=new URL(req.url()),p=url.pathname;
  const json=(status,data)=>r.fulfill({status,contentType:'application/json',body:JSON.stringify(data)});
  if(p===pagePath||p===asset)return r.fulfill({contentType:p===asset?'application/javascript':'text/html;charset=utf-8',body:fs.readFileSync('.'+p)});
  if(p==='/api/control/radio-remote-r627/command'){
   assert.deepEqual(req.postDataJSON(),{action});assert.equal(req.method(),'POST');
   posted++;stamp=new Date().toISOString();seen();await gate;
   if(mode==='auth')return json(401,{error:'unauthorized'});
   if(mode==='busy')return json(409,{error:'command-busy'});
   return json(200,{ok:true,command:{id:'current',createdAt:stamp,state:'queued',action}});
  }
  if(p==='/api/control/radio-remote-r627/status'){
   if(mode==='offline-auth')return json(401,{error:'unauthorized'});
   const info={paired:true,online:true,agent:{version:'R1265+R1640-ROTATION',status:{service:'active',loudnessR1137:{state:'READY',valid:109,missing:19,total:128}}}};
   if(posted){
    polls++;const old=mode==='started'&&polls===1;
    info.command={id:'current',action,state:old?'running':'done'};
    info.result={id:old?'old':'current',action,finishedAt:stamp,ok:true,output:old?'MISSING=0':mode==='already'?'ALREADY RUNNING':mode==='zero'?'MISSING=0':mode==='unknown'?'status received':'MISSING=19\nSTARTED ✅ state=activating'};
    if(mode==='fail'){info.result.ok=false;info.result.output='Эфир сейчас не полностью здоров';}
   }
   return json(200,info);
  }
  if(p.startsWith('/api/'))return json(200,{});
  return r.fulfill({contentType:p.endsWith('.css')?'text/css':'application/javascript',body:''});
 });
 await page.goto('http://panel.test'+pagePath);
 await page.locator('#youtubeStreamControlR1268 summary').tap();
 if(mode!=='offline-auth'){
  await button.tap();
  // Duplicate DOM action before roundtrip is ignored.
  await sent;await button.evaluate(b=>b.click());release();
 }
 return {notice,button,n:()=>posted,polls:()=>polls,page};
}
for(const [mode,pattern] of [
 ['started','VPS подтвердил запуск'],['already','Дубликат не запущен'],['zero','Все MP3 радио уже проанализированы'],
 ['auth','Нужен вход владельца'],['busy','Сервер уже выполняет другую команду'],['unknown','запуск анализатора не подтверждён'],['fail','Эфир сейчас не полностью здоров'],['offline-auth','Нужен вход владельца']
]){
 test('mobile loudness / '+mode,async t=>{
  const h=await pageFixture(t,mode);
  if(mode==='started'){
   await h.page.getByText('Команда в очереди. Жду ответа VPS…',{exact:true}).waitFor();
   await h.page.getByText('VPS получил команду. Проверяю запуск анализатора…',{exact:true}).waitFor();
  }
  await h.notice.filter({hasText:pattern}).waitFor({timeout:11000});
  assert.equal(await h.notice.isVisible(),true);assert.equal(await h.notice.getAttribute('aria-live'),'polite');
  assert.equal(h.n(),mode==='offline-auth'?0:1);
  if(mode==='started')assert.ok(h.polls()>=2);
  if(mode==='offline-auth')assert.equal(await h.button.isDisabled(),true);
 });
}
