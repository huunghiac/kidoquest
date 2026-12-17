import mongoose from 'mongoose';

const { Schema } = mongoose;
const id = { type: Schema.Types.ObjectId, required: true };
const optionalId = { type: Schema.Types.ObjectId, default: null };
const string = { type: String, required: true, trim: true };
const choice = new Schema({ id: string, label: string }, { _id: false });
const reference = { ownerId: id, sessionId: id };
const audio = new Schema({
  status: { type: String, enum: ['pending', 'ready', 'failed'], default: 'pending' },
  url: { type: String, default: null },
  voice: { type: String, default: null },
  contentHash: String, bytes: Number, attempt: Number, operationId: optionalId,
}, { _id: false });

export function createStoryModels(connection) {
  const session = new Schema({
    ownerId: id, characterName: { ...string, maxlength: 40 },
    themeId: { ...string, enum: ['forest', 'fantasy', 'galaxy'] },
    goalId: { ...string, default: 'help' },
    customTheme: { type: String, default: null, maxlength: 100 },
    customGoal: { type: String, default: null, maxlength: 100 },
    storyIdeaId: { type: String, default: null, maxlength: 60 },
    maxDepth: { type: Number, enum: [3, 5], default: 3 },
    title: { ...string, maxlength: 72 }, rootSceneId: optionalId, archived: { type: Boolean, default: false },
    progress: {
      sceneId: optionalId,
      positionMs: { type: Number, min: 0, default: 0 },
      revision: { type: Number, min: 0, default: 0 },
    },
  }, { timestamps: true });
  session.index({ ownerId: 1, archived: 1, updatedAt: -1, _id: -1 });

  const scene = new Schema({
    ...reference, parentSceneId: optionalId, sourceChoiceId: { type: String, default: null },
    depth: { type: Number, min: 1, max: 5, required: true, validate: Number.isInteger },
    text: { ...string, maxlength: 1500 },
    isEnding: { type: Boolean, required: true },
    choices: {
      type: [choice],
      validate(value) {
        return this.isEnding ? value.length === 0
          : value.length === 2 && value[0].id !== value[1].id && value[0].label !== value[1].label;
      },
    },
    audio: { type: audio, default: () => ({}) },
    promptVersion: String, model: String,
  }, { timestamps: true });
  scene.pre('validate', function () {
    if (this.depth === 1 ? this.parentSceneId || this.sourceChoiceId : !this.parentSceneId || !this.sourceChoiceId) {
      this.invalidate('parentSceneId', 'Root must have no parent or choice; descendants require both.');
    }
    if ((this.audio.status === 'ready') !== Boolean(this.audio.url)) {
      this.invalidate('audio.url', 'A media URL is required exactly when audio is ready.');
    }
  });
  scene.index({ sessionId: 1, parentSceneId: 1, sourceChoiceId: 1 }, { unique: true });
  scene.index({ ownerId: 1, sessionId: 1, depth: 1 });

  const operation = new Schema({
    ...reference, scopeKey: string, idempotencyKey: string, fingerprint: string,
    kind: { ...string, enum: ['create_session', 'choose_branch', 'create_audio', 'answer_question', 'create_answer_audio'] },
    parentSceneId: {
      type: Schema.Types.ObjectId, required() { return this.kind === 'choose_branch'; },
    },
    sourceChoiceId: {
      type: String, required() { return this.kind === 'choose_branch'; },
    },
    audioVoice: { type: String, required() { return ['create_audio', 'create_answer_audio'].includes(this.kind); } },
    audioAttempt: { type: Number, min: 1, max: 3, validate: Number.isInteger },
    audioOperationId: Schema.Types.ObjectId,
    status: { ...string, enum: ['queued', 'running', 'succeeded', 'failed', 'interrupted'], default: 'queued' },
    step: { ...string, enum: ['text', 'tts', 'upload', 'answer'] },
    attempt: { type: Number, min: 1, max: 3, default: 1, validate: Number.isInteger },
    openingInput: { type: new Schema({
      characterName: String, themeId: String, goalId: String, customTheme: String, customGoal: String,
      storyIdeaId: String, maxDepth: Number, storyTemplateId: String,
    }, { _id: false }), default: undefined },
    questionInput: { type: new Schema({ sceneId: id, question: { ...string, maxlength: 300 } }, { _id: false }),
      required() { return this.kind === 'answer_question'; } },
    retries: [{ _id: false, key: string, attempt: { type: Number, required: true } }],
    leaseUntil: Date, leaseToken: String,
    result: { sceneId: optionalId, questionId: optionalId },
    error: { code: String, message: String, retryable: Boolean },
  }, { timestamps: true });
  operation.index({ ownerId: 1, scopeKey: 1, idempotencyKey: 1 }, { unique: true });
  // One operation per branch, including failed jobs. Retry must reuse it.
  operation.index({ sessionId: 1, parentSceneId: 1, sourceChoiceId: 1 }, {
    unique: true, partialFilterExpression: { kind: 'choose_branch' },
  });
  operation.index({ sessionId: 1 }, {
    unique: true, partialFilterExpression: {
      kind: { $in: ['create_session', 'choose_branch'] }, status: { $in: ['queued', 'running'] },
    },
  });
  // Monotonic audio attempt per scene. Concurrent callers compete for the same slot.
  operation.index({ 'result.sceneId': 1, audioAttempt: -1 }, {
    unique: true, partialFilterExpression: { kind: 'create_audio' },
  });
  operation.index({ 'result.questionId': 1, audioAttempt: -1 }, {
    unique: true, partialFilterExpression: { kind: 'create_answer_audio' },
  });
  operation.index({ status: 1, leaseUntil: 1 });

  const evidence = new Schema({ sceneId: id, quote: string }, { _id: false });
  const question = new Schema({
    ...reference, sceneId: id, question: { ...string, maxlength: 300 }, answer: { type: String, default: null, maxlength: 600 },
    model: String, promptVersion: String,
    status: { ...string, enum: ['answered', 'insufficient_context'] },
    evidence: { type: [evidence], default: [] },
    audio: { type: audio, default: undefined },
  }, { timestamps: true });
  question.index({ ownerId: 1, sessionId: 1, sceneId: 1, createdAt: -1, _id: -1 });

  const usageCount = { type: Number, default: null, min: 0, validate: value => value === null || Number.isSafeInteger(value) };
  const usage = new Schema({
    ...reference, sceneId: optionalId, operationId: id,
    attempt: { type: Number, required: true, min: 1, max: 3, validate: Number.isInteger },
    kind: { ...string, enum: ['opening', 'branch', 'answer', 'tts'] },
    provider: { ...string, enum: ['ai', 'azure_tts'] },
    outcome: { ...string, enum: ['ok', 'rejected', 'failed', 'interrupted'] },
    model: { type: String, maxlength: 128, default: null }, promptVersion: String,
    promptTokens: usageCount, completionTokens: usageCount, totalTokens: usageCount, characters: usageCount,
    latencyMs: { ...usageCount, required: true },
  }, { timestamps: { createdAt: true, updatedAt: false }, bufferCommands: false });
  usage.index({ createdAt: -1 });
  usage.index({ sessionId: 1, createdAt: -1 });

  return Object.fromEntries(Object.entries({ StorySession: session, StoryScene: scene,
    GenerationOperation: operation, SceneQuestion: question, AiUsage: usage })
    .map(([name, schema]) => [name, connection.models[name] ?? connection.model(name, schema)]));
}
