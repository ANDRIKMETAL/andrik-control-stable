(()=>{'use strict';
const q=id=>document.getElementById(id+'R1640'),root=q('rotationMix');if(!root)return;
const mp3=q('rotationMp3'),clips=q('rotationClips'),apply=q('rotationApply'),reset=q('rotationReset'),msg=q('rotationMsg'),state=q('rotationState'),presets=[...root.querySelectorAll('[data-rotation-preset]')];
let ready=false,busy=false,pending=null,dirty=false,refreshing=false;
const fmt=v=>v&&Number.isInteger(v.mp3)&&Number.isInteger(v.clips)?v.mp3+' MP3 / '+v.clips+' клип.':'—';
function preview(){const p=q('rotationPreview');p.replaceChildren();for(const [n,label,color] of [[Number(mp3.value),'MP3','#80d7ad'],[Number(clips.value),'КЛИП','#e5bb52']])for(let i=0;i<n;i++){const el=document.createElement('span');el.textContent=label;el.style.cssText='padding:5px 7px;border:1px solid '+color+';border-radius:8px;color:'+color+';font-size:11px';p.append(el);}}
function lock(){for(const el of [mp3,clips,reset,...presets])el.disabled=busy||Boolean(pending);apply.disabled=!ready||busy||Boolean(pending);}
function pick(m,c){dirty=true;mp3.value=String(m);clips.value=String(c);preview();}
function say(s){msg.textContent=s;}
async function api(path,opts={}){const r=await fetch('/api/control/radio-remote-r627/'+path,{credentials:'include',cache:'no-store',...opts,headers:{accept:'application/json',...(opts.headers||{})},signal:AbortSignal.timeout(12000)});const d=await r.json();if(!r.ok||d.ok!==true)throw Error(d.error||'HTTP '+r.status);return d;}
async function refresh(){if(refreshing)return;refreshing=true;try{const d=await api('status?ts='+Date.now());const s=d.agent?.status||{},p=s.runtimeMetricsR1160K?.rotationControlR1640||{};const why=[];if(d.online!==true)why.push('нет свежего сигнала агента');if(!String(d.agent?.version||'').includes('+R1640-ROTATION'))why.push('агент без R1640');if(p.supported!==true)why.push('движок без R1640');if(s.publisher!==true||s.transportHealthy!==true)why.push('эфир не подтверждён');
ready=why.length===0;state.textContent=ready?(p.pending?'На границе':'LIVE · готов'):'Защита';q('rotationActive').textContent=fmt(p.active);q('rotationSaved').textContent=fmt(p.desired);
if(pending&&d.result?.id===pending.id){const ok=d.result.ok===true;pending=null;dirty=false;say(ok?'VPS подтвердил запись. Ротация применится между записями.':'VPS не подтвердил операцию; проверь сохранённое значение.');}
if(pending&&Date.now()-pending.at>180000){pending=null;say('Нет подтверждения VPS; проверь сохранённое значение.');}
if(!dirty&&!busy&&!pending&&p.desired){mp3.value=String(p.desired.mp3);clips.value=String(p.desired.clips);preview();}
if(!ready&&!pending&&!busy)say('Применение заблокировано: '+why.join('; ')+'.');else if(ready&&!busy&&!pending&&/^(Ожидаю|Применение заблокировано|Нет связи)/.test(msg.textContent))say('Готово. Текущая запись не прерывается.');
}catch(e){ready=false;state.textContent='Нет связи';say('Нет связи: '+e.message);}finally{refreshing=false;lock();}}
mp3.onchange=clips.onchange=()=>{dirty=true;preview();};for(const p of presets)p.onclick=()=>pick(...p.dataset.rotationPreset.split(',').map(Number));reset.onclick=()=>pick(3,1);
apply.onclick=async()=>{if(!ready||busy||pending)return;busy=true;lock();try{const d=await api('command',{method:'POST',headers:{'content-type':'application/json'},body:JSON.stringify({action:'rotation-mix-r1640',mp3:Number(mp3.value),clips:Number(clips.value)})});if(!d.command?.id)throw Error('Нет ID команды');pending={id:d.command.id,at:Date.now()};say('Команда принята. Ожидаю подтверждение VPS…');}catch(e){say('Отправка не подтверждена: '+e.message);}finally{busy=false;await refresh();}};
preview();lock();Promise.resolve(window.AndrikOwnerSession?.ready?.()).finally(refresh);setInterval(refresh,15000);
})();