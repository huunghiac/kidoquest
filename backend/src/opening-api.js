import { createHash, randomUUID } from 'node:crypto';
import express from 'express';
import mongoose from 'mongoose';
import { createStoryModels } from './story-models.js';
import { speechVoice, synthesize } from './ai/speech.js';
import { createSceneMedia, textHash } from './scene-media.js';
import { audioKind, createSceneAudio, maxAudioAttempts } from './scene-audio.js';
import {
  BRANCH_PROMPT_VERSION, STORY_PROMPT_VERSION, generateBranch, generatePilotOpening, parseBranchScene, parseOpeningScene,
} from './ai/story.js';

const themes = new Set(['forest', 'fantasy', 'galaxy']);
const leaseMs = 120_000;
const openingKind = 'create_session';
const branchKind = 'choose_branch';
const pendingStatuses = ['queued', 'running'];
const sceneLimit = 15;
const limitError = { code: 'SCENE_LIMIT_REACHED', message: 'Phiên đã đạt giới hạn 15 cảnh.', retryable: false };

function sceneResponse({ id, parentSceneId, sourceChoiceId, depth, text, isEnding, choices, audio }) {
  const { status, url, voice, bytes, operationId } = audio;
  return { id, parentSceneId, sourceChoiceId, depth, text, isEnding, choices,
    audio: { status, url, voice, bytes: bytes ?? null, operationId: operationId ?? null } };
}

function isIdempotencyKey(key) {
  return /^[a-zA-Z0-9_-]{1,100}$/.test(key ?? '');
}

export function createOpeningApi(connection, requireAuth,
  generate = input => generatePilotOpening(process.env, fetch, input), generateNext = generateBranch,
  { speak = synthesize, voice = speechVoice(), media = createSceneMedia(), autoAudio = true } = {}) {
  const models = createStoryModels(connection);
  const { StorySession, StoryScene, GenerationOperation } = models;
  const sceneAudio = createSceneAudio(models, { speak, voice, media });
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
    await Promise.all([StorySession, StoryScene, GenerationOperation].map(model => model.createIndexes()));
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
    const storyKinds = { $in: [openingKind, branchKind] };
    await sceneAudio.expire(now);
    await GenerationOperation.updateMany({ kind: storyKinds, status: 'running', leaseUntil: { $lte: now } }, {
      $set: { status: 'interrupted', error: {
        code: 'STORY_INTERRUPTED', message: 'Tác vụ sinh truyện bị gián đoạn.', retryable: false,
      } },
      $unset: { leaseUntil: 1, leaseToken: 1 },
    });
    const leaseToken = randomUUID();
    const job = await GenerationOperation.findOneAndUpdate({ kind: { $in: [openingKind, branchKind, audioKind] }, status: 'queued' }, {
      $set: { status: 'running', leaseToken, leaseUntil: new Date(Date.now() + leaseMs) },
    }, { sort: { _id: 1 }, new: true }).lean();
    if (!job) return;

    const claim = { _id: job._id, leaseToken, status: 'running' };
    if (job.kind === audioKind) await sceneAudio.work(job, claim);
    else if (job.kind === branchKind) await workBranch(job, claim);
    else await workOpening(job, claim);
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
        const output = await generate(openingInput);
        const story = parseOpeningScene(JSON.stringify(output.scene));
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
      const failure = { status: 'failed', error: {
        code: 'STORY_FAILED', message: 'Chưa hoàn tất cảnh đầu.', retryable: false,
      } };
      await GenerationOperation.updateOne(claim, {
        $set: result ? { ...failure, result } : failure,
        $unset: { leaseUntil: 1, leaseToken: 1 },
      });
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
          await finishBranch(claim, { status: 'failed', error: limitError });
          return;
        }
        const depth = parent.depth + 1;
        const isEnding = depth === session.maxDepth;
        const history = await branchContext(session, parent, sourceChoiceId);
        const { characterName, themeId, goalId, maxDepth } = session;
        const output = await generateNext({ characterName, themeId, goalId, maxDepth, depth, isEnding, history });
        const story = parseBranchScene(JSON.stringify(output.scene), isEnding);
        if (!(await GenerationOperation.exists({ ...claim, leaseUntil: { $gt: new Date() } }))) return;
        scene = await StoryScene.create({
          ...edge, depth, isEnding, text: story.text,
          choices: story.choices.map(label => ({ id: randomUUID(), label })),
          model: output.model, promptVersion: BRANCH_PROMPT_VERSION,
        });
      }
      const audioOperationId = await queueInitialAudio(scene);
      await finishBranch(claim, { status: 'succeeded', 'result.sceneId': scene.id,
        ...(audioOperationId && { audioOperationId }) });
    } catch (error) {
      console.error('Branch generation:', job._id.toString(), error.name);
      await finishBranch(claim, { status: 'failed', error: {
        code: 'STORY_FAILED', message: 'Chưa hoàn tất cảnh tiếp theo.', retryable: false,
      } });
    }
  }

  function finishBranch(claim, fields) {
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

  router.get('/operations/:id', async (req, res) => {
    if (!mongoose.isObjectIdOrHexString(req.params.id)) return missing(req, res);
    const job = await GenerationOperation.findOne({ _id: req.params.id, ownerId: req.auth.ownerId });
    if (!job) return missing(req, res);
    const { id, sessionId, kind, attempt, result, audioOperationId } = job;
    const { status, step, error } = await operationState(job);
    res.json({ operation: { id, sessionId, kind, status, step, attempt,
      result: result?.sceneId ? { sceneId: result.sceneId, ...(audioOperationId && { audioOperationId }) } : null,
      error: error?.code ? error : null } });
  });

  router.get('/sessions/:id', async (req, res) => {
    if (!mongoose.isObjectIdOrHexString(req.params.id)) return missing(req, res);
    const ownerId = req.auth.ownerId;
    const session = await StorySession.findOne({ _id: req.params.id, ownerId });
    if (!session) return missing(req, res);
    const { id, title, characterName, themeId, goalId, maxDepth, rootSceneId, progress, archived } = session;
    const scenes = await StoryScene.find({ sessionId: id, ownerId }).sort({ depth: 1, _id: 1 });
    res.json({
      session: { id, title, characterName, themeId, goalId, maxDepth, rootSceneId, progress, archived },
      scenes: scenes.map(sceneResponse),
    });
  });

  router.use((error, req, res, next) => {
    if (error.status === 400 || error.status === 413) return invalid(req, res);
    next(error);
  });
  return { router, initialize, start, stop };
}