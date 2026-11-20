import { access } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import express from 'express';

const file = fileURLToPath(new URL('../build/pilot/story.mp3', import.meta.url));
const host = '127.0.0.1';
const port = 3001;

try {
  await access(file);
  const app = express();
  app.disable('x-powered-by');
  app.get('/story.mp3', (_req, res) => {
    res.set('Cache-Control', 'no-store');
    res.sendFile(file);
  });
  const server = app.listen(port, host, () => {
    console.log(`Pilot audio: http://${host}:${port}/story.mp3`);
  });
  server.on('error', error => {
    console.error('Could not start the pilot media server:', error.code);
    process.exitCode = 1;
  });
} catch {
  console.error('Run npm run pilot:tts in backend before serving the pilot audio.');
  process.exitCode = 1;
}