(()=>{'use strict';
const q=id=>document.getElementById(id+'R1638'),root=q('clipSync');if(!root)return;
const slider=q('clipSyncSlider'),apply=q('clipSyncApply'),reset=q('clipSyncReset'),state=q('clipSyncState'),msg=q('clipSyncMsg'),nudges=[...root.querySelectorAll('[data-clip-sync-delta]')];
let selected=830,dirty=false,ready=false,busy=false,pending=null;
const clamp=n=>Math.max(0,Math.min(1000,Math.round(n/10)*10));
function paint(n){selected=clamp(n);slider.value=String(selected);q('clipSyncSelected').textContent=selected+' мс';}
function lock(){for(const el of [slider,apply,reset,...nudges])el.disabled=!ready||busy||Boolean(pending);}
function say(s){msg.textContent=s;}
async function api(path,opts={}){const r=await fetch('/api/control/radio-remote-r627/'+path,{credentials:'include',cache:'no-store',...opts,headers:{'accept':'application/json',...(opts.headers||{})},signal:AbortSignal.timeout(12000)});const d=await r.json();if(!r.ok||d.ok!==true)throw Error(d.error||'HTTP '+r.status);return d;}
async function refresh(){try{const d=await api('status?ts='+Date.now());const s=d.agent?.status||{},p=s.runtimeMetricsR1160K?.musicClipR1480||{};
ready=d.online===true&&s.clipSyncControlR1638===true&&p.supported===true&&s.publisher===true&&s.transportHealthy===true;
state.textContent=ready?'LIVE · готов':'Недоступно';
q('clipSyncSaved').textContent=Number.isInteger(p.advanceMs)?p.advanceMs+' мс':'—';
const a=p.lastApplied;q('clipSyncApplied').textContent=a&&Number.isInteger(a.advanceMs)?a.advanceMs+' мс · '+(a.title||'Клип'):'—';
if(!dirty&&!busy&&!pending&&ready&&Number.isInteger(p.advanceMs))paint(p.advanceMs);
if(pending&&d.result?.id===pending.id){const ok=d.result.ok===true;pending=null;dirty=false;say(ok?'VPS подтвердил запись настройки. Проверяй следующий клип.':'VPS не подтвердил операцию; проверь заданное значение.');}
if(pending&&Date.now()-pending.at>180000){pending=null;say('Нет подтверждения VPS; проверь заданное значение перед повтором.');}
if(!ready&&!pending&&!busy)say('R1638 или агент не готовы, либо эфир не подтверждён. Команда заблокирована.');
else if(ready&&!pending&&!busy&&msg.textContent.startsWith('R1638 или'))say('Готово. Меняется только параметр фазы.');
}catch(e){ready=false;state.textContent='Нет связи';say('Не удалось получить свежий статус: '+e.message);}finally{lock();}}
slider.oninput=()=>{dirty=true;paint(Number(slider.value));};
for(const el of nudges)el.onclick=()=>{dirty=true;paint(selected+Number(el.dataset.clipSyncDelta));};
reset.onclick=()=>{dirty=true;paint(330);say('330 мс выбрано. Нажми «Применить».');};
apply.onclick=async()=>{if(!ready||busy||pending)return;busy=true;lock();try{const d=await api('command',{method:'POST',headers:{'content-type':'application/json'},body:JSON.stringify({action:'clip-sync-r1638',advanceMs:selected})});if(!d.command?.id)throw Error('Нет ID команды');pending={id:d.command.id,at:Date.now()};say('Команда принята. Ожидаю подтверждение VPS…');}catch(e){say('Отправка не подтверждена: '+e.message+'. Сначала обнови статус.');}finally{busy=false;await refresh();}};
paint(830);lock();Promise.resolve(window.AndrikOwnerSession?.ready?.()).finally(refresh);setInterval(refresh,15000);
})();