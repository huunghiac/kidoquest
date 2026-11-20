import { readFile, writeFile } from 'node:fs/promises';
import { parseOpeningScene } from '../src/ai/story.js';

function escapeXml(value) {
  return value.replaceAll('&', '&amp;').replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;').replaceAll('"', '&quot;').replaceAll("'", '&apos;');
}

try {
  const { AZURE_SPEECH_REGION: region, AZURE_SPEECH_KEY: key } = process.env;
  const voice = process.env.AZURE_SPEECH_VOICE || 'vi-VN-HoaiMyNeural';
  if (!region || !/^[a-z0-9]+$/.test(region) || !key || !/^vi-VN-[A-Za-z]+Neural$/.test(voice)) {
    throw new Error('Set AZURE_SPEECH_REGION, AZURE_SPEECH_KEY and a Vietnamese AZURE_SPEECH_VOICE.');
  }
  const report = JSON.parse(await readFile('build/pilot/story.json', 'utf8'));
  const { text } = parseOpeningScene(JSON.stringify(report.scene));
  const startedAt = performance.now();
  const response = await fetch(`https://${region}.tts.speech.microsoft.com/cognitiveservices/v1`, {
    method: 'POST',
    redirect: 'error',
    signal: AbortSignal.timeout(30_000),
    headers: {
      'Ocp-Apim-Subscription-Key': key,
      'Content-Type': 'application/ssml+xml',
      'X-Microsoft-OutputFormat': 'audio-24khz-48kbitrate-mono-mp3',
    },
    body: `<speak version="1.0" xmlns="http://www.w3.org/2001/10/synthesis" xml:lang="vi-VN"><voice name="${voice}">${escapeXml(text)}</voice></speak>`,
  });
  if (!response.ok) throw new Error(`Azure Speech failed (HTTP ${response.status}).`);
  const audio = Buffer.from(await response.arrayBuffer());
  if (!audio.length || !response.headers.get('content-type')?.startsWith('audio/')) {
    throw new Error('Azure Speech did not return audio.');
  }
  await writeFile('build/pilot/story.mp3', audio);
  console.log(`Saved build/pilot/story.mp3 (${audio.length} bytes, ${voice}, ${Math.round(performance.now() - startedAt)} ms)`);
} catch (error) {
  console.error('TTS pilot failed:', error.message);
  process.exitCode = 1;
}