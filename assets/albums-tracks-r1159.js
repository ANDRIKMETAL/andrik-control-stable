(()=>{'use strict';
const LANG=String(document.documentElement.lang||'ru').toLowerCase().split('-')[0];
const C={
ru:{summary:'Треки альбома · слушать / скачать',loading:'Загружаем треки…',empty:'Треки доступны во встроенном плеере. MP3 появятся после загрузки альбома.',download:'↓ MP3'},
uk:{summary:'Треки альбому · слухати / завантажити',loading:'Завантажуємо треки…',empty:'Треки доступні у вбудованому плеєрі. MP3 з’являться після завантаження альбому.',download:'↓ MP3'},
sk:{summary:'Skladby albumu · počúvať / stiahnuť',loading:'Načítavam skladby…',empty:'Skladby sú dostupné vo vstavanom prehrávači. MP3 sa zobrazia po nahratí albumu.',download:'↓ MP3'},
en:{summary:'Album tracks · listen / download',loading:'Loading tracks…',empty:'Listen in the built-in player. MP3 files will appear after the album is uploaded.',download:'↓ MP3'}
}[LANG]||null;
const slugFor=id=>id==='album-illusion'?'illusion-of-life':String(id||'').replace(/^album-/,'');
const esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const articles=[...document.querySelectorAll('#discography article.album-card[id^="album-"]')];if(!articles.length)return;
const nodes=new Map();
for(const article of articles){const slug=slugFor(article.id),info=article.querySelector('.album-info');if(!slug||!info)continue;let d=info.querySelector('.album-track-spoiler-r1159[data-album-tracks]');if(!d){d=document.createElement('details');d.className='album-track-spoiler-r1159';d.dataset.albumTracks=slug;d.id=`album-native-tracks-${slug}`;d.innerHTML=`<summary>${C.summary}</summary><div class="album-track-list-r1159"><div class="album-track-empty-r1159">${C.loading}</div></div>`;info.appendChild(d)}nodes.set(slug,d)}
const stopOthers=audio=>document.querySelectorAll('.album-track-spoiler-r1159 audio').forEach(a=>{if(a!==audio&&!a.paused)a.pause()});
document.addEventListener('play',e=>{if(e.target instanceof HTMLAudioElement&&e.target.closest('.album-track-spoiler-r1159'))stopOthers(e.target)},true);
fetch('/api/music/albums/status?r1159='+Date.now(),{cache:'no-store'}).then(async r=>{const d=await r.json().catch(()=>({}));if(!r.ok||!d.ok)throw new Error(d.error||`HTTP ${r.status}`);return d}).then(data=>{
const by=new Map((data.albums||[]).map(a=>[String(a.slug||''),a]));
for(const [slug,d] of nodes){const list=d.querySelector('.album-track-list-r1159'),a=by.get(slug),tracks=Array.isArray(a?.tracks)?a.tracks:[];if(!tracks.length){
if(a?.removedTrackCount){
  const empty={ru:'В этом списке пока нет треков.',uk:'У цьому списку поки немає треків.',sk:'V tomto zozname zatiaľ nie sú žiadne skladby.',en:'No tracks in this list yet.'};
  list.innerHTML=`<div class="album-track-empty-r1159">${empty[LANG]||empty.en}</div>`;
  continue;
}
if(!list.querySelector('audio'))list.innerHTML=`<div class="album-track-empty-r1159">${C.empty}</div>`;continue}
// Keep the existing controls when the server confirms the rendered track list.
const rows=list.querySelectorAll('.album-track-row-r1159');
if(rows.length===tracks.length && tracks.every((t,i)=>{
  const row=rows[i], n=String(t.track||i+1).padStart(2,'0');
  return row.querySelector('audio')?.getAttribute('src')===t.url &&
    row.querySelector('a')?.getAttribute('href')===t.downloadUrl &&
    row.querySelector('.album-track-name-r1159')?.textContent.trim()===n+'. '+t.title;
}))continue;
list.innerHTML=tracks.map((t,i)=>{const n=String(t.track||i+1).padStart(2,'0'),title=t.title||t.key||`Track ${i+1}`,src=t.url||('https://music.andrikmetal.com/'+String(t.key||'')),dl=t.downloadUrl||('/api/music/download?key='+encodeURIComponent(t.key||''));return `<div class="album-track-row-r1159"><div class="album-track-name-r1159"><b>${esc(n)}.</b> ${esc(title)}</div><a class="album-track-download-r1159" href="${esc(dl)}">${C.download}</a><audio controls preload="none" aria-label="${esc(title)}" src="${esc(src)}"></audio></div>`}).join('')}
}).catch(()=>{for(const d of nodes.values()){const list=d.querySelector('.album-track-list-r1159');if(list&&!list.querySelector('audio'))list.innerHTML=`<div class="album-track-empty-r1159">${C.empty}</div>`}});
})();
