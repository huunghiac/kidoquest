import assert from 'node:assert/strict';
import test from 'node:test';
import { ProviderConfigurationError } from '../src/ai-usage.js';
import { speechVoice, synthesize } from '../src/ai/speech.js';

const harper = 'vi-VN-Harper:MAI-Voice-2.1';
const hoaiMy = 'vi-VN-HoaiMyNeural';
const fixtureAudio = Buffer.from('ID3 fixture');

function mockAzure(t, configuredVoice) {
  const keys = ['AZURE_SPEECH_REGION', 'AZURE_SPEECH_KEY', 'AZURE_SPEECH_VOICE', 'KIDOQUEST_DEMO_MODE'];
  const previous = keys.map(key => [key, process.env[key]]);
  t.after(() => {
    for (const [key, value] of previous) {
      if (value === undefined) delete process.env[key];
      else process.env[key] = value;
    }
  });
  delete process.env.KIDOQUEST_DEMO_MODE;
  process.env.AZURE_SPEECH_REGION = 'eastus';
  process.env.AZURE_SPEECH_KEY = 'fixture-key';
  if (configuredVoice === undefined) delete process.env.AZURE_SPEECH_VOICE;
  else process.env.AZURE_SPEECH_VOICE = configuredVoice;
  return t.mock.method(globalThis, 'fetch', async () =>
    new Response(fixtureAudio, { headers: { 'Content-Type': 'audio/mpeg' } }));
}

test('Azure TTS defaults to Harper audiobook and escapes the scene text', async t => {
  const fetchMock = mockAzure(t);
  assert.equal(speechVoice(), harper);
  assert.deepEqual(await synthesize(`Sóc nói: "<Cừu & Nhím>" 'ơi'`), { audio: fixtureAudio, voice: harper });
  assert.equal(fetchMock.mock.callCount(), 1);
  const [url, request] = fetchMock.mock.calls[0].arguments;
  assert.equal(url, 'https://eastus.tts.speech.microsoft.com/cognitiveservices/v1');
  assert.equal(request.headers['X-Microsoft-OutputFormat'], 'audio-24khz-48kbitrate-mono-mp3');
  assert.equal(request.body,
    `<speak version="1.0" xmlns="http://www.w3.org/2001/10/synthesis" xmlns:mstts="https://www.w3.org/2001/mstts" xml:lang="vi-VN"><voice name="${harper}"><mstts:express-as style="audiobook">Sóc nói: &quot;&lt;Cừu &amp; Nhím&gt;&quot; &apos;ơi&apos;</mstts:express-as></voice></speak>`);
});

test('Azure TTS retains configured and stored voice choices', async t => {
  const fetchMock = mockAzure(t, hoaiMy);
  assert.equal(speechVoice(), hoaiMy);
  assert.equal((await synthesize('Cừu Bông.')).voice, hoaiMy);
  assert.match(fetchMock.mock.calls[0].arguments[1].body, /<voice name="vi-VN-HoaiMyNeural">Cừu Bông\.<\/voice>/);
  assert.doesNotMatch(fetchMock.mock.calls[0].arguments[1].body, /mstts/);

  process.env.AZURE_SPEECH_VOICE = harper;
  assert.equal((await synthesize('Sóc Nâu.', hoaiMy)).voice, hoaiMy);
  assert.doesNotMatch(fetchMock.mock.calls[1].arguments[1].body, /mstts/);
  assert.equal((await synthesize('Sóc Nâu.', 'vi-VN-Grant:MAI-Voice-2.1')).voice, 'vi-VN-Grant:MAI-Voice-2.1');
  assert.match(fetchMock.mock.calls[2].arguments[1].body, /<mstts:express-as style="narrator">Sóc Nâu\.<\/mstts:express-as>/);
});

test('Offline demo uses Windows speech instead of the Azure voice', t => {
  mockAzure(t, harper);
  process.env.KIDOQUEST_DEMO_MODE = '1';
  assert.equal(speechVoice(), 'offline-windows-sapi');
});

test('Azure TTS rejects unsupported voice names before sending a request', async t => {
  const fetchMock = mockAzure(t, 'vi-VN-Unknown:MAI-Voice-2.1');
  await assert.rejects(synthesize('Cừu Bông.'), ProviderConfigurationError);
  await assert.rejects(synthesize('Cừu Bông.', `${harper}"`), ProviderConfigurationError);
  assert.equal(fetchMock.mock.callCount(), 0);
});
