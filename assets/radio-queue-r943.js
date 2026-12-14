(()=>{
'use strict';
const list=document.getElementById('radioQueueListR942');
if(!list)return;
const msg=document.getElementById('radioQueueMsgR942');
const cur=document.getElementById('radioCurrentTitleR942');
const esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const icon=t=>t==='clip'?'🎬':t==='bumper'?'📻':t==='special'?'⚡':'♪';
const fmtDur=v=>{v=Number(v)||0;if(v<=0)return'';const m=Math.floor(v/60),s=Math.floor(v%60);return `${m}:${String(s).padStart(2,'0')}`};
const set=(id,v)=>{const e=document.getElementById(id);if(e)e.textContent=new Intl.NumberFormat('ru-RU').format(Math.max(0,Number(v)||0))};
let rows=[],busy=false,rowsFresh=false;
const MAX_VISIBLE=5;
const audit=document.createElement('details');
audit.className='radio-preparation-r1633';audit.open=false;
audit.innerHTML='<summary><span>🎬 Подготовка клипов VPS</span><strong data-prep-percent>—</strong><progress data-prep-bar max="100" value="0" aria-label="Готовность клипов"></progress><small data-prep-summary>Ожидаю телеметрию VPS</small></summary><div data-prep-list></div>';
list.after(audit);
function renderAudit(data,seen=0){
  const pct=audit.querySelector('[data-prep-percent]'),bar=audit.querySelector('[data-prep-bar]'),summary=audit.querySelector('[data-prep-summary]'),items=audit.querySelector('[data-prep-list]');
  items.replaceChildren();
  if(!Array.isArray(data?.clips)||!data.clips.length){pct.textContent='—';bar.removeAttribute('value');summary.textContent='Нет свежих данных от VPS';return;}
  const ready=data.clips.filter(c=>c.ready===true).length,total=data.clips.length;
  const percent=100*ready/total;
  pct.textContent=percent.toLocaleString('ru-RU',{maximumFractionDigits:1})+'%';
  bar.value=percent;
  summary.textContent='Готово '+ready+' из '+total+' · ожидают '+(total-ready)+(seen?' · '+new Date(seen).toLocaleTimeString('ru-RU'):'');
  const line=(text,cls='')=>{const el=document.createElement('div');el.className=cls;el.textContent=text;items.append(el);};
  for(const clip of data.clips)line((clip.ready===true?'✓ Готов · ':'◷ Ожидает · ')+String(clip.title||'Клип'),clip.ready===true?'prep-ready':'prep-wait');
  const prep=data.preparation||{},current=prep.current;
  const waitLabels={'cpu':'высокая загрузка CPU','load':'высокая системная нагрузка','video-handoff':'в эфире клип или переход','background-encoder':'другой фоновый кодировщик','active-job':'обработка файла','retry-backoff':'пауза перед повторной попыткой','metrics-unavailable':'нет данных CPU','stopping':'остановка службы'};
  if(current){const stage={source:'загрузка / проверка источника',encoding:'кодирование',verifying:'проверка готового файла'}[current.stage]||current.stage;line('Сейчас: '+current.title+' · '+stage+(Number.isFinite(current.percent)?' · '+current.percent+'%':'')+(current.rate?' · лимит '+current.rate+'×':'')+(Number.isFinite(current.actualRate)?' · факт '+current.actualRate.toFixed(2)+'×':'')+(current.paused?' · пауза CPU':''),'prep-note');}
  else if(ready<total&&prep.wait)line('Причина ожидания: '+(waitLabels[prep.wait]||prep.wait),'prep-note');
  if(Number.isFinite(prep.cpu))line('CPU '+Math.round(prep.cpu)+'%'+(Number.isFinite(prep.load)?' · Load '+prep.load.toFixed(2):''),'prep-note');
  line('Верхний процент — доля готовых файлов.','prep-note');
  for(const event of [data.lastCut,data.lastDeferred,data.lastGuard,data.lastRecovery])if(event?.at)line(new Date(event.at).toLocaleString('ru-RU')+' · '+(event.title||event.next||'Переход')+' · '+(event.reason||'восстановление'),'prep-note');
}
const adminKeyR1038=()=>{try{return localStorage.getItem('andrik-comments-admin-key-persistent')||sessionStorage.getItem('andrik-comments-admin-key')||''}catch(_){return''}};
function currentTitleR1073(s){
const v=s?.current;
if(v&&typeof v==='object')return String(v.title||v.name||'').trim();
return String(v??'').trim();
}
function applyCurrentAndLiveR1073(data){
const s=data?.agent?.status||{};
const lastSeenMs=Date.parse(data?.agent?.lastSeen||'')||0;
const heartbeatFresh=Boolean(lastSeenMs&&Date.now()-lastSeenMs<90000);
const serverCurrent=currentTitleR1073(s);
if(cur)cur.textContent=serverCurrent||'LIVE · синхронизация названия…';
const live=Boolean(heartbeatFresh&&s.publisher&&s.producer&&['active','running'].includes(String(s.service||'').toLowerCase()));
const up=document.getElementById('youtubeRadioUptimeR565');
if(up&&!heartbeatFresh)up.textContent='—';
if(up&&live){
const start=Date.parse(s.streamStartedAt||s.publisherStartedAt||s.startedAt||'')||0;
if(start){const sec=Math.max(0,Math.floor((Date.now()-start)/1000)),d=Math.floor(sec/86400),h=Math.floor(sec%86400/3600),m=Math.floor(sec%3600/60);up.textContent=d?`${d} д ${h} ч`:h?`${h} ч ${m} мин`:`${m} мин`;}
else up.textContent='ДА · RTMPS 2/2';
}
}
async function api(path,opts={}){const k=adminKeyR1038();const r=await fetch(path,{...opts,credentials:'include',cache:'no-store',headers:{accept:'application/json',...(k?{'x-admin-key':k}:{}),...(opts.headers||{})}});const d=await r.json().catch(()=>({}));if(!r.ok)throw Object.assign(new Error(d.message||d.error||`HTTP ${r.status}`),{status:r.status,data:d});return d;}
function applyInventory(s){
if(String(s?.inventoryTelemetry||'').startsWith('R805-')||Number(s?.libraryTracks||0)>0)document.documentElement.dataset.radioLiveInventoryR943=String(Date.now());
}
function render(){
if(!rows.length){list.innerHTML='<div class="radio-queue-empty-r942">Сейчас нет следующих элементов. Очередь обновится автоматически.</div>';return;}
list.innerHTML=rows.slice(0,MAX_VISIBLE).map((r,i)=>`<div class="radio-queue-row-r942" data-qrow="${i}"><div class="radio-queue-num-r942">${i+1}</div><div class="radio-queue-icon-r942 radio-queue-type-${esc(r.type)}">${icon(r.type)}</div><div class="radio-queue-copy-r942"><b>${esc(r.title||'Без названия')}</b><small>${esc(r.type==='track'?'ANDRIK':r.type==='clip'?(r.ready===false?'КЛИП · готовится':'КЛИП'):r.type==='bumper'?'ЗАСТАВКА':'СПЕЦ')}</small></div><div class="radio-queue-dur-r942">${fmtDur(r.duration)}</div><button type="button" class="radio-queue-more-r942" data-qmore="${i}" aria-label="Действия">⋯</button><div class="radio-queue-menu-r942"><button type="button" data-qaction="next" data-qindex="${i}" ${!rowsFresh||i===0?'disabled':''}>⤒ Поставить следующей</button><button type="button" data-qaction="up" data-qindex="${i}" ${!rowsFresh||i===0?'disabled':''}>↑ Переместить выше</button><button type="button" data-qaction="down" data-qindex="${i}" ${!rowsFresh||i>=rows.length-1?'disabled':''}>↓ Переместить ниже</button></div></div>`).join('');
}
async function refresh(force=false){
try{let d=null;if(window.AndrikRadioStatusR1633)d=await window.AndrikRadioStatusR1633(force===true);else d=await api('/api/control/radio-remote-r627/status?ts='+Date.now());const s=d?.agent?.status||{};applyInventory(s);const nextRows=Array.isArray(s.upcomingR943)?s.upcomingR943.slice(0,MAX_VISIBLE):Array.isArray(s.upcomingR942)?s.upcomingR942.slice(0,MAX_VISIBLE):Array.isArray(s.upcomingR934)?s.upcomingR934.slice(0,MAX_VISIBLE):[];applyCurrentAndLiveR1073(d);const seen=Date.parse(d?.agent?.lastSeen||'')||0;rowsFresh=Boolean(seen&&Date.now()-seen<90000);rows=rowsFresh?nextRows:[];render();renderAudit(rowsFresh?s.runtimeMetricsR1160K?.rotationAudit:null,seen);if(msg){const prep=s.clipPreparationR1469;msg.textContent=!rowsFresh?'Нет свежих данных от сервера.':prep?.tickerRefresh?'Очередь актуальна · в фоне обновляется строка: '+String(prep.tickerTitle||'клип')+'.':rows.length?'Очередь актуальна · песни, клипы и заставки в порядке эфира.':'Очередь обновится при начале следующего цикла.';}}
catch(e){rowsFresh=false;rows=[];render();renderAudit(null);if(msg)msg.textContent='Не удалось обновить очередь: '+e.message+'.';}
}
async function sendMove(offset,direction,itemId){
return api('/api/control/radio-remote-r627/command',{method:'POST',headers:{'content-type':'application/json'},body:JSON.stringify({action:'queue-move',offset,direction,itemId:String(itemId||'')})});
}
async function move(index,direction){
if(busy||!rowsFresh)return;const row=rows[index];if(!row)return;busy=true;if(msg)msg.textContent=direction==='down'?'Перемещаю ниже…':'Перемещаю выше…';
try{await sendMove(index,direction,row.id);if(msg)msg.textContent='✅ Команда отправлена на OVH. Эфир не перезапускается.';setTimeout(()=>refresh(true),1200);setTimeout(()=>refresh(true),3200);setTimeout(()=>refresh(true),6500);}
catch(e){if(msg)msg.textContent='❌ '+(e.status===409?'OVH выполняет другую команду. Повтори через несколько секунд.':e.message);}
finally{busy=false;}
}
async function makeNext(index){
if(busy||!rowsFresh)return;const row=rows[index];if(!row||index<=0)return;busy=true;if(msg)msg.textContent='Ставлю следующей…';
try{
await sendMove(index,'next',row.id);
if(msg)msg.textContent='✅ Элемент поставлен следующим.';
setTimeout(()=>refresh(true),500);setTimeout(()=>refresh(true),1800);setTimeout(()=>refresh(true),4200);
}catch(e){
if(msg)msg.textContent='❌ '+(e.status===409?'OVH выполняет другую команду. Повтори через несколько секунд.':e.message);
}finally{busy=false;}
}
list.addEventListener('click',e=>{
const more=e.target.closest('[data-qmore]');
if(more){const row=more.closest('.radio-queue-row-r942');document.querySelectorAll('.radio-queue-row-r942.open').forEach(x=>{if(x!==row)x.classList.remove('open')});row?.classList.toggle('open');return;}
const b=e.target.closest('[data-qaction]');
if(b&&!b.disabled){const row=b.closest('.radio-queue-row-r942');row?.classList.remove('open');const idx=Number(b.dataset.qindex)||0;const action=b.dataset.qaction;if(action==='next')makeNext(idx);else move(idx,action);}
});
document.addEventListener('click',e=>{if(!e.target.closest('.radio-queue-row-r942'))document.querySelectorAll('.radio-queue-row-r942.open').forEach(x=>x.classList.remove('open'))});
refresh();setInterval(()=>{if(!document.hidden)refresh()},10000);document.addEventListener('visibilitychange',()=>{if(!document.hidden)refresh()});
window.addEventListener('andrik:radio-queue-refresh-r989',()=>{setTimeout(()=>refresh(true),500);setTimeout(()=>refresh(true),3500)});
})();
