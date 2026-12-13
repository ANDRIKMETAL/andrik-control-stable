const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const worker = fs.readFileSync(__dirname + '/../../_worker.js', 'utf8');
const report = Function('return ' + worker.slice(worker.indexOf('async function socialSnapshotReport'), worker.indexOf('async function runBackgroundR1539')))();

test('SOCIAL reads only snapshot dates and flags missing or stale platforms', async () => {
  const dates = {youtube:'2026-12-13T00:00:00Z', instagram:'2026-12-09T00:00:00Z', 'google-analytics':'2026-12-11T00:00:00Z'};
  const db = {prepare(sql) {
    assert.match(sql, /^SELECT created_at FROM platform_snapshots/);
    return {bind: key => ({first: async () => dates[key] ? {created_at:dates[key]} : null})};
  }};
  const result = await report(db, Date.parse('2026-12-13T00:00:00Z'));
  assert.deepEqual(result.platforms.map(p => p.ageHours), [0,96,null,48]);
  assert.deepEqual(result.issues.map(i => i.id), ['social-stale-instagram','social-stale-tiktok']);
});
