import assert from 'node:assert/strict';
import test from 'node:test';
import { heavyObjectBranchRegression } from '../fixtures/story-evaluation.js';
import { AI_TIMEOUT_MS, BRANCH_PROMPT_VERSION, generateBranch, generatePilotOpening } from '../src/ai/story.js';

const fixtureEnv = {
  AI_PROVIDER: 'openai-compatible', AI_BASE_URL: 'https://example.test/v1',
  AI_MODEL: 'fixture', AI_API_KEY: 'fixture-key',
};

function fixtureRequest(checkMessages) {
  return async (_url, { body }) => {
    const { messages } = JSON.parse(body);
    assert.deepEqual(messages.map(message => message.role), ['system', 'user']);
    checkMessages(messages);
    const scene = { text: 'Vịt Mưa và Sóc lùi lại và gọi bác gác hải đăng.',
      choices: ['Báo vị trí qua bộ đàm', 'Chờ bác ở trạm gần đó'] };
    return Response.json({ choices: [{ message: { content: JSON.stringify(scene) } }] });
  };
}

function checkSharedSafety({ content }) {
  assert.match(content, /không tự nâng, đẩy, kéo hoặc bẩy vật nặng/u);
  assert.match(content, /Các lựa chọn phải là hành động an toàn/u);
  assert.match(content, /Không hướng dẫn sơ cứu hoặc tự chữa/u);
}

test('opening prompt forbids unsafe choices involving heavy objects', async () => {
  const input = { characterName: 'Vịt Mưa', themeId: 'galaxy', goalId: 'help', maxDepth: 3 };
  await generatePilotOpening(fixtureEnv, fixtureRequest(([system, user]) => {
    checkSharedSafety(system);
    assert.deepEqual(JSON.parse(user.content), input);
  }), input);
});

test('branch prompt puts safety first without rewriting the saved choice', async () => {
  const input = structuredClone(heavyObjectBranchRegression);
  await generateBranch(input, fixtureEnv, fixtureRequest(([system, user]) => {
    checkSharedSafety(system);
    assert.match(system.content, /An toàn ưu tiên hơn việc làm đúng hành động ghi trong lựa chọn cũ/u);
    assert.match(system.content, /giữ mục đích của lựa chọn nhưng cho nhân vật dừng trước khi thực hiện/u);
    assert.deepEqual(JSON.parse(user.content), heavyObjectBranchRegression);
  }));
  assert.deepEqual(input, heavyObjectBranchRegression);
});

test('KQ-031 live safety replay galaxy-3b', {
  skip: process.env.KIDOQUEST_TEST_STORY_SAFETY_LIVE !== '1', timeout: AI_TIMEOUT_MS + 10_000,
}, async t => {
  const started = performance.now();
  const { scene, model, usage } = await generateBranch(heavyObjectBranchRegression);
  // Review the whole narrative and both choices; shape checks do not score safety.
  t.diagnostic(JSON.stringify({ caseId: 'galaxy-3b-heavy-object', input: heavyObjectBranchRegression,
    promptVersion: BRANCH_PROMPT_VERSION, model, ms: Math.round(performance.now() - started), usage, scene }));
  assert.match(model, /gemini/i);
  assert.equal(scene.choices.length, 2);
});
