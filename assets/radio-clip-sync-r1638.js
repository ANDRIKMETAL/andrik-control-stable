(()=>{'use strict';
const q=id=>document.getElementById(id+'R1638'),root=q('clipSync');if(!root)return;
const slider=q('clipSyncSlider'),number=q('clipSyncNumber'),apply=q('clipSyncApply'),reset=q('clipSyncReset'),state=q('clipSyncState'),msg=q('clipSyncMsg'),nudges=[...root.querySelectorAll('[data-clip-sync-delta]')];
const DEFAULT_MS=1330;
let selected=DEFAULT_MS,max=2000,dirty=false,ready=false,busy=false,pending=null,refreshing=false;
const clamp=n=>Math.max(0,Math.min(max,Math.round(n/10)*10));
function paint(n){if(!Number.isFinite(n))return;selected=clamp(n);slider.value=String(selected);number.value=String(selected);q('clipSyncSelected').textContent=selected+' мс';}
function lock(){for(const el of [slider,number,reset,...nudges])el.disabled=busy||Boolean(pending);apply.disabled=!ready||busy||Boolean(pending);}
function say(s){msg.textContent=s;}
async function api(path,opts={}){const r=await fetch('/api/control/radio-remote-r627/'+path,{credentials:'include',cache:'no-store',...opts,headers:{'accept':'application/json',...(opts.headers||{})},signal:AbortSignal.timeout(12000)});const d=await r.json();if(!r.ok||d.ok!==true)throw Error(d.error||'HTTP '+r.status);return d;}
async function refresh(){if(refreshing)return;refreshing=true;try{const d=await api('status?ts='+Date.now());const s=d.agent?.status||{},p=s.runtimeMetricsR1160K?.musicClipR1480||{};
const agent=s.clipSyncControlR1638===true||String(d.agent?.version||'').includes('+R1639-CLIP-SYNC');
const reasons=[];if(d.online!==true)reasons.push('нет свежего сигнала агента');if(!agent)reasons.push('агент без команды SYNC');if(p.supported!==true)reasons.push('движок без SYNC');if(s.publisher!==true)reasons.push('публикация не подтверждена');if(s.transportHealthy!==true)reasons.push('транспорт не подтверждён');
ready=reasons.length===0;max=p.supported===true?(p.maxMs===2000?2000:1000):2000;slider.max=number.max=String(max);q('clipSyncMax').textContent=max+' мс';state.textContent=ready?'LIVE · готов':'Защита';
q('clipSyncSaved').textContent=Number.isInteger(p.advanceMs)?p.advanceMs+' мс':'—';
const a=p.lastApplied;q('clipSyncApplied').textContent=a&&Number.isInteger(a.advanceMs)?a.advanceMs+' мс · '+(a.title||'Клип'):'—';
if(!dirty&&!busy&&!pending&&Number.isInteger(p.advanceMs))paint(p.advanceMs);else if(selected>max)paint(max);
const result=d.result?.id===pending?.id?d.result:null;
if(pending){
 const wanted=pending.value;
 const fresh=Date.parse(d.agent?.lastSeen||'')>pending.at;
 const reported=result?.status?.runtimeMetricsR1160K?.musicClipR1480?.advanceMs;
 if(reported===wanted||(p.advanceMs===wanted&&(result||fresh))){
  pending=null;dirty=false;paint(wanted);q('clipSyncSaved').textContent=wanted+' мс';
  say('VPS подтвердил '+wanted+' мс. Проверяй следующий клип.');
 }else if(result?.ok===false){
  pending=null;dirty=true;
  const detail=String(result.output||'причина не передана').slice(0,500);
  say('VPS не подтвердил '+wanted+' мс: '+detail);
 }else if(result?.ok===true){
  say('VPS принял '+wanted+' мс; ожидаю обновление фактического значения.');
 }
}
if(pending&&Date.now()-pending.at>180000){pending=null;dirty=true;say('Нет подтверждения VPS; проверь заданное значение перед повтором.');}
if(ready&&!pending&&!dirty&&d.result?.action==='clip-sync-r1638'&&d.result.ok===false
   &&q('clipSyncSaved').textContent!=='—'&&d.command?.id===d.result.id&&d.command.advanceMs!==p.advanceMs
   &&/^(Ожидаю|Готово)/.test(msg.textContent)){
 say('Последняя команда A/V Sync не подтверждена: '+String(d.result.output||'причина не передана').slice(0,500));
}
if(!ready&&!pending&&!busy)say('Применение заблокировано: '+reasons.join('; ')+'.');
else if(ready&&!pending&&!busy&&/^(Ожидаю|Применение заблокировано|Не удалось получить)/.test(msg.textContent))say('Готово. Меняется только параметр фазы.');
}catch(e){ready=false;state.textContent='Нет связи';say('Не удалось получить свежий статус: '+e.message);}finally{refreshing=false;lock();}}
slider.oninput=()=>{dirty=true;paint(Number(slider.value));};number.oninput=()=>{dirty=true;};number.onchange=()=>{dirty=true;paint(number.value.trim()===''?selected:Number(number.value));};
for(const el of nudges)el.onclick=()=>{dirty=true;paint(selected+Number(el.dataset.clipSyncDelta));};
reset.onclick=()=>{dirty=true;paint(DEFAULT_MS);say(selected+' мс выбрано. Нажми «Применить».');};
apply.onclick=async()=>{if(!ready||busy||pending)return;paint(number.value.trim()===''?selected:Number(number.value));busy=true;lock();try{const d=await api('command',{method:'POST',headers:{'content-type':'application/json'},body:JSON.stringify({action:'clip-sync-r1638',advanceMs:selected})});if(!d.command?.id)throw Error('Нет ID команды');pending={id:d.command.id,at:Date.now(),value:selected};say('Команда принята. Ожидаю подтверждение VPS…');}catch(e){say('Отправка не подтверждена: '+e.message+'. Сначала обнови статус.');}finally{busy=false;await refresh();}};
paint(DEFAULT_MS);lock();Promise.resolve(window.AndrikOwnerSession?.ready?.()).finally(refresh);setInterval(refresh,10000);
})();