import { createHash, randomUUID } from 'node:crypto';
import express from 'express';
import mongoose from 'mongoose';
import { createStoryModels } from './story-models.js';
import { createOnce } from './generation-operations.js';
import { branchKind, createStoryWorker, limitError, maxAttempts, openingKind, sceneLimit } from './story-worker.js';
import { pageQuery, pageResult } from './pagination.js';
import { speechVoice, synthesize } from './ai/speech.js';
import { audioExtension, createSceneMedia, textHash } from './scene-media.js';
import { answerAudioKind, audioKind, createSceneAudio, maxAudioAttempts } from './scene-audio.js';
import { generateAnswer } from './ai/answer.js';
import { createSceneQuestions, questionKind, questionResponse } from './scene-questions.js';
import { generateBranch, generatePilotOpening } from './ai/story.js';
import { getStoryTemplate } from './story-templates.js';
import { getStoryIdea } from './story-ideas.js';

const themes = new Set(['forest', 'fantasy', 'galaxy']);
const goals = new Set(['help', 'sharing', 'honesty', 'ask_help']);
const leaseMs = 120_000;
const pendingStatuses = ['queued', 'running'];
const canRetry = job => ['failed', 'interrupted'].includes(job.status) && job.error?.retryable === true;

function sceneResponse({ id, parentSceneId, sourceChoiceId, depth, text, isEnding, choices, audio }) {
  const { status, url, voice, bytes, operationId } = audio;
  return { id, parentSceneId, sourceChoiceId, depth, text, isEnding, choices,
    audio: { status, url, voice, bytes: bytes ?? null, operationId: operationId ?? null } };
}

function sessionResponse({ id, title, characterName, themeId, goalId, customTheme, customGoal, storyIdeaId, maxDepth, rootSceneId, progress, archived }) {
  return { id, title, characterName, themeId, goalId, customTheme: customTheme ?? null,
    customGoal: customGoal ?? null, storyIdeaId: storyIdeaId ?? null, maxDepth, rootSceneId, progress, archived };
}

function hasFields(req, ...fields) {
  const data = req.body;
  return req.is('application/json') && data && !Array.isArray(data) &&
    Object.keys(data).length === fields.length && fields.every(field => Object.hasOwn(data, field));
}

function hasBody(req) {
  return Boolean(req.get('Transfer-Encoding')) || Number(req.get('Content-Length')) > 0;
}

function isIdempotencyKey(key) {
  return /^[a-zA-Z0-9_-]{1,100}$/.test(key ?? '');
}

function normalizeCustomSetting(value) {
  if (typeof value !== 'string') return null;
  const normalized = value.trim().normalize('NFC');
  return normalized.length >= 2 && normalized.length <= 100 && !/[\p{Cc}\p{Cf}]/u.test(normalized)
    ? normalized : null;
}

