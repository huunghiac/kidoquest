import { readFile, writeFile } from 'node:fs/promises';
import { parseOpeningScene } from '../src/ai/story.js';

import { synthesize } from '../src/ai/speech.js';

try {
  const report = JSON.parse(await readFile('build/pilot/story.json', 'utf8'));
  const { text } = parseOpeningScene(JSON.stringify(report.scene));
  const startedAt = performance.now();
  const { audio, voice } = await synthesize(text);
  await writeFile('build/pilot/story.mp3', audio);
  console.log(`Saved build/pilot/story.mp3 (${audio.length} bytes, ${voice}, ${Math.round(performance.now() - startedAt)} ms)`);
} catch (error) {
  console.error('TTS pilot failed:', error.message);
  process.exitCode = 1;
}