import assert from 'node:assert/strict';
import { once } from 'node:events';
import { randomUUID } from 'node:crypto';
import { mkdtemp, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { setTimeout as delay } from 'node:timers/promises';
import test from 'node:test';
import mongoose from 'mongoose';
import { createApp } from '../src/app.js';
import { createAuth } from '../src/auth.js';
import { createOpeningApi } from '../src/opening-api.js';
import { createSceneMedia } from '../src/scene-media.js';

async function setup(t, generateNext, { cleanup, ...audio } = {}) {
  const connection = mongoose.createConnection(process.env.MONGODB_TEST_URI, {
    dbName: 'kidoquest_test_branch_' + randomUUID().replaceAll('-', ''),
    serverSelectionTimeoutMS: 5000,
  });
  const auth = createAuth(connection);
  const opening = createOpeningApi(connection, auth.requireAuth, async () => ({
    scene: { text: 'Ở bìa rừng, Thỏ Bông gặp Sóc bị lạc. Sau cơn mưa, lối về nhà bị chắn bởi một cành cây lớn.',
      choices: ['Nhờ Bác Gấu dời cành cây', 'Dẫn Sóc đi theo lối ven suối'] },
    model: 'fixture',
  }), generateNext, { autoAudio: false, ...audio });
  let server;
  t.after(async () => {
    await opening.stop();
    if (server) await new Promise(resolve => server.close(resolve));
    try {
      if (connection.readyState === 1) await connection.dropDatabase();
    } finally {
      try {
        await connection.close();
      } finally {
        await cleanup?.();
      }
    }
  });
  await connection.asPromise();
  await Promise.all([auth.initialize(), opening.initialize()]);
  opening.start();
  server = createApp(async () => true, auth, opening).listen(0, '127.0.0.1');
  await once(server, 'listening');
  const base = 'http://127.0.0.1:' + server.address().port + '/api/v1';
  function request(path, { token, key, data, headers, method = data ? 'POST' : 'GET' } = {}) {
    return fetch(base + path, { method, headers: {
      ...headers, ...(token && { Authorization: 'Bearer ' + token }), ...(key && { 'Idempotency-Key': key }),
      ...(data && { 'Content-Type': 'application/json' }),
    }, body: data ? JSON.stringify(data) : undefined });
  }
  async function signup(name) {
    const response = await request('/auth/signup', { data: { email: name + '@example.com', password: 'test-password' } });
    assert.equal(response.status, 201);
    return response.json();
  }
  async function detail(sessionId, token) {
    const response = await request(`/sessions/${sessionId}`, { token });
    assert.equal(response.status, 200);
    return response.json();
  }
  async function poll(operationId, token, { quiet = false } = {}) {
    const until = Date.now() + 52_000;
    while (Date.now() < until) {
      const response = await request(`/operations/${operationId}`, { token });
      assert.equal(response.status, 200);
      const { operation } = await response.json();
      if (!['queued', 'running'].includes(operation.status)) return operation;
      await delay(quiet ? 200 : 50);
    }
    assert.fail('Operation did not finish.');
  }
  async function startStory(token, key = 'first', maxDepth = 3) {
    const response = await request('/sessions', { token, key, data: { characterName: 'Thỏ Bông', themeId: 'forest', maxDepth } });
    assert.equal(response.status, 202);
    const { sessionId, operationId } = await response.json();
    const operation = await poll(operationId, token);
    assert.equal(operation.status, 'succeeded', JSON.stringify(operation.error));
    const { scenes } = await detail(sessionId, token);
    return { sessionId, root: scenes.find(scene => scene.id === operation.result.sceneId) };
  }
  function choose(sessionId, scene, choiceId, options) {
    return request(`/sessions/${sessionId}/scenes/${scene.id}/choices/${choiceId}`, { method: 'POST', ...options });
  }
  async function follow(sessionId, scene, choiceId, token, key, options) {
    const response = await choose(sessionId, scene, choiceId, { token, key });
    assert.equal(response.status, 202);
    const { operationId } = await response.json();
    const operation = await poll(operationId, token, options);
    assert.equal(operation.status, 'succeeded', JSON.stringify(operation.error));
    const { scenes } = await detail(sessionId, token);
    const next = scenes.find(item => item.id === operation.result.sceneId);
    assert.ok(next);
    return next;
  }
  return { connection, request, signup, detail, poll, startStory, choose, follow };
}

const dbOptions = { skip: !process.env.MONGODB_TEST_URI, timeout: 35_000 };

function fixtureBranch({ history, isEnding }) {
  const { selectedChoice } = history.at(-1);
  return { scene: { text: 'Thỏ Bông chọn: ' + selectedChoice + '.', choices: isEnding ? [] : ['Gọi Sóc', 'Tìm đường về'] },
    model: 'branch-fixture' };
}

test('branch API deduplicates concurrent choices and keeps sibling paths private and unchanged', dbOptions, async t => {
  const inputs = [];
  let release;
  const firstCall = new Promise(resolve => { release = resolve; });
  const api = await setup(t, async input => {
    inputs.push(input);
    if (inputs.length === 1) await firstCall;
    return fixtureBranch(input);
  });
  const { connection, signup, startStory, choose, request, poll, detail, follow } = api;
  const { accessToken: token } = await signup('owner');
  const { accessToken: other } = await signup('other');
  const { sessionId, root } = await startStory(token);
  const [a, b] = root.choices.map(item => item.id);
  const select = (choiceId, options) => choose(sessionId, root, choiceId, options);
  const second = await startStory(token, 'second-session');
  assert.equal((await select(a, { key: 'valid' })).status, 401);
  assert.equal((await select(a, { key: 'foreign', token: other })).status, 404);
  assert.equal((await choose(second.sessionId, root, a, { token, key: 'wrong-session' })).status, 404);
  assert.equal((await select(a, { token })).status, 400);
  assert.equal((await select(a, { token, key: 'body', data: { history: [] } })).status, 400);
  assert.equal((await select('unknown', { token, key: 'unknown' })).status, 404);
  let operationId;
  try {
    const replies = await Promise.all(['choose-a', 'choose-a', 'different-key'].map(key => select(a, { token, key })));
    assert.deepEqual(replies.map(reply => reply.status), [202, 202, 202]);
    const jobs = await Promise.all(replies.map(reply => reply.json()));
    operationId = jobs[0].operationId;
    assert.ok(jobs.every(job => job.operationId === operationId && job.step === 'text'));
    const busy = await select(b, { token, key: 'choose-b' });
    assert.equal(busy.status, 409);
    assert.equal((await busy.json()).error.code, 'SESSION_GENERATION_BUSY');
    assert.equal((await request(`/operations/${operationId}`, { token: other })).status, 404);
  } finally {
    release();
  }
  const operation = await poll(operationId, token);
  assert.equal(operation.kind, 'choose_branch');
  assert.equal(operation.status, 'succeeded', JSON.stringify(operation.error));
  const replay = await select(a, { token, key: 'choose-a' });
  assert.equal(replay.status, 200);
  const { scene: childA } = await replay.json();
  assert.equal(childA.id, operation.result.sceneId);
  assert.equal(childA.parentSceneId, root.id);
  assert.equal(childA.sourceChoiceId, a);
  assert.equal(childA.depth, 2);
  assert.equal(inputs.length, 1);
  const childB = await follow(sessionId, root, b, token, 'choose-b');
  assert.notEqual(childB.id, childA.id);
  assert.notEqual(childB.text, childA.text);
  const leaf = await follow(sessionId, childA, childA.choices[0].id, token, 'ending-a');
  assert.equal(leaf.depth, 3);
  assert.equal(leaf.isEnding, true);
  assert.deepEqual(leaf.choices, []);
  const ended = await choose(sessionId, leaf, 'unknown', { token, key: 'after-end' });
  assert.equal(ended.status, 409);
  assert.equal((await ended.json()).error.code, 'SCENE_ENDED');
  assert.deepEqual(inputs[2].history, [
    { depth: 1, text: root.text, selectedChoice: root.choices[0].label },
    { depth: 2, text: childA.text, selectedChoice: childA.choices[0].label },
  ]);
  const result = await detail(sessionId, token);
  assert.equal(result.session.progress.sceneId, root.id);
  assert.deepEqual(result.scenes.find(scene => scene.id === childA.id), childA);
  assert.deepEqual(result.scenes.find(scene => scene.id === childB.id), childB);
  assert.equal(await connection.models.StoryScene.countDocuments({ sessionId }), 4);
  assert.equal(await connection.models.GenerationOperation.countDocuments({ kind: 'choose_branch' }), 3);
});

test('branch API replays failed operations without calling AI again', dbOptions, async t => {
  let calls = 0;
  const { signup, startStory, choose, poll, detail } = await setup(t, async () => {
    calls++;
    return { scene: { text: 'Cảnh bị thiếu lựa chọn.', choices: ['Đi'] }, model: 'bad-fixture' };
  });
  const { accessToken: token } = await signup('owner');
  const { sessionId, root } = await startStory(token);
  const { id: choice } = root.choices[0];
  const first = await choose(sessionId, root, choice, { token, key: 'first' });
  assert.equal(first.status, 202);
  const { operationId } = await first.json();
  const operation = await poll(operationId, token);
  assert.equal(operation.status, 'failed');
  assert.equal(operation.error.code, 'STORY_FAILED');
  assert.equal(operation.error.retryable, false);
  assert.equal(operation.result, null);
  for (const key of ['first', 'different-key']) {
    const again = await choose(sessionId, root, choice, { token, key });
    assert.equal(again.status, 200);
    assert.deepEqual(await again.json(), { sessionId, operationId, status: 'failed', step: 'text' });
  }
  assert.equal(calls, 1);
  assert.deepEqual((await detail(sessionId, token)).scenes, [root]);
});

test('branch guard enforces depth five and caps new scenes without blocking text or audio replay', { ...dbOptions, timeout: 55_000 }, async t => {
  let calls = 0;
  let spoken = 0;
  const directory = await mkdtemp(join(tmpdir(), 'kidoquest-cap-'));
  const { signup, startStory, choose, follow, detail, request } = await setup(t, async input => {
    calls++;
    return fixtureBranch(input);
  }, {
    autoAudio: true, media: createSceneMedia(directory),
    cleanup: () => rm(directory, { recursive: true, force: true }),
    speak(text, voice) {
      spoken++;
      return { audio: Buffer.from(`fixture: ${text}`), voice };
    },
  });
  const { accessToken: token } = await signup('owner');
  const { sessionId, root } = await startStory(token, 'five', 5);
  const nodes = [root];
  const leaves = [];
  const todo = [];
  function addChoices(scene) {
    // Use a stack to complete a depth-five path before reaching the cap.
    todo.push(...scene.choices.map(choice => ({ scene, choiceId: choice.id })).reverse());
  }
  addChoices(root);
  while (nodes.length < 15) {
    const { scene, choiceId } = todo.pop();
    const child = await follow(sessionId, scene, choiceId, token, `cap-${nodes.length}`);
    assert.equal(child.depth, scene.depth + 1);
    assert.equal(child.isEnding, child.depth === 5);
    assert.equal(child.choices.length, child.isEnding ? 0 : 2);
    if (child.isEnding) leaves.push(child);
    nodes.push(child);
    addChoices(child);
  }
  assert.ok(leaves.length > 0);
  const { scene, choiceId } = todo.pop();
  const blocked = await choose(sessionId, scene, choiceId, { token, key: 'past-cap' });
  assert.equal(blocked.status, 409);
  assert.equal((await blocked.json()).error.code, 'SCENE_LIMIT_REACHED');
  const replay = await choose(sessionId, root, root.choices[0].id, { token, key: 'replay-at-cap' });
  assert.equal(replay.status, 200);
  const { scene: saved } = await replay.json();
  assert.deepEqual(saved, nodes[1]);
  assert.equal(saved.audio.status, 'ready');
  const mediaPath = saved.audio.url.slice('/api/v1'.length);
  const audio = await request(mediaPath, { token });
  assert.equal(audio.status, 200);
  const expected = Buffer.from(`fixture: ${saved.text}`);
  assert.deepEqual(Buffer.from(await audio.arrayBuffer()), expected);
  const range = await request(mediaPath, { token, headers: { Range: 'bytes=0-7' } });
  assert.equal(range.status, 206);
  assert.deepEqual(Buffer.from(await range.arrayBuffer()), expected.subarray(0, 8));
  assert.equal((await detail(sessionId, token)).scenes.length, 15);
  assert.equal(calls, 14);
  assert.equal(spoken, 15);
});

test('live 9Router continues the selected branch once', {
  skip: !process.env.MONGODB_TEST_URI || process.env.KIDOQUEST_TEST_BRANCH_LIVE !== '1', timeout: 65_000,
}, async t => {
  const { connection, signup, startStory, follow, choose } = await setup(t);
  const { accessToken: token } = await signup('owner');
  const { sessionId, root } = await startStory(token);
  const { id: choiceId, label } = root.choices[0];
  const started = performance.now();
  const child = await follow(sessionId, root, choiceId, token, 'live-branch', { quiet: true });
  const elapsed = Math.round(performance.now() - started);
  const replay = await choose(sessionId, root, choiceId, { token, key: 'live-replay' });
  assert.equal(replay.status, 200);
  assert.deepEqual((await replay.json()).scene, child);
  assert.equal(child.parentSceneId, root.id);
  assert.equal(child.sourceChoiceId, choiceId);
  assert.equal(child.choices.length, 2);
  const saved = await connection.models.StoryScene.findById(child.id);
  assert.equal(saved.promptVersion, 'branch-vi-v1');
  t.diagnostic(`Model: ${saved.model}; end-to-end ${elapsed} ms; choice: ${label}; scene: ${child.text}`);
});
