import { randomUUID } from 'node:crypto';
import express from 'express';

export function createApp(isDatabaseReady, auth, opening) {
  const app = express();
  app.disable('x-powered-by');

  app.use((req, res, next) => {
    req.requestId = randomUUID();
    res.set('X-Request-Id', req.requestId);
    next();
  });

  app.get('/health', (req, res) => res.json({ status: 'ok' }));

  app.get('/ready', async (req, res) => {
    const ready = await isDatabaseReady();
    res.status(ready ? 200 : 503).json({
      status: ready ? 'ready' : 'unavailable',
      database: ready ? 'connected' : 'unavailable',
    });
  });

  if (auth) app.use('/api/v1/auth', auth.router);
  if (opening) app.use('/api/v1', opening.router);

  app.use((req, res) => {
    res.status(404).json({
      error: { code: 'NOT_FOUND', message: 'Không tìm thấy đường dẫn.', retryable: false },
      requestId: req.requestId,
    });
  });

  app.use((error, req, res, next) => {
    if (res.headersSent) return next(error);
    console.error('Unexpected HTTP error', req.requestId, error.name);
    res.status(500).json({
      error: { code: 'INTERNAL_ERROR', message: 'Máy chủ gặp lỗi.', retryable: false },
      requestId: req.requestId,
    });
  });

  return app;
}