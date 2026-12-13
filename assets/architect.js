// The three rooms share the campaign's portal, inventory and checkpoint system.
export const symbols = ['◇', '△', '○'];
const distance = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
const boss = s => s.living.find(e => e.kind === 'boss');

export function buildBlocks(s, zone) {
 const platforms = [], main = [];
 function deck(x, z, w, d, h = 0, extra = {}) {
  const f = {x, z, w, d, h, node: platforms.length, route: z, ...extra};
  platforms.push(f);
  if (!f.bridge && !f.secret) {
   f.main = main.length;
   main.push(f);
  }
  return f;
 }
 const cache = (f, id) => ({x: f.x, z: f.z, y: f.h, taken: false, id: 'cache-' + id});
 s.switches = [];
 s.blocks = {step: 0, contact: null, checkpoints: []};
 if (zone === 0) {
  // Leave the central approach free. Stepping on a wrong pad never erases a note.
  const codes = [[0], [1, 2], [2, 0, 1]];
  const rows = [[1, 0, 2], [0, 2, 1], [1, 2, 0]];
  for (let id = 0; id < 3; id++) {
   const z = id * 28;
   deck(0, z, 16, 16);
   const bridge = deck(0, z + 14, 4.8, 12.2, 0, {bridge: true, gone: true});
   const pads = rows[id].map((symbol, i) => ({
    x: (1 - i) * 4.8, z: z + (i === 1 ? 5.4 : 2.8), h: 0, symbol, id: id + '-' + i
   }));
   s.switches.push({id, x: 0, z, h: 0, code: codes[id], pads, bridge, label: 'Мост ' + (id + 1)});
  }
  deck(0, 74, 12, 12);
  s.loot = [cache(deck(12.5, 0, 5, 5, .65, {secret: true}), 0),
            cache(deck(-12.5, 28, 5, 5, .65, {secret: true}), 1)];
  s.exit = {x: 0, y: 0, z: 76};
 } else if (zone === 1) {
  // Two parallel crossings. Guards stay on the amber causeway.
  deck(0, 0, 20, 16);
  deck(6.5, 12, 6, 5, .55, {high: true});
  const high = deck(6.5, 20, 6, 6, 1.15, {high: true});
  deck(6.5, 28, 6, 5, .55, {high: true});
  const near = deck(-6.5, 14, 7, 12.4, 0, {guarded: true});
  const far = deck(-6.5, 26, 7, 12.4, 0, {guarded: true});
  s.routeLinks.push({a: near.node, b: far.node, jump: false});
  const landing = deck(0, 38, 20, 12);
  deck(-2, 49, 8, 6, .65);
  deck(2, 57, 8, 6, 1.2);
  const end = deck(0, 67, 14, 10, 1.2);
  s.blocks.checkpoints = [main[0], main[0], landing, end];
  s.loot = [cache({...high, x: 8.5, z: 21.8}, 0), cache(deck(-10, 49, 5, 5, 1.3, {secret: true}), 1)];
  s.switches = [[0, 5, 0], [6.5, 20, high.h], [-6.5, 20, 0], [2, 57, 1.2]].map(
   ([x, z, h], id) => ({x, z, h, id, label: 'Осколок'}));
  s.switches[2].guarded = true;
  s.spawnAt('mask', near);
  s.spawnAt('shadow', far);
  s.exit = {x: 0, y: 1.2, z: 69};
 } else {
  deck(0, 0, 12, 12);
  deck(0, 12, 6, 12.2);
  const arena = deck(0, 33, 30, 30, 0, {arena: true});
  const e = s.spawnAt('boss', arena);
  Object.assign(e, {hp: 460, max: 460, worldRevision: 1457, bossType: 'architect',
   name: 'Архитектор', hurtRadius: .8, arena, mode: 'chase', cd: 2});
  s.bossOpen = 1;
  s.switches = [[9, 27], [-9, 27], [0, 41]].map(
   ([x, z], id) => ({x, z, h: 0, id, label: 'Резонатор'}));
  s.loot = [cache({x: 12, z: 42, h: 0}, 0), cache({x: -12, z: 42, h: 0}, 1)];
  s.exit = {x: 0, y: 0, z: 46};
 }
 s.geo = {length: s.exit.z + 8, walls: [], platforms};
 s.geo.pickupSpots = [
  [],
  [{x: -6, y: 0, z: 5}, {x: 4, y: 0, z: 40}],
  [{x: -2, y: 0, z: 6}, {x: -8, y: 0, z: 36}, {x: 8, y: 0, z: 36}]
 ][zone];
 s.routeMain = main.map(f => f.node);
 return main;
}

export function blocksOpen(s) {
 return s.zone === 2 ? !boss(s) : s.flags.length >= 3;
}

export function blocksTarget(s) {
 if (blocksOpen(s)) return {...s.exit, label: 'Выход'};
 if (s.zone === 2) return boss(s);
 const pending = s.switches.filter(q => !q.active);
 if (s.zone === 1) {
  // A shard on the other branch is optional. Prefer the way forward.
  const ahead = pending.filter(q => q.z >= s.p.z - 2);
  return (ahead.length ? ahead : pending).sort((a,b) => distance(a,s.p) - distance(b,s.p))[0];
 }
 const q = pending[0], symbol = q.code[s.blocks.step];
 return {...q.pads.find(p => p.symbol === symbol), label: 'Плита ' + symbols[symbol]};
}

