export class ProviderConfigurationError extends Error {
  name = 'ProviderConfigurationError';
}

export function providerFailure(error, outcome, metadata) {
  const failure = new Error(error.message, { cause: error });
  failure.name = error.name;
  failure.providerUsage = { ...metadata, outcome };
  return failure;
}

export const isAiInterrupted = error => ['TimeoutError', 'AbortError', 'AIResponseInterrupted'].includes(error?.name);

const count = value => Number.isSafeInteger(value) && value >= 0 ? value : null;
const label = value => typeof value === 'string' ?
  value.replace(/[\u0000-\u001f\u007f-\u009f]/g, '').trim().slice(0, 128) || null : null;
const elapsed = started => Math.round(performance.now() - started);

async function recordUsage(AiUsage, job, fields, metadata, latencyMs, outcome) {
  try {
    await AiUsage.insertMany([{
      ownerId: job.ownerId, sessionId: job.sessionId, operationId: job._id, attempt: job.attempt,
      ...fields, provider: fields.kind === 'tts' ? 'azure_tts' : 'ai', outcome,
      model: label(metadata?.model) ?? label(fields.model),
      promptTokens: count(metadata?.usage?.prompt_tokens),
      completionTokens: count(metadata?.usage?.completion_tokens),
      totalTokens: count(metadata?.usage?.total_tokens),
      latencyMs: count(metadata?.latencyMs) ?? latencyMs,
    }], { timeoutMS: 1000 });
  } catch (error) {
    console.error('Record provider usage:', error.name);
  }
}

// Wrap the actual provider invocation, not the HTTP handler or the full job.
export async function trackUsage(AiUsage, job, fields, call, validate) {
  const started = performance.now();
  let output;
  let latencyMs;
  let result;
  let outcome;
  try {
    output = await call();
    latencyMs = elapsed(started);
    ({ result, outcome = 'ok' } = validate(output));
  } catch (error) {
    if (!(error instanceof ProviderConfigurationError)) {
      const status = latencyMs !== undefined ? 'rejected' : error?.providerUsage?.outcome ??
        (isAiInterrupted(error) ? 'interrupted' : 'failed');
      await recordUsage(AiUsage, job, fields, output ?? error?.providerUsage, latencyMs ?? elapsed(started), status);
    }
    throw error;
  }
  await recordUsage(AiUsage, job, fields, output, latencyMs, outcome);
  return { output, result };
}
