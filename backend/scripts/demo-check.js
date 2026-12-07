import mongoose from 'mongoose';

const env = process.env;

async function check(label, run) {
  try {
    await run();
    console.log(`${label}: OK`);
  } catch (error) {
    console.error(`${label}: FAIL (${error.checkMessage ?? 'kiểm tra cấu hình và kết nối'})`);
    process.exitCode = 1;
  }
}

function requireCheck(ok, checkMessage) {
  if (!ok) throw Object.assign(new Error(), { checkMessage });
}

await Promise.all([
  check('MongoDB', async () => {
    requireCheck(env.MONGODB_URI, 'thiếu MONGODB_URI');
    const connection = mongoose.createConnection(env.MONGODB_URI, { serverSelectionTimeoutMS: 4000 });
    try {
      await connection.asPromise();
      await connection.db.command({ ping: 1 }, { timeoutMS: 2000 });
    } finally {
      await connection.close();
    }
  }),
  check('9Router /v1/models', async () => {
    requireCheck(env.AI_PROVIDER === 'openai-compatible' && env.AI_API_KEY && env.AI_MODEL && env.AI_BASE_URL,
      'thiếu cấu hình AI tương thích OpenAI');
    const url = new URL(env.AI_BASE_URL);
    requireCheck(!url.username && !url.password && !url.search && !url.hash &&
      (url.protocol === 'https:' || (url.protocol === 'http:' && ['localhost', '127.0.0.1', '[::1]'].includes(url.hostname))),
    'AI_BASE_URL phải là HTTPS hoặc HTTP loopback');
    url.pathname = url.pathname.replace(/\/+$/, '') + '/models';
    const response = await fetch(url, { headers: { Authorization: `Bearer ${env.AI_API_KEY}` },
      redirect: 'error', signal: AbortSignal.timeout(6000) });
    requireCheck(response.ok, `HTTP ${response.status}`);
    const result = await response.json();
    requireCheck(Array.isArray(result.data) && result.data.some(item => item?.id === env.AI_MODEL),
      'không tìm thấy AI_MODEL');
  }),
  check('Azure Speech issueToken', async () => {
    const { AZURE_SPEECH_REGION: region, AZURE_SPEECH_KEY: key } = env;
    requireCheck(/^[a-z0-9]+$/.test(region ?? '') && key, 'thiếu hoặc sai cấu hình Azure Speech');
    const response = await fetch(`https://${region}.api.cognitive.microsoft.com/sts/v1.0/issueToken`, {
      method: 'POST', headers: { 'Ocp-Apim-Subscription-Key': key, 'Content-Length': '0' },
      redirect: 'error', signal: AbortSignal.timeout(10000),
    });
    await response.body?.cancel();
    requireCheck(response.ok, `HTTP ${response.status}`);
  }),
]);
