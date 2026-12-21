(()=>{'use strict';
const $=id=>document.getElementById(id),card=$('mp3R2Card');if(!card)return;
const audio=$('singleR2AudioR560'),cover=$('singleR2CoverR560'),chooseAudio=$('singleR2ChooseAudioR560'),chooseCover=$('singleR2ChooseCoverR560'),audioName=$('singleR2AudioNameR560'),coverName=$('singleR2CoverNameR560'),title=$('singleR2TitleR560'),upload=$('singleR2UploadR560'),publish=$('singleR2PublishR616'),rename=$('singleR2RenameR560'),copy=$('mp3R2Copy'),del=$('mp3R2Delete'),status=$('mp3R2Status'),badge=$('mp3R2Badge'),bar=$('singleR2ProgressBarR560'),typeSingle=$('releaseTypeSingleR1162'),typeCover=$('releaseTypeCoverR1162'),eyeline=$('releaseEyelineR1162'),titleLabel=$('releaseTitleLabelR1162');
let audioFile=null,coverFile=null,currentKey='',currentUrl='',latestKey='',latestUrl='',latestTitle='',latestUploaded='',busy=false,releaseType='single';
const enc=new TextEncoder();
function auth(extra={}){const h={...extra};const k=$('lyricsAdminKey')?.value?.trim();if(k)h['x-admin-key']=k;return h}
function escName(v){return String(v||'').replace(/(?:\.(?:mp3|wav))+$/ig,'').replace(/^\s*\d{1,3}[\s._-]+/,'').replace(/[_]+/g,' ').trim()}
function translit(v){const m={'а':'a','б':'b','в':'v','г':'g','д':'d','е':'e','ё':'yo','ж':'zh','з':'z','и':'i','й':'y','к':'k','л':'l','м':'m','н':'n','о':'o','п':'p','р':'r','с':'s','т':'t','у':'u','ф':'f','х':'h','ц':'ts','ч':'ch','ш':'sh','щ':'sch','ъ':'','ы':'y','ь':'','э':'e','ю':'yu','я':'ya'};return [...String(v||'').toLowerCase()].map(c=>m[c]??c).join('')}
function safeName(v){let b=translit(escName(v)).normalize('NFKD').replace(/[\u0300-\u036f]/g,'').replace(/[^a-z0-9._-]+/g,'_').replace(/^_+|_+$/g,'').replace(/_+/g,'_').slice(0,150);return (b||('track_'+Date.now()))+'.mp3'}
function setProgress(n){if(bar)bar.style.width=Math.max(0,Math.min(100,Number(n)||0))+'%'}
function setStatus(msg,kind=''){status.textContent=msg;badge.textContent=kind==='ok'?'Готово ✓':busy?'Обработка…':(latestKey?'R2 ✓':'Нет файла');badge.classList.toggle('ok',kind==='ok'||Boolean(latestKey));copy.disabled=!currentUrl&&!latestUrl;del.disabled=!currentKey&&!latestKey;rename.disabled=!latestKey||busy;if(publish)publish.disabled=!latestKey||busy}
function syncUpload(){upload.disabled=busy||!audioFile||!escName(title.value)}
function concat(parts){const len=parts.reduce((n,p)=>n+p.length,0),out=new Uint8Array(len);let o=0;for(const p of parts){out.set(p,o);o+=p.length}return out}
function be32(n){return new Uint8Array([(n>>>24)&255,(n>>>16)&255,(n>>>8)&255,n&255])}
function synchsafe(n){return new Uint8Array([(n>>>21)&127,(n>>>14)&127,(n>>>7)&127,n&127])}
function utf16le(text){const arr=[0xff,0xfe];for(const ch of String(text||'')){const cp=ch.codePointAt(0);if(cp<=0xffff)arr.push(cp&255,(cp>>>8)&255);else{const x=cp-0x10000,hi=0xd800+(x>>>10),lo=0xdc00+(x&1023);arr.push(hi&255,hi>>>8,lo&255,lo>>>8)}}return new Uint8Array(arr)}
function frame(id,data){return concat([enc.encode(id),be32(data.length),new Uint8Array([0,0]),data])}
function textFrame(id,text){if(!String(text||'').trim())return new Uint8Array(0);return frame(id,concat([new Uint8Array([1]),utf16le(String(text).trim())]))}
async function apicFrame(file){if(!file)return new Uint8Array(0);const type=file.type==='image/png'?'image/png':'image/jpeg',bytes=new Uint8Array(await file.arrayBuffer());return frame('APIC',concat([new Uint8Array([0]),enc.encode(type),new Uint8Array([0,3,0]),bytes]))}
function stripId3(bytes){if(bytes.length<10||bytes[0]!==73||bytes[1]!==68||bytes[2]!==51)return bytes;const size=((bytes[6]&127)<<21)|((bytes[7]&127)<<14)|((bytes[8]&127)<<7)|(bytes[9]&127);let off=10+size;if((bytes[5]&0x10)!==0)off+=10;return bytes.subarray(Math.min(off,bytes.length))}
async function taggedBlob(file,trackTitle){const original=new Uint8Array(await file.arrayBuffer()),audioBytes=stripId3(original),albumTag=releaseType==='cover'?'Каверы ANDRIK':'Синглы ANDRIK';const frames=[textFrame('TIT2',trackTitle),textFrame('TPE1','ANDRIK'),textFrame('TALB',albumTag),textFrame('TYER',String(new Date().getFullYear())),textFrame('TCON','Heavy Metal')];const pic=await apicFrame(coverFile);if(pic.length)frames.push(pic);const body=concat(frames.filter(x=>x.length)),header=concat([enc.encode('ID3'),new Uint8Array([3,0,0]),synchsafe(body.length)]);return new Blob([header,body,audioBytes],{type:'audio/mpeg'})}
function announceLocal(track){try{localStorage.setItem('andrik-single-r616',JSON.stringify({...track,at:Date.now()}))}catch(_){};try{const bc=new BroadcastChannel('andrik-music-r616');bc.postMessage(track);bc.close()}catch(_){}}
async function verifyPublic(key){for(let i=0;i<4;i++){try{const r=await fetch(`/api/music/singles?r1162=${Date.now()}`,{cache:'no-store'}),d=await r.json().catch(()=>({}));if(r.ok&&(d.tracks||[]).some(x=>x.key===key))return true}catch(_){};await new Promise(r=>setTimeout(r,900*(i+1)))}return false}
function releaseFolder(){return releaseType==='cover'?'covers':'singles'}
function releaseAlbum(){return releaseType==='cover'?'Каверы ANDRIK':'Синглы ANDRIK'}
function releaseLabel(){return releaseType==='cover'?'кавер':'сингл'}
function syncReleaseType(){
typeSingle?.classList.toggle('is-active',releaseType==='single');
typeCover?.classList.toggle('is-active',releaseType==='cover');
if(eyeline)eyeline.textContent=releaseType==='cover'?'ANDRIK Music · COVER':'ANDRIK Music · SINGLE';
if(titleLabel)titleLabel.textContent=releaseType==='cover'?'Название кавера':'Название сингла';
if(title)title.placeholder=releaseType==='cover'?'Например: Ах эти розы':'Например: Падший ангел';
currentKey='';currentUrl='';latestKey='';latestUrl='';latestTitle='';latestUploaded='';
setProgress(0);syncUpload();loadLatest();
}
function pushLabel(p){if(!p)return 'PUSH: нет ответа';if(p.ok&&p.alreadyPublished)return 'PUSH всем уже был ✓';if(p.ok)return `PUSH всем ✓${p.recipients?` · ${p.recipients}`:''}`;return `PUSH не ушёл: ${p.error||'ошибка'}`}
async function publishLatest({auto=false}={}){if(!latestKey||busy)return null;publish&&(publish.disabled=true);if(!auto)setStatus(`Публикуем ${releaseLabel()} и отправляем PUSH всем…`);try{const r=await fetch('/api/control/music/single/publish-latest',{method:'POST',headers:auth({'content-type':'application/json'}),body:JSON.stringify({key:latestKey})}),d=await r.json().catch(()=>({}));if(!r.ok&&!d.ok)throw new Error(d.error||('HTTP '+r.status));const visible=await verifyPublic(latestKey);setStatus(`${latestTitle||latestKey} · ${visible?'на главной ✓':'R2 ✓, главная обновится автоматически'} · ${pushLabel(d)}`,'ok');announceLocal({key:latestKey,title:latestTitle});return d}catch(e){if(!auto)setStatus('Ошибка публикации: '+e.message);return null}finally{publish&&(publish.disabled=!latestKey||busy)}}
let latestRequest=0;
async function loadLatest(){
  const requestId=++latestRequest, folder=releaseFolder();
  latestKey='';latestUrl='';latestTitle='';latestUploaded='';
  setStatus('Проверяем список треков…');
  try{
    const r=await fetch('/api/music/singles?r1162='+Date.now(),{cache:'no-store'});
    const data=await r.json();
    if(!r.ok||!data.ok)throw new Error('unavailable');
    if(requestId!==latestRequest||busy||folder!==releaseFolder())return;
    const track=data.tracks.find(t=>t.key.startsWith(folder+'/'));
    if(!track){setStatus(folder==='covers'?'Нет опубликованных MP3-каверов.':'Нет опубликованных синглов.');return}
    latestKey=track.key;
    latestUrl=track.url||('https://music.andrikmetal.com/'+track.key);
    latestTitle=escName(track.title||track.name||track.key);
    latestUploaded=track.publishedAt||track.uploaded||'';
    setStatus(`Последний ${releaseLabel()} на сайте · ${latestTitle}`,'ok');
  }catch(_){
    if(requestId===latestRequest&&!busy)setStatus('Не удалось проверить список треков.');
  }
}
window.addEventListener('andrik-category-changed',({detail})=>{
  if(detail.category!==releaseFolder())return;
  if(detail.hidden&&detail.key===currentKey){currentKey='';currentUrl=''}
  if(!busy)loadLatest();
});
typeSingle?.addEventListener('click',()=>{if(!busy&&releaseType!=='single'){releaseType='single';syncReleaseType()}});
typeCover?.addEventListener('click',()=>{if(!busy&&releaseType!=='cover'){releaseType='cover';syncReleaseType()}});
chooseAudio?.addEventListener('click',()=>{if(!busy)audio.click()});
chooseCover?.addEventListener('click',()=>{if(!busy)cover.click()});
audio?.addEventListener('change',()=>{const f=audio.files?.[0]||null;if(f&&!/\.(?:wav|mp3)$/i.test(f.name)){audio.value='';audioFile=null;audioName.textContent='Нужен WAV или MP3';syncUpload();return}audioFile=f;audioName.textContent=f?f.name:'Файл не выбран';if(f&&!title.value.trim())title.value=escName(f.name);syncUpload();setStatus(f?'Аудио выбрано. Можно добавить обложку и загрузить.':'Выберите WAV или MP3.')});
cover?.addEventListener('change',()=>{const f=cover.files?.[0]||null;if(f&&!/^image\/(?:jpeg|png)$/i.test(f.type)){cover.value='';coverFile=null;coverName.textContent='Нужен JPG или PNG';return}coverFile=f;coverName.textContent=f?f.name:'Без обложки';setStatus(f?'Обложка выбрана ✓':'Обложка не выбрана.')});
title?.addEventListener('input',syncUpload);title?.addEventListener('blur',()=>{const clean=escName(title.value);if(clean)title.value=clean});
upload?.addEventListener('click',async()=>{if(busy||!audioFile)return;const trackTitle=escName(title.value);if(!trackTitle){title.focus();return}title.value=trackTitle;latestRequest++;busy=true;syncUpload();chooseAudio.disabled=true;chooseCover.disabled=true;rename.disabled=true;publish&&(publish.disabled=true);setProgress(4);setStatus('Подготовка «'+trackTitle+'»…');try{let source=audioFile;if(/\.wav$/i.test(audioFile.name)){if(typeof window.andrikWavToMp3R324!=='function')throw new Error('Модуль WAV → MP3 не загрузился');setStatus('WAV → MP3 320 kbps…');source=await window.andrikWavToMp3R324(audioFile,(pct,msg)=>{setProgress(5+Math.round((Number(pct)||0)*.70));if(msg)status.textContent=msg});}else setProgress(68);setStatus('Записываем название и обложку в MP3…');const blob=await taggedBlob(source,trackTitle);setProgress(82);const name=safeName(trackTitle),folder=releaseFolder(),albumTag=releaseAlbum(),r=await fetch('/api/control/music/mp3?name='+encodeURIComponent(name)+'&folder='+encodeURIComponent(folder),{method:'PUT',headers:auth({'content-type':'audio/mpeg','x-andrik-track-title':encodeURIComponent(trackTitle),'x-andrik-track-artist':encodeURIComponent('ANDRIK'),'x-andrik-track-album':encodeURIComponent(albumTag),'x-andrik-track-year':encodeURIComponent(String(new Date().getFullYear())),'x-andrik-track-genre':encodeURIComponent('Heavy Metal')}),body:blob}),d=await r.json().catch(()=>({}));if(!r.ok)throw new Error(d.message||d.error||('HTTP '+r.status));currentKey=latestKey=d.key;currentUrl=latestUrl=d.url;latestTitle=trackTitle;latestUploaded=d.metadata?.publishedAt||new Date().toISOString();setProgress(100);announceLocal({key:d.key,title:trackTitle});const visible=await verifyPublic(d.key);setStatus(`Готово: ${trackTitle} → R2 ✓ · ${visible?'главная ✓':'главная обновляется'} · ${pushLabel(d.releasePush)}${(d.singleCleanup?.deleted||d.coverCleanup?.deleted)?` · дублей удалено: ${Number(d.singleCleanup?.deleted||d.coverCleanup?.deleted||0)}`:''}`,'ok');audioFile=null;coverFile=null;audio.value='';cover.value='';audioName.textContent='Файл не выбран';coverName.textContent='Без обложки';title.value='';syncUpload()}catch(e){setProgress(0);setStatus('Ошибка: '+e.message)}finally{busy=false;chooseAudio.disabled=false;chooseCover.disabled=false;rename.disabled=!latestKey;publish&&(publish.disabled=!latestKey);syncUpload()}});
publish?.addEventListener('click',()=>publishLatest({auto:false}));
rename?.addEventListener('click',async()=>{const key=currentKey||latestKey,t=escName(title.value);if(!key){setStatus(`В R2 пока нет ${releaseLabel()}а для переименования.`);return}if(!t){title.focus();return}title.value=t;rename.disabled=true;setStatus('Сохраняем название «'+t+'»…');try{const r=await fetch('/api/control/music/mp3?key='+encodeURIComponent(key),{method:'PATCH',headers:auth({'x-andrik-track-title':encodeURIComponent(t)})}),d=await r.json().catch(()=>({}));if(!r.ok)throw new Error(d.message||d.error||('HTTP '+r.status));latestKey=d.key;latestUrl=d.url;latestTitle=t;if(currentKey===key){currentKey=d.key;currentUrl=d.url}announceLocal({key:d.key,title:t});setStatus('Название сохранено: '+t+' · главная обновится автоматически','ok')}catch(e){setStatus('Ошибка: '+e.message)}finally{rename.disabled=!latestKey||busy}});
copy?.addEventListener('click',async()=>{const url=currentUrl||latestUrl;if(!url)return;try{await navigator.clipboard.writeText(url);setStatus('Ссылка скопирована ✓','ok')}catch(_){prompt('Скопируйте ссылку',url)}});
del?.addEventListener('click',async()=>{const key=currentKey||latestKey;if(!key||!confirm(`Удалить этот ${releaseLabel()} из R2?`))return;del.disabled=true;try{const r=await fetch('/api/control/music/mp3?key='+encodeURIComponent(key),{method:'DELETE',headers:auth()}),d=await r.json().catch(()=>({}));if(!r.ok)throw new Error(d.message||d.error||('HTTP '+r.status));if(currentKey===key){currentKey='';currentUrl=''}if(latestKey===key){latestKey='';latestUrl='';latestTitle=''}announceLocal({deleted:key});setProgress(0);setStatus(`${releaseLabel()==='кавер'?'Кавер':'Сингл'} удалён из R2.`)}catch(e){setStatus('Ошибка удаления: '+e.message)}finally{del.disabled=!currentKey&&!latestKey}});
if(title)title.value='';setProgress(0);syncReleaseType();
})();
