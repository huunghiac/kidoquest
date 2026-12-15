import { randomUUID } from 'node:crypto';
import { isAiInterrupted, trackUsage } from './ai-usage.js';
import { activeClaim, finishOperation } from './generation-operations.js';
import { BRANCH_PROMPT_VERSION, STORY_PROMPT_VERSION, parseBranchScene, parseOpeningResult, parseOpeningScene } from './ai/story.js';
import { getStoryTemplate } from './story-templates.js';

export const openingKind = 'create_session';
export const branchKind = 'choose_branch';
export const sceneLimit = 15;
export const maxAttempts = 3;
export const limitError = { code: 'SCENE_LIMIT_REACHED', message: 'Phiên đã đạt giới hạn 15 cảnh.', retryable: false };
const interrupted = { status: 'interrupted', error: {
  code: 'STORY_INTERRUPTED', message: 'Tác vụ sinh truyện bị gián đoạn.', retryable: false,
} };

export function createStoryWorker({ StorySession, StoryScene, GenerationOperation, AiUsage },
  { generate, generateNext, sceneAudio, autoAudio }) {
  async function recoverStories(now) {
    const expired = { kind: { $in: [openingKind, branchKind] }, status: 'running', leaseUntil: { $lte: now } };
    for (const job of await GenerationOperation.find(expired).limit(20).lean()) {
      const { ownerId, sessionId } = job;
      const scene = await StoryScene.findOne({ ownerId, sessionId, parentSceneId: job.parentSceneId ?? null,
        sourceChoiceId: job.sourceChoiceId ?? null });
      const claim = { ...expired, _id: job._id, leaseToken: job.leaseToken };
      if (scene) {
        // Repair only persisted work. Normal worker finds text and skips provider.
        await finishOperation(GenerationOperation, claim, { status: 'queued' });
      } else await finishOperation(GenerationOperation, claim, interrupted);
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
    const storyTemplate = getStoryTemplate(openingInput.storyTemplateId);
    let scene;
    try {
      const session = await StorySession.findOne({ _id: sessionId, ownerId }) ??
        await StorySession.create({
          _id: sessionId,
          ownerId,
          ...openingInput,
          title: storyTemplate?.title ?? 'Chuyến phiêu lưu của ' + openingInput.characterName,
        });
      scene = await StoryScene.findOne({ ...owned, parentSceneId: null, sourceChoiceId: null });
      if (!scene) {
        let output;
        let story;
        let promptVersion = STORY_PROMPT_VERSION;
        if (storyTemplate) {
          story = storyTemplate.opening;
          output = { model: 'kidoquest-sample-template' };
          promptVersion = `sample-template-${storyTemplate.id}-v1`;
        } else {
          const generated = await trackUsage(AiUsage, job,
            { kind: 'opening', promptVersion: STORY_PROMPT_VERSION }, () => generate(openingInput),
            output => ({ result: typeof output.scene?.title === 'string'
              ? parseOpeningResult(JSON.stringify(output.scene))
              : parseOpeningScene(JSON.stringify(output.scene)) }));
          output = generated.output;
          story = generated.result;
        }
        if (!(await GenerationOperation.exists(activeClaim(claim)))) return;
        const title = storyTemplate?.title ?? story.title ?? `Chuyến phiêu lưu của ${openingInput.characterName}`;
        if (session.title !== title) {
          await StorySession.updateOne({ _id: sessionId, ownerId }, { $set: { title } });
        }
        scene = await StoryScene.create({
          ...owned, depth: 1, text: story.text, isEnding: false,
          choices: story.choices.map(label => ({ id: randomUUID(), label })),
          model: output.model, promptVersion,
        });
      }
      if (!session.rootSceneId) {
        await StorySession.updateOne({ _id: sessionId, ownerId, rootSceneId: null }, {
          $set: { rootSceneId: scene.id, 'progress.sceneId': scene.id },
        });
      }
      const audioOperationId = await queueInitialAudio(scene);
      await finishOperation(GenerationOperation, claim, { status: 'succeeded', 'result.sceneId': scene.id,
        ...(audioOperationId && { audioOperationId }) });
    } catch (error) {
      console.error('Opening generation:', job.id ?? job._id.toString(), error.name);
      const result = scene ? { sceneId: scene.id } : undefined;
      const failure = isAiInterrupted(error) ? interrupted : { status: 'failed', error: {
        code: 'STORY_FAILED', message: 'Chưa hoàn tất cảnh đầu.', retryable: job.attempt < maxAttempts,
      } };
      await finishOperation(GenerationOperation, activeClaim(claim), result ? { ...failure, result } : failure);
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
          await finishOperation(GenerationOperation, claim, { status: 'failed', error: limitError });
          return;
        }
        const depth = parent.depth + 1;
        const isEnding = depth === session.maxDepth;
        const history = await branchContext(session, parent, sourceChoiceId);
        const { characterName, themeId, goalId, customTheme, customGoal, maxDepth, storyIdeaId } = session;
        const { output, result: story } = await trackUsage(AiUsage, job,
          { kind: 'branch', promptVersion: BRANCH_PROMPT_VERSION },
          () => generateNext({ characterName, themeId, goalId, customTheme, customGoal, storyIdeaId, maxDepth, depth, isEnding, history }),
          output => ({ result: parseBranchScene(JSON.stringify(output.scene), isEnding) }));
        if (!(await GenerationOperation.exists(activeClaim(claim)))) return;
        scene = await StoryScene.create({
          ...edge, depth, isEnding, text: story.text,
          choices: story.choices.map(label => ({ id: randomUUID(), label })),
          model: output.model, promptVersion: BRANCH_PROMPT_VERSION,
        });
      }
      const audioOperationId = await queueInitialAudio(scene);
      await finishOperation(GenerationOperation, claim, { status: 'succeeded', 'result.sceneId': scene.id,
        ...(audioOperationId && { audioOperationId }) });
    } catch (error) {
      console.error('Branch generation:', job._id.toString(), error.name);
      await finishOperation(GenerationOperation, activeClaim(claim), isAiInterrupted(error) ? interrupted : {
        status: 'failed', error: {
          code: 'STORY_FAILED', message: 'Chưa hoàn tất cảnh tiếp theo.', retryable: job.attempt < maxAttempts,
        },
      });
    }
  }

  return { expire: recoverStories, workOpening, workBranch };
}
