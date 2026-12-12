// Run offline with node --test .github/tests/radio-live.cjs
const { test } = require('node:test');
const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { join } = require('node:path');
const worker = readFileSync(join(__dirname, '../../_worker.js'), 'utf8');
const channelId = 'UC_pZBqg_beILHuP5qrgvipg';
const radioId = 'NqArnWjMCxo';

function video(id) {
  return {
    id, snippet: { channelId, liveBroadcastContent: 'live' },
    liveStreamingDetails: { actualStartTime: '2026-11-18T21:29:37Z', concurrentViewers: '0' },
    status: { privacyStatus: 'public' }, statistics: { viewCount: '123', likeCount: '7' }
  };
}

// The radio Worker is a single Pages entry point. Stub only external services.
function fixture(items, hint = '') {
  const env = { YOUTUBE_CHANNEL_ID: 'legacy-site-channel', YOUTUBE_API_KEY: 'test' };
  const lookup = (endpoint, params) => {
    assert.equal(endpoint, 'videos');
    assert.ok(params.id.split(',').includes(radioId));
    return { data: { items: items.filter(item => params.id.split(',').includes(item.id)) } };
  };
  return new Function('env', 'lookup', 'hint', 'fetch', worker.replace('export default {', 'const worker = {') + `
    radioActiveBroadcastR1521 = async () => ({ id: '', reason: 'owner-probe-error:Bad Request' });
    radioScheduleReadR1517 = async () => ({mode:'always'});
    radioSessionReadR1517 = async () => null;
    getPushStatesR1501 = async () => new Map([['radio-live-hint-r1555', { value:hint }]]);
    youtubePublicLiveByUploadsR623 = async () => null;
    youtubeApiJson = async (env, endpoint, params) => lookup(endpoint, params);
    return async () => {
      const request = new Request('https://control.andrikmetal.com/api/public/youtube-live-target?fresh=1');
      const target = await (await worker.fetch(request, env, {})).json();
      return { target, metricsId: await radioMetricsCurrentIdR1517(env) };
    };
  `)(env, lookup, hint, async () => { throw Error('offline'); });
}

test('A 24/7 stream outside recent uploads survives a legacy site channel and failed OAuth', async () => {
  const { target, metricsId } = await fixture([video(radioId)])();
  assert.equal(metricsId, radioId);
  assert.equal(target.videoId, metricsId);
  assert.equal(target.active, true);
  assert.equal(target.views, 123);
  assert.equal(target.likes, 7);
  assert.equal(target.concurrentViewers, 0);
});

test('A new verified manual selection takes precedence over the long-running stream', async () => {
  const next = 'NextLive_01';
  const { target, metricsId } = await fixture([video(radioId), video(next)], next)();
  assert.equal(target.videoId, next);
  assert.equal(metricsId, next);
});

test('The candidate ID alone cannot make a foreign, private, missing or ended video LIVE', async () => {
  const foreign = video(radioId), hidden = video(radioId), ended = video(radioId);
  foreign.snippet.channelId = 'legacy-site-channel';
  hidden.status.privacyStatus = 'private';
  ended.liveStreamingDetails.actualEndTime = '2026-12-01T10:00:00Z';
  for (const items of [[foreign], [hidden], [ended], []]) {
    const { target, metricsId } = await fixture(items)();
    assert.equal(target.active, false);
    assert.equal(target.videoId, '');
    assert.equal(metricsId, '');
  }
});