export function blocksObjective(s) {
 if (blocksOpen(s)) return 'Войди в портал · C';
 if (s.zone === 2) return s.nearby ? 'C — оглушить Архитектора' :
  s.flags.length < 3 ? 'Сразись с Архитектором · C у резонатора' : 'Победи Архитектора';
 if (s.zone === 1) return 'Собери осколки · ' + s.flags.length + '/3';
 return 'Наступи на плиты · мост ' + (s.flags.length + 1) + '/3';
}

export function blocksHint(s) {
 if (blocksOpen(s)) return '';
 if (s.zone === 0) {
  const q = s.switches[s.flags.length];
  return q.code.map((n, i) => i < s.blocks.step ? '✓' : symbols[n]).join('  →  ');
 }
 if (s.zone === 1 && s.p.x < -3 && s.p.z >= 9 && s.p.z < 33 && s.living.length)
  return 'Стражей у осколка · ' + s.living.length;
 if (s.zone === 1 && s.p.z < 10) return 'Бирюзовый путь — прыжки · золотой — бой';
 if (s.zone === 2 && s.nearby) return 'Одноразовый разряд';
 return '';
}

export function updateBlocks(s) {
 if (s.zone === 2 || blocksOpen(s) || s.dead || s.won) return;
 if (s.zone === 1) {
  for (const q of s.switches) {
   if (q.guarded && s.living.length) continue;
   if (!q.active && distance(s.p, q) < 1.9 && Math.abs(s.p.y - q.h) < 2.6) {
    s.activate(q);
    s.emit('note', {symbol: s.flags.length - 1});
    s.emit('notice', {text: blocksOpen(s) ? 'Портал открыт' : 'Осколок получен · ' + s.flags.length + '/3'});
   }
  }
  return;
 }
 const q = s.switches[s.flags.length], b = s.blocks;
 const pad = s.p.grounded && q.pads.find(p => distance(p,s.p) < 1.45 && Math.abs(s.p.y - p.h) < .3);
 if (!pad) { b.contact = null; return; }
 if (b.contact === pad.id) return;
 b.contact = pad.id;
 if (pad.symbol !== q.code[b.step]) {
  s.emit('notice', {text: 'Следующая плита ' + symbols[q.code[b.step]]});
  return;
 }
 s.emit('note', {symbol: pad.symbol});
 b.step++;
 if (b.step === q.code.length) {
  q.bridge.gone = false;
  q.openedAt = s.time;
  b.step = 0;
  s.activate(q);
  s.emit('notice', {text: 'Мост собран · иди вперёд'});
 } else {
  s.emit('puzzle');
  s.emit('notice', {text: 'Следующая плита ' + symbols[q.code[b.step]]});
 }
}

export function discharge(s, q) {
 const e = boss(s);
 if (!e || q.active) return;
 s.activate(q);
 // Cancel both the campaign boss pattern and the base simulation's fallback.
 if (e.boss1468) Object.assign(e.boss1468, {action: null, recover: 4, dodgeCD: 4});
 Object.assign(e, {worldAction: null, mark: null, airLift: 0, mode: 'open', cd: 4});
 s.waves = [];
 s.shots = s.shots.filter(shot => shot.friendly);
 s.bossOpen = 4;
 q.openedAt = s.time;
 s.emit('note', {symbol: q.id});
 s.emit('notice', {text: 'Архитектор оглушён · атакуй!'});
}

export function restoreBlocks(s, data, legacy) {
 const flags = new Set(Array.isArray(data.flags) ? data.flags : []);
 s.flags = [];
 for (const q of s.switches) {
  q.active = flags.has(q.id) && (s.zone !== 0 || q.id === s.flags.length);
  if (q.active) s.flags.push(q.id);
  if (q.bridge) q.bridge.gone = !q.active;
 }
 const step = data.blocks?.step;
 if (s.zone === 0 && !legacy && Number.isInteger(step) && step > 0 && step < s.switches[s.flags.length]?.code.length)
  s.blocks.step = step;
 if (legacy) {
  // Keep the chapter, earned codes and boss health, never reuse the old coordinates.
  const f = s.zone === 1 ? s.blocks.checkpoints[s.flags.length] :
   s.geo.platforms[s.routeMain[s.zone === 0 ? s.flags.length : 0]];
  Object.assign(s.p, {x: f.x, y: f.h, z: f.z, yaw: 0});
 } else if (!s.p.grounded || !s.geo.platforms.some(f => !f.gone &&
     Math.abs(s.p.x - f.x) < f.w/2 - .05 && Math.abs(s.p.z - f.z) < f.d/2 - .05)) {
  // A mid-jump autosave resumes on the last solid deck.
  const f = s.geo.platforms[data.safeIndex], point = data.safe;
  if (f && !f.gone && !f.objectTop && point && Math.abs(point.x - f.x) < f.w/2 &&
      Math.abs(point.z - f.z) < f.d/2 && Math.abs(point.y - f.h) < .1) {
   Object.assign(s.p, {x: point.x, y: f.h, z: point.z, grounded: true, vy: 0, vx: 0, vz: 0, coyote: .12});
   s.jumps = 2;
  }
 }
}
