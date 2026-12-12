(()=>{
'use strict';
const root=document.getElementById('youtubeRadioR565');
if(!root)return;
const libraryUrl='/api/music/downloads';
const disabledAlbums=['albums/illusion-of-life/','albums/ocean/'];
const KEY_SESSION='andrik-comments-admin-key';
const KEY_LOCAL='andrik-comments-admin-key-persistent';
const getKey=()=>{try{return localStorage.getItem(KEY_LOCAL)||sessionStorage.getItem(KEY_SESSION)||''}catch(_){return''}};
const $=id=>document.getElementById(id);
const text=(id,value)=>{const el=$(id);if(el)el.textContent=value};
const safe=v=>String(v??'').trim();
const number=v=>new Intl.NumberFormat('ru-RU').format(Math.max(0,Number(v)||0));
const channelLiveUrl='https://www.youtube.com/@andrikmetal/live';
const videoIdPattern=/^[A-Za-z0-9_-]{11}$/;
const activeVideoId=data=>data?.active===true&&videoIdPattern.test(safe(data.videoId))?safe(data.videoId):'';
const watchUrl=id=>`https://www.youtube.com/watch?v=${id}`;
const setYoutubeTarget=window.AndrikYoutubeLinks?.setTarget||((link,url)=>{link.href=url;link.dataset.webUrl=url;});
function readYoutubeIdR1555(value){
 const input=safe(value);
 if(videoIdPattern.test(input))return input;
 try{
  const url=new URL(input);
  if(!['https:','http:'].includes(url.protocol)||url.username||url.password)return '';
  const host=url.hostname.toLowerCase(),parts=url.pathname.split('/').filter(Boolean);
  if(host==='youtu.be')return parts[0]||'';
  if(!['www.youtube.com','youtube.com','m.youtube.com','music.youtube.com'].includes(host))return '';
  if(parts[0]==='watch')return url.searchParams.get('v')||'';
  if(['live','embed','shorts'].includes(parts[0]))return parts[1]||'';
 }catch(_){}
 return '';
}
const hintForm=$('radioLiveHintR1555')?.querySelector('form');
hintForm?.addEventListener('submit',async event=>{
 event.preventDefault();
 const button=hintForm.querySelector('button'),result=hintForm.querySelector('output');
 const videoId=readYoutubeIdR1555($('radioLiveUrlR1555').value);
 result.style.color='#ffd786';
 if(!videoIdPattern.test(videoId)){result.textContent='Вставь ссылку на видео YouTube или его ID из 11 символов.';return;}
 button.disabled=true;result.textContent='Проверяю канал и статус LIVE…';
 try{
  const api=window.AndrikRadioDataR1483;
  await api.requestJson('/api/control/radio-live-hint-r1555',{body:{videoId}});
  if(youtubeLoadingR1502)await youtubeLoadingR1502;
  api.invalidate();
  await loadYoutube();
  result.textContent=currentLiveIdR1446===videoId?'Эфир подтверждён · '+videoId:'Ссылка проверена. Ожидаю обновления YouTube.';
  if(currentLiveIdR1446===videoId)result.style.color='#a3e5bf';
 }catch(error){result.textContent=explainRadioStatsR1484(error?.message);}
 finally{button.disabled=false;}
});
function explainRadioStatsR1484(value){
 const raw=safe(value);
 if(/^unauthorized$|HTTP 401/i.test(raw))return 'Нужен вход владельца в контрольку.';
 if(/D1.*(?:limit|quota|exceed)|rows[_ ]?written|daily D1/i.test(raw))return 'Достигнут лимит базы D1. Сохранённая статистика временно недоступна.';
 if(/quota|dailyLimit/i.test(raw))return 'Исчерпана квота YouTube API.';
 if(/invalid_grant|expired|revoked|oauth-not-connected|oauth-client-not-configured|(?:oauth|owner-probe-error).*bad request/i.test(raw))return 'Нужно проверить подключение YouTube для статистики.';
 if(/API.key.not.valid|API_KEY_INVALID|keyInvalid/i.test(raw))return 'YouTube отклонил API-ключ.';
 if(/sample-not-saved|sample-not-written|D1|database|binding/i.test(raw))return 'Не удалось сохранить замер статистики.';
 if(/concurrentViewers-missing/i.test(raw))return 'YouTube не сообщил зрителей онлайн (проверены video и канал владельца). Просмотры LIVE собираются отдельно.';
 if(/viewCount-missing/i.test(raw))return 'YouTube API не вернул счётчик просмотров.';
 if(/video-not-returned/i.test(raw))return 'YouTube не вернул данные выбранного эфира.';
 return raw||'Нет ответа от YouTube API.';
}
function statsDiagnosticR1484(kind,message,details=''){
 let box=$('radioStatsDiagnosticR1484');
 if(!box){
  box=document.createElement('div');box.id='radioStatsDiagnosticR1484';box.setAttribute('role','status');
  Object.assign(box.style,{marginTop:'10px',padding:'10px',border:'1px solid #3c4b61',borderRadius:'12px',fontSize:'12px',lineHeight:'1.45',wordBreak:'break-word',background:'#090e16'});
  root.appendChild(box);
 }
 box.dataset.kind=kind;box.style.color=kind==='ok'?'#a3e5bf':kind==='warn'?'#ffd786':'#ff9cae';
 const previousProbe=box.querySelector('[data-ingest-probe]');
 const title=document.createElement('div');title.textContent=message;box.replaceChildren(title);
 if(details){
  const fold=document.createElement('details'),summary=document.createElement('summary'),reason=document.createElement('div');
  summary.textContent='Причина / источник';reason.textContent=details;reason.style.marginTop='6px';fold.append(summary,reason);box.appendChild(fold);
 }
 if(kind!=='ok'&&/oauth|invalid_grant|token|expired|revoked|owner-probe-error/i.test(details)){
  const link=document.createElement('a');link.href='/youtube-device-auth-admin.html';link.textContent='Проверить подключение YouTube';link.style.color='#b8dfff';box.appendChild(link);
 }
 // Keep the manual result visible while the statistics panel refreshes.
 if(previousProbe){box.append(previousProbe);return;}
 const probe=document.createElement('div');probe.dataset.ingestProbe='';
 const diagnostic=document.createElement('button');diagnostic.type='button';diagnostic.textContent='🔎 Проверить ID и приём YouTube';
 Object.assign(diagnostic.style,{marginTop:'8px',border:'1px solid #3c637b',borderRadius:'9px',padding:'7px 10px',background:'#182637',color:'#b9e6ff'});
 const result=document.createElement('pre');Object.assign(result.style,{whiteSpace:'pre-wrap',fontSize:'11px',maxHeight:'200px',overflow:'auto',wordBreak:'break-word',margin:'7px 0 0'});
 diagnostic.addEventListener('click',async()=>{
  diagnostic.disabled=true;result.textContent='Проверяю эфир и входящий поток YouTube…';
  try{const data=await window.AndrikRadioDataR1483.requestJson(`/api/control/radio-live-debug-r1521?ts=${Date.now()}`,{timeoutMs:35000});
   const ingest=data.ingest;
   const summary=ingest?`YouTube · ${ingest.videoId} · ${ingest.cached?'сохранённый замер':'запрос к API'}\nПоток · ${ingest.streamStatus||'нет данных'}\nКачество · ${ingest.healthStatus||'нет данных'}`:'YouTube не подтвердил ID активного эфира.';
   result.textContent=summary+'\n'+(ingest?.updatedAt||data.at||'')+'\n\n'+JSON.stringify(data,null,2);
  }catch(error){result.textContent='Ошибка диагностики: '+String(error?.message||error)}
  finally{diagnostic.disabled=false}
 });
 probe.append(diagnostic,result);box.append(probe);
}
let lastAudienceDataR1484=null,currentViewsR1484=null;

let liveStartedAt='',currentLiveIdR1446='',hasVisibleViewsR1446=false,currentOnlineR1446=null;
function uptimeLabel(value){const start=Date.parse(value||'');if(!Number.isFinite(start))return '—';const sec=Math.max(0,Math.floor((Date.now()-start)/1000));const d=Math.floor(sec/86400),h=Math.floor((sec%86400)/3600),m=Math.floor((sec%3600)/60);if(d>0)return `${d} д ${h} ч ${m} мин`;if(h>0)return `${h} ч ${m} мин`;return `${m} мин`;}
function refreshUptime(){text('youtubeRadioUptimeR565',liveStartedAt?uptimeLabel(liveStartedAt):'—')}
function setLive(live,label){const pill=$('youtubeRadioLiveR565');if(!pill)return;pill.classList.toggle('is-live',Boolean(live));const span=pill.querySelector('span');if(span)span.textContent=label||(live?'ЭФИР ИДЁТ':'ОЖИДАЕТ СИГНАЛ')}
function healthLabel(data){const health=safe(data?.healthStatus).toLowerCase();const stream=safe(data?.streamStatus).toLowerCase();const life=safe(data?.lifeCycleStatus).toLowerCase();const issues=Array.isArray(data?.healthIssues)?data.healthIssues:[];if(['bad','error','poor','critical','failed'].includes(health)||issues.length)return'ПЛОХО';if(['good','ok','excellent'].includes(health))return'ОТЛИЧНО';if(stream==='active')return'СИГНАЛ ОК';if(life==='live'||data?.active)return'ЭФИР ИДЁТ';return'ЖДЁТ СИГНАЛ'}
async function loadLibrary(){
text('youtubeRadioModeR565','MP3 + КЛИП');text('youtubeRadioCycleR565','AUTO');refreshUptime();
}
function updateLinks(data){
 const liveId=activeVideoId(data);
 const liveTarget=liveId?watchUrl(liveId):channelLiveUrl;
 for(const link of [$('radioOpenLiveR943'),document.querySelector('#youtubeActionsBottomR1264 a[data-youtube-live-auto]')]){
  if(link)setYoutubeTarget(link,liveTarget);
 }
 const map=[['youtubeRadioStudioR576','studioUrl'],['youtubeRadioAnalyticsR576','analyticsUrl'],['youtubeRadioWatchR576','watchUrl']];
 for(const [id,key] of map){
  const link=$(id);
  if(!link)continue;
  if(key==='watchUrl')setYoutubeTarget(link,data?.watchUrl||channelLiveUrl);
  else link.href=data?.[key]||'https://studio.youtube.com/';
 }
}
function renderYoutube(data){
const healthCard=$('youtubeRadioHealthR565');if(healthCard)healthCard.title='';
currentLiveIdR1446=safe(data?.videoId);
currentOnlineR1446=data?.concurrentViewers??null;
currentViewsR1484=data?.views??null;
const life=safe(data?.lifeCycleStatus).toLowerCase();
const stream=safe(data?.streamStatus).toLowerCase();
const live=Boolean(activeVideoId(data));
const signal=Boolean(data?.signalActive)||stream==='active';
liveStartedAt=live?safe(data?.actualStartTime):'';
refreshUptime();
setLive(live,live?'ЭФИР ИДЁТ':'YOUTUBE · НЕТ ПОДТВЕРЖДЕНИЯ');
text('youtubeRadioViewersR565',!live||data?.concurrentViewers==null?'—':number(data.concurrentViewers));
// Daily starts come from dated D1 deltas, never from lifetime viewCount.
text('youtubeRadioStartsR947','—');
// An old browser cache must not override a current API response.
const visibleCandidates=[data?.visibleViews,data?.displayViews,data?.studioViews,data?.engagedViews].map(v=>v==null?null:Number(v)).filter(v=>Number.isFinite(v)&&v>=0);
const visible=visibleCandidates.length?visibleCandidates[0]:null;
hasVisibleViewsR1446=visible!=null;
text('youtubeRadioViewsR565',visible==null?(data?.views==null?'—':number(data.views)):number(visible));
const streamCaption=$('radioCurrentStreamR1518');
if(streamCaption){
 const id=videoIdPattern.test(currentLiveIdR1446)?currentLiveIdR1446:'';
 const label=document.createElement('span');
 label.textContent=id?'🔴 '+(safe(data?.title)||'ANDRIK RADIO')+' · '+id:'YouTube пока не подтвердил эфир.';
 streamCaption.replaceChildren(label);
 {
  const link=document.createElement('a');
  link.textContent=id?' · Открыть LIVE':' · Открыть канал';
  link.dataset.forceApp='youtube';
  link.rel='noopener noreferrer';
  setYoutubeTarget(link,id?watchUrl(id):channelLiveUrl);
  streamCaption.append(link);
 }
}
const viewsCard=$('youtubeRadioViewsCardR947');
if(viewsCard)viewsCard.title=visible!=null?'Просмотры текущего LIVE · YouTube':'YouTube Data API · viewCount текущего LIVE; возможна задержка YouTube';
const startsCard=$('youtubeRadioStartsCardR947');
if(startsCard)startsCard.title='YouTube Data API · playback starts / viewCount';
text('youtubeRadioLikesR565',data?.likes==null?'—':number(data.likes));
text('youtubeRadioHealthR565',live?healthLabel(data):life==='complete'?'ЗАВЕРШЁН':signal?'СИГНАЛ ЕСТЬ':'ОЖИДАНИЕ');
text('youtubeRadioNowTitleR565',live||signal||life==='complete'?(safe(data?.title)||'ANDRIK RADIO'):'Ожидаем новую трансляцию');
text('youtubeRadioNowMetaR565',live?'R2 MP3 → VPS → YouTube LIVE':life==='complete'?'Эфир завершён · доступен архив YouTube':signal?'YouTube получает видеосигнал':'Новый сеанс появится автоматически по расписанию');
text('youtubeRadioNextR565',live?'Воспроизведение идёт по настройкам текущего сеанса':'Следующий сеанс — по расписанию');
updateLinks(data);
const numericStatsR1484=[data?.views,data?.concurrentViewers,data?.likes].some(v=>v!=null&&Number.isFinite(Number(v)));
const sampleR1484=data?.audienceSampleR1484||data?.audienceSampleR1446;
const warningR1484=safe(data?.statisticsWarning||(sampleR1484?.ok===false?sampleR1484.warning:''));
const attemptsR1484=(data?.statisticsAttempts||[]).map(a=>safe(a.mode)+': '+safe(a.error)).join(' | ');
const stampR1484=data?.updatedAt?new Date(data.updatedAt).toLocaleTimeString('ru-RU',{timeZone:'Europe/Bratislava',hour:'2-digit',minute:'2-digit',second:'2-digit'}):'—';
statsDiagnosticR1484(numericStatsR1484?(warningR1484?'warn':'ok'):(safe(data?.status)==='waiting'?'ok':'warn'),
 numericStatsR1484?(warningR1484?explainRadioStatsR1484(warningR1484):'Статистика LIVE · '+stampR1484):safe(data?.status)==='waiting'?'Следующий эфир по расписанию · статистика появится после запуска':'Нет данных статистики YouTube',
 [data?.statisticsSource||data?.source,warningR1484,attemptsR1484,sampleR1484?.sampledAt?'Сохранён замер: '+sampleR1484.sampledAt:''].filter(Boolean).join(' · '));
const note=$('youtubeRadioNoteR565');
if(note){
const parts=[safe(data?.lifeCycleStatus),safe(data?.streamStatus),safe(data?.privacyStatus)].filter(Boolean);
const issues=Array.isArray(data?.healthIssues)?data.healthIssues:[];
note.textContent=issues.length?`YouTube: ${parts.join(' • ')} · ${issues.slice(0,2).map(x=>[safe(x?.type),safe(x?.reason),safe(x?.description)].filter(Boolean).join(' — ')).join(' · ')||'есть предупреждение'}`:`R1045 · ${live?'LIVE':signal?'СИГНАЛ ПРИНЯТ, ЭФИР ЕЩЁ НЕ НАЧАТ':'ЖДЁТ СИГНАЛ'} · YouTube: ${parts.join(' • ')||'—'} · ${new Date().toLocaleTimeString('ru-RU',{hour:'2-digit',minute:'2-digit',second:'2-digit'})}`;
}
}
async function loadAudienceFallbackR1264(){
window.dispatchEvent(new CustomEvent('andrik:radio-current-r1556',{detail:currentLiveIdR1446}));
try{
const d=await window.AndrikRadioDataR1483.load('',{videoId:currentLiveIdR1446});if(!d?.ok)return false;lastAudienceDataR1484=d;const q=d.summary||{};
const sameLive=/^[A-Za-z0-9_-]{11}$/.test(currentLiveIdR1446)&&d.videoId===currentLiveIdR1446&&d.activeVideoId===currentLiveIdR1446;
if(sameLive)text('youtubeRadioStartsR947',q.launches==null?'—':number(q.launches));
if(sameLive&&q.lastViewsVideoId===currentLiveIdR1446&&currentViewsR1484==null&&!hasVisibleViewsR1446&&q.lastCumulativeViews!=null)
 text('youtubeRadioViewsR565',number(q.lastCumulativeViews)+' · сохранено');
if(sameLive||(!currentLiveIdR1446&&!d.videoId))window.dispatchEvent(new CustomEvent('andrik:radio-audience-r1446',{detail:d}));
const a=$('youtubeRadioStartsCardR947');if(a)a.title='Fallback: локальная статистика эфира из двухминутных YouTube-сэмплов';
const v=$('youtubeRadioViewsCardR947');if(v&&currentViewsR1484==null&&!hasVisibleViewsR1446)v.title='YouTube API: последнее сохранённое суммарное viewCount текущего LIVE';
return true;
}catch(_){return false}
}
async function loadTransportFallbackR1264(reason=''){
const strip=$('radioVpsR1556');
try{
const d=await window.AndrikRadioDataR1483.requestJson(`/api/control/radio-remote-r627/status?ts=${Date.now()}`,{timeoutMs:8000});
const s=d?.agent?.status||{},service=['active','running'].includes(safe(s.service).toLowerCase());
const publisher=Boolean(s.publisher),video=Boolean(s.videoFeederRunning||s.clipActive),transport=s.transportHealthy===true;
const expected=Math.max(1,Number(s.rtmpsExpectedConnectionsR792)||2),lanes=Math.max(0,Number(s.rtmpsEstablishedConnectionsR792)||0);
const good=service&&publisher&&video&&transport&&lanes>=expected;
if(strip){
 strip.dataset.healthy=String(Boolean(d.online&&good));
 text('radioVpsLanesR1556',!d.online?'Нет свежих данных':(good?'':'Проверить · ')+`RTMPS ${lanes}/${expected}`);
 text('radioVpsTrackR1556',d.online&&service&&publisher?safe(s.current):'');
 return true;
}
text('youtubeRadioHealthR565',!d.online?'VPS · НЕТ СВЕЖИХ ДАННЫХ':good?`VPS · RTMPS ${lanes}/${expected}`:'ПРОВЕРЬ VPS');
const h=$('youtubeRadioHealthR565');if(h)h.title=`OVH master: service=${service?'OK':'OFF'} · publisher=${publisher?'OK':'OFF'} · video=${video?'OK':'OFF'} · transport=${transport?'OK':'BAD'} · RTMPS ${lanes}/${expected}${reason?' · YouTube API: '+safe(reason):''}`;
return true;
}catch(_){
 if(strip){strip.dataset.healthy='false';text('radioVpsLanesR1556','Нет данных');text('radioVpsTrackR1556','');}
 return false;
}
}
async function loadYoutubeCoreR1502(){
const strip=$('radioVpsR1556');
if(strip)void loadTransportFallbackR1264();
try{
const data=await window.AndrikRadioDataR1483.metrics();
if(!activeVideoId(data)){
  let fallback=null;
  try{fallback=await window.AndrikRadioDataR1483.requestJson(`/api/public/youtube-live-target?fresh=1&ts=${Date.now()}`,{timeoutMs:12000,authenticated:false})}catch(_){}
  if(activeVideoId(fallback)){renderYoutube({...fallback,source:fallback.source||'public-live-r1521'});await loadAudienceFallbackR1264();return;}
  renderYoutube({status:'unresolved',active:false});
  const lookup=data?.diagnostic?.lookupStatus;
  const reason=[data?.diagnostic?.ownerProbe,lookup,data?.diagnostic?.sessionStatus].filter(Boolean).join(' · ');
  text('youtubeRadioHealthR565','LIVE НЕ ПОДТВЕРЖДЁН');
  text('youtubeRadioNowTitleR565','YouTube пока не подтвердил эфир');
  text('youtubeRadioNowMetaR565','Проверь ссылку на LIVE и подключение YouTube.');
  const message=data?.diagnostic?.ownerProbe==='owner-live-not-public'?'У эфира ограничен доступ. Проверь видимость в YouTube Studio.':
    lookup==='quota-exceeded'?'Исчерпана квота YouTube API. Счётчики обновятся после восстановления доступа.':
    lookup==='youtube-unavailable'?'YouTube API недоступен. Проверь подключение YouTube.':
    'YouTube пока не подтвердил эфир. Если он идёт, выбери «Указать ссылку на LIVE» ниже.';
  statsDiagnosticR1484('warn',message,reason);
  await Promise.all([strip?false:loadTransportFallbackR1264(reason),loadAudienceFallbackR1264()]);
  return;
}
renderYoutube(data);await loadAudienceFallbackR1264();return;
}catch(error){
currentLiveIdR1446='';currentOnlineR1446=null;currentViewsR1484=null;hasVisibleViewsR1446=false;
statsDiagnosticR1484('error',explainRadioStatsR1484(error?.message),safe(error?.message));
for(const id of ['youtubeRadioViewersR565','youtubeRadioViewsR565','youtubeRadioLikesR565','youtubeRadioStartsR947'])text(id,'—');
let publicRendered=false;
try{const d=await window.AndrikRadioDataR1483.requestJson(`/api/public/youtube-live-target?fresh=1&ts=${Date.now()}`,{timeoutMs:12000,authenticated:false});if(activeVideoId(d)){renderYoutube(d);publicRendered=true}}catch(_){}
if(!publicRendered){
 setLive(false,'YOUTUBE · НЕТ ПОДТВЕРЖДЕНИЯ');
 liveStartedAt='';refreshUptime();
 text('youtubeRadioNowTitleR565','Статус эфира неизвестен');
 text('youtubeRadioNoteR565','Проверь приём потока в YouTube Studio.');
 updateLinks();
 text('radioCurrentStreamR1518','📺 ID текущего эфира временно недоступен.');
}
const [,transport]=await Promise.all([loadAudienceFallbackR1264(),publicRendered||strip?false:loadTransportFallbackR1264(error?.message||'')]);
if(!publicRendered&&!transport){text('youtubeRadioHealthR565','LIVE НЕ ПОДТВЕРЖДЁН');const h=$('youtubeRadioHealthR565');if(h)h.title=safe(error?.message)||'YouTube API недоступен'}
if(!publicRendered)text('youtubeRadioNowMetaR565',safe(error?.message)||'YouTube Data API временно недоступен; показаны локальные данные OVH/аудитории');
const q=lastAudienceDataR1484?.summary||{};
const saved=Boolean(currentLiveIdR1446)&&lastAudienceDataR1484?.videoId===currentLiveIdR1446&&(Number(q.viewSamples)>0||Number(q.viewerSamples)>0);
const publicStats=publicRendered&&[currentOnlineR1446,currentViewsR1484].some(v=>v!=null&&Number.isFinite(Number(v)));
const cause=[safe(error?.message),safe(lastAudienceDataR1484?.collector?.warning)].filter(Boolean).join(' | ');
statsDiagnosticR1484(saved||publicStats?'warn':'error',saved?'Свежая статистика недоступна; показаны сохранённые замеры.':publicStats?'Основной запрос статистики недоступен; показан резервный ответ.':explainRadioStatsR1484(cause),cause);

}
}
let youtubeLoadingR1502=null;
function loadYoutube(){
 if(youtubeLoadingR1502)return youtubeLoadingR1502;
 const work=loadYoutubeCoreR1502();youtubeLoadingR1502=work;
 return work.finally(()=>{if(youtubeLoadingR1502===work)youtubeLoadingR1502=null;});
}
let youtubeTimer=null,libraryTimer=null;
function armNetworkTimers(){
if(youtubeTimer)clearInterval(youtubeTimer);if(libraryTimer)clearInterval(libraryTimer);
youtubeTimer=libraryTimer=null;
if(document.hidden)return;
youtubeTimer=setInterval(()=>{if(!document.hidden)loadYoutube()},60000);
libraryTimer=setInterval(()=>{if(!document.hidden)loadLibrary()},300000);
}
loadLibrary();loadYoutube();setTimeout(()=>{if(!document.hidden)loadYoutube()},2500);armNetworkTimers();
document.addEventListener('visibilitychange',()=>{
if(document.hidden){if(youtubeTimer)clearInterval(youtubeTimer);if(libraryTimer)clearInterval(libraryTimer);youtubeTimer=libraryTimer=null;return;}
loadLibrary();loadYoutube();armNetworkTimers();
});
setInterval(refreshUptime,30000);
})();
