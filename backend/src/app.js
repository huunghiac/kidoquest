import { randomUUID } from 'node:crypto';
import { readFileSync } from 'node:fs';
import express from 'express';

const openApiDocument = JSON.parse(readFileSync(new URL('../openapi.json', import.meta.url), 'utf8'));

export function createApp(isDatabaseReady, auth, opening) {
  const app = express();
  app.disable('x-powered-by');

  app.use((req, res, next) => {
    req.requestId = randomUUID();
    res.set('X-Request-Id', req.requestId);
    next();
  });

  app.get('/health', (req, res) => res.json({ status: 'ok' }));

  app.get('/openapi.json', (req, res) => res.json(openApiDocument));
  app.get('/api-docs', (req, res) => {
    res.type('html').send(`<!doctype html>
<html lang="vi">
  <head>
    <meta charset="utf-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1" />
    <title>KidoQuest API – Swagger UI</title>
    <link rel="stylesheet" href="https://unpkg.com/swagger-ui-dist@5/swagger-ui.css" />
    <style>body { margin: 0; } .topbar { display: none; }</style>
  </head>
  <body>
    <div id="swagger-ui"></div>
    <script src="https://unpkg.com/swagger-ui-dist@5/swagger-ui-bundle.js"></script>
    <script>
      window.onload = () => SwaggerUIBundle({ url: '/openapi.json', dom_id: '#swagger-ui', deepLinking: true });
    </script>
  </body>
</html>`);
  });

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
