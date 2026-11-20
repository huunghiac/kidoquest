import assert from 'node:assert/strict';
import { once } from 'node:events';
import test from 'node:test';
import { createApp } from '../src/app.js';
import { parseOpeningScene } from '../src/ai/story.js';

test('health remains available while database readiness returns 503', async t => {
  let connected = false;
  const server = createApp(async () => connected).listen(0, '127.0.0.1');
  t.after(() => new Promise(resolve => server.close(resolve)));
  await once(server, 'listening');
  const base = `http://127.0.0.1:${server.address().port}`;
  const health = await fetch(base + '/health');
  assert.equal(health.status, 200);
  assert.deepEqual(await health.json(), { status: 'ok' });
  const unavailable = await fetch(base + '/ready');
  assert.equal(unavailable.status, 503);
  assert.deepEqual(await unavailable.json(), { status: 'unavailable', database: 'unavailable' });
  connected = true;
  const ready = await fetch(base + '/ready');
  assert.equal(ready.status, 200);
  assert.deepEqual(await ready.json(), { status: 'ready', database: 'connected' });
});

test('scene parser accepts fenced JSON but rejects missing or repeated choices', () => {
  const scene = { text: 'Thỏ tìm thấy đèn.', choices: ['Đem về', 'Tìm chủ nhân'] };
  const fence = '\x60'.repeat(3);
  assert.deepEqual(parseOpeningScene(fence + 'json\n' + JSON.stringify(scene) + '\n' + fence), scene);
  assert.throws(() => parseOpeningScene(JSON.stringify({ ...scene, choices: ['Đi'] })));
  assert.throws(() => parseOpeningScene(JSON.stringify({ ...scene, choices: ['Đi', ' đi '] })));
  assert.throws(() => parseOpeningScene('Xin chào!'));
});