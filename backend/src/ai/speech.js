import { ProviderConfigurationError } from '../ai-usage.js';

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
  return process.env.AZURE_SPEECH_VOICE || defaultVoice;
}

export async function synthesize(text, voice = speechVoice()) {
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
