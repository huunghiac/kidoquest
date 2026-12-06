import { createHash, randomUUID } from 'node:crypto';
import express from 'express';
import mongoose from 'mongoose';
import { createStoryModels } from './story-models.js';
import { trackUsage } from './ai-usage.js';
import { pageQuery, pageResult } from './pagination.js';
import { speechVoice, synthesize } from './ai/speech.js';
import { createSceneMedia, textHash } from './scene-media.js';
import { audioKind, createSceneAudio, maxAudioAttempts } from './scene-audio.js';
import { generateAnswer } from './ai/answer.js';
import { createSceneQuestions, questionKind, questionResponse } from './scene-questions.js';
import {
  BRANCH_PROMPT_VERSION, STORY_PROMPT_VERSION, generateBranch, generatePilotOpening, isAiInterrupted, parseBranchScene, parseOpeningScene,
} from './ai/story.js';

const themes = new Set(['forest', 'fantasy', 'galaxy']);
const leaseMs = 120_000;
const openingKind = 'create_session';
const branchKind = 'choose_branch';
const pendingStatuses = ['queued', 'running'];
const sceneLimit = 15;
const maxAttempts = 3;
const canRetry = job => ['failed', 'interrupted'].includes(job.status) && job.error?.retryable === true;
const limitError = { code: 'SCENE_LIMIT_REACHED', message: 'Phiên đã đạt giới hạn 15 cảnh.', retryable: false };
const interrupted = { status: 'interrupted', error: {
  code: 'STORY_INTERRUPTED', message: 'Tác vụ sinh truyện bị gián đoạn.', retryable: false,
} };

function sceneResponse({ id, parentSceneId, sourceChoiceId, depth, text, isEnding, choices, audio }) {
  const { status, url, voice, bytes, operationId } = audio;
  return { id, parentSceneId, sourceChoiceId, depth, text, isEnding, choices,
    audio: { status, url, voice, bytes: bytes ?? null, operationId: operationId ?? null } };
}

function sessionResponse({ id, title, characterName, themeId, goalId, maxDepth, rootSceneId, progress, archived }) {
  return { id, title, characterName, themeId, goalId, maxDepth, rootSceneId, progress, archived };
}

function hasFields(req, ...fields) {
  const data = req.body;
  return req.is('application/json') && data && !Array.isArray(data) &&
    Object.keys(data).length === fields.length && fields.every(field => Object.hasOwn(data, field));
}

function isIdempotencyKey(key) {
  return /^[a-zA-Z0-9_-]{1,100}$/.test(key ?? '');
}

