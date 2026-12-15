import { ProviderConfigurationError } from '../ai-usage.js';
import { execFile as execFileCallback } from 'node:child_process';
import { mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { promisify } from 'node:util';

const execFile = promisify(execFileCallback);
const offlineVoice = 'offline-windows-sapi';

const defaultVoice = 'vi-VN-Harper:MAI-Voice-2.1';
// Keep style tied to the stored voice so retries and cached audio use the same preset.
const voiceStyles = new Map([
  [defaultVoice, 'audiobook'],
  ['vi-VN-Harper:MAI-Voice-2.1-Flash', 'audiobook'],
  ['vi-VN-Grant:MAI-Voice-2.1', 'narrator'],
  ['vi-VN-Grant:MAI-Voice-2.1-Flash', 'narrator'],
  ['vi-VN-HoaiMy:DragonLatestNeural', null],
]);

function escapeXml(value) {
  return value.replaceAll('&', '&amp;').replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;').replaceAll('"', '&quot;').replaceAll("'", '&apos;');
}

export function speechVoice() {
  if (process.env.KIDOQUEST_DEMO_MODE === '1') return offlineVoice;
  return process.env.AZURE_SPEECH_VOICE || defaultVoice;
}

async function synthesizeOffline(text, voice) {
  const directory = await mkdtemp(join(tmpdir(), 'kidoquest-demo-'));
  const textFile = join(directory, 'scene.txt');
  const waveFile = join(directory, 'scene.wav');
  const script = [
    "$ErrorActionPreference = 'Stop'",
    'Add-Type -AssemblyName System.Speech',
    '$synth = New-Object System.Speech.Synthesis.SpeechSynthesizer',
    'try {',
    '  $text = [IO.File]::ReadAllText($env:KQ_DEMO_TEXT_FILE, [Text.Encoding]::UTF8)',
    "  $synth.SelectVoice('Microsoft Zira Desktop')",
    '  $synth.SetOutputToWaveFile($env:KQ_DEMO_WAVE_FILE)',
    '  $synth.Speak($text)',
    '} finally { $synth.Dispose() }',
  ].join('\n');
  try {
    await writeFile(textFile, text, 'utf8');
    const encodedScript = Buffer.from(script, 'utf16le').toString('base64');
    await execFile('powershell.exe', ['-NoLogo', '-NoProfile', '-NonInteractive', '-EncodedCommand', encodedScript], {
      windowsHide: true,
      timeout: 30_000,
      env: {
        SystemRoot: process.env.SystemRoot ?? 'C:\\Windows',
        PATH: process.env.PATH,
        KQ_DEMO_TEXT_FILE: textFile,
        KQ_DEMO_WAVE_FILE: waveFile,
      },
    });
    const audio = await readFile(waveFile);
    if (audio.subarray(0, 4).toString() !== 'RIFF' || audio.subarray(8, 12).toString() !== 'WAVE') {
      throw new Error('Windows offline speech did not return WAV audio.');
    }
    return { audio, voice };
  } finally {
    await rm(directory, { recursive: true, force: true });
  }
}

export async function synthesize(text, voice = speechVoice()) {
  if (process.env.KIDOQUEST_DEMO_MODE === '1') return synthesizeOffline(text, voice);
  const { AZURE_SPEECH_REGION: region, AZURE_SPEECH_KEY: key } = process.env;
  if (!region || !/^[a-z0-9]+$/.test(region) || !key ||
      !(voiceStyles.has(voice) || /^vi-VN-[A-Za-z]+Neural$/.test(voice))) {
    throw new ProviderConfigurationError('Set AZURE_SPEECH_REGION, AZURE_SPEECH_KEY and a supported Vietnamese AZURE_SPEECH_VOICE.');
  }
  const style = voiceStyles.get(voice);
  const namespace = style ? ' xmlns:mstts="https://www.w3.org/2001/mstts"' : '';
  const escaped = escapeXml(text);
  const content = style ? `<mstts:express-as style="${style}">${escaped}</mstts:express-as>` : escaped;
  const response = await fetch(`https://${region}.tts.speech.microsoft.com/cognitiveservices/v1`, {
    method: 'POST',
    redirect: 'error',
    signal: AbortSignal.timeout(30_000),
    headers: {
      'Ocp-Apim-Subscription-Key': key,
      'Content-Type': 'application/ssml+xml',
      'X-Microsoft-OutputFormat': 'audio-24khz-48kbitrate-mono-mp3',
    },
    body: `<speak version="1.0" xmlns="http://www.w3.org/2001/10/synthesis"${namespace} xml:lang="vi-VN"><voice name="${voice}">${content}</voice></speak>`,
  });
  if (!response.ok) throw new Error(`Azure Speech failed (HTTP ${response.status}).`);
  const audio = Buffer.from(await response.arrayBuffer());
  if (!audio.length || !response.headers.get('content-type')?.startsWith('audio/')) {
    throw new Error('Azure Speech did not return audio.');
  }
  return { audio, voice };
}
