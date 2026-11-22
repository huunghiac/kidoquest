import { randomUUID } from 'node:crypto';
import express from 'express';
import { generatePilotOpening } from './ai/story.js';
import { synthesize } from './ai/speech.js';

export function createPilotApp({ generate = input => generatePilotOpening(process.env, fetch, input), speak = synthesize } = {}) {
  const app = express();
  app.disable('x-powered-by');
  app.use(express.json({ limit: '4kb' }));
  app.use((_req, res, next) => {
    res.set('Cache-Control', 'no-store');
    next();
  });
  const jobs = new Map();
  const requests = new Map();
  const themes = new Set(['forest', 'fantasy', 'galaxy']);
  let busy = false;

  function fail(res, status, code, message, retryable = false) {
    return res.status(status).json({ error: { code, message, retryable }, requestId: randomUUID() });
  }

  function accepted(res, job) {
    const { id, sessionId, status, step } = job.operation;
    return res.status(status === 'running' || status === 'queued' ? 202 : 200)
      .json({ operationId: id, sessionId, status, step });
  }

  function key(req, res) {
    const value = req.get('Idempotency-Key');
    if (/^[a-zA-Z0-9_-]{1,100}$/.test(value ?? '')) return value;
    fail(res, 400, 'INVALID_INPUT', 'Cần Idempotency-Key hợp lệ.');
    return null;
  }

  async function run(job) {
    busy = true;
    const op = job.operation;
    op.status = 'running';
    op.error = null;
    try {
      if (!job.scene) {
        const { scene } = await generate(job.input);
        job.scene = {
          id: randomUUID(), parentSceneId: null, sourceChoiceId: null, depth: 1,
          text: scene.text, isEnding: false,
          choices: scene.choices.map(label => ({ id: randomUUID(), label })),
          audio: { status: 'pending', url: null, voice: null },
        };
        op.result = { sceneId: job.scene.id };
      }
      op.step = 'tts';
      job.scene.audio.status = 'pending';
      const { audio, voice } = await speak(job.scene.text);
      job.audio = audio;
      job.scene.audio = { status: 'ready', url: '/pilot/sessions/' + op.sessionId + '/audio.mp3', voice };
      op.status = 'succeeded';
    } catch (error) {
      console.error('Pilot', op.id, op.step, error.message);
      op.status = 'failed';
      if (job.scene) job.scene.audio.status = 'failed';
      op.error = {
        code: job.scene ? 'TTS_FAILED' : 'STORY_FAILED',
        message: job.scene ? 'Chưa tạo được giọng đọc.' : 'Chưa tạo được cảnh truyện.',
        retryable: op.attempt < 3,
      };
    } finally {
      busy = false;
    }
  }

  app.post('/pilot/sessions', (req, res) => {
    const requestKey = key(req, res);
    if (!requestKey) return;
    const characterName = typeof req.body?.characterName === 'string'
      ? req.body.characterName.trim().normalize('NFC') : '';
    const themeId = req.body?.themeId;
    if (!characterName || characterName.length > 40 || /[\p{Cc}\p{Cf}]/u.test(characterName) || !themes.has(themeId)) {
      return fail(res, 400, 'INVALID_INPUT', 'Nhập tên nhân vật tối đa 40 ký tự và chọn chủ đề hợp lệ.');
    }
    const input = { characterName, themeId };
    const fingerprint = JSON.stringify(input);
    const prior = requests.get(requestKey);
    if (prior) {
      if (prior.fingerprint !== fingerprint) return fail(res, 409, 'IDEMPOTENCY_CONFLICT', 'Key đã dùng cho dữ liệu khác.');
      return accepted(res, prior.job);
    }
    if (busy) return fail(res, 429, 'PILOT_BUSY', 'Đang xử lý một truyện khác.', true);
    if (jobs.size >= 10) return fail(res, 429, 'PILOT_LIMIT', 'Đã đạt giới hạn 10 phiên thử. Khởi động lại pilot để tiếp tục.');
    const job = {
      input,
      retries: new Map(),
      operation: {
        id: randomUUID(), sessionId: randomUUID(), kind: 'create_session',
        status: 'queued', step: 'text', attempt: 1, result: null, error: null,
      },
    };
    jobs.set(job.operation.sessionId, job);
    requests.set(requestKey, { fingerprint, job });
    accepted(res, job);
    void run(job);
  });

  const findOperation = id => [...jobs.values()].find(job => job.operation.id === id);
  const missing = res => fail(res, 404, 'NOT_FOUND', 'Không tìm thấy dữ liệu thử.');

  app.get('/pilot/operations/:id', (req, res) => {
    const job = findOperation(req.params.id);
    return job ? res.json({ operation: job.operation }) : missing(res);
  });

  app.post('/pilot/operations/:id/retry', (req, res) => {
    const job = findOperation(req.params.id);
    if (!job) return missing(res);
    const requestKey = key(req, res);
    if (!requestKey) return;
    const attempt = req.body?.attempt;
    if (job.retries.has(requestKey)) {
      if (job.retries.get(requestKey) !== attempt) return fail(res, 409, 'IDEMPOTENCY_CONFLICT', 'Key đã dùng cho dữ liệu khác.');
      return accepted(res, job);
    }
    if (job.operation.status !== 'failed' || !job.operation.error?.retryable || job.operation.attempt !== attempt) {
      return fail(res, 409, 'RETRY_UNAVAILABLE', 'Tác vụ không thể thử lại ở trạng thái hiện tại.');
    }
    if (busy) return fail(res, 429, 'PILOT_BUSY', 'Đang xử lý một truyện khác.', true);
    job.retries.set(requestKey, attempt);
    job.operation.attempt++;
    job.operation.status = 'queued';
    job.operation.error = null;
    accepted(res, job);
    void run(job);
  });

  app.get('/pilot/sessions/:id', (req, res) => {
    const job = jobs.get(req.params.id);
    if (!job) return missing(res);
    return res.json({
      session: {
        id: req.params.id, title: 'Chuyến phiêu lưu của ' + job.input.characterName,
        ...job.input, goalId: 'help', maxDepth: 3, rootSceneId: job.scene?.id ?? null,
        progress: job.scene ? { sceneId: job.scene.id, positionMs: 0, revision: 0 } : null,
        archived: false,
      },
      scenes: job.scene ? [job.scene] : [],
    });
  });

  app.get('/pilot/sessions/:id/audio.mp3', (req, res) => {
    const audio = jobs.get(req.params.id)?.audio;
    if (!audio) return missing(res);
    // Serve byte ranges so Android can seek within an MP3.
    const range = req.range(audio.length, { combine: true });
    res.type('audio/mpeg').set('Accept-Ranges', 'bytes');
    if (range === -1) return res.status(416).set('Content-Range', 'bytes */' + audio.length).end();
    if (Array.isArray(range) && range.type === 'bytes' && range.length === 1) {
      const { start, end } = range[0];
      return res.status(206).set('Content-Range', `bytes ${start}-${end}/${audio.length}`)
        .send(audio.subarray(start, end + 1));
    }
    return res.send(audio);
  });

  app.use((_req, res) => missing(res));
  app.use((error, _req, res, next) => {
    if (res.headersSent) return next(error);
    if (error.status === 400 || error.status === 413) {
      return fail(res, error.status, 'INVALID_INPUT', 'JSON không hợp lệ hoặc vượt giới hạn.');
    }
    return fail(res, 500, 'INTERNAL_ERROR', 'Máy chủ thử gặp lỗi.');
  });
  return app;
}