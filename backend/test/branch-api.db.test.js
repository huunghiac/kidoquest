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
import { ANSWER_PROMPT_VERSION, generateAnswer, validateAnswer } from '../src/ai/answer.js';
import { AI_TIMEOUT_MS, BRANCH_PROMPT_VERSION, generateBranch, generatePilotOpening } from '../src/ai/story.js';
import { answerCases, groundingRegressions, journeyCases, journeyQuestions } from '../fixtures/story-evaluation.js';
import { createSignupFixture } from '../fixtures/verified-signup.js';

const operationTimeoutMs = AI_TIMEOUT_MS + 10_000;

async function setup(t, generateNext, { cleanup, generate, ...audio } = {}) {
  const connection = mongoose.createConnection(process.env.MONGODB_TEST_URI, {
    dbName: 'kidoquest_test_branch_' + randomUUID().replaceAll('-', ''),
    serverSelectionTimeoutMS: 5000,
  });
  const signupFixture = createSignupFixture();
  const auth = createAuth(connection, { sendEmailVerification: signupFixture.sendEmailVerification });
  const opening = createOpeningApi(connection, auth.requireAuth, generate ?? (async () => ({
    scene: { text: 'Ở bìa rừng, Thỏ Bông gặp Sóc bị lạc. Sau cơn mưa, lối về nhà bị chắn bởi một cành cây lớn.',
      choices: ['Nhờ Bác Gấu dời cành cây', 'Dẫn Sóc đi theo lối ven suối'] },
    model: 'fixture',
  })), generateNext, { autoAudio: false, ...audio });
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
  const signup = name => signupFixture.signup(request, name);
  async function detail(sessionId, token) {
    const response = await request(`/sessions/${sessionId}`, { token });
    assert.equal(response.status, 200);
    return response.json();
  }
  async function poll(operationId, token, { quiet = false } = {}) {
    const until = Date.now() + operationTimeoutMs;
    while (Date.now() < until) {
      const response = await request(`/operations/${operationId}`, { token });
      assert.equal(response.status, 200);
      const { operation } = await response.json();
      if (!['queued', 'running'].includes(operation.status)) return operation;
      await delay(quiet ? 200 : 50);
    }
    assert.fail('Operation did not finish.');
  }
  async function startStory(token, key = 'first', maxDepth = 3, { characterName = 'Thỏ Bông', themeId = 'forest' } = {}) {
    const response = await request('/sessions', { token, key, data: { characterName, themeId, maxDepth } });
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

test('library paginates owned stories and CAS prevents stale progress from replacing a newer scene', dbOptions, async t => {
  let generated = 0;
  const api = await setup(t, input => { generated++; return fixtureBranch(input); });
  const { connection, signup, startStory, follow, request, detail } = api;
  const { accessToken: token } = await signup('owner');
  const { accessToken: other } = await signup('other');
  assert.equal((await request('/sessions')).status, 401);
  assert.deepEqual(await (await request('/sessions', { token })).json(), { items: [], nextCursor: null });
  const first = await startStory(token);
  const second = await startStory(token, 'second');
  const foreign = await startStory(other);
  const child = await follow(first.sessionId, first.root, first.root.choices[0].id, token, 'move');
  const sessions = connection.models.StorySession;
  await sessions.updateMany({ _id: { $in: [first.sessionId, second.sessionId] } }, {
    $set: { updatedAt: new Date('2026-01-01T00:00:00Z') },
  }, { timestamps: false });
  const page = await (await request('/sessions?limit=1', { token })).json();
  assert.deepEqual(page.items.map(item => item.id), [second.sessionId]);
  assert.ok(page.nextCursor);
  const next = await (await request(`/sessions?limit=1&cursor=${page.nextCursor}`, { token })).json();
  assert.deepEqual(next.items.map(item => item.id), [first.sessionId]);
  assert.equal(next.nextCursor, null);
  for (const query of ['limit=0', 'limit=1&limit=2', 'cursor=bad', 'archived=1']) {
    assert.equal((await request(`/sessions?${query}`, { token })).status, 400);
  }
  const path = `/sessions/${first.sessionId}`;
  const patch = (suffix, data, auth = token) => request(path + suffix, { data, token: auth, method: 'PATCH' });
  assert.deepEqual((await detail(first.sessionId, token)).session.progress, { sceneId: first.root.id, positionMs: 0, revision: 0 });
  const data = { sceneId: child.id, positionMs: 1400, revision: 0 };
  assert.equal((await patch('/progress', data, other)).status, 404);
  assert.equal((await patch('/progress', { ...data, sceneId: second.root.id })).status, 404);
  assert.equal((await patch('/progress', { ...data, sceneId: foreign.root.id })).status, 404);
  assert.equal((await patch('/progress', { ...data, positionMs: -1 })).status, 400);
  const answers = await Promise.all([patch('/progress', data), patch('/progress', data)]);
  assert.deepEqual(answers.map(response => response.status).sort(), [200, 409]);
  const progress = { ...data, revision: 1 };
  assert.deepEqual(await answers.find(response => response.status === 200).json(), { progress });
  const stale = await patch('/progress', { sceneId: first.root.id, positionMs: 100, revision: 0 });
  assert.equal((await stale.json()).error.code, 'PROGRESS_CONFLICT');
  assert.deepEqual((await detail(first.sessionId, token)).session.progress, progress);
  assert.equal((await patch('', { archived: true }, other)).status, 404);
  assert.equal((await (await patch('', { archived: true })).json()).session.archived, true);
  assert.deepEqual((await (await request('/sessions', { token })).json()).items.map(item => item.id), [second.sessionId]);
  const archived = await (await request('/sessions?archived=true', { token })).json();
  assert.deepEqual(archived.items.map(item => item.id), [first.sessionId]);
  assert.deepEqual(archived.items[0].progress, progress);
  assert.equal((await (await patch('', { archived: false })).json()).session.archived, false);
  assert.equal(generated, 1);
  assert.equal(await connection.models.GenerationOperation.countDocuments(), 4);
});

test('resending the same POST after discarding its response reuses one saved session', dbOptions, async t => {
  let openings = 0;
  const api = await setup(t, fixtureBranch, { generate() {
    openings++;
    return { scene: { text: 'Thỏ Bông gặp bạn Sóc bị lạc.', choices: ['Gọi Bác Gấu', 'Tìm đường về'] }, model: 'fixture' };
  } });
  const { accessToken: token } = await api.signup('owner');
  const options = { token, key: 'lost-open-response', data: { characterName: 'Thỏ Bông', themeId: 'forest', maxDepth: 3 } };
  const discarded = await api.request('/sessions', options);
  assert.equal(discarded.status, 202);
  await discarded.body.cancel();

  const replay = await api.request('/sessions', options);
  assert.ok([200, 202].includes(replay.status));
  const { sessionId, operationId } = await replay.json();
  const done = await api.poll(operationId, token);
  assert.equal(done.status, 'succeeded');
  const { scenes } = await api.detail(sessionId, token);
  assert.deepEqual(scenes.map(scene => scene.id), [done.result.sceneId]);
  assert.equal(openings, 1);
  assert.equal(await api.connection.models.StorySession.countDocuments(), 1);
  assert.equal(await api.connection.models.GenerationOperation.countDocuments(), 1);
});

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

test('retry claims one attempt, checks ownership and leaves timeout interrupted', dbOptions, async t => {
  let calls = 0;
  const { connection, signup, startStory, choose, poll, request, detail } = await setup(t, async input => {
    calls++;
    if (input.history.at(-1).selectedChoice.includes('suối')) throw new DOMException('Fixture timeout.', 'TimeoutError');
    if (calls === 1) return generateBranch(input, {
      AI_PROVIDER: 'openai-compatible', AI_BASE_URL: 'https://example.test/v1', AI_MODEL: 'fixture', AI_API_KEY: 'fixture',
    }, async () => Response.json({ model: 'branch-fixture', usage: { total_tokens: 31 },
      choices: [{ message: { content: 'invalid JSON' } }] }));
    if (calls === 2) throw new Error('Fixture provider failure.');
    return fixtureBranch(input);
  });
  const { accessToken: token } = await signup('owner');
  const { accessToken: other } = await signup('other');
  const { sessionId, root } = await startStory(token);
  const open = await choose(sessionId, root, root.choices[0].id, { token, key: 'first' });
  const { operationId } = await open.json();
  const retry = (key, attempt, auth = token, id = operationId) => request(`/operations/${id}/retry`, {
    key, data: { attempt }, token: auth,
  });
  const failed = await poll(operationId, token);
  assert.equal(failed.error.retryable, true);
  assert.equal((await retry('foreign', 1, other)).status, 404);
  assert.equal((await retry('stale', 2)).status, 409);
  const replies = await Promise.all([retry('first-retry', 1), retry('first-retry', 1), retry('other-key', 1)]);
  const accepted = replies.filter(response => response.ok);
  assert.ok(accepted.length >= 1);
  for (const response of accepted) assert.equal((await response.json()).operationId, operationId);
  const attemptTwo = await poll(operationId, token);
  assert.equal(attemptTwo.attempt, 2);
  assert.equal(attemptTwo.status, 'failed');
  const replay = await retry('first-retry', 1);
  if (replies[2].status === 409) assert.equal(replay.status, 200);
  const winningKey = replies[2].ok ? 'other-key' : 'first-retry';
  const conflict = await retry(winningKey, 2);
  assert.equal((await conflict.json()).error.code, 'IDEMPOTENCY_CONFLICT');
  assert.equal((await retry('second-retry', 2)).status, 202);
  const done = await poll(operationId, token);
  assert.equal(done.attempt, 3);
  assert.equal(done.status, 'succeeded');
  assert.equal(done.error, null);
  assert.equal((await retry('too-many', 3)).status, 409);
  assert.deepEqual((await detail(sessionId, token)).scenes.map(scene => scene.id), [root.id, done.result.sceneId]);
  const alt = await choose(sessionId, root, root.choices[1].id, { token, key: 'timeout' });
  const { operationId: altId } = await alt.json();
  const timeout = await poll(altId, token);
  assert.equal(timeout.status, 'interrupted');
  assert.equal(timeout.error.retryable, false);
  assert.equal((await retry('unknown-result', 1, token, altId)).status, 409);
  assert.equal(calls, 4);
  assert.equal(await connection.models.GenerationOperation.countDocuments(), 3);
  const usage = connection.models.AiUsage;
  const attempts = await usage.find({ operationId }).sort({ attempt: 1 }).lean();
  assert.deepEqual(attempts.map(row => [row.kind, row.attempt, row.outcome, row.totalTokens]), [
    ['branch', 1, 'rejected', 31], ['branch', 2, 'failed', null], ['branch', 3, 'ok', null],
  ]);
  assert.equal(attempts[0].model, 'branch-fixture');
  const stopped = await usage.findOne({ operationId: altId }).lean();
  assert.equal(stopped.outcome, 'interrupted');
  assert.equal(stopped.totalTokens, null);
});

test('expired story leases reconcile saved text and leave unknown work interrupted without Gemini', dbOptions, async t => {
  let generated = 0;
  const { connection, signup, startStory, poll, detail } = await setup(t, () => { generated++; });
  const { accessToken: token } = await signup('owner');
  const { sessionId, root } = await startStory(token);
  const jobs = connection.models.GenerationOperation;
  const session = await connection.models.StorySession.findById(sessionId);
  const expiry = { status: 'running', leaseUntil: new Date(0), leaseToken: 'expired-fixture' };
  const opening = await jobs.findOneAndUpdate({ sessionId, kind: 'create_session' }, {
    $set: expiry, $unset: { result: 1 },
  });
  const repaired = await poll(opening.id, token);
  assert.equal(repaired.status, 'succeeded');
  assert.equal(repaired.result.sceneId, root.id);
  assert.equal(repaired.attempt, 1);
  const pending = await jobs.create({ ...expiry, ownerId: session.ownerId, sessionId, kind: 'choose_branch',
    step: 'text', parentSceneId: root.id, sourceChoiceId: root.choices[0].id, scopeKey: 'expired',
    idempotencyKey: 'expired', fingerprint: 'fixture' });
  const interrupted = await poll(pending.id, token);
  assert.equal(interrupted.status, 'interrupted');
  assert.equal(interrupted.error.retryable, false);
  assert.deepEqual((await detail(sessionId, token)).scenes, [root]);
  assert.equal(generated, 0);
});

test('question API stores only validated evidence from viewed path and never regenerates on read', dbOptions, async t => {
  const inputs = [];
  const [grounded, missing, nonLocal] = answerCases;
  const groundedAnswer = 'Sóc không đi được vì một cành cây to chắn đường về nhà.';
  const fakeQuoteQuestion = 'Sóc đang làm gì?';
  const copiedQuoteQuestion = 'Điều gì cản Sóc về nhà?';
  let sibling;
  const api = await setup(t, fixtureBranch, { answerQuestion(input) {
    inputs.push(input);
    const root = input.context[0];
    if (input.question === missing.question) return {
      value: { status: 'insufficient_context', answer: null, evidence: [] }, model: 'fixture',
    };
    const evidence = input.question === nonLocal.question
      ? { sceneId: sibling.id, quote: sibling.text }
      : { sceneId: root.sceneId, quote: input.question === fakeQuoteQuestion ? 'Câu trích bịa.' : grounded.quote };
    const answer = input.question === copiedQuoteQuestion ? evidence.quote : groundedAnswer;
    return { value: { status: 'answered', answer, evidence: [evidence] }, model: 'fixture' };
  } });
  const { connection, signup, startStory, follow, request, poll } = api;
  const { accessToken: token } = await signup('owner');
  const { accessToken: other } = await signup('other');
  const { sessionId, root } = await startStory(token);
  const child = await follow(sessionId, root, root.choices[0].id, token, 'first-branch');
  sibling = await follow(sessionId, root, root.choices[1].id, token, 'second-branch');
  const path = `/sessions/${sessionId}/scenes/${child.id}/questions`;
  const ask = (key, question, auth = token, extra = {}) => request(path, { token: auth, key, data: { question, ...extra } });
  assert.equal((await ask('foreign', grounded.question, other)).status, 404);
  assert.equal((await request(path, { token: other })).status, 404);
  assert.equal((await ask('injected-path', grounded.question, token, { context: [] })).status, 400);
  const dup = await Promise.all([ask('grounded', grounded.question), ask('grounded', ' ' + grounded.question + ' ')]);
  assert.ok(dup.every(response => response.ok));
  const [first, second] = await Promise.all(dup.map(response => response.json()));
  assert.equal(first.operationId, second.operationId);
  assert.equal((await ask('grounded', 'Câu khác?')).status, 409);
  const done = await poll(first.operationId, token);
  assert.equal(done.status, 'succeeded');
  assert.equal(done.result.questionId, done.id);
  const readPath = `${path}/${done.result.questionId}`;
  const expected = { id: done.id, sceneId: child.id, question: grounded.question, status: 'answered',
    answer: groundedAnswer, evidence: [{ sceneId: root.id, quote: grounded.quote }], audio: null };
  assert.deepEqual(await (await request(readPath, { token })).json(), { question: expected });
  assert.equal((await request(readPath, { token: other })).status, 404);
  assert.equal((await request(readPath.replace(child.id, sibling.id), { token })).status, 404);
  for (const { id, question } of [missing, nonLocal, { id: 'fake-quote', question: fakeQuoteQuestion },
    { id: 'copied-quote', question: copiedQuoteQuestion }]) {
    const job = await (await ask(id, question)).json();
    const operation = await poll(job.operationId, token);
    assert.equal(operation.status, 'succeeded');
    const saved = await (await request(`${path}/${operation.result.questionId}`, { token })).json();
    assert.deepEqual(saved.question, { id: operation.result.questionId, sceneId: child.id, question,
      status: 'insufficient_context', answer: null, evidence: [], audio: null });
  }
  const replay = await ask('grounded', grounded.question);
  assert.equal(replay.status, 200);
  assert.equal((await replay.json()).operationId, first.operationId);
  const page = await (await request(path + '?limit=4', { token })).json();
  assert.equal(page.items.length, 4);
  const rest = await (await request(path + '?cursor=' + page.nextCursor, { token })).json();
  assert.deepEqual(rest, { items: [expected], nextCursor: null });
  assert.equal(inputs.length, 5);
  for (const { context } of inputs) {
    assert.deepEqual(context, [
      { sceneId: root.id, text: root.text, selectedChoice: root.choices[0].label },
      { sceneId: child.id, text: child.text, selectedChoice: null },
    ]);
  }
  const record = await connection.models.SceneQuestion.findById(done.id);
  assert.equal(record.promptVersion, ANSWER_PROMPT_VERSION);
  assert.equal(record.model, 'fixture');
  const usage = await connection.models.AiUsage.find({ sessionId, kind: 'answer' }).lean();
  assert.equal(usage.length, 5);
  assert.equal(usage.filter(row => row.outcome === 'ok').length, 2);
  assert.equal(usage.filter(row => row.outcome === 'rejected').length, 3);
  assert(usage.every(row => String(row.sceneId) === child.id && row.totalTokens === null));
});

test('live 9Router answers three fixed story questions', {
  skip: !process.env.MONGODB_TEST_URI || process.env.KIDOQUEST_TEST_ANSWER_LIVE !== '1',
  timeout: (answerCases.length + 1) * operationTimeoutMs,
}, async t => {
  const calls = [];
  const api = await setup(t, fixtureBranch, { async answerQuestion(input) {
    const started = performance.now();
    const output = await generateAnswer(input);
    calls.push({ model: output.model, ms: Math.round(performance.now() - started), usage: output.usage });
    return output;
  } });
  const { accessToken: token } = await api.signup('owner');
  const { sessionId, root } = await api.startStory(token);
  const child = await api.follow(sessionId, root, root.choices[0].id, token, 'live-first');
  await api.follow(sessionId, root, root.choices[1].id, token, 'live-sibling');
  const path = `/sessions/${sessionId}/scenes/${child.id}/questions`;
  for (const { id, question, status } of answerCases) {
    const response = await api.request(path, { token, key: id, data: { question } });
    assert.equal(response.status, 202);
    const { operationId } = await response.json();
    const operation = await api.poll(operationId, token, { quiet: true });
    assert.equal(operation.status, 'succeeded', JSON.stringify(operation.error));
    const saved = await (await api.request(`${path}/${operation.result.questionId}`, { token })).json();
    t.diagnostic(JSON.stringify({ caseId: id, ...calls.at(-1), promptVersion: ANSWER_PROMPT_VERSION, ...saved.question }));
    assert.match(calls.at(-1).model, /gemini/i);
    assert.equal(saved.question.status, status);
    if (status === 'answered') {
      assert.match(saved.question.answer, /cành cây/i);
      assert.ok(saved.question.evidence.some(item => item.sceneId === root.id && /cành cây/i.test(item.quote)));
    } else {
      assert.equal(saved.question.answer, null);
      assert.deepEqual(saved.question.evidence, []);
    }
  }
  assert.equal(calls.length, answerCases.length);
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
  assert.equal(operation.error.retryable, true);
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

test('KQ-031 live grounding regressions', {
  skip: process.env.KIDOQUEST_TEST_GROUNDING_LIVE !== '1',
  timeout: groundingRegressions.length * operationTimeoutMs,
}, async t => {
  for (const { id, question, context, status, supported } of groundingRegressions) {
    await t.test(id, async sub => {
      const started = performance.now();
      const output = await generateAnswer({ question, context });
      const saved = validateAnswer(output.value, context);
      sub.diagnostic(JSON.stringify({ caseId: id, question, model: output.model, promptVersion: ANSWER_PROMPT_VERSION,
        ms: Math.round(performance.now() - started), usage: output.usage, rawStatus: output.value?.status, ...saved }));
      assert.match(output.model, /gemini/i);
      assert.equal(output.value?.status, status);
      assert.equal(saved.status, status);
      if (supported) assert.match(saved.answer, supported);
      else assert.deepEqual(saved, { status, answer: null, evidence: [] });
    });
  }
});

for (const [index, { id, characterName, themeId, maxDepth, choiceIndex }] of journeyCases.entries()) {
  test(`KQ-031 live journey ${id}`, {
    skip: !process.env.MONGODB_TEST_URI ||
      !(process.env.KIDOQUEST_TEST_EVALUATION_LIVE === 'full' ||
        (process.env.KIDOQUEST_TEST_EVALUATION_LIVE === 'pilot' && index < 3)),
    timeout: (maxDepth + 4) * operationTimeoutMs,
  }, async t => {
    const calls = [];
    const measure = (step, fn) => async input => {
      const started = performance.now();
      try {
        const output = await fn(input);
        calls.push({ model: output.model, ms: Math.round(performance.now() - started), usage: output.usage });
        return output;
      } catch (error) {
        const status = /^AI request failed \(HTTP (\d{3})\)\.$/.exec(error.message)?.[1];
        t.diagnostic(JSON.stringify({ type: 'error', caseId: id, step, ms: Math.round(performance.now() - started),
          model: process.env.AI_MODEL, error: error.name, ...(status && { httpStatus: Number(status) }) }));
        throw error;
      }
    };
    const api = await setup(t, measure('branch', generateBranch), {
      generate: measure('opening', input => generatePilotOpening(process.env, fetch, input)),
      answerQuestion: measure('answer', generateAnswer),
      speak: () => assert.fail('Content evaluation must not synthesize audio.'),
    });
    const { accessToken: token } = await api.signup('evaluation');
    const started = performance.now();
    const { sessionId, root } = await api.startStory(token, id, maxDepth, { characterName, themeId });
    const storyRows = [];
    const record = async (scene, selectedChoice, onPath) => {
      const saved = await api.connection.models.StoryScene.findById(scene.id).lean();
      const row = { caseId: id, themeId, depth: scene.depth, onPath, selectedChoice, scene, ...calls.at(-1),
        promptVersion: saved.promptVersion };
      storyRows.push(row);
      t.diagnostic(JSON.stringify({ type: 'scene', ...row }));
    };
    await record(root, null, true);
    let current = root;
    for (let depth = 2; depth <= maxDepth; depth++) {
      const choice = current.choices[choiceIndex];
      current = await api.follow(sessionId, current, choice.id, token, `main-${depth}`, { quiet: true });
      await record(current, choice.label, true);
    }
    assert.equal(current.depth, maxDepth);
    assert.equal(current.isEnding, true);
    assert.deepEqual(current.choices, []);
    const other = root.choices[1 - choiceIndex];
    const sibling = await api.follow(sessionId, root, other.id, token, 'sibling', { quiet: true });
    await record(sibling, other.label, false);
    const allowed = new Map(storyRows.filter(row => row.onPath).map(row => [row.scene.id, row.scene.text]));
    const path = `/sessions/${sessionId}/scenes/${current.id}/questions`;
    const results = [];
    for (const item of journeyQuestions(other.label, index)) {
      const response = await api.request(path, { token, key: item.id, data: { question: item.question } });
      assert.equal(response.status, 202);
      const { operationId } = await response.json();
      const operation = await api.poll(operationId, token, { quiet: true });
      assert.equal(operation.status, 'succeeded', JSON.stringify(operation.error));
      const read = await api.request(`${path}/${operation.result.questionId}`, { token });
      assert.equal(read.status, 200);
      const { question } = await read.json();
      const row = { questionId: item.id, expected: item.status, question, ...calls.at(-1) };
      results.push(row);
      t.diagnostic(JSON.stringify({ type: 'question', caseId: id, themeId, promptVersion: ANSWER_PROMPT_VERSION, ...row }));
    }
    const callCount = calls.length;
    assert.equal((await api.request(path, { token })).status, 200);
    assert.equal(calls.length, callCount);
    assert.equal(callCount, maxDepth + 4);
    assert.equal(await api.connection.models.GenerationOperation.countDocuments({ kind: 'create_audio' }), 0);
    const providerRows = await api.connection.models.AiUsage.find({ sessionId }).sort({ _id: 1 }).lean();
    const seenTokens = providerRows.map(row => row.totalTokens).filter(Number.isSafeInteger);
    t.diagnostic(JSON.stringify({ type: 'summary', caseId: id, calls: callCount, ms: Math.round(performance.now() - started),
      usageRows: providerRows.length, tokensReported: seenTokens.length,
      recordedTokens: seenTokens.reduce((total, tokens) => total + tokens, 0) }));
    assert.deepEqual(providerRows.map(row => row.totalTokens ?? null), calls.map(call => call.usage?.total_tokens ?? null));
    for (const call of calls) assert.match(call.model, /gemini/i);
    for (const { question, expected, questionId } of results) {
      assert.equal(question.status, expected, `${id}/${questionId}`);
      if (expected === 'answered') {
        assert.ok(question.evidence.length > 0 && question.evidence.every(({ sceneId, quote }) => allowed.get(sceneId)?.includes(quote)));
      } else {
        assert.equal(question.answer, null);
        assert.deepEqual(question.evidence, []);
      }
    }
  });
}

test('live 9Router continues the selected branch once', {
  skip: !process.env.MONGODB_TEST_URI || process.env.KIDOQUEST_TEST_BRANCH_LIVE !== '1',
  timeout: operationTimeoutMs + 10_000,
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
  assert.equal(saved.promptVersion, BRANCH_PROMPT_VERSION);
  t.diagnostic(`Model: ${saved.model}; end-to-end ${elapsed} ms; choice: ${label}; scene: ${child.text}`);
});
