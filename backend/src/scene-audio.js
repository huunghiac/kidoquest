import { audioUrl, textHash } from './scene-media.js';
import { trackUsage } from './ai-usage.js';

export const audioKind = 'create_audio';
export const maxAudioAttempts = 3;
export const ttsError = { code: 'TTS_FAILED', message: 'Chưa tạo được giọng đọc.', retryable: true };
export const storageError = { code: 'AUDIO_STORAGE_FAILED', message: 'Chưa lưu được giọng đọc.', retryable: true };
const interruptedError = { code: 'AUDIO_INTERRUPTED', message: 'Tác vụ audio bị gián đoạn.', retryable: true };

export function createSceneAudio({ StoryScene, GenerationOperation, AiUsage }, { speak, voice, media }) {
  function target(scene) {
    return { kind: audioKind, ownerId: scene.ownerId, sessionId: scene.sessionId, 'result.sceneId': scene._id };
  }
  const scope = scene => `audio:${scene.id}`;
  const latest = scene => GenerationOperation.findOne(target(scene)).sort({ audioAttempt: -1 });
  const atAttempt = (scene, audioAttempt) => GenerationOperation.findOne({ ...target(scene), audioAttempt });
  const replay = (scene, idempotencyKey) => GenerationOperation.findOne({ ...target(scene), scopeKey: scope(scene), idempotencyKey });

  async function enqueue(scene, audioAttempt, idempotencyKey, previous) {
    try {
      const job = await GenerationOperation.create({
        ownerId: scene.ownerId, sessionId: scene.sessionId, kind: audioKind, scopeKey: scope(scene), idempotencyKey,
        fingerprint: String(audioAttempt - 1), result: { sceneId: scene._id }, step: 'tts',
        attempt: audioAttempt, audioAttempt, audioVoice: previous?.audioVoice ?? voice,
      });
      return job;
    } catch (error) {
      if (error.code !== 11000) throw error;
      const job = await replay(scene, idempotencyKey) ?? await atAttempt(scene, audioAttempt);
      if (!job) throw error;
      return job;
    }
  }

  function sceneSelector(job) {
    return { _id: job.result.sceneId, ownerId: job.ownerId, sessionId: job.sessionId };
  }

  function jobError(job, error) {
    return { ...error, retryable: job.audioAttempt < maxAudioAttempts };
  }

  async function work(job, claim) {
    const selector = sceneSelector(job);
    const active = { ...claim, leaseUntil: { $gt: new Date() } };
    let step = 'tts';
    try {
      const scene = await StoryScene.findOne(selector);
      if (!scene) throw new Error('Audio scene no longer exists.');
      const hash = textHash(scene.text);
      const desiredVoice = job.audioVoice;
      const claimedScene = { ...selector, 'audio.attempt': job.audioAttempt, 'audio.status': 'pending' };
      if (!(await GenerationOperation.exists(active))) return;
      const updated = await StoryScene.updateOne({ ...selector, $or: [
        { 'audio.attempt': { $exists: false } }, { 'audio.attempt': { $lte: job.audioAttempt } },
      ], 'audio.status': { $ne: 'ready' } }, {
        $set: { audio: { status: 'pending', url: null, voice: desiredVoice, attempt: job.audioAttempt, operationId: job._id } },
      });
      if (!updated.matchedCount) {
        const saved = await StoryScene.findOne(selector);
        if (saved?.audio.status !== 'ready') throw new Error('Audio attempt is no longer current.');
        await finish(claim, { status: 'succeeded' });
        return;
      }
      step = 'upload';
      let bytes = await media.size(scene.id, hash, desiredVoice);
      if (!bytes) {
        step = 'tts';
        const { result } = await trackUsage(AiUsage, job,
          { kind: 'tts', sceneId: scene._id, model: desiredVoice, characters: scene.text.length },
          () => speak(scene.text, desiredVoice), result => {
            if (result.voice !== desiredVoice || !Buffer.isBuffer(result.audio) || !result.audio.length) {
              throw new Error('Unexpected audio or voice.');
            }
            return { result };
          });
        if (!(await GenerationOperation.exists({ ...claim, leaseUntil: { $gt: new Date() } }))) return;
        step = 'upload';
        await GenerationOperation.updateOne(claim, { $set: { step } });
        await media.save(scene.id, hash, desiredVoice, result.audio);
        bytes = await media.size(scene.id, hash, desiredVoice);
        if (!bytes) throw new Error('Published MP3 is missing.');
      }
      if (!(await GenerationOperation.exists({ ...claim, leaseUntil: { $gt: new Date() } }))) return;
      const published = await StoryScene.updateOne(claimedScene, { $set: { audio: {
        status: 'ready', url: audioUrl(job.sessionId, scene.id), voice: desiredVoice, contentHash: hash,
        bytes, attempt: job.audioAttempt, operationId: job._id,
      } } });
      if (published.matchedCount) await finish(claim, { status: 'succeeded' });
    } catch (error) {
      console.error('Scene audio:', job._id.toString(), step, error.name);
      await fail(job, { ...claim, leaseUntil: { $gt: new Date() } }, 'failed', step === 'upload' ? storageError : ttsError);
    }
  }

  function finish(claim, fields) {
    return GenerationOperation.updateOne(claim, { $set: fields, $unset: { leaseUntil: 1, leaseToken: 1 } });
  }

  async function fail(job, claim, status, error) {
    if (!(await GenerationOperation.exists(claim))) return;
    await StoryScene.updateOne({ ...sceneSelector(job), 'audio.status': { $ne: 'ready' }, $or: [
      { 'audio.attempt': { $exists: false } }, { 'audio.attempt': { $lte: job.audioAttempt } },
    ] }, { $set: { audio: { status: 'failed', url: null, voice: job.audioVoice, attempt: job.audioAttempt, operationId: job._id } } });
    const ready = await StoryScene.exists({ ...sceneSelector(job), 'audio.status': 'ready', 'audio.attempt': job.audioAttempt });
    await finish(claim, ready ? { status: 'succeeded' } : { status, error: jobError(job, error) });
  }

  async function expire(now) {
    const filter = { kind: audioKind, status: 'running', leaseUntil: { $lte: now } };
    for (const job of await GenerationOperation.find(filter).limit(20).lean()) {
      await fail(job, { ...filter, _id: job._id, leaseToken: job.leaseToken }, 'interrupted', interruptedError);
    }
  }

  return { latest, atAttempt, replay, enqueue, work, expire };
}
