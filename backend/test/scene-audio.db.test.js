import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { randomUUID } from 'node:crypto';
import { once } from 'node:events';
import { mkdtemp, readFile, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { setTimeout as delay } from 'node:timers/promises';
import test from 'node:test';
import mongoose from 'mongoose';
import { speechVoice, synthesize } from '../src/ai/speech.js';
import { AI_TIMEOUT_MS, BRANCH_PROMPT_VERSION, STORY_PROMPT_VERSION, generateBranch, generatePilotOpening } from '../src/ai/story.js';
import { createApp } from '../src/app.js';
import { createAuth } from '../src/auth.js';
import { createOpeningApi } from '../src/opening-api.js';
import { createSceneMedia, textHash } from '../src/scene-media.js';
import { createSignupFixture } from '../fixtures/verified-signup.js';

const dbOptions = { skip: !process.env.MONGODB_TEST_URI, timeout: 25_000 };
const rootText = 'Ở bìa rừng, Thỏ Bông gặp Sóc đang tìm đường về nhà.';
const voice = 'vi-VN-HoaiMyNeural';
const bytesFor = text => Buffer.from(`fixture: ${text}`);
const fixtureSpeak = (text, selectedVoice) => ({ audio: bytesFor(text), voice: selectedVoice });

async function setup(t, { speak, save, selectedVoice = voice, autoAudio = true, generate, generateNext, answerQuestion } = {}) {
  const directory = await mkdtemp(join(tmpdir(), 'kidoquest-audio-'));
  const connection = mongoose.createConnection(process.env.MONGODB_TEST_URI, {
    dbName: 'kidoquest_test_audio_' + randomUUID().replaceAll('-', ''), serverSelectionTimeoutMS: 5000,
  });
  const media = createSceneMedia(directory);
  const signupFixture = createSignupFixture();
  const auth = createAuth(connection, { sendEmailVerification: signupFixture.sendEmailVerification });
  const spoken = [];
  const calls = { opening: 0, branch: 0 };
  const options = { voice: selectedVoice, autoAudio, answerQuestion, media: save ? { ...media, save: (...args) => save(media, ...args) } : media,
    async speak(text, desiredVoice) {
      spoken.push([text, desiredVoice]);
      return (speak ?? fixtureSpeak)(text, desiredVoice, spoken.length);
    } };
  const opening = createOpeningApi(connection, auth.requireAuth, async input => {
    calls.opening++;
    if (generate) return generate(input);
    return { model: 'fixture', scene: { text: rootText, choices: ['Hỏi Bác Gấu', 'Theo lối ven suối'] } };
  }, async input => {
    calls.branch++;
    if (generateNext) return generateNext(input);
    const { history, isEnding } = input;
    return { model: 'fixture', scene: { text: `Thỏ Bông chọn: ${history.at(-1).selectedChoice}.`,
      choices: isEnding ? [] : ['Gọi Sóc', 'Tìm đường về'] } };
  }, options);
  let api = opening;
  let server;
  const stop = async () => {
    if (server) await new Promise(resolve => server.close(resolve));
    await api.stop();
  };
  t.after(async () => {
    try {
      await stop();
      if (connection.readyState === 1) await connection.dropDatabase();
    } finally {
      await connection.close();
      await rm(directory, { recursive: true, force: true });
    }
  });
  await connection.asPromise();
  await auth.initialize();
  async function start() {
    await api.initialize();
    api.start();
    server = createApp(async () => true, auth, api).listen(0, '127.0.0.1');
    await once(server, 'listening');
  }
  await start();
  function request(path, { token, key, method = 'GET', data, headers } = {}) {
    return fetch(`http://127.0.0.1:${server.address().port}/api/v1${path}`, {
      method, headers: { ...headers, ...(token && { Authorization: `Bearer ${token}` }),
        ...(key && { 'Idempotency-Key': key }), ...(data && { 'Content-Type': 'application/json' }) },
      body: data && JSON.stringify(data),
    });
  }
  async function signup(name) {
    return (await signupFixture.signup(request, name)).accessToken;
  }
  async function post(path, token, key, data) {
    const response = await request(path, { token, key, method: 'POST', data });
    assert.equal(response.status, 202);
    return response.json();
  }
  const open = (token, maxDepth = 3) => post('/sessions', token, `create-${maxDepth}`, {
    characterName: 'Thỏ Bông', themeId: 'forest', maxDepth,
  });
  async function poll(id, token, until = operation => !['queued', 'running'].includes(operation.status)) {
    const deadline = Date.now() + (generate ? AI_TIMEOUT_MS + 10_000 : 40_000);
    while (Date.now() < deadline) {
      const response = await request(`/operations/${id}`, { token });
      assert.equal(response.status, 200);
      const { operation } = await response.json();
      if (until(operation)) return operation;
      await delay(generate ? 250 : 75);
    }
    assert.fail('Operation did not reach expected state.');
  }
  async function scene(sessionId, sceneId, token) {
    const response = await request(`/sessions/${sessionId}`, { token });
    assert.equal(response.status, 200);
    const { scenes } = await response.json();
    const found = scenes.find(item => item.id === sceneId);
    assert.ok(found);
    return found;
  }
  const playback = (item, token, opts) => request(item.audio.url.replace('/api/v1', ''), { token, ...opts });
  async function restart() {
    await stop();
    api = createOpeningApi(connection, auth.requireAuth,
      () => assert.fail('Replay called story AI.'), () => assert.fail('Replay called branch AI.'),
      { ...options, voice: 'vi-VN-NamMinhNeural', speak: () => assert.fail('Replay called TTS.') });
    await start();
  }
  return { connection, media, spoken, calls, request, signup, post, open, poll, scene, playback, restart };
}

test('answer text is independent of audio; retry only synthesizes and media stays owner-only', dbOptions, async t => {
  const text = 'Bong giup Soc vi Soc chua tim duoc duong ve nha.';
  let answers = 0;
  let readings = 0;
  const api = await setup(t, {
    answerQuestion({ context }) {
      answers++;
      return { model: 'fixture', value: { status: 'answered', answer: text,
        evidence: [{ sceneId: context[0].sceneId, quote: rootText }] } };
    },
    speak(content, selectedVoice) {
      if (content === text && ++readings === 1) throw new Error('Fixture answer TTS failure');
      return fixtureSpeak(content, selectedVoice);
    },
  });
  const token = await api.signup('owner');
  const stranger = await api.signup('stranger');
  const { sessionId, operationId } = await api.open(token);
  const { result: { sceneId } } = await api.poll(operationId, token);
  const questions = `/sessions/${sessionId}/scenes/${sceneId}/questions`;
  const job = await api.post(questions, token, 'ask', { question: 'Why did Bong help?' });
  const answer = await api.poll(job.operationId, token);
  assert.equal(answer.status, 'succeeded');
  const path = `${questions}/${answer.result.questionId}`;
  const get = async () => (await (await api.request(path, { token })).json()).question;
  const saved = await get();
  assert.equal(saved.answer, text);
  assert.ok(saved.audio.operationId);
  assert.equal((await api.poll(saved.audio.operationId, token)).status, 'failed');
  assert.equal((await get()).audio.attempt, 1);
  assert.equal((await api.request(`${path}/audio`, { token: stranger, key: 'foreign', method: 'POST' })).status, 404);
  const retry = key => api.request(`${path}/audio`, { token, key, method: 'POST', data: { attempt: 1 } });
  const [a, b] = await Promise.all([retry('retry-a'), retry('retry-b')]);
  const jobs = await Promise.all([a.json(), b.json()]);
  const id = jobs.find(x => x.operationId).operationId;
  assert.ok(jobs.every(x => !x.operationId || x.operationId === id));
  assert.equal((await api.poll(id, token)).status, 'succeeded');
  for (const key of ['retry-a', 'retry-b']) {
    const replay = await retry(key);
    assert.equal(replay.status, 200);
    assert.equal((await replay.json()).question.audio.operationId, id);
  }
  const ready = await get();
  assert.equal(ready.audio.status, 'ready');
  assert.equal(ready.audio.attempt, 2);
  assert.equal(ready.answer, text);
  const range = await api.playback(ready, token, { headers: { Range: 'bytes=0-7' } });
  assert.equal(range.status, 206);
  assert.deepEqual(Buffer.from(await range.arrayBuffer()), bytesFor(text).subarray(0, 8));
  assert.equal((await api.playback(ready, stranger)).status, 404);
  await api.restart();
  assert.equal((await get()).audio.url, ready.audio.url);
  assert.deepEqual(Buffer.from(await (await api.playback(ready, token)).arrayBuffer()), bytesFor(text));
  assert.equal(answers, 1);
  assert.equal(readings, 2);
});

test('product audio saves text first and serves stable owner-only MP3 after restart', dbOptions, async t => {
  let release;
  const held = new Promise(resolve => { release = resolve; });
  const api = await setup(t, { async speak(text, desiredVoice, call) {
    if (call === 1) await held;
    return fixtureSpeak(text, desiredVoice);
  } });
  const token = await api.signup('owner');
  const other = await api.signup('other');
  const { sessionId, operationId } = await api.open(token);
  let pending;
  try {
    const writingAudio = await api.poll(operationId, token, op => op.result?.sceneId && op.step === 'tts');
    assert.equal(writingAudio.status, 'running');
    pending = await api.scene(sessionId, writingAudio.result.sceneId, token);
    assert.equal(pending.text, rootText);
    assert.equal(pending.audio.status, 'pending');
    assert.equal(pending.audio.url, null);
    const path = `/sessions/${sessionId}/scenes/${pending.id}/audio`;
    const requests = await Promise.all(['a', 'a', 'b'].map(key => api.post(path, token, key)));
    assert.ok(requests.every(job => job.operationId === writingAudio.result.audioOperationId));
    assert.equal((await api.request(`${path}.mp3`, { token })).status, 404);
  } finally {
    release();
  }
  const done = await api.poll(operationId, token);
  assert.equal(done.status, 'succeeded');
  const root = await api.scene(sessionId, pending.id, token);
  assert.equal(root.audio.status, 'ready');
  assert.equal(root.audio.voice, voice);
  assert.equal(root.audio.bytes, bytesFor(root.text).length);
  const choose = `/sessions/${sessionId}/scenes/${root.id}/choices/${root.choices[0].id}`;
  const next = await api.post(choose, token, 'next');
  const childJob = await api.poll(next.operationId, token);
  assert.equal(childJob.status, 'succeeded');
  const child = await api.scene(sessionId, childJob.result.sceneId, token);
  assert.equal(child.audio.status, 'ready');
  assert.notEqual(child.audio.url, root.audio.url);
  assert.deepEqual(api.spoken, [[root.text, voice], [child.text, voice]]);
  assert.deepEqual(await readFile(api.media.file(child.id, textHash(child.text), voice)), bytesFor(child.text));

  await api.restart();
  for (const item of [root, child]) {
    const path = item.audio.url.replace('/api/v1', '');
    assert.equal((await api.playback(item)).status, 401);
    assert.equal((await api.playback(item, other)).status, 404);
    assert.equal((await api.request(path.replace('.mp3', ''), { token: other, key: 'foreign', method: 'POST' })).status, 404);
    const full = await api.playback(item, token);
    assert.equal(full.status, 200);
    assert.equal(full.headers.get('Content-Type'), 'audio/mpeg');
    assert.deepEqual(Buffer.from(await full.arrayBuffer()), bytesFor(item.text));
    const part = await api.playback(item, token, { headers: { Range: 'bytes=2-7' } });
    assert.equal(part.status, 206);
    assert.equal(part.headers.get('Content-Range'), `bytes 2-7/${item.audio.bytes}`);
    assert.deepEqual(Buffer.from(await part.arrayBuffer()), bytesFor(item.text).subarray(2, 8));
    const invalid = await api.playback(item, token, { headers: { Range: `bytes=${item.audio.bytes}-` } });
    assert.equal(invalid.status, 416);
    assert.equal(invalid.headers.get('Content-Range'), `bytes */${item.audio.bytes}`);
    const cached = await api.request(path.replace('.mp3', ''), { token, key: 'cached', method: 'POST' });
    assert.deepEqual((await cached.json()).scene, item);
  }
  const saved = await api.request(choose, { token, key: 'again', method: 'POST' });
  assert.equal(saved.status, 200);
  assert.deepEqual((await saved.json()).scene, child);
  assert.deepEqual(api.calls, { opening: 1, branch: 1 });
  assert.equal(api.spoken.length, 2);
});

test('audio-only retry preserves text, joins duplicate attempts and stops after three failures', dbOptions, async t => {
  const api = await setup(t, { speak() { throw new Error('Injected Azure failure.'); } });
  const token = await api.signup('owner');
  const { sessionId, operationId } = await api.open(token);
  const first = await api.poll(operationId, token);
  assert.equal(first.status, 'failed');
  assert.equal(first.error.code, 'TTS_FAILED');
  assert.equal(first.error.retryable, true);
  const original = await api.scene(sessionId, first.result.sceneId, token);
  assert.equal(original.audio.status, 'failed');
  assert.equal(original.audio.url, null);
  const path = `/sessions/${sessionId}/scenes/${original.id}/audio`;
  const old = await api.request(path, { token, key: 'replay', method: 'POST' });
  assert.equal(old.status, 200);
  assert.equal((await old.json()).operationId, first.result.audioOperationId);
  for (const attempt of [1, 2]) {
    const replies = await Promise.all(['a', 'b', 'a'].map(suffix => api.post(path, token, `retry-${attempt}-${suffix}`, { attempt })));
    assert.ok(replies.every(job => job.operationId === replies[0].operationId));
    const failed = await api.poll(replies[0].operationId, token);
    assert.equal(failed.kind, 'create_audio');
    assert.equal(failed.status, 'failed');
    assert.equal(failed.attempt, attempt + 1);
    assert.equal(failed.error.retryable, attempt === 1);
    const replay = await api.request(path, { token, key: `retry-${attempt}-a`, method: 'POST', data: { attempt } });
    assert.equal(replay.status, 200);
    assert.equal((await replay.json()).operationId, failed.id);
  }
  assert.equal((await api.request(path, { token, key: 'past-cap', method: 'POST', data: { attempt: 3 } })).status, 400);
  const after = await api.scene(sessionId, original.id, token);
  assert.equal(after.text, original.text);
  assert.deepEqual(after.choices, original.choices);
  assert.equal(after.audio.status, 'failed');
  assert.equal(api.spoken.length, 3);
  assert.equal(api.calls.opening, 1);
  const usage = await api.connection.models.AiUsage.find({ sessionId, kind: 'tts' }).sort({ attempt: 1 }).lean();
  assert.deepEqual(usage.map(row => [row.attempt, row.outcome]), [[1, 'failed'], [2, 'failed'], [3, 'failed']]);
  assert.equal(new Set(usage.map(row => String(row.operationId))).size, 3);
});

test('storage failure keeps text and retries with an already saved complete file', dbOptions, async t => {
  const api = await setup(t, { async save(media, ...args) {
    await media.save(...args);
    throw new Error('Injected failure after publishing MP3.');
  } });
  const token = await api.signup('owner');
  const { sessionId, operationId } = await api.open(token);
  const first = await api.poll(operationId, token);
  assert.equal(first.error.code, 'AUDIO_STORAGE_FAILED');
  const initial = await api.scene(sessionId, first.result.sceneId, token);
  assert.equal(initial.audio.status, 'failed');
  const operationPath = `/operations/${first.result.audioOperationId}/retry`;
  const other = await api.signup('other');
  assert.equal((await api.request(operationPath, { token: other, key: 'foreign', method: 'POST', data: { attempt: 1 } })).status, 404);
  const [retry, same] = await Promise.all([1, 1].map(attempt => api.post(operationPath, token, 'retry', { attempt })));
  assert.equal(retry.operationId, same.operationId);
  assert.notEqual(retry.operationId, first.result.audioOperationId);
  assert.equal((await api.poll(retry.operationId, token)).status, 'succeeded');
  const replay = await api.request(operationPath, { token, key: 'retry', method: 'POST', data: { attempt: 1 } });
  assert.equal(replay.status, 200);
  assert.equal((await replay.json()).operationId, retry.operationId);
  const conflict = await api.request(operationPath, { token, key: 'retry', method: 'POST', data: { attempt: 2 } });
  assert.equal(conflict.status, 409);
  assert.equal((await conflict.json()).error.code, 'IDEMPOTENCY_CONFLICT');
  const saved = await api.scene(sessionId, initial.id, token);
  assert.equal(saved.audio.status, 'ready');
  assert.equal(saved.text, initial.text);
  const response = await api.playback(saved, token);
  assert.equal(response.status, 200);
  assert.deepEqual(Buffer.from(await response.arrayBuffer()), bytesFor(initial.text));
  assert.equal(api.spoken.length, 1);
  assert.equal(api.calls.opening, 1);
  const usage = await api.connection.models.AiUsage.find({ sessionId, kind: 'tts' }).lean();
  assert.equal(usage.length, 1);
  const [row] = usage;
  assert.equal(String(row.sceneId), initial.id);
  assert.equal(String(row.operationId), first.result.audioOperationId);
  assert.equal(row.attempt, 1);
  assert.equal(row.provider, 'azure_tts');
  assert.equal(row.model, voice);
  assert.equal(row.outcome, 'ok');
  assert.equal(row.characters, initial.text.length);
  assert.equal(row.totalTokens, null);
});

test('a saved scene without audio can queue once via the product route', dbOptions, async t => {
  const api = await setup(t, { autoAudio: false });
  const token = await api.signup('owner');
  const { sessionId, operationId } = await api.open(token);
  const text = await api.poll(operationId, token);
  assert.equal(text.step, 'text');
  assert.equal(text.result.audioOperationId, undefined);
  const path = `/sessions/${sessionId}/scenes/${text.result.sceneId}/audio`;
  const jobs = await Promise.all(['one', 'one', 'two'].map(key => api.post(path, token, key)));
  assert.equal(new Set(jobs.map(job => job.operationId)).size, 1);
  assert.equal((await api.poll(jobs[0].operationId, token)).status, 'succeeded');
  const ready = await api.scene(sessionId, text.result.sceneId, token);
  assert.equal(ready.audio.status, 'ready');
  assert.deepEqual(api.spoken, [[ready.text, voice]]);
  const head = await api.playback(ready, token, { method: 'HEAD' });
  assert.equal(head.status, 200);
  assert.equal(Number(head.headers.get('Content-Length')), ready.audio.bytes);
  assert.equal((await head.arrayBuffer()).byteLength, 0);
});

test('live Azure Speech returns MP3 through the product API', {
  skip: !process.env.MONGODB_TEST_URI || process.env.KIDOQUEST_TEST_AUDIO_LIVE !== '1', timeout: 50_000,
}, async t => {
  const api = await setup(t, { speak: synthesize, selectedVoice: speechVoice() });
  const token = await api.signup('owner');
  const { sessionId, operationId } = await api.open(token);
  const done = await api.poll(operationId, token);
  assert.equal(done.status, 'succeeded', JSON.stringify(done.error));
  const scene = await api.scene(sessionId, done.result.sceneId, token);
  assert.equal(scene.audio.voice, speechVoice());
  assert.equal(scene.audio.status, 'ready');
  const response = await api.playback(scene, token);
  const bytes = Buffer.from(await response.arrayBuffer());
  assert.equal(response.status, 200);
  assert.equal(response.headers.get('Content-Type'), 'audio/mpeg');
  assert.equal(bytes.length, scene.audio.bytes);
  assert.ok(bytes.length > 1024);
  assert.ok(bytes.subarray(0, 3).toString() === 'ID3' || (bytes[0] === 0xff && (bytes[1] & 0xe0) === 0xe0));
  assert.equal(api.spoken.length, 1);
  t.diagnostic(`${scene.audio.voice}: ${bytes.length} bytes via product MP3 route.`);
});

test('live Azure Speech returns a Harper MP3 for a saved answer', {
  skip: !process.env.MONGODB_TEST_URI || process.env.KIDOQUEST_TEST_AUDIO_LIVE !== '1', timeout: 50_000,
}, async t => {
  const answer = 'Thỏ Bông gặp Sóc khi Sóc đang tìm đường để trở về nhà.';
  const api = await setup(t, {
    autoAudio: false, speak: synthesize, selectedVoice: 'vi-VN-Harper:MAI-Voice-2.1',
    answerQuestion({ context }) {
      return { model: 'fixture', value: { status: 'answered', answer,
        evidence: [{ sceneId: context[0].sceneId, quote: rootText }] } };
    },
  });
  const token = await api.signup('harper');
  const { sessionId, operationId } = await api.open(token);
  const { result: { sceneId } } = await api.poll(operationId, token);
  const questions = `/sessions/${sessionId}/scenes/${sceneId}/questions`;
  const job = await api.post(questions, token, 'ask-harper', { question: 'Thỏ Bông gặp Sóc khi nào?' });
  const { result: { questionId } } = await api.poll(job.operationId, token);
  const path = `${questions}/${questionId}`;
  const audio = await api.post(`${path}/audio`, token, 'harper-audio');
  const done = await api.poll(audio.operationId, token);
  assert.equal(done.status, 'succeeded', JSON.stringify(done.error));
  const { question } = await (await api.request(path, { token })).json();
  assert.equal(question.answer, answer);
  assert.equal(question.audio.voice, 'vi-VN-Harper:MAI-Voice-2.1');
  const response = await api.playback(question, token);
  const bytes = Buffer.from(await response.arrayBuffer());
  assert.equal(response.status, 200);
  assert.equal(response.headers.get('Content-Type'), 'audio/mpeg');
  assert.equal(bytes.length, question.audio.bytes);
  assert.ok(bytes.length > 1024);
  assert.ok(bytes.subarray(0, 3).toString() === 'ID3' || (bytes[0] === 0xff && (bytes[1] & 0xe0) === 0xe0));
  assert.equal(api.spoken.length, 1);
  t.diagnostic(`${question.audio.voice}: ${bytes.length} bytes via answer MP3 route.`);
});

for (const maxDepth of [3, 5]) {
  test(`live Gemini + Azure product journey: ${maxDepth} scenes`, {
    skip: !process.env.MONGODB_TEST_URI || process.env.KIDOQUEST_TEST_JOURNEY_LIVE !== String(maxDepth),
    timeout: maxDepth * (AI_TIMEOUT_MS + 45_000),
  }, async t => {
    const runtimeVoice = speechVoice();
    const api = await setup(t, {
      generate: input => generatePilotOpening(process.env, fetch, input),
      generateNext: generateBranch,
      speak: synthesize,
      selectedVoice: runtimeVoice,
    });
    const token = await api.signup('journey');
    const stranger = await api.signup('stranger');
    const journeyStarted = performance.now();
    let started = journeyStarted;
    const created = await api.open(token, maxDepth);
    const { sessionId } = created;
    let { operationId } = created;
    const pathFor = (scene, choiceId) => `/sessions/${sessionId}/scenes/${scene.id}/choices/${choiceId}`;
    const path = [];
    let parent;
    let choice;
    for (let depth = 1; depth <= maxDepth; depth++) {
      const written = await api.poll(operationId, token,
        operation => operation.result?.sceneId || ['failed', 'interrupted'].includes(operation.status));
      assert.ok(written.result?.sceneId, JSON.stringify(written.error));
      const firstRead = await api.scene(sessionId, written.result.sceneId, token);
      if (depth === 1) {
        const response = await api.request(`/sessions/${sessionId}`, { token });
        assert.equal(response.status, 200);
        const { session } = await response.json();
        assert.equal(session.maxDepth, maxDepth);
        assert.equal(session.rootSceneId, firstRead.id);
      }
      const done = await api.poll(operationId, token);
      assert.equal(done.status, 'succeeded', JSON.stringify(done.error));
      assert.equal(done.result.sceneId, written.result.sceneId);
      const scene = await api.scene(sessionId, done.result.sceneId, token);
      assert.equal(scene.text, firstRead.text);
      assert.deepEqual(scene.choices, firstRead.choices);
      assert.equal(scene.depth, depth);
      assert.equal(scene.parentSceneId, parent?.id ?? null);
      assert.equal(scene.sourceChoiceId, choice?.id ?? null);
      assert.equal(scene.isEnding, depth === maxDepth);
      assert.equal(scene.choices.length, depth === maxDepth ? 0 : 2);
      assert.equal(scene.audio.status, 'ready');
      assert.equal(scene.audio.voice, runtimeVoice);
      assert.equal(scene.audio.operationId, done.result.audioOperationId);
      const saved = await api.connection.models.StoryScene.findById(scene.id);
      assert.match(saved.model, /gemini/i);
      assert.equal(saved.promptVersion, depth === 1 ? STORY_PROMPT_VERSION : BRANCH_PROMPT_VERSION);
      assert.equal(saved.audio.contentHash, textHash(scene.text));
      const full = await api.playback(scene, token);
      assert.equal(full.status, 200);
      assert.equal(full.headers.get('Content-Type'), 'audio/mpeg');
      const bytes = Buffer.from(await full.arrayBuffer());
      assert.equal(bytes.length, scene.audio.bytes);
      assert.ok(bytes.length > 1024);
      const decoded = spawnSync('ffmpeg', ['-v', 'error', '-xerror', '-f', 'mp3', '-i', 'pipe:0', '-f', 'null', '-'],
        { input: bytes, timeout: 10_000, encoding: 'utf8', windowsHide: true });
      assert.ifError(decoded.error);
      assert.equal(decoded.status, 0, decoded.stderr);
      const range = await api.playback(scene, token, { headers: { Range: 'bytes=32-95' } });
      assert.equal(range.status, 206);
      assert.equal(range.headers.get('Content-Range'), `bytes 32-95/${bytes.length}`);
      assert.deepEqual(Buffer.from(await range.arrayBuffer()), bytes.subarray(32, 96));
      const elapsed = Math.round(performance.now() - started);
      console.log(`[${maxDepth}/${depth}] ${saved.model}, ${elapsed} ms, ${bytes.length} bytes; ` +
        `choice: ${choice?.label ?? '(opening)'}; scene: ${scene.text}`);
      path.push({ scene, bytes });
      if (!scene.isEnding) {
        parent = scene;
        [choice] = scene.choices;
        started = performance.now();
        ({ operationId } = await api.post(pathFor(parent, choice.id), token, `choose-${depth}`));
      }
    }

    const root = path[0].scene;
    const leaf = path.at(-1).scene;
    assert.equal((await api.playback(root)).status, 401);
    assert.equal((await api.playback(root, stranger)).status, 404);
    const blocked = await api.request(pathFor(leaf, 'after-ending'), { token, method: 'POST', key: 'after-ending' });
    assert.equal(blocked.status, 409);
    assert.equal((await blocked.json()).error.code, 'SCENE_ENDED');
    const beforeReplay = await api.connection.models.GenerationOperation.countDocuments({ sessionId });
    assert.equal(beforeReplay, maxDepth * 2);
    const savedProgress = await api.request(`/sessions/${sessionId}/progress`, {
      token, method: 'PATCH', data: { sceneId: leaf.id, positionMs: 1200, revision: 0 },
    });
    assert.equal(savedProgress.status, 200);
    const progress = { sceneId: leaf.id, positionMs: 1200, revision: 1 };
    assert.deepEqual(await savedProgress.json(), { progress });
    const library = await api.request('/sessions', { token });
    assert.equal(library.status, 200);
    const { items } = await library.json();
    assert.deepEqual(items.map(item => [item.id, item.progress]), [[sessionId, progress]]);
    assert.equal((await (await api.request('/sessions', { token: stranger })).json()).items.length, 0);
    const reopened = await api.request(`/sessions/${sessionId}`, { token });
    assert.deepEqual((await reopened.json()).session.progress, progress);
    for (const [index, { scene, bytes }] of path.entries()) {
      if (index) {
        const previous = path[index - 1].scene;
        const replay = await api.request(pathFor(previous, scene.sourceChoiceId), { token, method: 'POST', key: `replay-${index}` });
        assert.equal(replay.status, 200);
        assert.deepEqual((await replay.json()).scene, scene);
      }
      assert.deepEqual(await api.scene(sessionId, scene.id, token), scene);
      const cached = await api.playback(scene, token);
      assert.equal(cached.status, 200);
      assert.deepEqual(Buffer.from(await cached.arrayBuffer()), bytes);
    }
    assert.equal(await api.connection.models.StoryScene.countDocuments({ sessionId }), maxDepth);
    assert.equal(await api.connection.models.GenerationOperation.countDocuments({ sessionId }), beforeReplay);
    assert.deepEqual(api.calls, { opening: 1, branch: maxDepth - 1 });
    assert.deepEqual(api.spoken, path.map(({ scene }) => [scene.text, runtimeVoice]));
    t.diagnostic(`${maxDepth} scenes, ${Math.round(performance.now() - journeyStarted)} ms, voice ${runtimeVoice}; zero new AI/TTS jobs on replay.`);
  });
}
