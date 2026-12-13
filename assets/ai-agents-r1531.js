(() => {
  'use strict';

  const byId = id => document.getElementById(id);
  const setText = (id, text) => { byId(id).textContent = text; };
  const apiRoot = '/api/control/agents/guard';
  const units = {
    'andrik-radio.service': 'Радио',
    'andrik-radio-web-control.service': 'Веб-агент радио',
    'andrik-radio-web-agent.service': 'Веб-агент радио (другое имя)',
    'andrik-radio-schedule-r1517.service': 'Расписание радио',
    'ssh.service': 'SSH',
    'ssh.socket': 'Сокет SSH'
  };
  const unitState = {
    active: 'Работает', inactive: 'Остановлена', failed: 'Сбой', activating: 'Запускается',
    deactivating: 'Останавливается', reloading: 'Перезагрузка', maintenance: 'Обслуживание',
    missing: 'Отсутствует', unknown: 'Нет данных'
  };
  const formatDate = new Intl.DateTimeFormat('ru-RU', { dateStyle:'short', timeStyle:'short' });
  const formatNumber = new Intl.NumberFormat('ru-RU', { maximumFractionDigits:1 });
  const percent = value => Number.isFinite(value) ? `${formatNumber.format(value)}%` : '—';
  const capacity = value => value ? `Свободно ${size(value.availableBytes)} из ${size(value.totalBytes)}` : 'Нет данных';
  let current = null;
  let pairTimer;
  let staleTimer;
  let mediaTimer;
  let measureRetry;
  let lastLiveAt = 0;
  let youtubeTimer;
  let youtubeRequest;
  const clock = time => new Date(time).toLocaleTimeString('ru-RU');

  function size(bytes) {
    if (bytes >= 1024 ** 3) return `${formatNumber.format(bytes / 1024 ** 3)} ГБ`;
    if (bytes >= 1024 ** 2) return `${formatNumber.format(bytes / 1024 ** 2)} МБ`;
    if (bytes >= 1024) return `${formatNumber.format(bytes / 1024)} КБ`;
    return `${bytes} Б`;
  }

  async function api(path, method = 'GET') {
    const response = await fetch(apiRoot + path, {
      method, credentials:'same-origin', cache:'no-store',
      headers:{ accept:'application/json' }, signal:AbortSignal.timeout(12000)
    });
    const data = await response.json().catch(() => null);
    if (!response.ok || data?.ok !== true) {
      const error = new Error(data?.error || `HTTP ${response.status}`);
      error.status = response.status;
      throw error;
    }
    return data;
  }

  function connection(text, tone = '') {
    const el = byId('connection');
    if (el.textContent !== text) el.textContent = text;
    el.dataset.tone = tone;
  }

  function metric(id, value, detail = '', tone = '') {
    setText(`${id}-value`, value);
    setText(`${id}-detail`, detail);
    byId(`${id}-value`).dataset.tone = tone;
  }

  function clearPair(message = '') {
    clearTimeout(pairTimer);
    byId('pair-code').value = '';
    byId('pair-code').hidden = true;
    byId('copy-code').hidden = true;
    setText('pair-message', message);
  }

  function showMedia(media) {
    clearTimeout(mediaTimer);
    for (const [id, label] of [['audio', 'Аудиоданные'], ['video', 'Кадры']]) {
      if (id === 'audio' && media?.level && media.audio !== 'stalled') {
        const quiet = media.level.dbfs < -48;
        metric(id, quiet ? 'Очень тихо' : 'Идёт', media.level.dbfs.toLocaleString('ru-RU') + ' dBFS · 4 с', quiet ? 'warn' : 'good');
      } else if (media?.[id] === 'moving') metric(id, 'Идёт', label + ' поступают', 'good');
      else if (media?.[id] === 'stalled') metric(id, 'Пауза', `Без изменений за ${media.interval} с`, 'warn');
      else metric(id, media ? 'Проверяем…' : 'Нет данных',
        media ? 'Ждём следующий замер VPS' : 'Нет свежего замера');
    }
    const transport = byId('transport');
    const lanes = media?.connections != null && media.expected > 0;
    const warning = media?.transport === false || (lanes && media.connections < media.expected);
    transport.dataset.tone = warning ? 'warn' : '';
    transport.textContent = !media ? 'Передача с VPS пока не подтверждена' : [
      'VPS · ' + clock(media.at),
      lanes ? `соединений ${media.connections} из ${media.expected}` : '',
      media.transport === false ? 'сбой передачи' : ''
    ].filter(Boolean).join(' · ');
    if (media) mediaTimer = setTimeout(() => {
      if (current) current.media = null;
      showMedia(null);
      if (current && !document.hidden) refresh();
    }, Math.max(0, 75000 - media.ageMs));
  }

  function showRadio(report, fresh) {
    const state = report.services['andrik-radio.service'];
    const local = {
      ok:'Локальный выход готов',
      'not-ready':'Готовность локального выхода не подтверждена',
      unavailable:'Нет ответа от локальной проверки'
    }[report.radioSignal];
    const active = state === 'active';
    metric('radio', unitState[state] || 'Нет данных', active ? local || 'Проверяем выход' : 'Состояние на VPS',
      !fresh ? '' : state === 'failed' ? 'bad' : active && report.radioSignal === 'ok' ? 'good' : '');
    showMedia(report.media);
    const media = report.media;
    if (fresh && active && media && (media.audio === 'unknown' || media.video === 'unknown')) {
      // Only re-read the counters. Do not interrupt an ongoing YouTube request.
      measureRetry = setTimeout(async () => {
        if (document.hidden || current?.media !== media) return;
        try {
          const next = await api('/status');
          if (current?.media !== media || !next.report?.media || next.report.media.at <= media.at) return;
          current.media = next.report.media;
          showMedia(current.media);
        } catch { /* The regular poll will retry. */ }
      }, Math.max(4000, 34000 - media.ageMs));
    }
  }

  // This check is independent of the local /status flag and the VPS counters.
  function showYoutube(value, detail, tone = '') {
    setText('broadcast-state', value);
    byId('broadcast-state').dataset.tone = tone;
    setText('broadcast-detail', detail);
  }

  function showPreviousLive(report) {
    const age = Date.now() - lastLiveAt;
    if (age < 0 || age >= 300000 || !lastLiveAt) {
      report.youtube = null;
      showYoutube('Статус не подтверждён', 'Повторим проверку YouTube автоматически.', 'warn');
      return;
    }
    const status = 'Был в эфире';
    report.youtube = { status, checkedAt:lastLiveAt, cached:true };
    showYoutube(status, 'Последнее подтверждение в ' + clock(lastLiveAt) + '. Обновляем статус.', 'warn');
    youtubeTimer = setTimeout(() => {
      if (current === report) showPreviousLive(report);
    }, 300000 - age);
  }

  async function checkYoutube(report) {
    const controller = new AbortController();
    youtubeRequest = controller;
    if (!lastLiveAt) showYoutube('Проверяем…', 'Уточняем статус трансляции');
    // Keep the owner check independent of the public statistics request.
    for (const path of ['/api/public/youtube-live-target', apiRoot + '/broadcast']) {
      const probe = new AbortController();
      const cancel = () => probe.abort();
      controller.signal.addEventListener('abort', cancel, {once:true});
      const timeout = setTimeout(cancel, 12000);
      try {
        const response = await fetch(path, {
          headers:{accept:'application/json'}, cache:'no-store', credentials:'same-origin', signal:probe.signal
        });
        if (!response.ok) continue;
        const result = await response.json();
        if (controller.signal.aborted || report !== current) return;
        if (!result?.ok) continue;
        const ended = Boolean(result.actualEndTime) || result.lifeCycleStatus === 'complete';
        const live = !ended && result.videoId && result.broadcastLive === true && result.lifeCycleStatus === 'live';
        const upcoming = result.lifeCycleStatus === 'upcoming';
        if (!ended && !live && !upcoming) continue;
        const checkedAt = Date.parse(result.updatedAt) || Date.now();
        if (Date.now() - checkedAt > 90000) continue;
        lastLiveAt = live ? checkedAt : 0;
        const state = ended ? 'Завершён' : live ? 'В эфире' : 'Ожидается';
        report.youtube = { status:state, checkedAt };
        showYoutube(state, live ? 'YouTube подтвердил эфир в ' + clock(checkedAt) :
          ended ? 'YouTube сообщил о завершении трансляции' : 'Трансляция запланирована', live ? 'good' : '');
        youtubeTimer = setTimeout(() => {
          if (report === current) showPreviousLive(report);
        }, Math.max(0, 90000 - (Date.now() - checkedAt)));
        return;
      } catch {
        if (controller.signal.aborted || report !== current) return;
      } finally {
        clearTimeout(timeout);
        controller.signal.removeEventListener('abort', cancel);
      }
    }
    if (report === current && !controller.signal.aborted) showPreviousLive(report);
  }

  function cpuWarning(report) {
    const history = report.cpuHistory?.['15m'];
    if (history?.samples >= 4 && history.average >= 90) {
      return 'Средняя загрузка CPU за 15 минут достигла 90% или выше. Проверь самые активные процессы.';
    }
    if (['sustained-high', 'sustained-critical'].includes(report.cpuDiagnosis?.state)) {
      return 'GUARD фиксирует длительную высокую нагрузку CPU. Сравни нагрузку FFmpeg и Node с пропусками и повторами кадров в журнале эфира.';
    }
    return '';
  }

  function recommendations(report, fresh) {
    const issues = [];
    if (!fresh) return ['Эти значения из последнего замера. Проверь связь GUARD с контролькой перед действиями.'];
    if (report.disk?.usedPct >= 85) issues.push('Корневой диск заполнен на 85% или больше. Проверь размер журналов, архивов и кэша.');
    if (report.radioDisk?.usedPct >= 85) issues.push('Диск с кэшем радио заполнен на 85% или больше. Проверь объём кэша и временных файлов.');
    if (report.ram?.usedPct >= 85) issues.push('Занято 85% RAM или больше. Проверь процессы по потреблению памяти.');
    const cpu = cpuWarning(report);
    if (cpu) issues.push(cpu);
    for (const [unit, state] of Object.entries(report.services)) {
      if (state === 'failed') issues.push(`Сбой службы «${units[unit]}». Посмотри журнал командой sudo journalctl -u ${unit} -n 30 --no-pager`);
    }
    const media = report.media;
    const sending = media?.audio === 'moving' && media.video === 'moving' && media.transport === true;
    if (media?.transport === false || (media?.expected > 0 && media.connections === 0)) {
      issues.push('VPS сообщил о сбое передачи. Проверь соединение и статус трансляции на YouTube.');
    } else if (media?.audio === 'stalled' || media?.video === 'stalled') {
      issues.push('Один из счётчиков передачи не меняется. Проверь звук и изображение в плеере.');
    } else if (report.services['andrik-radio.service'] === 'active' && report.radioSignal !== 'ok' &&
               !(sending && media.at >= report.sampledAt)) {
      issues.push('Локальная проверка не подтвердила готовность радио. Сверь время замера с показателями звука, видео и YouTube.');
    }
    if (report.ffmpeg?.zombies) issues.push('Найдены завершившиеся процессы FFmpeg в состоянии zombie. Проверь родительский процесс.');
    if (report.temporary?.files) issues.push('Найдены старые временные файлы. Проверь, используются ли они, перед ручной очисткой.');
    if (report.ffmpeg?.partial || report.temporary?.partial) issues.push('Часть процессов или файлов недоступна для проверки либо достигнут лимит сканирования.');
    if (!report.disk || !report.ram || report.cpuPercent === null || !report.ffmpeg || !report.temporary ||
        Object.values(report.services).includes('unknown')) issues.push('Часть показателей VPS недоступна в этом замере.');
    return issues.length ? issues : ['В проверенных показателях отклонений нет.'];
  }

  function clearTimers() {
    clearTimeout(staleTimer);
    clearTimeout(measureRetry);
    clearTimeout(mediaTimer);
    clearTimeout(youtubeTimer);
    youtubeRequest?.abort();
  }

  function render(data) {
    clearTimers();
    const report = data.report;
    const fresh = data.state === 'fresh';
    const statuses = {
      unpaired:['VPS ещё не подключён.', ''],
      waiting:['VPS подключён. Ждём первый отчёт.', ''],
      fresh:['Связь с GUARD есть.', 'good'],
      stale:['Данные устарели. Последнему замеру 5 минут или больше.', 'warn']
    };
    connection(...statuses[data.state]);
    byId('measurements').hidden = !report;
    byId('fill').disabled = !report;
    current = report ? { ...report, state:data.state } : null;
    if (!report) return;
    if (fresh) {
      staleTimer = setTimeout(() => render({ state:'stale', report:{ ...report, media:null } }), Math.max(0, 300000 - (data.ageMs ?? 0)));
    }
    setText('last-sample', `Последний замер · ${formatDate.format(report.sampledAt)}`);
    const diskDetail = report.radioDisk ? `${capacity(report.disk)} · Диск радио ${percent(report.radioDisk.usedPct)}` : capacity(report.disk);
    metric('disk', percent(report.disk?.usedPct), diskDetail,
      fresh && (report.disk?.usedPct >= 85 || report.radioDisk?.usedPct >= 85) ? 'warn' : '');
    metric('ram', percent(report.ram?.usedPct), capacity(report.ram), fresh && report.ram?.usedPct >= 85 ? 'warn' : '');
    metric('cpu', percent(report.cpuPercent), report.cpuPercent === null ? 'Нет данных' : ('5/15/60 мин: ' + ['5m','15m','60m'].map(k => report.cpuHistory?.[k] ? percent(report.cpuHistory[k].average) : '—').join(' / ')),
      fresh && (cpuWarning(report) || report.cpuPercent >= 90) ? 'warn' : '');
    showRadio(report, fresh);
    checkYoutube(current);
    const ffmpeg = report.ffmpeg;
    metric('ffmpeg', ffmpeg ? String(ffmpeg.running) : '—', ffmpeg
      ? `Живых процессов${ffmpeg.radio === null ? '' : ` · В службе радио ${ffmpeg.radio}`}${ffmpeg.zombies ? ` · Zombie ${ffmpeg.zombies}` : ''}`
      : 'Нет данных', fresh && ffmpeg?.zombies ? 'warn' : '');
    metric('temp', report.temporary ? String(report.temporary.files) : '—',
      report.temporary ? `${size(report.temporary.bytes)} · Кэш радио и временные каталоги` : 'Нет данных',
      fresh && report.temporary?.files ? 'warn' : '');

    byId('issues').replaceChildren(...recommendations(report, fresh).map(text => {
      const item = document.createElement('li');
      item.textContent = text;
      return item;
    }));
    byId('units').replaceChildren(...Object.entries(units).map(([unit, label]) => {
      const row = document.createElement('div');
      const title = document.createElement('dt');
      const value = document.createElement('dd');
      title.textContent = label;
      title.title = unit;
      const state = report.services[unit];
      value.textContent = unitState[state] || 'Нет данных';
      value.dataset.tone = fresh && state === 'failed' ? 'bad' : '';
      row.append(title, value);
      return row;
    }));
  }

  async function refresh() {
    const button = byId('refresh');
    if (button.disabled) return;
    button.disabled = true;
    try {
      const data = await api('/status');
      byId('login').hidden = true;
      byId('setup').hidden = false;
      if (data.state === 'unpaired') byId('setup').open = true;
      render(data);
    } catch (error) {
      if (error.status === 401) {
        clearTimers();
        byId('login').hidden = false;
        byId('setup').hidden = true;
        byId('measurements').hidden = true;
        byId('fill').disabled = true;
        current = null;
        lastLiveAt = 0;
        clearPair();
        connection('Для просмотра отчёта войди как владелец.', 'warn');
      } else {
        if (current) {
          render({ state:'stale', report:{ ...current, media:null, youtube:null } });
        }
        const message = error.status === 404 ? 'API GUARD появится после публикации R1531.'
          : 'Не удалось получить данные из контрольки. Попробуй обновить.';
        connection(current ? `${message} Показан последний полученный замер.` : message, 'warn');
      }
    } finally {
      button.disabled = false;
    }
  }

  byId('refresh').addEventListener('click', refresh);
  byId('login').addEventListener('submit', async event => {
    event.preventDefault();
    const field = byId('admin-key');
    const button = event.currentTarget.querySelector('button');
    const key = field.value.trim();
    if (!key) return;
    field.value = '';
    button.disabled = true;
    setText('login-message', 'Проверяю доступ…');
    try {
      await window.AndrikOwnerSession.establish(key);
      setText('login-message', '');
      await refresh();
    } catch (error) {
      const message = error.status === 401 ? 'Проверь ADMIN_KEY.'
        : error.status === 429 ? 'Слишком много попыток входа. Повтори позже.'
        : 'Не удалось открыть сессию. Попробуй ещё раз.';
      setText('login-message', message);
    } finally {
      button.disabled = false;
    }
  });

  byId('pair').addEventListener('click', async () => {
    const button = byId('pair');
    button.disabled = true;
    clearPair('Получаю код…');
    try {
      const data = await api('/pair', 'POST');
      byId('pair-code').value = data.code;
      byId('pair-code').hidden = false;
      byId('copy-code').hidden = false;
      setText('pair-message', `Код действует до ${formatDate.format(data.expiresAt)}. Вставь его в терминал VPS.`);
      pairTimer = setTimeout(() => clearPair('Код истёк. Получи новый.'), Math.max(0, data.expiresAt - Date.now()));
    } catch (error) {
      if (error.status === 401) await refresh();
      else setText('pair-message', 'Не удалось получить код. Попробуй ещё раз.');
    } finally {
      button.disabled = false;
    }
  });

  byId('copy-install').addEventListener('click', async () => {
    const command = byId('setup').querySelector('pre');
    try {
      await navigator.clipboard.writeText(command.textContent + '\n');
      setText('install-message', 'Команды скопированы.');
    } catch (_) {
      setText('install-message', 'Выдели и скопируй команды вручную.');
    }
  });

  byId('copy-code').addEventListener('click', async () => {
    const code = byId('pair-code');
    try {
      await navigator.clipboard.writeText(code.value);
      setText('pair-message', 'Код скопирован. Вставь его в терминал VPS.');
    } catch (_) {
      code.focus();
      code.select();
      setText('pair-message', 'Скопируй выделенный код.');
    }
  });

  const reportBox = byId('report');
  byId('fill').addEventListener('click', () => {
    if (!current) return;
    reportBox.value = JSON.stringify(current, null, 2);
    setText('report-message', 'Последний замер подставлен.');
  });
  byId('copy').addEventListener('click', async () => {
    const report = reportBox.value.trim();
    if (!report) {
      setText('report-message', 'Сначала подставь или вставь отчёт.');
      return;
    }
    const prefix = 'Проанализируй отчёт ANDRIK GUARD для Ubuntu VPS. Объясни проблемы и предложи шаги диагностики. Ничего не удаляй и не перезапускай.\n\n';
    const request = report.startsWith(prefix) ? report : prefix + report;
    try {
      await navigator.clipboard.writeText(request);
      setText('report-message', 'Запрос скопирован. Вставь его в ChatGPT.');
    } catch (_) {
      reportBox.value = request;
      reportBox.focus();
      reportBox.select();
      setText('report-message', 'Скопируй выделенный запрос.');
    }
  });
  byId('clear').addEventListener('click', () => {
    reportBox.value = '';
    setText('report-message', '');
  });

  Promise.resolve(window.AndrikOwnerSession?.ready?.()).finally(refresh);
  setInterval(() => { if (!document.hidden && byId('login').hidden) refresh(); }, 60000);
  document.addEventListener('visibilitychange', () => {
    if (!document.hidden && byId('login').hidden) refresh();
  });
})();
