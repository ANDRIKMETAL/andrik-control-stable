(()=>{
const esc=v=>String(v??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const fmt=v=>{if(!v)return '—';try{return new Intl.DateTimeFormat('ru-RU',{hour:'2-digit',minute:'2-digit',second:'2-digit'}).format(new Date(v))}catch(_){return String(v)}};
const num=v=>new Intl.NumberFormat('ru-RU').format(Math.max(0,Number(v)||0));
const setText=(id,value)=>{const el=document.getElementById(id);if(el)el.textContent=value};
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
let busy=false,timer=null,tickerTimer=null,tickerSaving=false,lastServerTicker='',lastRemote=null,inventoryCatalogTimer=null;
let inventoryCatalogR1219={extended:null,officialFallback:null,singlesFallback:null,totalFallback:null,at:0};
async function api(path,opts={}){
let k='';try{k=localStorage.getItem('andrik-comments-admin-key-persistent')||sessionStorage.getItem('andrik-comments-admin-key')||''}catch(_){}
const r=await fetch(path,{...opts,credentials:'include',cache:'no-store',headers:{accept:'application/json','cache-control':'no-cache',...(k?{'x-admin-key':k}:{}),...(opts.headers||{})}});
const d=await r.json().catch(()=>({}));
if(!r.ok){const e=new Error(d.message||d.error||`HTTP ${r.status}`);e.data=d;e.status=r.status;throw e}
return d;
}
function setMsg(text,kind=''){document.querySelectorAll('[data-radio-remote-message]').forEach(el=>{const value=String(text||'').trim();el.textContent=value;el.dataset.kind=kind;el.hidden=!value||value==='Готов.'})}
function setTickerMsg(text,kind=''){document.querySelectorAll('[data-radio-ticker-message]').forEach(el=>{el.textContent=text;el.dataset.kind=kind})}
function setResult(text){document.querySelectorAll('[data-radio-result]').forEach(el=>el.textContent=String(text||'').trim()||'Последний результат появится здесь.')}
function setWatch(url=''){document.querySelectorAll('[data-radio-watch]').forEach(a=>{a.hidden=!url;if(url)a.href=url})}
function tickerTextFrom(data){return String(data?.ticker?.text ?? data?.agent?.status?.ticker ?? '').trim()}
function ytLife(data){return String(data?.lifeCycleStatus||'').toLowerCase().replace(/[^a-z]/g,'')}
function ytStream(data){return String(data?.streamStatus||'').toLowerCase()}
function agentVersion(data=lastRemote){return String(data?.agent?.version||'').trim()}
function agentNumber(data=lastRemote){const m=agentVersion(data).match(/R(\d{3,})/i);return m?Number(m[1]):0}
function hasR665Agent(data=lastRemote){return agentNumber(data)>=665}
function hasR867Agent(data=lastRemote){return agentNumber(data)>=867}
function hasR926Agent(data=lastRemote){return agentNumber(data)>=926}
function hasR1098Agent(data=lastRemote){return agentNumber(data)>=1098}
function hasR1264Agent(data=lastRemote){return agentNumber(data)>=1264}
function hasR1265Agent(data=lastRemote){return agentNumber(data)>=1265}
function humanBytesR1015(v){const n=Math.max(0,Number(v)||0),g=1024**3,m=1024**2;if(n>=g)return `${Math.round(n/g)}G`;if(n>=m)return `${Math.round(n/m)}M`;return `${Math.round(n/1024)}K`}
const mp3R1219=x=>/\.mp3(?:$|\?)/i.test(String(x?.url||x?.key||''));
const slugR1219=x=>{const pa=String(x?.pickerAlbum||'').toLowerCase();if(pa)return pa;const m=String(x?.key||'').toLowerCase().match(/^albums\/([^/]+)\//);return m?m[1]:''};
async function refreshInventoryCatalogR1219(force=false){
if(!force&&Date.now()-Number(inventoryCatalogR1219.at||0)<240000)return inventoryCatalogR1219;
try{
const r=await fetch('/api/music/downloads?ts='+Date.now(),{credentials:'include',cache:'no-store',headers:{accept:'application/json'}});
if(!r.ok)throw new Error('HTTP '+r.status);
const d=await r.json();const all=(Array.isArray(d?.tracks)?d.tracks:[]).filter(mp3R1219);
const disabled=['albums/illusion-of-life/','albums/ocean/'];
const activeAlbums=all.filter(x=>{const k=String(x?.key||'').toLowerCase();return /^albums\//.test(k)&&!disabled.some(p=>k.startsWith(p))});
const extended=activeAlbums.filter(x=>slugR1219(x)==='extended').length;
const official=activeAlbums.length-extended;
const singles=all.filter(x=>/^singles\//i.test(String(x?.key||''))&&!/(?:^|[\s([{-])(?:ai\s*)?cover(?:[\s)\]}-]|$)|(?:^|[\s([{-])кавер(?:[\s)\]}-]|$)/iu.test(String(x?.title||x?.name||''))).length;
inventoryCatalogR1219={extended,officialFallback:official,singlesFallback:singles,totalFallback:official+extended+singles,at:Date.now()};
}catch(_){}
return inventoryCatalogR1219;
}
function renderInventoryR1219(s){
const ready=String(s?.inventoryTelemetry||'').startsWith('R805-')||Number(s?.libraryTracks||0)>0;
const ext=inventoryCatalogR1219.extended==null?null:(Number.isFinite(Number(inventoryCatalogR1219.extended))?Math.max(0,Number(inventoryCatalogR1219.extended)):null);
if(ready){
const total=Math.max(0,Number(s.libraryTracks)||0);
const albumTotal=Math.max(0,Number(s.libraryAlbumTracks)||0);
const singles=Math.max(0,Number(s.librarySingleTracks)||0);
const official=ext==null?null:Math.max(0,albumTotal-ext);
setText('youtubeRadioSongsR805',num(total));
setText('youtubeRadioVideosR805',num(s.libraryVideos));
setText('youtubeRadioStationR805',num(Number(s.libraryBumpers||0)+Number(s.librarySpecial||0)));
setText('youtubeRadioTracksR565',official==null?'—':num(official));
setText('youtubeRadioSinglesR805',`${num(singles)} / ${ext==null?'—':num(ext)}`);
return;
}
if(inventoryCatalogR1219.at){
setText('youtubeRadioSongsR805',num(inventoryCatalogR1219.totalFallback));
setText('youtubeRadioTracksR565',num(inventoryCatalogR1219.officialFallback));
setText('youtubeRadioSinglesR805',`${num(inventoryCatalogR1219.singlesFallback)} / ${num(inventoryCatalogR1219.extended)}`);
}
}
const loudAction='loudness-new-r1098';
let loudReceipt=null,loudPending=false;
function loudNotice(text,kind=''){
 const el=document.getElementById('loudnessNotice');if(!el)return;
 if(el.textContent!==text)el.textContent=text;
 el.dataset.kind=kind;
}
function loudAccess(e){
 if(e.status===401||e.status===403)return 'Нужен вход владельца. Войди в контрольку и повтори.';
 if(e.data?.error==='command-busy')return 'Сервер уже выполняет другую команду. Дождись её завершения.';
 return 'Нет подтверждения от сервера: '+String(e.message||e);
}
function loudContext(data,blocked){
 if(loudPending)return;
 if(blocked){loudNotice(blocked,'bad');return}
 if(loudReceipt){loudNotice(loudReceipt.text,loudReceipt.kind);return}
 const state=data.agent?.status?.loudnessR1137?.state;
 loudNotice(state==='COMPLETE'?'Все треки радио уже проанализированы.':
 state==='RUNNING'?'Анализ идёт на VPS. Страница может быть закрыта.':
 state==='PAUSED'?'Анализ приостановлен для защиты эфира.':
 'Кнопка запускает анализ недостающих MP3 для эфира. Исходные файлы не меняются.');
}
function renderLoudnessR1137(s){
const l=s?.loudnessR1137||{};
const card=document.getElementById('loudnessStatusR1137');if(!card)return;
const state=String(l.state||'UNKNOWN').toUpperCase();card.dataset.state=state;
const labels={RUNNING:'🟢 RUNNING',PAUSED:'🟡 PAUSED',COMPLETE:'✅ COMPLETE',READY:'⚪ READY',NOT_INSTALLED:'❌ НЕ УСТАНОВЛЕН',ERROR:'🔴 ERROR',UNKNOWN:'⚪ НЕТ ДАННЫХ'};
setText('loudnessStateR1137',labels[state]||state);
setText('loudnessValidR1137',Number.isFinite(Number(l.valid))?num(l.valid):'—');
setText('loudnessMissingR1137',Number.isFinite(Number(l.missing))?num(l.missing):'—');
setText('loudnessTotalR1137',Number.isFinite(Number(l.total))?num(l.total):'—');
const total=Math.max(0,Number(l.total)||0),valid=Math.max(0,Number(l.valid)||0),pct=total?Math.max(0,Math.min(100,valid/total*100)):0;
const bar=document.getElementById('loudnessProgressR1137');if(bar)bar.style.width=`${pct.toFixed(1)}%`;
const current=String(l.currentTrack||'').trim();const last=String(l.lastLine||'').trim();
setText('loudnessCurrentR1137',current?`Сейчас: ${current}`:(state==='COMPLETE'?'Все MP3 имеют точный анализ.':state==='READY'?'Готов к продолжению анализа.':last||'Ожидаю телеметрию OVH…'));
}
function renderDiskR1015(s){
const d=s?.diskRootR1015||{};const rec=s?.recoveryR1015||{};const ok=Boolean(d.ok);const pct=Math.max(0,Math.min(100,Number(d.usedPercent)||0));
setText('vpsDiskFsR1015',ok?String(d.filesystem||'—'):'—');setText('vpsDiskTotalR1015',ok?humanBytesR1015(d.totalBytes):'—');setText('vpsDiskUsedR1015',ok?humanBytesR1015(d.usedBytes):'—');setText('vpsDiskFreeR1015',ok?humanBytesR1015(d.availableBytes):'—');setText('vpsDiskPercentR1015',ok?`${pct}%`:'—');
const bar=document.getElementById('vpsDiskBarR1015');if(bar){bar.style.width=`${pct}%`;bar.dataset.level=pct>=90?'bad':pct>=80?'warn':'ok'}
document.querySelectorAll('[data-vps-disk-state]').forEach(el=>{el.textContent=ok?`${pct}% занято`:'нет данных';el.className='state '+(ok?(pct>=90?'is-error':'is-ready'):'is-error')});
const gold=String(rec.latestGold||'').replace(/\.tar\.gz$/i,'');const screen=rec.screenReady&&rec.safeR974?'экран ✅':rec.screenReady?'экран ⚠':'экран ❌';const g=rec.goldReady&&gold?`GOLD ✅ ${gold}`:rec.goldReady?'GOLD ⚠ без latest':'GOLD ❌';
const note=document.getElementById('vpsRecoveryNoteR1015');if(note)note.textContent=`${screen} · ${g}`;
}
function render(data){
lastRemote=data||null;
const paired=Boolean(data?.paired),agent=data?.agent||{},s=agent.status||{},cmd=data?.command||{},rawRes=data?.result||{};const serviceLive=['active','running'].includes(String(s?.service||'').toLowerCase());const online=Boolean(data?.online)||Boolean(paired&&serviceLive);
renderDiskR1015(s);
renderLoudnessR1137(s);
const legacyFullFit=String(cmd?.action||rawRes?.action||'').toLowerCase()==='full-fit'||/full-fit/i.test(String(rawRes?.output||''));
const res=legacyFullFit?{}:rawRes;
const version=String(agent.version||'').trim();
document.querySelectorAll('[data-radio-remote-state]').forEach(el=>{
el.textContent=!paired?'OVH не привязан':online?'OVH ONLINE':'OVH OFFLINE';
el.className='service-access-state '+(online?'is-ready':paired?'':'is-error');
});
document.querySelectorAll('[data-radio-remote-detail]').forEach(el=>{
el.innerHTML=`<b>${online?'🟢':'⚪'} OVH:</b> ${online?'ONLINE':'OFFLINE'}${version?` · ${esc(version)}`:''}`;
});
renderInventoryR1219(s);
const commandState=String(cmd?.state||'');
const commandStarted=Date.parse(cmd?.claimedAt||cmd?.createdAt||'')||0;
const commandAge=commandStarted?Date.now()-commandStarted:0;
const activeRaw=!legacyFullFit&&['queued','running'].includes(commandState);
const activeLimit=String(cmd?.action||'')==='gold-restore'?780000:185000;
const active=activeRaw&&commandAge<activeLimit;
const stale=activeRaw&&commandAge>=activeLimit;
const r867Only=new Set(['cache-clean','soft-restart']);
const r926Only=new Set(['screen-restore']);
const r1098Only=new Set(['loudness-new-r1098']);
const r1264Only=new Set(['fullscreen-r1383']);
const r1265Only=new Set(['gold-restore']);
document.querySelectorAll('[data-radio-action]').forEach(b=>{
const action=String(b.dataset.radioAction||'');
const needsR867=r867Only.has(action),needsR926=r926Only.has(action),needsR1098=r1098Only.has(action),needsR1264=r1264Only.has(action),needsR1265=r1265Only.has(action);
b.disabled=busy||active||!online||(needsR867&&!hasR867Agent(data))||(needsR926&&!hasR926Agent(data))||(needsR1098&&!hasR1098Agent(data))||(needsR1264&&!hasR1264Agent(data))||(needsR1265&&!hasR1265Agent(data));
b.title=!online?'OVH Agent offline':needsR1265&&!hasR1265Agent(data)?'Нужен OVH Agent R1265+ для R2 Compact GOLD':needsR1264&&!hasR1264Agent(data)?'Нужен OVH Agent R1264+':needsR1098&&!hasR1098Agent(data)?'Нужен OVH Agent R1098+ (R1138 рекомендуется)':needsR926&&!hasR926Agent(data)?'Нужен OVH Agent R926+':needsR867&&!hasR867Agent(data)?'Нужен OVH Agent R867+':' ';
});
if(document.getElementById('loudnessNotice')){
 const blocked=!online?'Радиосервер недоступен.':!hasR1098Agent(data)?'Агент радиосервера не поддерживает анализ громкости.':
 active?'Сервер выполняет команду: '+cmd.action+'.':busy?'Дождись завершения текущей команды.':'';
 loudContext(data,blocked);
}
document.querySelectorAll('[data-radio-command-state]').forEach(el=>{
el.textContent=stale?`⚠ ${cmd.action||'команда'} зависла — управление разблокировано`:active?`OVH: ${cmd.action} · ${cmd.state==='queued'?'в очереди':'выполняется…'}`:res?.finishedAt?`${res.ok?'✅':'❌'} ${res.action||''} · ${fmt(res.finishedAt)}`:'Готов к команде';
});
if(stale)setMsg('⚠ Предыдущая команда зависла больше 3 минут. Кнопки разблокированы.','bad');
const out=String(res.output||'').trim();
if(out&&!busy)setResult(out);
const watch=out.match(/https:\/\/www\.youtube\.com\/watch\?v=[A-Za-z0-9_-]+/)?.[0]||'';
if(watch)setWatch(watch);
const ticker=tickerTextFrom(data);lastServerTicker=ticker;
document.querySelectorAll('[data-radio-ticker-input]').forEach(el=>{if(document.activeElement!==el&&el.value!==ticker)el.value=ticker});
document.querySelectorAll('[data-radio-ticker-live]').forEach(el=>el.textContent=ticker||'—');
}
async function refresh(strict=false){
try{const d=await (window.AndrikRadioStatusR1633?window.AndrikRadioStatusR1633(busy):api('/api/control/radio-remote-r627/status'));render(d);return d}
catch(e){setMsg(e.status===401?'Нужен вход владельца.':`OVH статус: ${e.message}`,'bad');if(!loudPending)loudNotice(loudAccess(e),'bad');if(strict===true)throw e;return null}
}
async function waitAgent(action,createdAt,id,onState){
const createdMs=Date.parse(createdAt||'')||Date.now();
const timeoutMs=action==='gold-restore'?720000:105000;
const until=Date.now()+timeoutMs;
while(Date.now()<until){
await sleep(1700);
const d=await refresh(action===loudAction);if(!d)continue;
const r=d.result||{},c=d.command||{};
const doneAt=Date.parse(r.finishedAt||'')||0;
if(r.action===action&&(action===loudAction?r.id===id:doneAt>=createdMs-1500)){
if(!r.ok)throw new Error(String(r.output||`${action} failed`).trim());
return d;
}
if(c.id===id&&['queued','running'].includes(String(c.state||''))){onState?.(c.state);continue}
}
throw new Error(`OVH не завершил ${action} за ${Math.round(timeoutMs/1000)} сек.`);
}
async function agentAction(action){
const d=await api('/api/control/radio-remote-r627/command',{method:'POST',headers:{'content-type':'application/json'},body:JSON.stringify({action})});
const c=d.command||{};
return waitAgent(action,c.createdAt,c.id);
}
async function youtubeState(){return api(`/api/control/youtube-live-r565?active=1&fresh=1&t=${Date.now()}`)}
async function ensureAutoStartWhenEditable(state){
const life=ytLife(state),stream=ytStream(state);
if(!['created','ready'].includes(life)||stream==='active')return {skipped:true,life,stream};
try{return await api('/api/control/youtube-live-r609/auto',{method:'POST',headers:{'content-type':'application/json'},body:'{}'})}
catch(e){if(e.status===409)return {skipped:true,life,stream,message:e.message};throw e}
}
async function transitionLive(){
let last=null;
for(let i=0;i<13;i++){
try{
const d=await api('/api/control/youtube-live-r609/start',{method:'POST',headers:{'content-type':'application/json'},body:'{}'});
last=d;if(d.watchUrl)setWatch(d.watchUrl);
if(d.ok||['live','livestarting'].includes(ytLife(d)))return d;
}catch(e){
last=e.data||{error:e.message};
const recoverable=e.status===409&&/inactive|encoder/i.test(`${e.data?.error||''} ${e.message||''}`);
if(!recoverable)throw e;
}
setMsg(`OVH encoder запущен. Жду сигнал YouTube… ${i+1}/13`,'work');
await sleep(5000);
}
const err=new Error(last?.message||last?.error||'YouTube не увидел encoder за 65 секунд.');err.data=last;throw err;
}
async function ensureLiveR689(){
let last=null,lastData=null;
for(let i=0;i<36;i++){
try{
const d=await api('/api/control/youtube-live-r689/ensure',{method:'POST',headers:{'content-type':'application/json'},body:'{}'});
lastData=d;
if(d.watchUrl)setWatch(d.watchUrl);
const life=ytLife(d);
if(d.ok||life==='live')return d;
if(d.pending){
const stage=String(d.stage||'').toLowerCase();
const label=life==='testing'||stage==='live'?'TESTING готов ✅ Перевожу в LIVE…':
life==='teststarting'||stage==='testing'?'Сигнал есть ✅ Перевожу READY → TESTING…':
life==='ready'?'Сигнал есть ✅ Запускаю TESTING перед LIVE…':
life==='created'?'Broadcast создан. Жду READY после привязки…':
'YouTube запускает эфир…';
setMsg(`${label} ${i+1}/36`,'work');
await sleep(3000);
continue;
}
throw new Error(d.message||d.error||`YouTube не запустился. Статус: ${d.lifeCycleStatus||'unknown'}`);
}catch(e){
last=e;
const waiting=e.status===409&&['youtube-active-stream-not-found','youtube-stream-binding-pending'].includes(String(e.data?.error||''));
if(!waiting)throw e;
setMsg(`OVH encoder работает. Жду ACTIVE stream / bind на YouTube… ${i+1}/36`,'work');
await sleep(3000);
}
}
const state=lastData?.lifeCycleStatus||last?.data?.lifeCycleStatus||'unknown';
throw last||new Error(`YouTube не перешёл в LIVE. Последний статус: ${state}.`);
}
async function startBoundLiveR1214(){
let last=null,lastData=null;
for(let i=0;i<30;i++){
try{
const d=await api('/api/control/youtube-live-r1214/start-bound',{method:'POST',headers:{'content-type':'application/json'},body:'{}'});
lastData=d;
if(d.watchUrl)setWatch(d.watchUrl);
const life=ytLife(d);
if(d.ok||life==='live')return d;
if(d.pending){
const label=life==='testing'?'TESTING готов · перевожу в LIVE…':
life==='teststarting'?'Перевожу READY → TESTING…':
life==='livestarting'?'YouTube переводит эфир в LIVE…':
life==='ready'?'Сигнал привязан · запускаю существующий эфир…':
life==='created'?'Существующий эфир найден · жду READY…':
'Жду готовность существующей трансляции…';
setMsg(`${label} ${i+1}/30`,'work');
await sleep(2500);
continue;
}
throw new Error(d.message||d.error||`YouTube не запустился. Статус: ${d.lifeCycleStatus||'unknown'}`);
}catch(e){
last=e;
const code=String(e.data?.error||'');
if(e.status===409&&code==='youtube-active-stream-not-found'){
setMsg(`Жду сигнал от VPS… ${i+1}/30`,'work');
await sleep(2500);
continue;
}
throw e;
}
}
const state=lastData?.lifeCycleStatus||last?.data?.lifeCycleStatus||'unknown';
throw last||new Error(`YouTube не перешёл в LIVE. Последний статус: ${state}.`);
}
async function encoderStartOnlyR1214(){
if(busy)return;busy=true;render(lastRemote||{});
try{
setMsg('Шаг 1/2 · запускаю ТОЛЬКО сигнал VPS на текущий YouTube key…','work');
if(hasR665Agent())await agentAction('encoder-start');
else await agentAction('start');
setResult(`R1214 SIGNAL ✅\nOVH encoder запущен.\nYouTube broadcast НЕ создавался и НЕ запускался.\nТеперь проверь оба preview в Studio и нажми «2 · НАЧАТЬ YOUTUBE LIVE».`);
setMsg('Сигнал VPS запущен ✅ · YouTube не трогал','ok');
}catch(e){
setResult(`R1214 SIGNAL ERROR\n${String(e.message||e)}`);
setMsg(`Ошибка запуска сигнала: ${e.message||e}`,'bad');
}finally{busy=false;await refresh()}
}
async function youtubeStartOnlyR1214(){
if(busy)return;busy=true;render(lastRemote||{});
try{
setMsg('Шаг 2/2 · запускаю ТОЛЬКО уже существующий broadcast YouTube…','work');
const live=await startBoundLiveR1214();
const url=live.watchUrl||'';if(url)setWatch(url);
setResult(`R1214 YOUTUBE LIVE ✅\nНовый broadcast НЕ создавался.\nYouTube: ${live.lifeCycleStatus||'LIVE'}\nStream: ${live.streamStatus||'active'}${live.videoId?`\nVideo ID: ${live.videoId}`:''}${url?`\n${url}`:''}`);
setMsg('YouTube LIVE ✅ · использована только существующая привязка','ok');
}catch(e){
const code=String(e.data?.error||'');
let hint='';
if(code==='youtube-bound-broadcast-not-found')hint='\nОткрой YouTube Studio: назначь текущий key нужной трансляции, включи Dual Stream и дождись preview.';
else if(code==='youtube-bound-broadcast-ambiguous')hint='\nYouTube видит несколько незавершённых трансляций на одном ACTIVE stream. Заверши лишнюю в Studio — контролька ничего создавать не будет.';
else if(code==='youtube-active-stream-not-found')hint='\nСначала нажми «1 · ЗАПУСТИТЬ СИГНАЛ VPS» и дождись preview.';
setResult(`R1214 YOUTUBE LIVE ERROR\n${String(e.message||e)}${hint}`);
setMsg(`YouTube LIVE не запущен: ${e.message||e}`,'bad');
}finally{busy=false;await refresh()}
}
async function startSequence({recover=false}={}){
if(busy)return;busy=true;render(lastRemote||{});
try{
setMsg(recover?'Восстанавливаю эфир R715…':'Запускаю эфир R715…','work');
const before=await youtubeState().catch(()=>null);
if(before&&ytLife(before)==='live'&&ytStream(before)==='active'&&!recover){
if(before.watchUrl)setWatch(before.watchUrl);
setResult(`YouTube уже LIVE ✅${before.watchUrl?`\n${before.watchUrl}`:''}`);
setMsg('Эфир уже идёт ✅','ok');return;
}
const modern=hasR665Agent();
if(modern){
setMsg('Запускаю OVH encoder без stop/restart…','work');
await agentAction('encoder-start');
}else{
setMsg(`${agentVersion()||'Старый агент'}: запускаю OVH encoder…`,'work');
await agentAction('start');
}
setMsg('OVH encoder запущен. Нахожу ACTIVE stream, bind и запускаю YouTube LIVE…','work');
await sleep(2500);
const live=await ensureLiveR689();
const url=live.watchUrl||'';if(url)setWatch(url);
const mode=live.mode==='create-and-bind'?'создан новый эфир + bind':live.mode==='rebind-existing'?'существующий эфир перепривязан':live.mode==='reuse-bound'?'активная связка восстановлена':(live.mode||'готово');
setResult(`R689 START ✅\n${mode}\nYouTube: ${live.lifeCycleStatus||'LIVE'}\nStream: ${live.streamStatus||'active'}${live.streamId?`\nStream ID: ${live.streamId}`:''}${url?`\n${url}`:''}`);
setMsg('YouTube LIVE ✅ · ACTIVE stream найден и привязан','ok');
}catch(e){
const reconnect=e.status===403&&/oauth|scope|permission/i.test(`${e.data?.error||''} ${e.data?.reason||''} ${e.message||''}`);
setResult(`R689 START ERROR\n${String(e.message||e)}${e.data?.reason?`\nReason: ${e.data.reason}`:''}`);
setMsg(reconnect?'YouTube OAuth требует переподключения. Нажми кнопку ниже.':`Ошибка запуска R715: ${e.message||e}`,'bad');
}finally{busy=false;await refresh()}
}
async function stopSequence(){
if(busy)return;if(!confirm('Завершить YouTube LIVE и остановить OVH encoder?'))return;
busy=true;render(lastRemote||{});
try{
setMsg('Завершаю YouTube LIVE…','work');
const yt=await api('/api/control/youtube-live-r665/stop',{method:'POST',headers:{'content-type':'application/json'},body:'{}'});
if(yt.watchUrl)setWatch(yt.watchUrl);
setMsg('Останавливаю OVH encoder…','work');
await agentAction(hasR665Agent()?'encoder-stop':'stop');
setResult(`R665 STOP ✅\nYouTube: ${yt.lifeCycleStatus||'не LIVE'}\nOVH encoder: stopped`);
setMsg('Эфир остановлен ✅','ok');
}catch(e){
const oldAgent=/ENOENT|andrik-youtube|Неизвестная команда/i.test(String(e.message||e));
setResult(`R665 STOP ERROR\n${String(e.message||e)}${oldAgent?'\n\nУстанови OVH Agent R665 одной командой из инструкции.':''}`);
setMsg(oldAgent?'Нужен OVH Agent R665 — одна команда на сервере.':`Ошибка остановки: ${e.message||e}`,'bad');
}finally{busy=false;await refresh()}
}
async function statusSequence(){
if(busy)return;busy=true;render(lastRemote||{});
try{
const [remote,yt]=await Promise.all([refresh(),youtubeState()]);
const s=remote?.agent?.status||{};const url=yt.watchUrl||'';if(url)setWatch(url);
setResult(`R665 STATUS\nOVH Agent: ${agentVersion(remote)||'—'}\nOVH service: ${s.service||'—'}\nproducer: ${s.producer?'YES':'NO'}\npublisher: ${s.publisher?'YES':'NO'}\nYouTube life: ${yt.lifeCycleStatus||'—'}\nYouTube stream: ${yt.streamStatus||'—'}\nHealth: ${yt.healthStatus||'—'}${s.lastError?`\nFFmpeg: ${s.lastError}`:''}${url?`\n${url}`:''}`);
setMsg(ytLife(yt)==='live'?'YouTube LIVE ✅':'Статус обновлён.','ok');
}catch(e){setMsg(`Проверка: ${e.message||e}`,'bad');setResult(`STATUS ERROR\n${e.message||e}`)}finally{busy=false;await refresh()}
}
async function autoSequence(){
if(busy)return;busy=true;render(lastRemote||{});
try{
if(hasR665Agent()){
setMsg('Останавливаю encoder для настройки Auto-start…','work');
await agentAction('encoder-stop');await sleep(2500);
const st=await youtubeState();const d=await ensureAutoStartWhenEditable(st);
setResult(`AUTO-START R665 ✅\nenableAutoStart: ${d.enableAutoStart===true?'ON':d.skipped?'без изменений':'—'}\nenableAutoStop: ${d.enableAutoStop===false?'OFF':'—'}\nOVH encoder оставлен STOP — нажми «ЗАПУСТИТЬ СТРИМ».`);
setMsg('Auto-start настроен ✅ · encoder остановлен','ok');
}else{
const st=await youtubeState();
if(ytStream(st)==='active')throw new Error('Старый агент не умеет безопасно остановить encoder. Сначала установи OVH Agent R665.');
const d=await ensureAutoStartWhenEditable(st);
setResult(`AUTO-START ✅\nenableAutoStart: ${d.enableAutoStart===true?'ON':'—'}\nenableAutoStop: ${d.enableAutoStop===false?'OFF':'—'}`);
setMsg('Auto-start настроен ✅','ok');
}
}catch(e){setMsg(`Auto-start: ${e.message||e}`,'bad');setResult(`AUTO-START ERROR\n${e.message||e}`)}finally{busy=false;await refresh()}
}
async function liveRestartR1221(){
if(busy)return;busy=true;render(lastRemote||{});
try{
setMsg('🚀 ЗАПУСК LIVE · sudo systemctl restart andrik-radio.service…','work');
const d=await agentAction('restart');
setMsg('Сервис перезапущен · жду 10 секунд перед проверкой…','work');
await sleep(10000);
const remote=await refresh().catch(()=>null);
const s=remote?.agent?.status||{};
const service=String(s.service||'—');
const rtmpsNow=Number(s.rtmpsEstablishedConnectionsR792 ?? s.rtmpsEstablishedConnections ?? 0);
const rtmpsExpected=Number(s.rtmpsExpectedConnectionsR792 ?? s.rtmpsExpectedConnections ?? 2);
const healthy=s.transportHealthy===true?'True':s.transportHealthy===false?'False':'—';
setResult(`=== RADIO ===\n${service}\n\n=== YOUTUBE ===\nRTMPS: ${rtmpsNow} / ${rtmpsExpected}\ntransportHealthy: ${healthy}\n\n${String(d?.result?.output||'systemctl restart andrik-radio.service завершён')}`);
setMsg(`LIVE запущен ✅ · RADIO ${service} · RTMPS ${rtmpsNow}/${rtmpsExpected}`,'ok');
}catch(e){
setMsg(`ЗАПУСК LIVE: ${e.message||e}`,'bad');
setResult(`ЗАПУСК LIVE ERROR\n${e.message||e}`);
}finally{busy=false;await refresh()}
}
async function cacheClean(){
if(busy)return;if(!confirm('Очистить ТОЛЬКО пересобираемый кэш заставок / SPECIAL? MP3 и visual masters не удаляются.'))return;
busy=true;render(lastRemote||{});
try{
setMsg('Очищаю безопасный station-кэш…','work');
const d=await agentAction('cache-clean');
setResult(String(d?.result?.output||'CACHE CLEAN ✅'));
setMsg('Кэш заставок очищен ✅ · эфир не перезапускался','ok');
}catch(e){setMsg(`Очистка кэша: ${e.message||e}`,'bad');setResult(`CACHE CLEAN ERROR\n${e.message||e}`)}
finally{busy=false;await refresh()}
}
async function airRestore(){
if(busy)return;if(!confirm('🚑 R2 COMPACT GOLD: восстановить рабочий ANDRIK из Cloudflare R2?\n\nБудет использован ANDRIK-GOLD-COMPACT-20261007T193449Z.tar.gz. SHA256 проверяется ДО распаковки. /var/cache/andrik-radio-r622 с музыкой, клипами и визуалами НЕ удаляется. Radio service будет остановлен и поднят снова.'))return;
busy=true;render(lastRemote||{});
try{
setMsg('🚑 Скачиваю и проверяю Compact GOLD из R2…','work');
const d=await agentAction('gold-restore');
setResult(String(d?.result?.output||'R2 COMPACT GOLD ВОССТАНОВЛЕН ✅'));
setMsg('R2 Compact GOLD восстановлен ✅ · жду стабильный сигнал…','ok');
await sleep(5000);
await refresh();
}catch(e){setMsg(`Восстановление эфира: ${e.message||e}`,'bad');setResult(`AIR RESTORE ERROR\n${e.message||e}`)}
finally{busy=false;await refresh()}
}
async function screenRestore(){
if(busy)return;if(!confirm('🖥 ПЕРЕПОДНЯТЬ ВИДЕО? Будет заново применён текущий morning visual через живой control endpoint. server.mjs, MP3, R2 и radio service не перезапускаются.'))return;
busy=true;render(lastRemote||{});
try{
setMsg('🖥 Переподнимаю текущий video feeder без рестарта радио…','work');
const d=await agentAction('screen-restore');
setResult(String(d?.result?.output||'ЭКРАН ВОССТАНОВЛЕН ✅'));
setMsg('Экран восстановлен ✅ · проверяю сигнал…','ok');
await sleep(5000);
await refresh();
}catch(e){setMsg(`Video feeder recovery: ${e.message||e}`,'bad');setResult(`SCREEN RESTORE ERROR\n${e.message||e}`)}
finally{busy=false;await refresh()}
}
async function forceFullscreenR1383(){
if(busy)return;
if(!confirm('🖥 НА ВЕСЬ ЭКРАН? Будет применён проверенный R1383 Global Hard Fullscreen ко ВСЕМУ видеоряду: 1920×1080, без crop/pad. Радио перезапустится один раз. Queue 96, MP3 и Facebook-код не переписываются.'))return;
busy=true;render(lastRemote||{});
try{
setMsg('🖥 Применяю R1383 Global Hard Fullscreen ко всему video feeder…','work');
const d=await agentAction('fullscreen-r1383');
setResult(String(d?.result?.output||'GLOBAL FULLSCREEN R1383 ✅'));
setMsg('✅ Весь видеоряд принудительно 1920×1080 · проверяю сигнал…','ok');
await sleep(5000);
await refresh();
}catch(e){setMsg(`Global fullscreen R1383: ${e.message||e}`,'bad');setResult(`R1383 FULLSCREEN ERROR\n${e.message||e}`)}
finally{busy=false;await refresh()}
}
async function loudnessNewR1098(){
if(busy)return;
busy=true;loudPending=true;loudReceipt=null;
const report=(text,kind)=>{loudNotice(text,kind);setMsg(text,kind)};
try{
render(lastRemote||{});
report('Передаю команду анализа на радиосервер…','work');
const ack=await api('/api/control/radio-remote-r627/command',{method:'POST',headers:{'content-type':'application/json'},body:JSON.stringify({action:loudAction})});
const c=ack.command;
if(!ack.ok||!c?.id||c.action!==loudAction)throw new Error('Сервер не подтвердил постановку в очередь.');
const progress=state=>report(state==='running'?'VPS получил команду. Проверяю запуск анализатора…':'Команда в очереди. Жду ответа VPS…','work');
progress(c.state);
const d=await waitAgent(loudAction,c.createdAt,c.id,progress);
const out=String(d.result.output||'');setResult(out);
const text=/MISSING\s*=\s*0\b|нет новых|nothing to do/i.test(out)?'Все MP3 радио уже проанализированы.':
 /ALREADY RUNNING/i.test(out)?'Анализ уже идёт на VPS. Дубликат не запущен.':
 /(?:^|\n)STARTED\s|R1137_SAFE_LOUDNESS[^\n]*STARTED/i.test(out)?'VPS подтвердил запуск. Счётчик обновится после обработки трека.':
 'VPS ответил, но запуск анализатора не подтверждён.';
loudReceipt={text,kind:/не подтверждён/.test(text)?'bad':'ok'};report(text,loudReceipt.kind);
}catch(e){
const text=loudAccess(e);loudReceipt={text,kind:'bad'};report(text,'bad');setResult(text);
}finally{busy=false;loudPending=false;await refresh()}
}
async function saveTicker(text){
if(tickerSaving)return;
text=String(text??'').replace(/[\r\n\t]+/g,' ').replace(/\s+/g,' ').trim().slice(0,240);
if(text===lastServerTicker)return;
tickerSaving=true;setTickerMsg('Передаю текст на OVH…','work');
try{const d=await api('/api/control/radio-remote-r627/ticker',{method:'POST',headers:{'content-type':'application/json'},body:JSON.stringify({text})});lastServerTicker=String(d?.ticker?.text||text);setTickerMsg('✅ Текст сохранён. Появится с начала следующей песни или клипа.','ok');document.querySelectorAll('[data-radio-ticker-live]').forEach(el=>el.textContent=lastServerTicker||'—')}
catch(e){setTickerMsg(`Ошибка строки: ${e.message}`,'bad')}
finally{tickerSaving=false}
}
function setYoutubeOauthMessage(text,kind=''){
document.querySelectorAll('[data-radio-youtube-oauth-message]').forEach(el=>{el.textContent=text;el.dataset.kind=kind});
}
async function reconnectYoutube(){
const button=document.querySelector('[data-radio-youtube-oauth-connect]');
if(button){button.disabled=true;button.textContent='ОТКРЫВАЮ GOOGLE…'}
setYoutubeOauthMessage('Готовлю одноразовую ссылку Google…','work');
try{
const result=await api('/api/control/youtube-oauth/start');
if(!result?.url)throw new Error('Ссылка Google не получена');
setYoutubeOauthMessage('Открываю Google. Выбери аккаунт канала ANDRIK Metal и подтверди разрешения.','ok');
window.location.assign(result.url);
}catch(e){
setYoutubeOauthMessage(`YouTube OAuth: ${e.message||e}`,'bad');
if(button){button.disabled=false;button.textContent='🔐 ПЕРЕПОДКЛЮЧИТЬ YOUTUBE'}
}
}
document.addEventListener('click',e=>{
const oauth=e.target.closest('[data-radio-youtube-oauth-connect]');if(oauth){e.preventDefault();reconnectYoutube();return}
const b=e.target.closest('[data-radio-action]');
if(b){e.preventDefault();const a=b.dataset.radioAction;if(a==='restart')liveRestartR1221();else if(a==='encoder-start')encoderStartOnlyR1214();else if(a==='youtube-start-bound')youtubeStartOnlyR1214();else if(a==='gold-restore')airRestore();else if(a==='screen-restore')screenRestore();else if(a==='fullscreen-r1383')forceFullscreenR1383();else if(a==='cache-clean')cacheClean();else if(a==='soft-restart')liveRestartR1221();else if(a==='stop')stopSequence();else if(a==='status')statusSequence();else if(a==='auto-safe')autoSequence();else if(a==='loudness-new-r1098')loudnessNewR1098();return}
const t=e.target.closest('[data-radio-ticker-apply]');if(t){e.preventDefault();const input=document.querySelector('[data-radio-ticker-input]');if(input)saveTicker(input.value)}
});
document.addEventListener('input',e=>{
const input=e.target.closest?.('[data-radio-ticker-input]');if(!input)return;
document.querySelectorAll('[data-radio-ticker-live]').forEach(el=>el.textContent=input.value||'—');
clearTimeout(tickerTimer);tickerTimer=setTimeout(()=>saveTicker(input.value),850);
});
window.AndrikRadioRemoteR926={refresh,start:()=>liveRestartR1221(),encoderStart:encoderStartOnlyR1214,youtubeStart:youtubeStartOnlyR1214,airRestore,goldRestore:airRestore,screenRestore,forceFullscreenR1383,cacheClean,liveRestart:liveRestartR1221,stop:stopSequence,status:statusSequence,loudnessNewR1098,saveTicker};window.AndrikRadioRemoteR925=window.AndrikRadioRemoteR926;window.AndrikRadioRemoteR870=window.AndrikRadioRemoteR926;window.AndrikRadioRemoteR867=window.AndrikRadioRemoteR926;window.AndrikRadioRemoteR687=window.AndrikRadioRemoteR926;window.AndrikRadioRemoteR665=window.AndrikRadioRemoteR926;
const arm=()=>{if(timer)clearInterval(timer);timer=null;if(document.hidden)return;timer=setInterval(refresh,15000)};
const armInventoryR1219=()=>{if(inventoryCatalogTimer)clearInterval(inventoryCatalogTimer);inventoryCatalogTimer=null;if(document.hidden)return;inventoryCatalogTimer=setInterval(()=>refreshInventoryCatalogR1219(true).then(()=>lastRemote&&render(lastRemote)),300000)};
const boot=()=>{if(!document.hidden){refreshInventoryCatalogR1219(true).finally(refresh)}arm();armInventoryR1219()};
if(window.AndrikOwnerSession?.ready)window.AndrikOwnerSession.ready().finally(boot);else boot();
document.addEventListener('visibilitychange',()=>{if(document.hidden){if(timer)clearInterval(timer);if(inventoryCatalogTimer)clearInterval(inventoryCatalogTimer);timer=null;inventoryCatalogTimer=null;return}refreshInventoryCatalogR1219(true).finally(refresh);arm();armInventoryR1219()});
})();