export function createOpeningApi(connection, requireAuth,
  generate = input => generatePilotOpening(process.env, fetch, input), generateNext = generateBranch,
  { speak = synthesize, voice = speechVoice(), media = createSceneMedia(), autoAudio = true, answerQuestion = generateAnswer } = {}) {
  const models = createStoryModels(connection);
  const { StorySession, StoryScene, GenerationOperation, SceneQuestion } = models;
  const sceneAudio = createSceneAudio(models, { speak, voice, media });
  const answerAudio = createSceneAudio(models, { speak, voice, media, answer: true });
  const sceneQuestions = createSceneQuestions(models, answerQuestion, maxAttempts,
    autoAudio ? question => answerAudio.enqueue(question, 1, '@auto') : null);
  const storyWorker = createStoryWorker(models, { generate, generateNext, sceneAudio, autoAudio });
  const router = express.Router();
  let timer;
  let initialized = false;
  let active;

  function start() {
    timer = setInterval(wake, 1000);
    timer.unref();
    wake();
  }

  async function initialize() {
    await Promise.all(Object.values(models).map(model => model.createIndexes()));
    initialized = true;
  }

  function wake() {
    if (active || !initialized || connection.readyState !== 1) return;
    active = work().catch(error => console.error('Opening worker:', error.name))
      .finally(() => { active = undefined; });
  }

  async function stop() {
    clearInterval(timer);
    await active;
  }

  async function work() {
    const now = new Date();
    await sceneAudio.expire(now);
    await answerAudio.expire(now);
    await sceneQuestions.expire(now);
    await storyWorker.expire(now);
    const leaseToken = randomUUID();
    const job = await GenerationOperation.findOneAndUpdate({ status: 'queued' }, {
      $set: { status: 'running', leaseToken, leaseUntil: new Date(Date.now() + leaseMs) },
    }, { sort: { _id: 1 }, new: true }).lean();
    if (!job) return;

    const claim = { _id: job._id, leaseToken, status: 'running' };
    if (job.kind === audioKind) await sceneAudio.work(job, claim);
    else if (job.kind === answerAudioKind) await answerAudio.work(job, claim);
    else if (job.kind === questionKind) await sceneQuestions.work(job, claim);
    else if (job.kind === branchKind) await storyWorker.workBranch(job, claim);
    else await storyWorker.workOpening(job, claim);
  }

  async function operationState(job) {
    const audioJob = job.audioOperationId && await GenerationOperation.findOne({
      _id: job.audioOperationId, ownerId: job.ownerId, sessionId: job.sessionId, kind: audioKind,
    });
    const { status, step, error } = audioJob ?? job;
    return { status: audioJob && status === 'queued' ? 'running' : status, step, error };
  }

  async function sendOperation(res, job) {
    const { status, step } = await operationState(job);
    return res.status(pendingStatuses.includes(status) ? 202 : 200).json({
      sessionId: job.sessionId, operationId: job.id, status, step,
    });
  }

  function fail(req, res, status, code, message, retryable = false) {
    return res.status(status).json({ error: { code, message, retryable }, requestId: req.requestId });
  }
  function missing(req, res) {
    return fail(req, res, 404, 'NOT_FOUND', 'Không tìm thấy dữ liệu.');
  }
  function invalid(req, res) {
    return fail(req, res, 400, 'INVALID_INPUT', 'Tên nhân vật, chủ đề, cấu hình hoặc key không hợp lệ.');
  }

  router.use((req, res, next) => {
    res.set('Cache-Control', 'no-store');
    if (!initialized) return fail(req, res, 503, 'STORY_UNAVAILABLE', 'API truyện chưa sẵn sàng.', true);
    next();
  });
  router.use(requireAuth);
  router.use(express.json({ limit: '4kb' }));

  router.post('/sessions', async (req, res) => {
    const ownerId = req.auth.ownerId;
    const raw = req.body;
    const storyTemplateId = raw?.storyTemplateId;
    const storyTemplate = storyTemplateId === undefined ? null : getStoryTemplate(storyTemplateId);
    const storyIdeaId = raw?.storyIdeaId;
    const storyIdea = storyIdeaId === undefined ? null : getStoryIdea(storyIdeaId);
    const characterName = typeof raw?.characterName === 'string' ? raw.characterName.trim().normalize('NFC') : '';
    const themeId = raw?.themeId;
    const goalId = raw?.goalId === undefined ? 'help' : raw.goalId;
    const customTheme = raw?.customTheme === undefined ? null : normalizeCustomSetting(raw.customTheme);
    const customGoal = raw?.customGoal === undefined ? null : normalizeCustomSetting(raw.customGoal);
    const maxDepth = raw?.maxDepth === undefined ? 3 : raw.maxDepth;
    const idempotencyKey = req.get('Idempotency-Key');
    if (!characterName || characterName.length > 40 || /[\p{Cc}\p{Cf}]/u.test(characterName) ||
        !themes.has(themeId) || !goals.has(goalId) || ![3, 5].includes(maxDepth) ||
        (storyTemplateId !== undefined && (!storyTemplate || characterName !== storyTemplate.characterName ||
          themeId !== storyTemplate.themeId || goalId !== storyTemplate.goalId)) ||
        (raw?.customTheme !== undefined && !customTheme) || (raw?.customGoal !== undefined && !customGoal) ||
        (storyIdeaId !== undefined && !storyIdea) ||
        (storyTemplate && (customTheme || customGoal || storyIdea)) ||
        (storyIdea && (themeId !== storyIdea.themeId || goalId !== storyIdea.goalId)) ||
        !isIdempotencyKey(idempotencyKey)) return invalid(req, res);
    const openingInput = {
      characterName, themeId, goalId, maxDepth,
      ...(storyTemplate && { storyTemplateId: storyTemplate.id }),
      ...(customTheme && { customTheme }), ...(customGoal && { customGoal }),
      ...(storyIdea && { storyIdeaId: storyIdea.id }),
    };
    const fingerprint = createHash('sha256').update(JSON.stringify(openingInput)).digest('hex');
    const selector = { ownerId, scopeKey: 'sessions', idempotencyKey };

    const job = await createOnce(GenerationOperation, selector, {
      fingerprint, openingInput, sessionId: new mongoose.Types.ObjectId(), kind: openingKind, step: 'text',
    });

    if (job.fingerprint !== fingerprint) {
      return fail(req, res, 409, 'IDEMPOTENCY_CONFLICT', 'Key đã dùng cho dữ liệu khác.');
    }
    await sendOperation(res, job);
    wake();
  });

  router.post('/sessions/:sessionId/scenes/:sceneId/choices/:choiceId', async (req, res) => {
    const { sessionId, sceneId, choiceId } = req.params;
    if (![sessionId, sceneId].every(id => mongoose.isObjectIdOrHexString(id))) return missing(req, res);
    const idempotencyKey = req.get('Idempotency-Key');
    if (!isIdempotencyKey(idempotencyKey) || (hasBody(req) && !req.is('application/json')) ||
        (req.body !== undefined && (!req.body || Array.isArray(req.body) || Object.keys(req.body).length))) {
      return fail(req, res, 400, 'INVALID_INPUT', 'Chỉ gửi đường dẫn lựa chọn và key hợp lệ.');
    }
    const ownerId = req.auth.ownerId;
    const owned = { ownerId, sessionId };
    const [session, parent] = await Promise.all([
      StorySession.findOne({ ownerId, _id: sessionId }),
      StoryScene.findOne({ ...owned, _id: sceneId }),
    ]);
    if (!session || !parent) return missing(req, res);
    if (parent.isEnding || parent.depth >= session.maxDepth) {
      return fail(req, res, 409, 'SCENE_ENDED', 'Cảnh kết thúc không có lựa chọn.');
    }
    if (!parent.choices.some(choice => choice.id === choiceId)) return missing(req, res);

    const edge = { ...owned, parentSceneId: parent._id, sourceChoiceId: choiceId };
    const branchJob = { ...edge, kind: branchKind };
    const previous = await GenerationOperation.findOne(branchJob);
    const scene = await StoryScene.findOne(edge);
    if (scene) return res.json({ scene: sceneResponse(scene) });
    if (previous) return sendOperation(res, previous);
    if (await StoryScene.countDocuments(owned) >= sceneLimit) {
      return fail(req, res, 409, limitError.code, limitError.message);
    }

    // Fail fast on a busy session; unique partial index closes races across processes.
    const scopeKey = `branch:${session.id}:${parent.id}:${choiceId}`;
    const fingerprint = createHash('sha256').update(scopeKey).digest('hex');
    const busy = () => fail(req, res, 409, 'SESSION_GENERATION_BUSY', 'Phiên đang sinh cảnh khác.', true);
    let job;
    try {
      job = await GenerationOperation.create({ ...branchJob, scopeKey, idempotencyKey, fingerprint, step: 'text' });
    } catch (error) {
      if (error.code !== 11000) throw error;
      const saved = await StoryScene.findOne(edge);
      if (saved) return res.json({ scene: sceneResponse(saved) });
      job = await GenerationOperation.findOne(branchJob);
      if (!job) return busy();
    }
    await sendOperation(res, job);
    wake();
  });

  async function ownedScene(req) {
    const { sessionId, sceneId } = req.params;
    if (![sessionId, sceneId].every(id => mongoose.isObjectIdOrHexString(id))) return null;
    return StoryScene.findOne({ _id: sceneId, sessionId, ownerId: req.auth.ownerId });
  }

  const questionPath = '/sessions/:sessionId/scenes/:sceneId/questions';
  router.post(questionPath, async (req, res) => {
    const idempotencyKey = req.get('Idempotency-Key');
    const question = typeof req.body?.question === 'string' ? req.body.question.trim().normalize('NFC') : '';
    if (!hasFields(req, 'question') || !isIdempotencyKey(idempotencyKey) ||
        !question || question.length > 300 || /[\p{Cc}\p{Cf}]/u.test(question)) {
      return fail(req, res, 400, 'INVALID_INPUT', 'Cần câu hỏi tối đa 300 ký tự và key hợp lệ.');
    }
    const scene = await ownedScene(req);
    if (!scene) return missing(req, res);
    const selector = { ownerId: scene.ownerId, scopeKey: `question:${scene.sessionId}:${scene.id}`, idempotencyKey };
    const fingerprint = createHash('sha256').update(question).digest('hex');
    const job = await createOnce(GenerationOperation, selector, {
      sessionId: scene.sessionId, fingerprint, kind: questionKind, step: 'answer',
      questionInput: { sceneId: scene._id, question },
    });

    if (job.fingerprint !== fingerprint) {
      return fail(req, res, 409, 'IDEMPOTENCY_CONFLICT', 'Key đã dùng cho dữ liệu khác.');
    }
    await sendOperation(res, job);
    wake();
  });

  router.get(questionPath, async (req, res) => {
    const page = pageQuery(req.query, 'createdAt');
    if (!page) return fail(req, res, 400, 'INVALID_INPUT', 'Bộ lọc lịch sử không hợp lệ.');
    const scene = await ownedScene(req);
    if (!scene) return missing(req, res);
    const rows = await SceneQuestion.find({ ownerId: scene.ownerId, sessionId: scene.sessionId, sceneId: scene._id,
      ...page.filter }).sort(page.sort).limit(page.limit + 1);
    res.json(pageResult(rows, page.limit, 'createdAt', questionResponse));
  });

  async function ownedQuestion(req) {
    const { questionId, sessionId, sceneId } = req.params;
    if (![questionId, sessionId, sceneId].every(id => mongoose.isObjectIdOrHexString(id))) return null;
    return SceneQuestion.findOne({ _id: questionId, ownerId: req.auth.ownerId, sessionId, sceneId });
  }

  router.get(questionPath + '/:questionId', async (req, res) => {
    const saved = await ownedQuestion(req);
    if (!saved) return missing(req, res);
    res.json({ question: questionResponse(saved) });
  });

  const enqueueAudio = (load, worker, readyResponse) => async (req, res) => {
    const key = req.get('Idempotency-Key');
    const attempt = req.body?.attempt ?? 0;
    if (!isIdempotencyKey(key) || (hasBody(req) && !req.is('application/json')) ||
        (req.body !== undefined && (Array.isArray(req.body) || Object.keys(req.body).some(field => field !== 'attempt'))) ||
        (req.body?.attempt !== undefined && (!Number.isInteger(req.body.attempt) || attempt < 1 || attempt >= maxAudioAttempts))) {
      return fail(req, res, 400, 'INVALID_INPUT', 'Cần key hợp lệ và attempt hiện tại khi thử lại audio.');
    }
    const scene = await load(req);
    if (!scene) return missing(req, res);

    const prior = await worker.replay(scene, key);
    if (prior && prior.fingerprint !== String(attempt)) {
      return fail(req, res, 409, 'IDEMPOTENCY_CONFLICT', 'Key đã dùng cho dữ liệu khác.');
    }
    if (scene.audio?.status === 'ready') return res.json(readyResponse(scene));
    if (prior) return sendOperation(res, prior);
    // A request can only queue the next slot once, even with a different key.
    const existing = await worker.atAttempt(scene, attempt + 1);
    if (existing) return sendOperation(res, existing);
    const previous = await worker.latest(scene);
    if (previous?.audioAttempt === attempt + 1) return sendOperation(res, previous);
    if (attempt !== (previous?.audioAttempt ?? 0) ||
        (previous && (!['failed', 'interrupted'].includes(previous.status) || !previous.error?.retryable))) {
      return fail(req, res, 409, 'AUDIO_RETRY_UNAVAILABLE', 'Không thể tạo lại audio với số lần chạy này.');
    }
    const job = await worker.enqueue(scene, attempt + 1, key, previous);
    if (job.fingerprint !== String(attempt)) {
      return fail(req, res, 409, 'IDEMPOTENCY_CONFLICT', 'Key đã dùng cho dữ liệu khác.');
    }
    await sendOperation(res, job);
    wake();
  };

  const sceneAudioPath = '/sessions/:sessionId/scenes/:sceneId/audio';
  const answerAudioPath = questionPath + '/:questionId/audio';
  async function ownedAnswer(req) {
    const question = await ownedQuestion(req);
    return question?.status === 'answered' ? question : null;
  }
  router.post(sceneAudioPath, enqueueAudio(ownedScene, sceneAudio, scene => ({ scene: sceneResponse(scene) })));
  router.post(answerAudioPath, enqueueAudio(ownedAnswer, answerAudio, question => ({ question: questionResponse(question) })));

  const streamAudio = (load, content, mediaId) => async (req, res, next) => {
    if (req.params.extension !== audioExtension()) return missing(req, res);
    const item = await load(req);
    if (item?.audio?.status !== 'ready' || !item.audio.voice ||
        item.audio.contentHash !== textHash(content(item))) return missing(req, res);
    const file = media.file(mediaId(item), item.audio.contentHash, item.audio.voice);
    res.type(req.params.extension === 'wav' ? 'audio/wav' : 'audio/mpeg')
      .set({ 'X-Content-Type-Options': 'nosniff', 'Cache-Control': 'private, no-store' });
    // sendFile handles HEAD, byte ranges, and streaming without buffering the audio.
    res.sendFile(file, error => {
      if (!error || res.destroyed) return;
      if (res.headersSent) return next(error);
      res.removeHeader('Content-Type');
      if (error.status === 404) return missing(req, res);
      if (error.status === 416) return res.status(416).end();
      next(error);
    });
  };
  router.get(sceneAudioPath + '.:extension', streamAudio(ownedScene, scene => scene.text, scene => scene.id));
  router.get(answerAudioPath + '.:extension', streamAudio(ownedAnswer, question => question.answer, question => `answer-${question.id}`));

  router.post('/operations/:id/retry', async (req, res) => {
    if (!mongoose.isObjectIdOrHexString(req.params.id)) return missing(req, res);
    const idempotencyKey = req.get('Idempotency-Key');
    const { attempt } = req.body ?? {};
    if (!hasFields(req, 'attempt') || !isIdempotencyKey(idempotencyKey) || ![1, 2, 3].includes(attempt)) {
      return fail(req, res, 400, 'INVALID_INPUT', 'Cần key hợp lệ và attempt hiện tại.');
    }
    const owner = { _id: req.params.id, ownerId: req.auth.ownerId };
    const job = await GenerationOperation.findOne(owner);
    if (!job) return missing(req, res);
    const conflict = () => fail(req, res, 409, 'IDEMPOTENCY_CONFLICT', 'Key đã dùng cho dữ liệu khác.');
    const unavailable = () => fail(req, res, 409, 'OPERATION_RETRY_UNAVAILABLE', 'Không thể thử lại tác vụ với lần chạy này.');

    if (job.kind === audioKind || job.kind === answerAudioKind) {
      const isAnswer = job.kind === answerAudioKind;
      const worker = isAnswer ? answerAudio : sceneAudio;
      const Model = isAnswer ? SceneQuestion : StoryScene;
      const scene = await Model.findOne({ _id: isAnswer ? job.result.questionId : job.result.sceneId,
        ownerId: job.ownerId, sessionId: job.sessionId });
      if (!scene) return missing(req, res);
      const audioKey = `@retry:${job.id}:${idempotencyKey}`;
      const previous = await worker.replay(scene, audioKey);
      if (previous) return previous.fingerprint === String(attempt) ? sendOperation(res, previous) : conflict();
      if (attempt !== job.attempt || attempt >= maxAudioAttempts || !canRetry(job) || scene.audio?.status === 'ready') {
        return unavailable();
      }
      const next = await worker.enqueue(scene, attempt + 1, audioKey, job);
      if (next.idempotencyKey !== audioKey) return unavailable();
      if (next.fingerprint !== String(attempt)) return conflict();
      await sendOperation(res, next);
      wake();
      return;
    }

    function replay(current) {
      const record = current?.retries.find(item => item.key === idempotencyKey);
      if (!record) return null;
      return record.attempt === attempt ? sendOperation(res, current) : conflict();
    }
    const prior = replay(job);
    if (prior) return prior;
    if (attempt !== job.attempt || attempt >= maxAttempts || !canRetry(job)) return unavailable();

    let updated;
    try {
      updated = await GenerationOperation.findOneAndUpdate({ ...owner, attempt, status: job.status,
        'error.retryable': true, 'retries.key': { $ne: idempotencyKey } }, {
        $set: { status: 'queued', step: job.step }, $unset: { error: 1, leaseUntil: 1, leaseToken: 1 },
        $inc: { attempt: 1 }, $push: { retries: { key: idempotencyKey, attempt } },
      }, { new: true });
    } catch (error) {
      if (error.code !== 11000) throw error;
      return fail(req, res, 409, 'SESSION_GENERATION_BUSY', 'Phiên đang sinh cảnh khác.', true);
    }
    if (!updated) return replay(await GenerationOperation.findOne(owner)) ?? unavailable();
    await sendOperation(res, updated);
    wake();
  });

  router.get('/operations/:id', async (req, res) => {
    if (!mongoose.isObjectIdOrHexString(req.params.id)) return missing(req, res);
    const job = await GenerationOperation.findOne({ _id: req.params.id, ownerId: req.auth.ownerId });
    if (!job) return missing(req, res);
    const { id, sessionId, kind, attempt, result, audioOperationId } = job;
    const { status, step, error } = await operationState(job);
    const output = result?.sceneId ? { sceneId: result.sceneId, ...(audioOperationId && { audioOperationId }) }
      : result?.questionId ? { questionId: result.questionId } : null;
    res.json({ operation: { id, sessionId, kind, status, step, attempt, result: output, error: error?.code ? error : null } });
  });

  router.get('/sessions', async (req, res) => {
    const page = pageQuery(req.query, 'updatedAt', ['archived']);
    const { archived = 'false' } = req.query;
    if (!page || !['true', 'false'].includes(archived)) {
      return fail(req, res, 400, 'INVALID_INPUT', 'Bộ lọc thư viện không hợp lệ.');
    }
    const rows = await StorySession.find({ ownerId: req.auth.ownerId, archived: archived === 'true',
      rootSceneId: { $ne: null }, ...page.filter }).sort(page.sort).limit(page.limit + 1);
    res.json(pageResult(rows, page.limit, 'updatedAt', sessionResponse));
  });

  router.patch('/sessions/:sessionId/progress', async (req, res) => {
    const { sessionId } = req.params;
    if (!mongoose.isObjectIdOrHexString(sessionId)) return missing(req, res);
    const { sceneId, positionMs, revision } = req.body ?? {};
    if (!hasFields(req, 'sceneId', 'positionMs', 'revision') || !mongoose.isObjectIdOrHexString(sceneId) ||
        !Number.isSafeInteger(positionMs) || positionMs < 0 || !Number.isSafeInteger(revision) ||
        revision < 0 || revision === Number.MAX_SAFE_INTEGER) {
      return fail(req, res, 400, 'INVALID_INPUT', 'Cần cảnh, vị trí mili giây và revision hợp lệ.');
    }
    const owned = { _id: sessionId, ownerId: req.auth.ownerId };
    const scene = await StoryScene.exists({ _id: sceneId, sessionId, ownerId: owned.ownerId });
    if (!scene) return missing(req, res);
    const session = await StorySession.findOneAndUpdate({ ...owned, rootSceneId: { $ne: null }, 'progress.revision': revision }, {
      $set: { 'progress.sceneId': sceneId, 'progress.positionMs': positionMs }, $inc: { 'progress.revision': 1 },
    }, { new: true });
    if (session) return res.json({ progress: session.progress });
    if (!(await StorySession.exists({ ...owned, rootSceneId: { $ne: null } }))) return missing(req, res);
    return fail(req, res, 409, 'PROGRESS_CONFLICT', 'Tiến độ đã đổi. Đọc lại phiên trước khi lưu.');
  });

  router.patch('/sessions/:id', async (req, res) => {
    if (!mongoose.isObjectIdOrHexString(req.params.id)) return missing(req, res);
    if (!hasFields(req, 'archived') || typeof req.body.archived !== 'boolean') {
      return fail(req, res, 400, 'INVALID_INPUT', 'Cần archived kiểu boolean.');
    }
    const selector = { _id: req.params.id, ownerId: req.auth.ownerId };
    const { archived } = req.body;
    const session = await StorySession.findOneAndUpdate({ ...selector, archived: { $ne: archived } }, {
      $set: { archived },
    }, { new: true }) ?? await StorySession.findOne(selector);
    if (!session) return missing(req, res);
    res.json({ session: sessionResponse(session) });
  });

  router.get('/sessions/:id', async (req, res) => {
    if (!mongoose.isObjectIdOrHexString(req.params.id)) return missing(req, res);
    const ownerId = req.auth.ownerId;
    const session = await StorySession.findOne({ _id: req.params.id, ownerId });
    if (!session) return missing(req, res);
    const scenes = await StoryScene.find({ sessionId: session.id, ownerId }).sort({ depth: 1, _id: 1 });
    res.json({ session: sessionResponse(session), scenes: scenes.map(sceneResponse) });
  });

  router.use((error, req, res, next) => {
    if (error.status === 400 || error.status === 413) return invalid(req, res);
    next(error);
  });
  return { router, initialize, start, stop };
}
