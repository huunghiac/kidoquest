import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import test from 'node:test';
import mongoose from 'mongoose';
import { createStoryModels } from '../src/story-models.js';

test('MongoDB protects story branches and scopes reads to their owner',
  { skip: !process.env.MONGODB_TEST_URI }, async () => {
    const connection = mongoose.createConnection(process.env.MONGODB_TEST_URI, {
      dbName: 'kidoquest_test_' + randomUUID().replaceAll('-', ''),
      serverSelectionTimeoutMS: 5000,
    });
    try {
      await connection.asPromise();
      const models = createStoryModels(connection);
      await Promise.all(Object.values(models).map(model => model.init()));
      const { StorySession, StoryScene, GenerationOperation } = models;
      const ownerId = new mongoose.Types.ObjectId();
      const stranger = new mongoose.Types.ObjectId();
      const session = await StorySession.create({ ownerId, title: 'Rừng', characterName: 'Bông', themeId: 'forest' });
      const common = { ownerId, sessionId: session.id, text: 'Thỏ gặp Sóc.', isEnding: false,
        choices: [{ id: 'a', label: 'Đi' }, { id: 'b', label: 'Ở lại' }] };
      const root = await StoryScene.create({ ...common, depth: 1 });
      await assert.rejects(StoryScene.create({ ...common, depth: 1 }), { code: 11000 });
      const child = { ...common, parentSceneId: root.id, sourceChoiceId: 'a', depth: 2 };
      const outcomes = await Promise.allSettled([StoryScene.create(child), StoryScene.create(child)]);
      assert.equal(outcomes.filter(result => result.status === 'fulfilled').length, 1);
      assert.equal(outcomes.find(result => result.status === 'rejected').reason.code, 11000);
      await StoryScene.create({ ...child, sourceChoiceId: 'b' });
      assert.equal(await StoryScene.countDocuments({ ownerId, sessionId: session.id }), 3);
      assert.equal(await StoryScene.countDocuments({ ownerId: stranger, sessionId: session.id }), 0);
      const job = { ownerId, sessionId: session.id, scopeKey: 'sessions', idempotencyKey: 'one',
        fingerprint: 'payload', kind: 'create_session', step: 'text' };
      await GenerationOperation.create(job);
      await assert.rejects(GenerationOperation.create(job), { code: 11000 });
      assert.equal(await StorySession.findOne({ _id: session.id, ownerId: stranger }), null);
    } finally {
      if (connection.readyState === 1) await connection.dropDatabase();
      await connection.close();
    }
  });