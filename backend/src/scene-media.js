import { createHash, randomUUID } from 'node:crypto';
import { link, mkdir, rm, stat, writeFile } from 'node:fs/promises';
import { dirname, join, resolve } from 'node:path';

export const textHash = text => createHash('sha256').update(text).digest('hex');
export const audioExtension = () => process.env.KIDOQUEST_DEMO_MODE === '1' ? 'wav' : 'mp3';
export const audioUrl = (sessionId, sceneId) => `/api/v1/sessions/${sessionId}/scenes/${sceneId}/audio.${audioExtension()}`;

export const answerAudioUrl = (sessionId, sceneId, questionId) =>
  `/api/v1/sessions/${sessionId}/scenes/${sceneId}/questions/${questionId}/audio.${audioExtension()}`;

export function createSceneMedia(directory = process.env.STORY_MEDIA_DIR || 'build/story-audio') {
  const root = resolve(directory);
  function file(sceneId, hash, voice) {
    const key = textHash(`${hash}:${voice}`);
    return join(root, String(sceneId), `${key}.${audioExtension()}`);
  }
  async function save(sceneId, hash, voice, bytes) {
    if (!Buffer.isBuffer(bytes) || !bytes.length) throw new Error('Missing audio bytes.');
    const target = file(sceneId, hash, voice);
    await mkdir(dirname(target), { recursive: true });
    const temporary = `${target}.${randomUUID()}.tmp`;
    try {
      await writeFile(temporary, bytes, { flag: 'wx' });
      // Publish complete bytes without overwriting a file from another attempt.
      await link(temporary, target);
    } catch (error) {
      if (error.code !== 'EEXIST') throw error;
    } finally {
      await rm(temporary, { force: true });
    }
  }
  async function size(sceneId, hash, voice) {
    try {
      const info = await stat(file(sceneId, hash, voice));
      return info.isFile() ? info.size : 0;
    } catch (error) {
      if (error.code !== 'ENOENT') throw error;
      return 0;
    }
  }
  return { file, save, size };
}
