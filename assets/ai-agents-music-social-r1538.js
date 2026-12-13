(()=>{'use strict';
const $=id=>document.getElementById(id);
const state={music:'',social:''};
function card(parent,title,detail,level=''){const d=document.createElement('div');d.className='agent-check-item'+(level?' agent-check-'+level:'');const b=document.createElement('strong');b.textContent=title;const t=document.createElement('small');t.textContent=detail;d.append(b,t);parent.append(d)}
async function get(path){const response=await fetch(path,{credentials:'same-origin',cache:'no-store'});if(!response.ok)throw Error(response.status===401?'Требуется вход владельца':'HTTP '+response.status);const j=await response.json();if(!j.ok)throw Error(j.error||'Ошибка ответа');return j}
function fmt(v){return typeof v==='number'?v.toLocaleString('ru-RU'):String(v??'—')}
async function music(){const root=$('music-results');root.replaceChildren();$('music-state').textContent='Проверяю R2…';try{const j=await get('/api/control/music/albums');const lines=['ANDRIK MUSIC · '+new Date().toLocaleString('ru-RU')];const excludedAlbums=new Set(['каверы','covers','extended version']);const albums=(Array.isArray(j.albums)?j.albums:[]).filter(a=>!excludedAlbums.has(String(a.label||a.name||a.id||'').trim().toLowerCase()));if(!albums.length)card(root,'Нет данных','Список альбомов пуст','warning');for(const a of albums){const name=String(a.label||a.name||a.id||'Альбом');const count=Number(a.trackCount??a.tracksCount??0);const zip=Boolean(a.zipExists??a.archiveExists??a.zip?.exists??false);const detail='Треков: '+fmt(count)+' · ZIP: '+(zip?'есть':'не подтверждён');card(root,name,detail,count===0?'warning':'');lines.push(name+': '+detail)}state.music=lines.join('\n');$('music-state').textContent='Проверено: '+albums.length+' альбомов · '+new Date().toLocaleTimeString('ru-RU')}catch(e){$('music-state').textContent='Не удалось получить данные: '+e.message;card(root,'Проверка недоступна','Проверь авторизацию и доступность R2','error');state.music='ANDRIK MUSIC: '+e.message}}
const sources = [['youtube','YouTube'], ['tiktok','TikTok'], ['instagram','Instagram'], ['site','Сайт']];
async function socialRequest(path) {
  const response = await fetch(path, {credentials:'same-origin', cache:'no-store', signal:AbortSignal.timeout(12000)});
  if (!response.ok) throw Object.assign(Error('HTTP ' + response.status), {status:response.status});
  const data = await response.json();
  if (!data?.ok) throw Error('Нет ответа');
  return data;
}

function socialCards(root, report, saved) {
  const lines = [];
  let warnings = 0;
  for (const [key, label] of sources) {
    const item = report.platforms.find(entry => entry?.platform === key);
    const time = Date.parse(item?.updatedAt || '');
    const issue = item?.problem || report.issues?.find(entry => entry?.id === 'social-stale-' + key)?.detail;
    const warning = issue || (!Number.isFinite(time) ? 'Нет сохранённых данных' :
      Date.now() - time > 48 * 3600000 ? 'Последняя запись старше 48 часов' : '');
    if (warning) warnings++;
    const mode = item?.mode === 'sandbox' ? ' · тестовый режим' : '';
    const detail = [warning, Number.isFinite(time) ? 'Запись от ' + new Date(time).toLocaleString('ru-RU') : ''].filter(Boolean).join(' · ');
    card(root, label + mode, detail, warning ? 'warning' : '');
    lines.push(label + mode + ' · ' + detail);
  }
  const time = new Date(report.checkedAt || Date.now()).toLocaleString('ru-RU');
  const summary = saved ? 'Показан фоновый отчёт от ' + time + '. Повторите проверку позже.' :
    'Проверено ' + time + ' · ' + (warnings ? 'Предупреждений — ' + warnings : 'Все записи свежие');
  $('social-state').textContent = summary;
  state.social = ['ANDRIK SOCIAL', summary, ...lines].join('\n');
}

async function social() {
  const root = $('social-results');
  const button = $('social-refresh');
  if (button.disabled) return;
  button.disabled = true;
  $('social-state').textContent = 'Читаю сохранённую аналитику…';
  root.replaceChildren();
  state.social = '';
  try {
    let report;
    let saved = false;
    try {
      report = await socialRequest('/api/control/social-snapshots');
      if (!Array.isArray(report.platforms) || !report.platforms.length || report.platforms.every(item => item.unavailable)) {
        throw Error('Нет данных');
      }
    } catch (error) {
      if ([401,403].includes(error.status)) throw error;
      const background = await socialRequest('/api/control/agents/background/status');
      const last = background.agents?.social;
      if (last?.status !== 'ok' || !Array.isArray(last.report?.platforms) || last.report.platforms.every(item => item.unavailable)) throw error;
      report = { ...last.report, checkedAt:last.checkedAt };
      saved = true;
    }
    socialCards(root, report, saved);
  } catch (error) {
    const login = [401,403].includes(error.status);
    const message = login ? 'Войдите как владелец, чтобы проверить аналитику.' :
      'Не удалось прочитать отчёты' + (error.status ? ' (HTTP ' + error.status + ')' : '') + '. Повторите проверку позже.';
    $('social-state').textContent = message;
    state.social = 'ANDRIK SOCIAL · ' + message;
  } finally {
    button.disabled = false;
  }
}
async function copy(key){const value=state[key]||'Сначала нажми «Проверить»';try{await navigator.clipboard.writeText(value)}catch(_){const el=document.createElement('textarea');el.value=value;document.body.append(el);el.select();document.execCommand('copy');el.remove()}const el=$(key+'-state');el.textContent='Отчёт скопирован'}
document.addEventListener('DOMContentLoaded',()=>{ $('music-refresh')?.addEventListener('click',music);$('social-refresh')?.addEventListener('click',social);$('music-copy')?.addEventListener('click',()=>copy('music'));$('social-copy')?.addEventListener('click',()=>copy('social'));music();Promise.resolve(window.AndrikOwnerSession?.ready?.()).finally(social)});
})();