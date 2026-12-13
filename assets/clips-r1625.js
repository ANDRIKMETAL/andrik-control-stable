(() => {
  'use strict';
  // Static previews are tied to the R2 key and byte size. Replaced and new
  // uploads get a lazy video frame until their own previews are published.
  const images = {
    "radio/clips/andrik-clip-1797191341278.mp4": ["last-light", 352, 229463301],
    "radio/clips/andrik-clip-1797191237238.mp4": ["basement", 204, 164917742],
    "radio/clips/andrik-clip-1797191106726.mp4": ["battle", 325, 227891461],
    "radio/clips/andrik-clip-1797190979977.mp4": ["endless", 323, 220247097],
    "radio/clips/andrik-clip-1797190827554.mp4": ["om", 320, 266345126],
    "radio/clips/andrik-clip-1797190689711.mp4": ["here", 361, 303748048],
    "radio/clips/nothing-to-become.mp4": ["nothing", 276, 285798158],
    "radio/clips/andrik-clip-1797190373818.mp4": ["abyss", 295, 260112810],
    "radio/clips/andrik-clip-1797190239598.mp4": ["eternity", 294, 205362430],
    "radio/clips/the-lost-ring.mp4": ["lost-ring", 295, 190798192],
    "radio/clips/i-am-not-my-mind.mp4": ["not-my-mind", 319, 469371018],
    "radio/clips/beneath-the-skin.mp4": ["beneath", 368, 228650283],
    "radio/clips/andrik-clip-1791492540024.mp4": ["dust", 250, 224150052],
    "radio/clips/mind-is-a-trap.mp4": ["mind", 318, 280787197],
    "radio/clips/you-are-already-that.mp4": ["already", 433, 467021164],
    "radio/clips/dance-of-death.mp4": ["dance", 253, 252818471],
    "radio/clips/andrik-clip-1788563451059.mp4": ["moon", 316, 183822926],
    "clips/joy-of-being-official-2026.mp4": ["joy", 322, 283405023],
    "clips/ya-est-official-2026.mp4": ["i-am", 300, 258936039]
  };
  const labels = {
    ru: ['Смотреть','Превью','Стоп','Скачать','Клипов пока нет','Ничего не найдено','Не удалось загрузить клипы','Повторить','Видео недоступно','Открыть файл'],
    uk: ['Дивитися','Прев’ю','Стоп','Завантажити','Кліпів поки немає','Нічого не знайдено','Не вдалося завантажити кліпи','Повторити','Відео недоступне','Відкрити файл'],
    sk: ['Prehrať','Ukážka','Zastaviť','Stiahnuť','Zatiaľ žiadne klipy','Nič sa nenašlo','Klipy sa nepodarilo načítať','Skúsiť znova','Video nie je dostupné','Otvoriť súbor'],
    en: ['Watch','Preview','Stop','Download','No videos yet','No matches','Could not load videos','Retry','Video unavailable','Open file']
  };
  const [watch, preview, stop, download, empty, noMatch, failed, retry, unavailable, openFile] = labels[document.documentElement.lang];
  const $ = s => document.querySelector(s);
  const dialog = $('dialog');
  const player = $('.player video');
  const list = $('#clips');
  const filter = $('#filter');
  const status = $('#status');
  const reduced = matchMedia('(prefers-reduced-motion: reduce)');
  const mouse = matchMedia('(hover: hover) and (pointer: fine)');
  const loading = status.textContent;
  let active, hoverTimer;
  const duration = s => Math.floor(s/60) + ':' + String(Math.floor(s%60)).padStart(2,'0');
  const normal = s => s.toLowerCase().replace(/ё/g,'е').trim();
  const bytes = size => size < 1048576 ? Math.round(size/1024)+' KB' : Math.round(size/1048576)+' MB';

  function release(video) {
    video.pause();
    video.removeAttribute('src');
    video.load();
  }

  function stopPreview() {
    clearTimeout(hoverTimer);
    if (!active) return;
    const {row, button, video} = active;
    active = null;
    row.classList.remove('active');
    row.style.removeProperty('--progress');
    button.setAttribute('aria-pressed','false');
    button.querySelector('span').textContent = preview;
    video.remove();
    release(video);
  }

  function sample(row, button, source, full, manual) {
    stopPreview();
    if (dialog.open || row.hidden || document.hidden) return;
    const poster = row.querySelector('.poster');
    const video = document.createElement('video');
    active = {row, button, video, manual};
    video.muted = video.playsInline = true;
    video.setAttribute('aria-hidden','true');
    video.hidden = true;
    poster.append(video);
    button.setAttribute('aria-pressed','true');
    button.querySelector('span').textContent = stop;
    row.classList.add('active');
    const finish = () => { if (active?.video === video) stopPreview(); };
    video.onplaying = () => { video.hidden = false; };
    video.ontimeupdate = () => {
      if (active?.video !== video) return;
      row.style.setProperty('--progress', Math.min(100,video.currentTime * 25)+'%');
      if (video.currentTime >= 4) finish();
    };
    video.onended = finish;
    video.onerror = () => {
      if (active?.video !== video) return;
      if (source !== full && manual) sample(row,button,full,full,manual);
      else if (!manual) finish();
      else {
        finish();
        button.querySelector('span').textContent = unavailable;
      }
    };
    video.src = source;
    video.play().catch(finish);
  }

  function openClip(clip, image, title) {
    stopPreview();
    $('#playing').textContent = title;
    $('#message').textContent = 'MP4 · ' + bytes(clip.size);
    $('#save').href = clip.downloadUrl;
    $('#save').download = clip.name;
    player.classList.remove('vertical');
    player.poster = image || '';
    player.src = clip.url;
    dialog.showModal();
    player.play().catch(() => { /* Keep native controls available if autoplay is blocked. */ });
  }
  player.onloadedmetadata = () => player.classList.toggle('vertical',player.videoHeight > player.videoWidth);
  player.onerror = () => {
    if (!dialog.open) return;
    const link = document.createElement('a');
    link.href = player.src;
    link.textContent = openFile;
    $('#message').replaceChildren(unavailable+' · ', link);
  };
  $('#close').onclick = () => dialog.close();
  dialog.onclick = e => { if (e.target === dialog) dialog.close(); };
  dialog.onclose = () => release(player);
  document.addEventListener('visibilitychange', () => { if (document.hidden) stopPreview(); });

  // For a fresh upload only: request a still when its row comes into view.
  const visible = 'IntersectionObserver' in window ? new IntersectionObserver(entries => {
    for (const {target, isIntersecting} of entries) {
      if (!isIntersecting) {
        if (active?.row === target) stopPreview();
        continue;
      }
      const still = target.querySelector('[data-frame]');
      if (still) {
        still.src = still.dataset.frame;
        delete still.dataset.frame;
      }
    }
  }) : null;

  function card(clip) {
    const row = $('#card').content.firstElementChild.cloneNode(true);
    const title = clip.title || clip.name;
    const poster = row.querySelector('.poster');
    const stamp = row.querySelector('.duration');
    const button = row.querySelector('.preview');
    const link = row.querySelector('.download');
    const [slug, seconds, size] = images[clip.key] || [];
    const base = slug && size === clip.size ? '/assets/clips-r1625/'+slug : '';
    function lazyFrame() {
      const still = document.createElement('video');
      still.muted = still.playsInline = true;
      still.preload = 'metadata';
      still.setAttribute('aria-hidden','true');
      still.dataset.frame = clip.url + '#t=1';
      still.onloadedmetadata = () => {
        if (Number.isFinite(still.duration)) stamp.textContent = duration(Math.ceil(still.duration));
      };
      still.onerror = () => still.remove();
      poster.prepend(still);
      if (visible) { visible.unobserve(row); visible.observe(row); }
      else still.src = still.dataset.frame;
    }
    if (base) {
      const img = new Image(768,432);
      img.alt = '';
      img.loading = 'lazy';
      img.onerror = () => { img.remove(); lazyFrame(); };
      img.src = base + '.webp';
      poster.prepend(img);
      stamp.textContent = duration(seconds);
    } else lazyFrame();
    const play = row.querySelector('.watch');
    row.querySelector('.title').textContent = title;
    play.setAttribute('aria-label',watch+' · '+title+(seconds ? ' · '+duration(seconds) : ''));
    play.onclick = () => openClip(clip,poster.querySelector('img')?.src,title);
    link.href = clip.downloadUrl;
    link.download = clip.name;
    link.title = download+' · '+title+' · MP4 · '+bytes(clip.size);
    link.setAttribute('aria-label',link.title);
    button.querySelector('span').textContent = preview;
    button.setAttribute('aria-label',preview+' · '+title);
    const previewUrl = base ? base+'.mp4' : clip.url;
    button.onclick = () => active?.row === row ? stopPreview() : sample(row,button,previewUrl,clip.url,true);
    poster.onpointerenter = event => {
      if (!base || event.pointerType !== 'mouse' || !mouse.matches || reduced.matches || navigator.connection?.saveData || active?.manual) return;
      clearTimeout(hoverTimer);
      hoverTimer = setTimeout(() => sample(row,button,previewUrl,clip.url,false),350);
    };
    poster.onpointerleave = () => {
      clearTimeout(hoverTimer);
      if (active?.row === row && !active.manual) stopPreview();
    };
    visible?.observe(row);
    return row;
  }

  function search() {
    stopPreview();
    const query = normal(filter.value);
    let shown = 0;
    for (const entry of list.children) {
      entry.hidden = !normal(entry.querySelector('.title').textContent).includes(query);
      if (!entry.hidden) shown++;
    }
    $('#count').textContent = shown;
    status.textContent = shown ? '' : list.children.length ? noMatch : empty;
  }
  async function load() {
    filter.disabled = true;
    status.textContent = loading;
    const abort = new AbortController();
    const timeout = setTimeout(() => abort.abort(),15000);
    try {
      const res = await fetch('/api/music/clips-r965',{cache:'no-store',signal:abort.signal});
      if (!res.ok) throw new Error(res.status);
      const data = await res.json();
      if (!data.ok || !Array.isArray(data.clips)) throw new Error('Invalid catalog');
      list.replaceChildren(...data.clips.map(card));
      filter.disabled = false;
      search();
    } catch {
      const again = document.createElement('button');
      again.textContent = retry;
      again.onclick = load;
      status.replaceChildren(failed,again);
    } finally { clearTimeout(timeout); }
  }
  filter.addEventListener('input',search);
  load();
})();
