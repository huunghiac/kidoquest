import assert from 'node:assert/strict';
import { once } from 'node:events';
import { randomUUID } from 'node:crypto';
import { setTimeout as delay } from 'node:timers/promises';
import test from 'node:test';
import mongoose from 'mongoose';
import { createApp } from '../src/app.js';
import { createAuth } from '../src/auth.js';
import { AI_TIMEOUT_MS } from '../src/ai/story.js';
import { createOpeningApi } from '../src/opening-api.js';
import { summarizeUsage, usageProjection, usageReportOptions } from '../src/usage-report.js';

const operationTimeoutMs = AI_TIMEOUT_MS + 10_000;

test('opening API claims a repeated request once and persists a private first scene',
  { skip: !process.env.MONGODB_TEST_URI, timeout: operationTimeoutMs + 10_000 }, async () => {
    const connection = mongoose.createConnection(process.env.MONGODB_TEST_URI, {
      dbName: 'kidoquest_opening_test_' + randomUUID().replaceAll('-', ''),
      serverSelectionTimeoutMS: 5000,
    });
    let server;
    let calls = 0;
    const auth = createAuth(connection);
    const opening = createOpeningApi(connection, auth.requireAuth, process.env.KIDOQUEST_TEST_LIVE === '1' ? undefined : async () => {
      calls++;
      await delay(50);
      return { scene: { text: 'Thỏ gặp Sóc.', choices: ['Đi tiếp', 'Hỏi bạn'] }, model: 'fixture',
        usage: { prompt_tokens: 8, completion_tokens: 2, total_tokens: 10 }, latencyMs: 50 };
    }, undefined, { autoAudio: false });
    try {
      await connection.asPromise();
      await Promise.all([auth.initialize(), opening.initialize()]);
      opening.start();
      server = createApp(async () => true, auth, opening).listen(0, '127.0.0.1');
      await once(server, 'listening');
      const base = 'http://127.0.0.1:' + server.address().port + '/api/v1';
      function request(path, options = {}) {
        const { token, data, key } = options;
        return fetch(base + path, {
          method: data ? 'POST' : 'GET',
          headers: { ...(token && { Authorization: 'Bearer ' + token }),
            ...(key && { 'Idempotency-Key': key }), ...(data && { 'Content-Type': 'application/json' }) },
          body: data ? JSON.stringify(data) : undefined,
        });
      }
      async function signup(name) {
        const response = await request('/auth/signup', { data: { email: name + '@example.com', password: 'test-password' } });
        assert.equal(response.status, 201);
        return (await response.json()).accessToken;
      }
      const token = await signup('owner');
      const stranger = await signup('stranger');
      const data = { characterName: 'Bông', themeId: 'forest' };
      assert.equal((await request('/sessions', { data, key: 'one' })).status, 401);
      assert.equal((await request('/sessions', { token, data: { ...data, themeId: 'ocean' }, key: 'one' })).status, 400);
      const replies = await Promise.all([1, 2].map(() => request('/sessions', { token, data, key: 'one' })));
      assert(replies.every(response => response.status === 202));
      const [first, duplicate] = await Promise.all(replies.map(response => response.json()));
      assert.equal(first.sessionId, duplicate.sessionId);
      assert.equal(first.operationId, duplicate.operationId);
      assert.equal((await request('/sessions', { token, data: { ...data, themeId: 'galaxy' }, key: 'one' })).status, 409);
      const job = '/operations/' + first.operationId;
      const path = '/sessions/' + first.sessionId;
      let operation;
      const deadline = Date.now() + operationTimeoutMs;
      while (Date.now() < deadline) {
        ({ operation } = await (await request(job, { token })).json());
        if (['succeeded', 'failed', 'interrupted'].includes(operation.status)) break;
        await delay(200);
      }
      assert.equal(operation?.status, 'succeeded', JSON.stringify(operation?.error));
      const result = await (await request(path, { token })).json();
      assert.equal(result.session.rootSceneId, operation.result.sceneId);
      assert.equal(result.session.progress.sceneId, operation.result.sceneId);
      assert.equal(result.session.maxDepth, 3);
      assert(result.scenes[0].text);
      assert.equal(result.scenes[0].choices.length, 2);
      assert.equal(result.scenes[0].audio.status, 'pending');
      assert.equal((await request(path, { token: stranger })).status, 404);
      assert.equal((await request(job, { token: stranger })).status, 404);
      assert.equal((await request('/sessions', { token, data, key: 'one' })).status, 200);
      assert.equal(await connection.models.StorySession.countDocuments(), 1);
      assert.equal(await connection.models.StoryScene.countDocuments(), 1);
      assert.equal(await connection.models.GenerationOperation.countDocuments(), 1);
      if (process.env.KIDOQUEST_TEST_LIVE !== '1') {
        assert.equal(calls, 1);
        const usage = await connection.models.AiUsage.find().lean();
        assert.equal(usage.length, 1);
        const [row] = usage;
        assert.equal(String(row.sessionId), first.sessionId);
        assert.equal(String(row.operationId), first.operationId);
        assert.equal(row.kind, 'opening');
        assert.equal(row.provider, 'ai');
        assert.equal(row.outcome, 'ok');
        assert.equal(row.model, 'fixture');
        assert.deepEqual([row.promptTokens, row.completionTokens, row.totalTokens, row.latencyMs], [8, 2, 10, 50]);
        assert(!Object.hasOwn(row, 'text') && !Object.hasOwn(row, 'usage'));
        assert(!Object.hasOwn(result.scenes[0], 'usage'));

        const { filter } = usageReportOptions(['--session', first.sessionId, '--since', row.createdAt.toISOString()]);
        const rows = await summarizeUsage(connection.models.AiUsage.find(filter).select(usageProjection).lean().cursor());
        assert.equal(rows.length, 1);
        assert.deepEqual([rows[0].kind, rows[0].requests, rows[0].totalTokens, rows[0].p95Ms], ['opening', 1, 10, 50]);
      }
    } finally {
      await opening.stop();
      if (server) await new Promise(resolve => server.close(resolve));
      if (connection.readyState === 1) await connection.dropDatabase();
      await connection.close();
    }
  });