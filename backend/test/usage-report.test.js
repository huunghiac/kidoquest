import assert from 'node:assert/strict';
import test from 'node:test';
import { ProviderConfigurationError, trackUsage } from '../src/ai-usage.js';
import { summarizeUsage, usageMarkdown, usageReportOptions } from '../src/usage-report.js';

test('usage report groups attempts, preserves zero and missing tokens, and uses nearest-rank latency', async () => {
  const base = { kind: 'answer', model: 'gemini|test' };
  const rows = await summarizeUsage([
    { ...base, outcome: 'ok', promptTokens: 9, completionTokens: 3, totalTokens: 12, latencyMs: 20 },
    { ...base, outcome: 'rejected', promptTokens: 0, completionTokens: 0, totalTokens: 0, latencyMs: 10 },
    { ...base, outcome: 'interrupted', totalTokens: null, latencyMs: 40 },
    { kind: 'branch', model: null, outcome: 'failed', totalTokens: null, latencyMs: 0 },
    { kind: 'tts', model: 'voice', outcome: 'ok', characters: 34, latencyMs: 12 },
  ]);
  assert.deepEqual(rows, [
    { ...base, requests: 3, ok: 1, rejected: 1, failed: 0, interrupted: 1,
      promptTokens: 9, completionTokens: 3, totalTokens: 12, characters: null, missingTotalTokens: 1, p50Ms: 20, p95Ms: 40 },
    { kind: 'branch', model: null, requests: 1, ok: 0, rejected: 0, failed: 1, interrupted: 0,
      promptTokens: null, completionTokens: null, totalTokens: null, characters: null, missingTotalTokens: 1, p50Ms: 0, p95Ms: 0 },
    { kind: 'tts', model: 'voice', requests: 1, ok: 1, rejected: 0, failed: 0, interrupted: 0,
      promptTokens: null, completionTokens: null, totalTokens: null, characters: 34, missingTotalTokens: 0, p50Ms: 12, p95Ms: 12 },
  ]);
  assert.match(usageMarkdown(rows), /\| answer \| gemini&#124;test \| 3 \|/);
  assert.deepEqual(await summarizeUsage([]), []);
  assert.match(usageMarkdown([]), /Không có dữ liệu/);
});

test('usage report accepts only supported filters and explicit dates', () => {
  const sessionId = '1234567890abcdef12345678';
  assert.deepEqual(usageReportOptions(['--since', '2026-12-01', '--session', sessionId, '--json']), {
    filter: { sessionId, createdAt: { $gte: new Date('2026-12-01T00:00:00.000Z') } }, json: true,
  });
  assert.equal(usageReportOptions(['--since=2026-12-01T08:00:00+07:00']).filter.createdAt.$gte.toISOString(),
    '2026-12-01T01:00:00.000Z');
  for (const args of [['--since=2026-02-29'], ['--since=yesterday'], ['--since=2026-12-01T08:00:00'],
    ['--session=no'], ['--since'], ['--cost'], ['positional']]) assert.throws(() => usageReportOptions(args));
});

test('telemetry rejects invalid counts, skips preflight failures, and never fails provider result on insert error', async t => {
  const job = { _id: 'op', ownerId: 'owner', sessionId: 'session', attempt: 1 };
  const fields = { kind: 'opening' };
  const output = { model: ' provider\n ', usage: { prompt_tokens: -1, completion_tokens: 0, total_tokens: '0' }, scene: 'fixture' };
  let writes = 0;
  const model = { async insertMany([record], options) {
    writes++;
    assert.equal(options.timeoutMS, 1000);
    assert.equal(record.model, 'provider');
    assert.deepEqual([record.promptTokens, record.completionTokens, record.totalTokens], [null, 0, null]);
    assert.equal(record.outcome, 'ok');
    assert(!Object.hasOwn(record, 'scene'));
  } };
  const validate = value => ({ result: value.scene });
  const error = new ProviderConfigurationError('Missing configuration');
  await assert.rejects(trackUsage(model, job, fields, () => { throw error; }, validate), value => value === error);
  assert.equal(writes, 0);
  const warning = t.mock.method(console, 'error', () => {});
  assert.equal((await trackUsage(model, job, fields, () => output, validate)).result, 'fixture');
  assert.equal(warning.mock.callCount(), 0);
  assert.equal(writes, 1);
  assert.equal((await trackUsage({ async insertMany() { throw new Error('private URI'); } },
    job, fields, () => output, validate)).result, 'fixture');
  assert.deepEqual(warning.mock.calls.map(call => call.arguments), [['Record provider usage:', 'Error']]);
});
