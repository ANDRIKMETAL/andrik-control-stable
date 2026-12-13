(() => {
  'use strict';
  const $ = selector => document.querySelector(selector);
  const lang = document.documentElement.lang.split('-')[0];
  const copy = {
    ru: ['Пауза', 'Не удалось включить песню. Попробуй ещё раз или открой все синглы.', 'Далее', 'Открыть радио на YouTube'],
    en: ['Pause', 'Could not play this track. Try again or open all singles.', 'Next', 'Open radio on YouTube'],
    uk: ['Пауза', 'Не вдалося відтворити пісню. Спробуй ще раз або відкрий усі сингли.', 'Далі', 'Відкрити радіо на YouTube'],
    sk: ['Pozastaviť', 'Skladbu sa nepodarilo prehrať. Skús to znova alebo otvor všetky single.', 'Ďalej', 'Otvoriť rádio na YouTube']
  };
  const [pauseLabel, playError, nextLabel, radioLabel] = copy[lang] || copy.en;

  async function getJSON(path) {
    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), 10000);
    try {
      const response = await fetch('/api/' + path, {
        signal: controller.signal, cache: 'no-store', headers: {accept: 'application/json'}
      });
      if (!response.ok) return null;
      const data = await response.json();
      return data?.ok === false ? null : data;
    } catch {
      return null;
    } finally {
      clearTimeout(timeout);
    }
  }

  // The shared navigation script handles the toggle, links and Escape.
  const menu = $('#siteMenu');
  const menuButton = $('#navToggle');
  function closeMenuOutside(event) {
    if (menu.classList.contains('is-open') && !menu.contains(event.target) && !menuButton.contains(event.target)) {
      menuButton.click();
    }
  }
  document.addEventListener('pointerdown', closeMenuOutside);
  document.addEventListener('focusin', closeMenuOutside);
  document.addEventListener('keydown', event => {
    if (event.key === 'Escape' && menu.contains(document.activeElement)) menuButton.focus();
  }, true);

  const video = $('#homeHeroVideo');
  const motion = $('#heroMotionToggle');
  const reduced = matchMedia('(prefers-reduced-motion: reduce)');
  // Start muted inline, including on mobile data. An explicit pause always
  // wins over readiness events, visibility changes and gesture retries.
  let wantsMotion = !reduced.matches;
  let heroVisible = true;
  let awaitingGesture = false;

  function motionState() {
    motion.hidden = false;
    motion.classList.toggle('playing', !video.paused);
    motion.setAttribute('aria-label', video.paused ? motion.dataset.playLabel : motion.dataset.pauseLabel);
  }
  function syncMotion() {
    video.autoplay = wantsMotion && heroVisible && !document.hidden;
    if (document.hidden || !heroVisible || !wantsMotion) {
      video.pause();
      motionState();
      return;
    }
    if (!video.paused) { motionState(); return; }
    video.defaultMuted = video.muted = video.playsInline = true;
    video.play().catch(error => {
      if (error.name === 'NotAllowedError') awaitingGesture = true;
      motionState();
    });
  }
  function retryOnInput(event) {
    if (awaitingGesture && wantsMotion && !motion.contains(event.target)) syncMotion();
  }
  video.addEventListener('playing', () => {
    awaitingGesture = false;
    video.classList.add('is-ready');
    motionState();
  });
  video.addEventListener('pause', motionState);
  video.addEventListener('canplay', syncMotion);
  motion.addEventListener('click', () => {
    wantsMotion = video.paused;
    awaitingGesture = false;
    syncMotion();
  });
  document.addEventListener('touchend', retryOnInput, {capture: true, passive: true});
  document.addEventListener('click', retryOnInput, true);
  document.addEventListener('keydown', retryOnInput, true);
  reduced.addEventListener?.('change', () => {
    if (reduced.matches) { wantsMotion = false; syncMotion(); }
  });
  if (video.readyState >= 2 && !video.paused && wantsMotion) video.classList.add('is-ready');
  syncMotion();

  // One audio element for the entire page, including native seeking and volume.
  const bar = $('#singleBar');
  const audio = $('#singleBar audio');
  const play = $('#latestSinglePlayer button');
  const playLabel = play.textContent;
  const error = $('#playerError');
  function openBar(open) {
    bar.hidden = !open;
    document.body.classList.toggle('has-single', open);
  }
  function reflectAudio() {
    play.classList.toggle('playing', !audio.paused);
    play.textContent = audio.paused ? playLabel : pauseLabel;
    play.setAttribute('aria-label', play.textContent + ' — ' + $('#latestSingleTitle').textContent);
  }
  function reportError() {
    error.textContent = playError;
    error.hidden = false;
    openBar(false);
    reflectAudio();
  }
  play.addEventListener('click', async () => {
    if (!audio.paused) { audio.pause(); return; }
    error.hidden = true;
    try {
      if (audio.error) audio.load();
      await audio.play();
    } catch (e) {
      if (e.name !== 'AbortError') reportError();
    }
  });
  audio.addEventListener('play', () => { openBar(true); reflectAudio(); });
  audio.addEventListener('pause', reflectAudio);
  audio.addEventListener('error', reportError);
  audio.addEventListener('ended', () => { openBar(false); reflectAudio(); });
  $('#singleBar button').addEventListener('click', () => {
    audio.pause();
    openBar(false);
    play.focus({preventScroll: true});
  });
  document.addEventListener('play', event => {
    if (event.target.tagName !== 'AUDIO') return;
    document.querySelectorAll('audio').forEach(other => {
      if (other !== event.target && !other.paused) other.pause();
    });
    if (event.target !== audio) openBar(false);
  }, true);
  $('#andrikAudio').addEventListener('pause', () => {
    const themeButton = $('#audioToggle');
    themeButton.setAttribute('aria-label', themeButton.dataset.playLabel);
  });

  const normalize = value => String(value || '').toLowerCase().replace(/ё/g, 'е')
    .replace(/\.(mp3|wav)$/i, '').replace(/[^\p{L}\p{N}]+/gu, ' ').trim();
  // Older catalogue responses can include tracks from Silent.
  const silentTitles = new Set(['Dance of Deth','Mind Is A Trap','Выбора нет','Жизнь идёт сама','Monument to the Great Void','I Run Away','Вспышка Узнавания','Что есть Истина','No choice','Стирай','Верни меня','Дверь освобождения','Ты проснулся живой','Сила знает путь','You Are Already That','Всё есть Брахман','Ты уже то','You Are The Light','Вне времени','Заветная звезда','Свобода','Тишина','Ты уже достоин','Горячий Асфальт','Полные карманы','Ах эти розы','А я скажу нет'].map(normalize));
  async function loadPremiere() {
    const data = await getJSON('music/singles');
    if (!Array.isArray(data?.tracks)) return;
    const published = t => Date.parse(t.publishedAt || t.uploaded) || 0;
    const tracks = data.tracks.filter(t => t?.url && (t.title || t.name)
      && !String(t.key).startsWith('covers/') && (!t.releaseType || t.releaseType === 'single')
      && !silentTitles.has(normalize(t.title || t.name)));
    const track = tracks.sort((a,b) => published(b) - published(a))[0];
    if (!track) return;
    let url;
    try { url = new URL(track.url, location.href); } catch { return; }
    if (url.origin !== 'https://music.andrikmetal.com' && url.origin !== location.origin) return;
    const title = String(track.title || track.name).trim();
    if (!title) return;
    const label = $('[data-single]');
    label.textContent = label.dataset.single;
    const longest = Math.max(...title.split(/\s+/).map(w => w.length));
    const size = longest > 10 || title.length > 27 ? 'long' : longest > 7 || title.length > 16 ? 'medium' : 'short';
    $('#singles').classList.add('premiere', size);
    $('#latestSingleTitle').textContent = title;
    $('#singleBar strong').textContent = title;
    audio.setAttribute('aria-label', title);
    audio.src = url.href;
    reflectAudio();
    $('#latestSinglePlayer a').hidden = true;
    play.hidden = false;
  }

  const clip = $('#homeLatestVideo');
  const clipImage = $('#homeLatestVideo img');
  const fallbackImage = clipImage.src;
  clipImage.addEventListener('error', () => {
    if (clipImage.src.endsWith('/maxresdefault.jpg')) {
      clipImage.src = clipImage.src.replace('/maxresdefault.jpg', '/hqdefault.jpg');
    } else if (clipImage.src !== fallbackImage) clipImage.src = fallbackImage;
  });
  async function loadClip() {
    const {latest} = await getJSON('public/youtube-latest') || {};
    const id = latest?.videoId;
    if (!/^[\w-]{11}$/.test(id || '') || !latest.title || /24\s*\/\s*7|прямой эфир|radio live/i.test(latest.title)) return;
    const url = 'https://www.youtube.com/watch?v=' + id;
    if (clip.dataset.webUrl === url && clip.title === latest.title) return;
    clip.title = latest.title;
    clip.dataset.webUrl = url;
    clip.href = url;
    window.AndrikYoutubeLinks?.setTarget(clip, url);
    $('#homeVideoTitle').textContent = latest.title.replace(/^ANDRIK\s+[—–-]\s*/i, '').split(/\s+\|\s+Official\b/i)[0];
    const format = latest.thumbnail?.endsWith('/maxresdefault.jpg') ? 'maxresdefault' : 'hqdefault';
    clipImage.src = 'https://i.ytimg.com/vi/' + id + '/' + format + '.jpg';
  }

  const radio = $('#radio');
  const radioTitle = $('#radio-title');
  const radioLink = $('.youtube-link');
  const station = $('#radioTrack').textContent;
  const idleLabel = radioTitle.textContent;
  const art = new Map();
  const defaultCover = $('.h-radio-cover').src;
  let diagnostics = null;
  let receivedAt = 0;
  radioLink.setAttribute('aria-label', radioLabel);
  function song(value) {
    const name = String(value || '').trim();
    return /^(заставка|вставка|спецвставка|идент|джингл|station\b|bumper\b)|(?:30|60)\s*мин\b/i.test(name) ? '' : name;
  }
  function updateRadio() {
    // The existing app-link resolver only supplies a watch URL for an active YouTube broadcast.
    const live = /^https:\/\/www\.youtube\.com\/watch\?v=[\w-]{11}$/.test(radioLink.dataset.webUrl);
    const d = diagnostics;
    const age = Date.now() - Date.parse(d?.lastSeen);
    const active = d?.online && age >= -60000 && age < 90000 && Date.now() - receivedAt < 90000 &&
      d.service === 'active' && d.publisher === true && d.producer === true &&
      d.transportHealthy !== false && Number(d.rtmpsEstablishedConnectionsR792) > 0;
    const track = active ? song(d.current) : '';
    const queue = active && Array.isArray(d.upcoming) ? d.upcoming : [];
    const queued = queue.find(item => ['track','clip'].includes(item?.type) && song(item.title || item.name));
    const next = active ? song(queued?.title || queued?.name) || song(d.next) : '';
    radio.classList.toggle('is-live', live);
    radioTitle.textContent = live ? radioTitle.dataset.live : idleLabel;
    $('#radioTrack').textContent = track || station;
    const note = $('#radioNote');
    note.hidden = !track || !next || normalize(track) === normalize(next);
    note.textContent = note.hidden ? '' : nextLabel + ': ' + next;
    const cover = $('.h-radio-cover');
    const src = art.get(normalize(track)) || defaultCover;
    if (cover.src !== src) cover.src = src;
  }
  new MutationObserver(updateRadio).observe(radioLink, {attributes:true, attributeFilter:['data-web-url']});
  async function loadArt() {
    const data = await getJSON('music/albums/status');
    if (!Array.isArray(data?.albums)) return;
    for (const album of data.albums) {
      const slug = album.slug === 'illusion-of-life' ? 'illusion' : album.slug;
      const img = [...document.querySelectorAll('.h-album')].find(a => a.hash === '#album-' + slug)?.querySelector('img');
      if (img && Array.isArray(album.tracks)) {
        for (const t of album.tracks) if (t.title) art.set(normalize(t.title), img.src);
      }
    }
    updateRadio();
  }
  async function loadRadio() {
    diagnostics = await getJSON('public/radio-diagnostics-r803');
    receivedAt = Date.now();
    updateRadio();
  }

  // Poll only visible sections and never duplicate a pending request on pageshow.
  function watch(section, refresh, interval) {
    let visible = false, busy = false, timer = 0, last = 0;
    async function sync() {
      clearTimeout(timer);
      if (document.hidden || !visible || busy) return;
      const wait = last + interval - Date.now();
      if (wait > 0) { timer = setTimeout(sync, wait); return; }
      busy = true;
      try { await refresh(); }
      finally {
        busy = false;
        last = Date.now();
        if (visible && !document.hidden) timer = setTimeout(sync, interval);
      }
    }
    observe(section, show => { visible = show; sync(); }, '240px');
    document.addEventListener('visibilitychange', sync);
    window.addEventListener('pageshow', sync);
    window.addEventListener('pagehide', () => clearTimeout(timer));
  }
  function observe(element, set, rootMargin = '0px') {
    if (!('IntersectionObserver' in window)) { set(true); return; }
    new IntersectionObserver(entries => set(entries[entries.length-1].isIntersecting), {rootMargin}).observe(element);
  }

  observe($('.h-hero'), visible => { heroVisible = visible; syncMotion(); });
  // A static source avoids fetching the GIF in reduced-motion mode.
  const gameStill = $('.h-game-art source');
  const gameToggle = $('#gameMotionToggle');
  function setGameMotion(active) {
    gameStill.media = active ? 'not all' : 'all';
    gameToggle.classList.toggle('playing', active);
    gameToggle.setAttribute('aria-label', active ? gameToggle.dataset.pauseLabel : gameToggle.dataset.playLabel);
    gameToggle.hidden = false;
  }
  setGameMotion(!reduced.matches);
  gameToggle.addEventListener('click', () => setGameMotion(!gameToggle.classList.contains('playing')));
  reduced.addEventListener?.('change', () => setGameMotion(!reduced.matches));
  document.addEventListener('visibilitychange', syncMotion);
  window.addEventListener('pageshow', syncMotion);
  window.addEventListener('pagehide', () => video.pause());
  loadPremiere();
  loadArt();
  watch(radio, loadRadio, 30000);
  watch(clip, loadClip, 300000);
})();