export function createOpeningApi(connection, requireAuth,
  generate = input => generatePilotOpening(process.env, fetch, input), generateNext = generateBranch,
  { speak = synthesize, voice = speechVoice(), media = createSceneMedia(), autoAudio = true, answerQuestion = generateAnswer } = {}) {
  const models = createStoryModels(connection);
  const { StorySession, StoryScene, GenerationOperation, SceneQuestion, AiUsage } = models;
  const sceneAudio = createSceneAudio(models, { speak, voice, media });
  const sceneQuestions = createSceneQuestions(models, answerQuestion, maxAttempts);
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
    await sceneQuestions.expire(now);
    await recoverStories(now);
    const leaseToken = randomUUID();
    const job = await GenerationOperation.findOneAndUpdate({ status: 'queued' }, {
      $set: { status: 'running', leaseToken, leaseUntil: new Date(Date.now() + leaseMs) },
    }, { sort: { _id: 1 }, new: true }).lean();
    if (!job) return;

    const claim = { _id: job._id, leaseToken, status: 'running' };
    if (job.kind === audioKind) await sceneAudio.work(job, claim);
    else if (job.kind === questionKind) await sceneQuestions.work(job, claim);
    else if (job.kind === branchKind) await workBranch(job, claim);
    else await workOpening(job, claim);
  }

  async function recoverStories(now) {
    const expired = { kind: { $in: [openingKind, branchKind] }, status: 'running', leaseUntil: { $lte: now } };
    for (const job of await GenerationOperation.find(expired).limit(20).lean()) {
      const { ownerId, sessionId } = job;
      const scene = await StoryScene.findOne({ ownerId, sessionId, parentSceneId: job.parentSceneId ?? null,
        sourceChoiceId: job.sourceChoiceId ?? null });
      const claim = { ...expired, _id: job._id, leaseToken: job.leaseToken };
      if (scene) {
        // Repair only persisted work. Normal worker finds text and skips provider.
        await finishStory(claim, { status: 'queued' });
      } else await finishStory(claim, interrupted);
    }
  }

  async function queueInitialAudio(scene) {
    if (!autoAudio || scene.audio.status !== 'pending') return;
    try {
      const job = await sceneAudio.enqueue(scene, 1, '@auto');
      return job._id;
    } catch (error) {
      // Text is already saved. POST /audio can queue audio again if enqueue failed.
      console.error('Queue scene audio:', scene.id, error.name);
    }
  }

  async function workOpening(job, claim) {
    const { ownerId, sessionId, openingInput } = job;
    const owned = { ownerId, sessionId };
    let scene;
    try {
      const session = await StorySession.findOne({ _id: sessionId, ownerId }) ??
        await StorySession.create({
          _id: sessionId, ownerId, ...openingInput, title: 'Chuyến phiêu lưu của ' + openingInput.characterName,
        });
      scene = await StoryScene.findOne({ ...owned, parentSceneId: null, sourceChoiceId: null });
      if (!scene) {
        const { output, result: story } = await trackUsage(AiUsage, job,
          { kind: 'opening', promptVersion: STORY_PROMPT_VERSION }, () => generate(openingInput),
          output => ({ result: parseOpeningScene(JSON.stringify(output.scene)) }));
        if (!(await GenerationOperation.exists({ ...claim, leaseUntil: { $gt: new Date() } }))) return;
        scene = await StoryScene.create({
          ...owned, depth: 1, text: story.text, isEnding: false,
          choices: story.choices.map(label => ({ id: randomUUID(), label })),
          model: output.model, promptVersion: STORY_PROMPT_VERSION,
        });
      }
      if (!session.rootSceneId) {
        await StorySession.updateOne({ _id: sessionId, ownerId, rootSceneId: null }, {
          $set: { rootSceneId: scene.id, 'progress.sceneId': scene.id },
        });
      }
      const audioOperationId = await queueInitialAudio(scene);
      await GenerationOperation.updateOne(claim, {
        $set: { status: 'succeeded', 'result.sceneId': scene.id, ...(audioOperationId && { audioOperationId }) },
        $unset: { leaseUntil: 1, leaseToken: 1 },
      });
    } catch (error) {
      console.error('Opening generation:', job.id ?? job._id.toString(), error.name);
      const result = scene ? { sceneId: scene.id } : undefined;
      const failure = isAiInterrupted(error) ? interrupted : { status: 'failed', error: {
        code: 'STORY_FAILED', message: 'Chưa hoàn tất cảnh đầu.', retryable: job.attempt < maxAttempts,
      } };
      await finishStory({ ...claim, leaseUntil: { $gt: new Date() } }, result ? { ...failure, result } : failure);
    }
  }

  async function branchContext(session, parent, sourceChoiceId) {
    const history = [];
    let current = parent;
    let choiceId = sourceChoiceId;
    const owned = { ownerId: session.ownerId, sessionId: session.id };
    while (current) {
      const choice = current.choices.find(item => item.id === choiceId);
      if (!choice || current.isEnding) break;
      history.push({ depth: current.depth, text: current.text, selectedChoice: choice.label });
      if (current.depth === 1) {
        if (current.id === session.rootSceneId?.toString() && !current.parentSceneId) return history.reverse();
        break;
      }
      if (!current.parentSceneId || !current.sourceChoiceId) break;
      choiceId = current.sourceChoiceId;
      current = await StoryScene.findOne({ ...owned, _id: current.parentSceneId, depth: current.depth - 1 });
    }
    throw new Error('Invalid branch ancestry.');
  }

  async function workBranch(job, claim) {
    const { sessionId, ownerId, parentSceneId, sourceChoiceId } = job;
    const owned = { sessionId, ownerId };
    const edge = { ...owned, parentSceneId, sourceChoiceId };
    try {
      let scene = await StoryScene.findOne(edge);
      if (!scene) {
        const [session, parent] = await Promise.all([
          StorySession.findOne({ _id: sessionId, ownerId }),
          StoryScene.findOne({ ...owned, _id: parentSceneId }),
        ]);
        if (!session || !parent || parent.depth >= session.maxDepth) throw new Error('Invalid branch parent.');
        if (await StoryScene.countDocuments(owned) >= sceneLimit) {
          await finishStory(claim, { status: 'failed', error: limitError });
          return;
        }
        const depth = parent.depth + 1;
        const isEnding = depth === session.maxDepth;
        const history = await branchContext(session, parent, sourceChoiceId);
        const { characterName, themeId, goalId, maxDepth } = session;
        const { output, result: story } = await trackUsage(AiUsage, job,
          { kind: 'branch', promptVersion: BRANCH_PROMPT_VERSION },
          () => generateNext({ characterName, themeId, goalId, maxDepth, depth, isEnding, history }),
          output => ({ result: parseBranchScene(JSON.stringify(output.scene), isEnding) }));
        if (!(await GenerationOperation.exists({ ...claim, leaseUntil: { $gt: new Date() } }))) return;
        scene = await StoryScene.create({
          ...edge, depth, isEnding, text: story.text,
          choices: story.choices.map(label => ({ id: randomUUID(), label })),
          model: output.model, promptVersion: BRANCH_PROMPT_VERSION,
        });
      }
      const audioOperationId = await queueInitialAudio(scene);
      await finishStory(claim, { status: 'succeeded', 'result.sceneId': scene.id,
        ...(audioOperationId && { audioOperationId }) });
    } catch (error) {
      console.error('Branch generation:', job._id.toString(), error.name);
      await finishStory({ ...claim, leaseUntil: { $gt: new Date() } }, isAiInterrupted(error) ? interrupted : {
        status: 'failed', error: {
          code: 'STORY_FAILED', message: 'Chưa hoàn tất cảnh tiếp theo.', retryable: job.attempt < maxAttempts,
        },
      });
    }
  }

  function finishStory(claim, fields) {
    return GenerationOperation.updateOne(claim, {
      $set: fields, $unset: { leaseUntil: 1, leaseToken: 1 },
    });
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
    const characterName = typeof raw?.characterName === 'string' ? raw.characterName.trim().normalize('NFC') : '';
    const themeId = raw?.themeId;
    const goalId = raw?.goalId === undefined ? 'help' : raw.goalId;
    const maxDepth = raw?.maxDepth === undefined ? 3 : raw.maxDepth;
    const idempotencyKey = req.get('Idempotency-Key');
    if (!characterName || characterName.length > 40 || /[\p{Cc}\p{Cf}]/u.test(characterName) ||
        !themes.has(themeId) || goalId !== 'help' || ![3, 5].includes(maxDepth) ||
        !isIdempotencyKey(idempotencyKey)) return invalid(req, res);
    const openingInput = { characterName, themeId, goalId, maxDepth };
    const fingerprint = createHash('sha256').update(JSON.stringify(openingInput)).digest('hex');
    const selector = { ownerId, scopeKey: 'sessions', idempotencyKey };

    let job;
    try {
      job = await GenerationOperation.create({
        ...selector, fingerprint, openingInput, sessionId: new mongoose.Types.ObjectId(),
        kind: openingKind, step: 'text',
      });
    } catch (error) {
      if (error.code !== 11000) throw error;
      job = await GenerationOperation.findOne(selector);
      if (!job) throw error;
    }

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
    const hasBody = Boolean(req.get('Transfer-Encoding')) || Number(req.get('Content-Length')) > 0;
    if (!isIdempotencyKey(idempotencyKey) || (hasBody && !req.is('application/json')) ||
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
    let job;
    try {
      job = await GenerationOperation.create({ ...selector, sessionId: scene.sessionId, fingerprint,
        kind: questionKind, step: 'answer', questionInput: { sceneId: scene._id, question } });
    } catch (error) {
      if (error.code !== 11000) throw error;
      job = await GenerationOperation.findOne(selector);
      if (!job) throw error;
    }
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

  router.get(questionPath + '/:questionId', async (req, res) => {
    if (!mongoose.isObjectIdOrHexString(req.params.questionId)) return missing(req, res);
    const scene = await ownedScene(req);
    if (!scene) return missing(req, res);
    const saved = await SceneQuestion.findOne({ _id: req.params.questionId, ownerId: scene.ownerId,
      sessionId: scene.sessionId, sceneId: scene._id });
    if (!saved) return missing(req, res);
    res.json({ question: questionResponse(saved) });
  });

  router.post('/sessions/:sessionId/scenes/:sceneId/audio', async (req, res) => {
    const key = req.get('Idempotency-Key');
    const attempt = req.body?.attempt ?? 0;
    const hasBody = Boolean(req.get('Transfer-Encoding')) || Number(req.get('Content-Length')) > 0;
    if (!isIdempotencyKey(key) || (hasBody && !req.is('application/json')) ||
        (req.body !== undefined && (Array.isArray(req.body) || Object.keys(req.body).some(field => field !== 'attempt'))) ||
        (req.body?.attempt !== undefined && (!Number.isInteger(req.body.attempt) || attempt < 1 || attempt >= maxAudioAttempts))) {
      return fail(req, res, 400, 'INVALID_INPUT', 'Cần key hợp lệ và attempt hiện tại khi thử lại audio.');
    }
    const scene = await ownedScene(req);
    if (!scene) return missing(req, res);

    const prior = await sceneAudio.replay(scene, key);
    if (prior && prior.fingerprint !== String(attempt)) {
      return fail(req, res, 409, 'IDEMPOTENCY_CONFLICT', 'Key đã dùng cho dữ liệu khác.');
    }
    if (scene.audio.status === 'ready') return res.json({ scene: sceneResponse(scene) });
    if (prior) return sendOperation(res, prior);
    // A request can only queue the next slot once, even with a different key.
    const existing = await sceneAudio.atAttempt(scene, attempt + 1);
    if (existing) return sendOperation(res, existing);
    const previous = await sceneAudio.latest(scene);
    if (previous?.audioAttempt === attempt + 1) return sendOperation(res, previous);
    if (attempt !== (previous?.audioAttempt ?? 0) ||
        (previous && (!['failed', 'interrupted'].includes(previous.status) || !previous.error?.retryable))) {
      return fail(req, res, 409, 'AUDIO_RETRY_UNAVAILABLE', 'Không thể tạo lại audio với số lần chạy này.');
    }
    const job = await sceneAudio.enqueue(scene, attempt + 1, key, previous);
    if (job.fingerprint !== String(attempt)) {
      return fail(req, res, 409, 'IDEMPOTENCY_CONFLICT', 'Key đã dùng cho dữ liệu khác.');
    }
    await sendOperation(res, job);
    wake();
  });

  router.get('/sessions/:sessionId/scenes/:sceneId/audio.mp3', async (req, res, next) => {
    const scene = await ownedScene(req);
    if (!scene || scene.audio.status !== 'ready' || !scene.audio.voice ||
        scene.audio.contentHash !== textHash(scene.text)) return missing(req, res);
    const file = media.file(scene.id, scene.audio.contentHash, scene.audio.voice);
    res.type('audio/mpeg').set('X-Content-Type-Options', 'nosniff');
    // sendFile handles HEAD, byte ranges, and streaming without buffering the MP3.
    res.sendFile(file, error => {
      if (!error || res.destroyed) return;
      if (res.headersSent) return next(error);
      res.removeHeader('Content-Type');
      if (error.status === 404) return missing(req, res);
      if (error.status === 416) return res.status(416).end();
      next(error);
    });
  });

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

    if (job.kind === audioKind) {
      const scene = await StoryScene.findOne({ _id: job.result.sceneId, ownerId: job.ownerId, sessionId: job.sessionId });
      if (!scene) return missing(req, res);
      const audioKey = `@retry:${job.id}:${idempotencyKey}`;
      const previous = await sceneAudio.replay(scene, audioKey);
      if (previous) return previous.fingerprint === String(attempt) ? sendOperation(res, previous) : conflict();
      if (attempt !== job.attempt || attempt >= maxAudioAttempts || !canRetry(job) || scene.audio.status === 'ready') {
        return unavailable();
      }
      const next = await sceneAudio.enqueue(scene, attempt + 1, audioKey, job);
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