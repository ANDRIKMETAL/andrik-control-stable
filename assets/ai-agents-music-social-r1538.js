(()=>{'use strict';
const $=id=>document.getElementById(id);
const state={music:'',social:''};
function card(parent,title,detail,level=''){const d=document.createElement('div');d.className='agent-check-item'+(level?' agent-check-'+level:'');const b=document.createElement('strong');b.textContent=title;const t=document.createElement('small');t.textContent=detail;d.append(b,t);parent.append(d)}
async function get(path){const response=await fetch(path,{credentials:'same-origin',cache:'no-store'});if(!response.ok)throw Error(response.status===401?'Требуется вход владельца':'HTTP '+response.status);const j=await response.json();if(!j.ok)throw Error(j.error||'Ошибка ответа');return j}
function fmt(v){return typeof v==='number'?v.toLocaleString('ru-RU'):String(v??'—')}
async function music(){const root=$('music-results');root.replaceChildren();$('music-state').textContent='Проверяю R2…';try{const j=await get('/api/control/music/albums');const lines=['ANDRIK MUSIC · '+new Date().toLocaleString('ru-RU')];const excludedAlbums=new Set(['каверы','covers','extended version']);const albums=(Array.isArray(j.albums)?j.albums:[]).filter(a=>!excludedAlbums.has(String(a.label||a.name||a.id||'').trim().toLowerCase()));if(!albums.length)card(root,'Нет данных','Список альбомов пуст','warning');for(const a of albums){const name=String(a.label||a.name||a.id||'Альбом');const count=Number(a.trackCount??a.tracksCount??0);const zip=Boolean(a.zipExists??a.archiveExists??a.zip?.exists??false);const detail='Треков: '+fmt(count)+' · ZIP: '+(zip?'есть':'не подтверждён');card(root,name,detail,count===0?'warning':'');lines.push(name+': '+detail)}state.music=lines.join('\n');$('music-state').textContent='Проверено: '+albums.length+' альбомов · '+new Date().toLocaleTimeString('ru-RU')}catch(e){$('music-state').textContent='Не удалось получить данные: '+e.message;card(root,'Проверка недоступна','Проверь авторизацию и доступность R2','error');state.music='ANDRIK MUSIC: '+e.message}}
async function social(){
  const root=$('social-results'), status=$('social-state'), button=$('social-refresh');
  if(button.disabled)return;
  button.disabled=true;
  root.replaceChildren();
  state.social='';
  status.textContent='Читаю сохранённую аналитику…';
  try{
    const {platforms,issues}=await get('/api/control/social-snapshots');
    const labels={youtube:'YouTube',instagram:'Instagram',tiktok:'TikTok',site:'Сайт'};
    const lines=['ANDRIK SOCIAL · '+new Date().toLocaleString('ru-RU')];
    for(const row of platforms){
      const label=labels[row.platform];
      const issue=issues.find(item=>item.id==='social-stale-'+row.platform);
      const detail=[issue?.detail,row.updatedAt && 'Последняя запись: '+row.updatedAt].filter(Boolean).join(' · ');
      card(root,label,detail,issue?'warning':'');
      lines.push(label+': '+detail);
    }
    state.social=lines.join('\n');
    status.textContent='Проверено источников: '+platforms.length+' · Замечаний: '+issues.length;
  }catch(e){
    status.textContent='Не удалось прочитать сохранённую аналитику';
    card(root,'Ошибка проверки',e.message,'error');
    state.social='ANDRIK SOCIAL: '+e.message;
  }finally{button.disabled=false}
}
async function copy(key){const value=state[key]||'Сначала нажми «Проверить»';try{await navigator.clipboard.writeText(value)}catch(_){const el=document.createElement('textarea');el.value=value;document.body.append(el);el.select();document.execCommand('copy');el.remove()}const el=$(key+'-state');el.textContent='Отчёт скопирован'}
document.addEventListener('DOMContentLoaded',()=>{ $('music-refresh')?.addEventListener('click',music);$('social-refresh')?.addEventListener('click',social);$('music-copy')?.addEventListener('click',()=>copy('music'));$('social-copy')?.addEventListener('click',()=>copy('social'));music();social()});
})();