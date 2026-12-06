import { parseArgs } from 'node:util';

export const usageProjection = 'kind model outcome promptTokens completionTokens totalTokens characters latencyMs -_id';

export function usageReportOptions(args) {
  const { values } = parseArgs({ args, options: {
    since: { type: 'string' }, session: { type: 'string' }, json: { type: 'boolean' },
  } });
  const filter = {};
  if (values.since !== undefined) {
    const since = new Date(values.since);
    if (!/^\d{4}-\d{2}-\d{2}(?:T\d{2}:\d{2}:\d{2}(?:\.\d{3})?(?:Z|[+-]\d{2}:\d{2}))?$/.test(values.since) ||
        !Number.isFinite(since.getTime()) || new Date(values.since.slice(0, 10)).toISOString().slice(0, 10) !== values.since.slice(0, 10)) {
      throw new Error('--since must be an ISO date (YYYY-MM-DD) or timestamp with timezone.');
    }
    filter.createdAt = { $gte: since };
  }
  if (values.session !== undefined) {
    if (!/^[a-f0-9]{24}$/i.test(values.session)) throw new Error('--session must be a MongoDB ObjectId.');
    filter.sessionId = values.session;
  }
  return { filter, json: values.json ?? false };
}

const counters = ['promptTokens', 'completionTokens', 'totalTokens', 'characters'];
const isCount = value => Number.isSafeInteger(value) && value >= 0;
const nearestRank = (sorted, quantile) => sorted[Math.ceil(sorted.length * quantile) - 1] ?? null;

export async function summarizeUsage(records) {
  const groups = new Map();
  for await (const record of records) {
    const { kind, model = null, outcome } = record;
    const key = JSON.stringify([kind, model]);
    if (!groups.has(key)) groups.set(key, {
      kind, model, requests: 0, ok: 0, rejected: 0, failed: 0, interrupted: 0,
      promptTokens: null, completionTokens: null, totalTokens: null, characters: null,
      missingTotalTokens: 0, latencies: [],
    });
    const group = groups.get(key);
    group.requests++;
    group[outcome]++;
    for (const field of counters) {
      if (isCount(record[field])) group[field] = (group[field] ?? 0) + record[field];
    }
    if (kind !== 'tts' && !isCount(record.totalTokens)) group.missingTotalTokens++;
    if (isCount(record.latencyMs)) group.latencies.push(record.latencyMs);
  }
  return [...groups.values()].sort((a, b) => a.kind.localeCompare(b.kind) ||
    (a.model ?? '').localeCompare(b.model ?? '')).map(({ latencies, ...group }) => {
    latencies.sort((a, b) => a - b);
    return { ...group, p50Ms: nearestRank(latencies, 0.5), p95Ms: nearestRank(latencies, 0.95) };
  });
}

function markdownCell(value) {
  return String(value ?? '—').replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
    .replaceAll('|', '&#124;').replace(/[\\`*_\[\]~]/g, '\\$&');
}

export function usageMarkdown(rows) {
  if (!rows.length) return 'Không có dữ liệu usage cho bộ lọc này.';
  const headers = ['Tác vụ', 'Model/giọng', 'Request', 'OK', 'Bị loại', 'Lỗi', 'Gián đoạn',
    'Token vào', 'Token ra', 'Tổng token đã biết', 'Lượt AI thiếu tổng token', 'Ký tự TTS', 'p50 (ms)', 'p95 (ms)'];
  const line = cells => `| ${cells.map(markdownCell).join(' | ')} |`;
  return [line(headers), line(headers.map(() => '---')), ...rows.map(row => line([
    row.kind, row.model, row.requests, row.ok, row.rejected, row.failed, row.interrupted,
    row.promptTokens, row.completionTokens, row.totalTokens, row.kind === 'tts' ? null : row.missingTotalTokens,
    row.characters, row.p50Ms, row.p95Ms,
  ]))].join('\n');
}
