(() => {
  'use strict';
  const byId = id => document.getElementById(id);
  const panel = byId('acs-categories');
  if (!panel) return;

  const select = byId('releaseCategory');
  const shortcut = byId('releaseCategoryOpen');
  const refresh = byId('releaseCategoryRefresh');
  const status = byId('releaseCategoryStatus');
  const lists = byId('releaseCategoryLists');
  const visible = byId('releaseVisibleTracks');
  const removed = byId('releaseHiddenTracks');
  const hiddenPanel = byId('releaseHidden');
  const endpoint = '/api/control/music/category';
  let pending;
  let saving = false;

  function setStatus(message, error = false) {
    status.textContent = message;
    status.classList.toggle('is-error', error);
  }

  function render({category, categories, tracks}) {
    select.replaceChildren(...categories.map(({label, slug}) => new Option(label, slug)));
    select.value = category;
    visible.replaceChildren();
    removed.replaceChildren();
    for (const track of tracks) {
      const row = document.createElement('li');
      const name = document.createElement('span');
      const title = track.title || track.key;
      name.textContent = track.track ? `${track.track}. ${title}` : title;
      const button = document.createElement('button');
      button.type = 'button';
      button.className = 'btn';
      button.textContent = track.hidden ? 'Вернуть' : 'Убрать';
      button.setAttribute('aria-label', `${button.textContent} «${title}»`);
      button.addEventListener('click', () => {
        if (pending || select.value !== category || !button.isConnected) return;
        const label = select.selectedOptions[0].text;
        if (!track.hidden && !confirm(`Убрать «${title}» из категории «${label}»?\n\nЗапись сохранится. Трек можно вернуть.`)) return;
        request({category, key: track.key, version: track.version, hidden: !track.hidden});
      });
      row.append(name, button);
      (track.hidden ? removed : visible).append(row);
    }
    byId('releaseVisibleCount').textContent = visible.childElementCount;
    byId('releaseHiddenCount').textContent = removed.childElementCount;
    byId('releaseCategoryEmpty').hidden = !!visible.childElementCount;
    hiddenPanel.hidden = !removed.childElementCount;
    if (hiddenPanel.hidden) hiddenPanel.open = false;
    lists.hidden = false;
  }

  async function request(change) {
    if (saving) return;
    pending?.abort();
    const controller = new AbortController();
    pending = controller;
    const category = select.value;
    const headers = {};
    const key = byId('lyricsAdminKey')?.value.trim();
    if (key) headers['x-admin-key'] = key;
    const options = {headers, signal: controller.signal, cache: 'no-store'};
    if (change) {
      saving = true;
      select.disabled = shortcut.disabled = true;
      for (const button of lists.querySelectorAll('button')) button.disabled = true;
      options.method = 'POST';
      headers['Content-Type'] = 'application/json';
      options.body = JSON.stringify(change);
    } else {
      lists.hidden = true;
      hiddenPanel.open = false;
    }
    refresh.disabled = true;
    setStatus(change ? 'Сохраняем изменения…' : 'Загружаем треки…');
    try {
      const url = change ? endpoint : endpoint + '?category=' + encodeURIComponent(category) + '&fresh=1';
      const response = await fetch(url, options);
      const data = await response.json().catch(() => ({}));
      if (pending !== controller) return;
      if (!response.ok || !data.ok) {
        throw new Error(data.message || (response.status === 401 ? 'Войдите в панель управления.' : 'Не удалось получить список треков.'));
      }
      if (data.category !== category || !data.categories?.some(c => c.slug === category) || !Array.isArray(data.tracks)) {
        throw new Error('Список не соответствует выбранной категории.');
      }
      render(data);
      setStatus(change ? (change.hidden ? 'Трек убран из категории.' : 'Трек возвращён в категорию.') : '');
      if (change) {
        const {key, hidden} = change;
        window.dispatchEvent(new CustomEvent('andrik-category-changed', {detail: {category, key, hidden}}));
      }
    } catch (error) {
      if (pending !== controller) return;
      lists.hidden = true;
      setStatus(`${error.message} Нажмите «Обновить», чтобы проверить список.`, true);
    } finally {
      if (pending === controller) {
        pending = null;
        saving = false;
        refresh.disabled = select.disabled = shortcut.disabled = false;
      }
    }
  }

  panel.addEventListener('toggle', () => {
    if (panel.open) request();
  });
  select.addEventListener('change', () => request());
  refresh.addEventListener('click', () => request());
  shortcut.addEventListener('click', () => {
    select.value = byId('releaseTypeCoverR1162').classList.contains('is-active') ? 'covers' : 'singles';
    if (panel.open) request();
    else panel.open = true;
    panel.scrollIntoView({block: 'start'});
    select.focus({preventScroll: true});
  });
})();
