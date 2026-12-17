import { ANSWER_PROMPT_VERSION, validateAnswer } from './ai/answer.js';
import { isAiInterrupted, trackUsage } from './ai-usage.js';
import { activeClaim, finishOperation } from './generation-operations.js';

export const questionKind = 'answer_question';

export function questionResponse({ id, sceneId, question, status, answer, evidence, audio }) {
  return { id, sceneId, question, status, answer, evidence, audio: audio?.status ? {
    status: audio.status, url: audio.url ?? null, voice: audio.voice ?? null, bytes: audio.bytes ?? null,
    operationId: audio.operationId ?? null, attempt: audio.attempt ?? 0,
  } : null };
}

export function createSceneQuestions({ StorySession, StoryScene, GenerationOperation, SceneQuestion, AiUsage }, answerQuestion, maxAttempts, queueAudio) {
  async function contextFor(job) {
    const { ownerId, sessionId, questionInput } = job;
    const owned = { ownerId, sessionId };
    const [session, scene] = await Promise.all([
      StorySession.findOne({ _id: sessionId, ownerId }),
      StoryScene.findOne({ ...owned, _id: questionInput.sceneId }),
    ]);
    if (!session || !scene || scene.depth > session.maxDepth) return null;
    const path = [];
    let current = scene;
    let selectedChoice = null;
    while (current) {
      path.push({ sceneId: current.id, text: current.text, selectedChoice });
      if (current.depth === 1) {
        return current.id === session.rootSceneId?.toString() && !current.parentSceneId && !current.sourceChoiceId
          ? path.reverse() : null;
      }
      if (!current.parentSceneId || !current.sourceChoiceId) break;
      const parent = await StoryScene.findOne({ ...owned, _id: current.parentSceneId, depth: current.depth - 1 });
      const choice = parent?.choices.find(item => item.id === current.sourceChoiceId);
      if (!choice || parent.isEnding) break;
      selectedChoice = choice.label;
      current = parent;
    }
    return null;
  }

  const selector = job => ({ _id: job._id, ownerId: job.ownerId, sessionId: job.sessionId, sceneId: job.questionInput.sceneId });
  const completed = questionId => ({ status: 'succeeded', 'result.questionId': questionId });
  const interrupted = { status: 'interrupted', error: {
    code: 'ANSWER_INTERRUPTED', message: 'Tác vụ hỏi đáp bị gián đoạn.', retryable: false,
  } };

  async function work(job, claim) {
    const active = activeClaim(claim);
    const target = selector(job);
    try {
      let saved = await SceneQuestion.findOne(target);
      if (!saved) {
        const context = await contextFor(job);
        if (!context) {
          await finishOperation(GenerationOperation, active, { status: 'failed', error: {
            code: 'ANSWER_CONTEXT_UNAVAILABLE', message: 'Không tìm thấy đường đi của cảnh.', retryable: false,
          } });
          return;
        }
        const { question } = job.questionInput;
        const { output, result: value } = await trackUsage(AiUsage, job,
          { kind: 'answer', sceneId: target.sceneId, promptVersion: ANSWER_PROMPT_VERSION },
          () => answerQuestion({ question, context }), output => {
            const result = validateAnswer(output.value, context);
            const declined = output.value?.status === 'insufficient_context' && output.value.answer === null &&
              Array.isArray(output.value.evidence) && output.value.evidence.length === 0;
            return { result, outcome: result.status === 'answered' || declined ? 'ok' : 'rejected' };
          });
        if (!(await GenerationOperation.exists(activeClaim(claim)))) return;
        saved = await SceneQuestion.create({ ...target, question, ...value, model: output.model, promptVersion: ANSWER_PROMPT_VERSION });
      }
      if (queueAudio && saved.status === 'answered' && !saved.audio) {
        try {
          const audio = await queueAudio(saved);
          await SceneQuestion.updateOne({ ...target, 'audio.status': { $exists: false } }, {
            $set: { audio: { status: 'pending', voice: audio.audioVoice, operationId: audio._id, attempt: 1 } },
          });
        } catch (error) {
          // Keep the validated text; the owner can request audio later.
          console.error('Queue answer audio:', saved.id, error.name);
        }
      }
      await finishOperation(GenerationOperation, claim, completed(job._id));
    } catch (error) {
      console.error('Scene question:', job._id.toString(), error.name);
      await finishOperation(GenerationOperation, activeClaim(claim), isAiInterrupted(error) ? interrupted : {
        status: 'failed', error: { code: 'ANSWER_FAILED', message: 'Chưa trả lời được câu hỏi.', retryable: job.attempt < maxAttempts },
      });
    }
  }

  async function expire(now) {
    const filter = { kind: questionKind, status: 'running', leaseUntil: { $lte: now } };
    for (const job of await GenerationOperation.find(filter).limit(20).lean()) {
      const saved = await SceneQuestion.exists(selector(job));
      await finishOperation(GenerationOperation, { ...filter, _id: job._id, leaseToken: job.leaseToken }, saved ? completed(job._id) : interrupted);
    }
  }

  return { work, expire };
}
