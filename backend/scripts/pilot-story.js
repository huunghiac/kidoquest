import { mkdir, writeFile } from 'node:fs/promises';
import { generatePilotOpening, STORY_PROMPT_VERSION } from '../src/ai/story.js';

try {
  const startedAt = performance.now();
  const result = await generatePilotOpening();
  const report = {
    ...result,
    promptVersion: STORY_PROMPT_VERSION,
    elapsedMs: Math.round(performance.now() - startedAt),
  };
  await mkdir('build/pilot', { recursive: true });
  await writeFile('build/pilot/story.json', JSON.stringify(report, null, 2) + '\n');
  console.log(JSON.stringify(report, null, 2));
  console.log('Saved build/pilot/story.json');
} catch (error) {
  console.error('Story pilot failed:', error.message);
  process.exitCode = 1;
}