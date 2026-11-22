import { createHash, randomUUID } from 'node:crypto';
import express from 'express';
import mongoose from 'mongoose';
import { createStoryModels } from './story-models.js';
import { generatePilotOpening, parseOpeningScene, STORY_PROMPT_VERSION } from './ai/story.js';

const themes = new Set(['forest', 'fantasy', 'galaxy']);
const leaseMs = 120_000;
const kind = 'create_session';

export function createOpeningApi(connection, requireAuth, generate = input => generatePilotOpening(process.env, fetch, input)) {
  const { StorySession, StoryScene, GenerationOperation } = createStoryModels(connection);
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
    await GenerationOperation.updateMany({ kind, status: 'running', leaseUntil: { $lte: now } }, {
      $set: { status: 'interrupted', error: {
        code: 'STORY_INTERRUPTED', message: 'Tác vụ sinh truyện bị gián đoạn.', retryable: false,
      } },
      $unset: { leaseUntil: 1, leaseToken: 1 },
    });
    const leaseToken = randomUUID();
    const job = await GenerationOperation.findOneAndUpdate({ kind, status: 'queued' }, {
      $set: { status: 'running', leaseToken, leaseUntil: new Date(Date.now() + leaseMs) },
    }, { sort: { _id: 1 }, new: true }).lean();
    if (!job) return;

    const { ownerId, sessionId, openingInput } = job;
    const owned = { ownerId, sessionId };
    const claim = { _id: job._id, leaseToken, status: 'running' };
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
      await GenerationOperation.updateOne(claim, {
        $set: { status: 'succeeded', 'result.sceneId': scene.id },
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
        !/^[a-zA-Z0-9_-]{1,100}$/.test(idempotencyKey ?? '')) return invalid(req, res);
    const openingInput = { characterName, themeId, goalId, maxDepth };
    const fingerprint = createHash('sha256').update(JSON.stringify(openingInput)).digest('hex');
    const selector = { ownerId, scopeKey: 'sessions', idempotencyKey };

    let job;
    let created = false;
    try {
      job = await GenerationOperation.create({
        ...selector, fingerprint, openingInput, sessionId: new mongoose.Types.ObjectId(),
        kind, step: 'text',
      });
      created = true;
    } catch (error) {
      if (error.code !== 11000) throw error;
      job = await GenerationOperation.findOne(selector);
      if (!job) throw error;
    }

    if (job.fingerprint !== fingerprint) {
      return fail(req, res, 409, 'IDEMPOTENCY_CONFLICT', 'Key đã dùng cho dữ liệu khác.');
    }
    res.status(created || ['queued', 'running'].includes(job.status) ? 202 : 200).json({
      sessionId: job.sessionId, operationId: job.id, status: job.status, step: job.step,
    });
    wake();
  });

  router.get('/operations/:id', async (req, res) => {
    if (!mongoose.isObjectIdOrHexString(req.params.id)) return missing(req, res);
    const job = await GenerationOperation.findOne({ _id: req.params.id, ownerId: req.auth.ownerId });
    if (!job) return missing(req, res);
    const { id, sessionId, kind, status, step, attempt, result, error } = job;
    res.json({ operation: { id, sessionId, kind, status, step, attempt,
      result: result?.sceneId ? { sceneId: result.sceneId } : null, error: error?.code ? error : null } });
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
      scenes: scenes.map(({ id, parentSceneId, sourceChoiceId, depth, text, isEnding, choices, audio }) =>
        ({ id, parentSceneId, sourceChoiceId, depth, text, isEnding, choices, audio })),
    });
  });

  router.use((error, req, res, next) => {
    if (error.status === 400 || error.status === 413) return invalid(req, res);
    next(error);
  });
  return { router, initialize, start, stop };
}