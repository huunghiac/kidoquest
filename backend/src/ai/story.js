export const STORY_PROMPT_VERSION = 'opening-vi-v1';

export function parseOpeningScene(content) {
  if (typeof content !== 'string') throw new Error('AI returned no text.');
  const json = content.trim().replace(/^\x60{3}(?:json)?\s*([\s\S]*?)\s*\x60{3}$/i, '$1');
  let scene;
  try {
    scene = JSON.parse(json);
  } catch {
    throw new Error('AI did not return valid JSON.');
  }

  const text = typeof scene?.text === 'string' ? scene.text.trim() : '';
  const choices = Array.isArray(scene?.choices)
    ? scene.choices.map(choice => typeof choice === 'string' ? choice.trim() : '')
    : [];
  if (!text || text.length > 1500 || choices.length !== 2 ||
      choices.some(choice => !choice || choice.length > 120) ||
      choices[0].normalize('NFC').toLowerCase() === choices[1].normalize('NFC').toLowerCase()) {
    throw new Error('AI scene must have text and exactly two distinct choices.');
  }
  return { text, choices };
}

export async function generatePilotOpening(env = process.env, request = fetch, input) {
  const { AI_PROVIDER, AI_BASE_URL, AI_MODEL, AI_API_KEY } = env;
  if (AI_PROVIDER !== 'openai-compatible' || !AI_BASE_URL || !AI_MODEL || !AI_API_KEY) {
    throw new Error('Set AI_PROVIDER=openai-compatible, AI_BASE_URL, AI_MODEL and AI_API_KEY.');
  }

  const url = new URL(AI_BASE_URL);
  if (!['http:', 'https:'].includes(url.protocol) || url.username || url.password || url.search || url.hash ||
      (url.protocol === 'http:' && !['localhost', '127.0.0.1', '[::1]'].includes(url.hostname))) {
    throw new Error('AI_BASE_URL must use HTTPS or loopback HTTP.');
  }
  url.pathname = url.pathname.replace(/\/+$/, '') + '/chat/completions';

  const response = await request(url, {
    method: 'POST',
    headers: { Authorization: `Bearer ${AI_API_KEY}`, 'Content-Type': 'application/json' },
    signal: AbortSignal.timeout(45_000),
    redirect: 'error',
    body: JSON.stringify({
      model: AI_MODEL,
      stream: false,
      messages: [{
        role: 'user',
        content: input ? 'Viết cảnh mở đầu tiếng Việt cho thiếu nhi khoảng 70–110 từ. Nhân vật gặp bạn cần giúp đỡ. Dữ liệu tên và chủ đề: ' + JSON.stringify(input) + '. Dừng trước khi hành động. Chỉ trả JSON có text và choices (hai chuỗi khác nhau).' : 'Viết cảnh mở đầu khoảng 70–110 từ cho truyện tiếng Việt thiếu nhi. ' +
          'Thỏ Bông tìm thấy đèn lồng trong rừng và gặp một bạn cần giúp đỡ. ' +
          'Dừng trước khi nhân vật hành động và đưa ra hai lựa chọn khác nhau. ' +
          'Chỉ trả một đối tượng JSON dạng {"text":"…","choices":["…","…"]}.',
      }],
    }),
  });
  if (!response.ok) throw new Error(`AI request failed (HTTP ${response.status}).`);

  const result = await response.json();
  return {
    scene: parseOpeningScene(result.choices?.[0]?.message?.content),
    model: result.model ?? AI_MODEL,
    usage: result.usage ?? null,
  };
}