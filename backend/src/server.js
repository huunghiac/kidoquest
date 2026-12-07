import mongoose from 'mongoose';
import { createApp } from './app.js';
import { createAuth } from './auth.js';
import { createOpeningApi } from './opening-api.js';

const host = process.env.HOST || '127.0.0.1';
const port = Number(process.env.PORT || 3000);
const mongoUri = process.env.MONGODB_URI;
if (!Number.isInteger(port) || port < 1 || port > 65535) {
  throw new Error('PORT must be an integer between 1 and 65535.');
}

mongoose.set('bufferCommands', false);

const auth = createAuth(mongoose.connection);
const opening = createOpeningApi(mongoose.connection, auth.requireAuth);

let initialized = false;
let shuttingDown = false;
let retryTimer;
let startup;

const app = createApp(async () => {
  if (!initialized || mongoose.connection.readyState !== 1) return false;
  try {
    await mongoose.connection.db.command({ ping: 1 }, { timeoutMS: 2000 });
    return true;
  } catch {
    return false;
  }
}, auth, opening);

const server = app.listen(port, host, () => {
  console.log(`KidoQuest listening at http://${host}:${port}`);
});

function connectDatabase() {
  startup = (async () => {
    try {
      if (mongoose.connection.readyState !== 1) {
        await mongoose.connect(mongoUri, { serverSelectionTimeoutMS: 4000 });
      }
      if (shuttingDown) return;
      await Promise.all([auth.initialize(), opening.initialize()]);
      if (shuttingDown) return;
      opening.start();
      initialized = true;
      console.log('MongoDB, auth and opening indexes ready.');
    } catch {
      if (shuttingDown) return;
      console.error('MongoDB not ready. Retrying in 5 seconds.');
      retryTimer = setTimeout(connectDatabase, 5000);
    }
  })();
}

if (mongoUri) connectDatabase();
else console.log('Set MONGODB_URI to enable database readiness.');

function shutdown() {
  if (shuttingDown) return;
  shuttingDown = true;
  clearTimeout(retryTimer);
  server.close(async () => {
    try {
      await startup;
      await opening.stop();
      await mongoose.disconnect();
    } catch {
      console.error('MongoDB shutdown failed.');
      process.exitCode = 1;
    }
  });
}

process.once('SIGINT', shutdown);
process.once('SIGTERM', shutdown);