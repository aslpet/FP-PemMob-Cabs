import type { WorkerEnv } from './types.ts';

export const DEFAULT_GEMINI_MODELS = [
  'gemini-3.5-flash-lite',
  'gemini-3.1-flash-lite',
  'gemini-3.8-flash',
] as const;

const MODEL_REGEX = /^[a-zA-Z0-9._-]+$/;

interface GeminiProxyRequestBody {
  model?: unknown;
  fallbackModels?: unknown;
  payload?: unknown;
}

export function buildModelCascade(model?: unknown, fallbackModels?: unknown): string[] {
  const candidates: string[] = [];

  if (typeof model === 'string') {
    const trimmed = model.trim();
    if (trimmed && MODEL_REGEX.test(trimmed)) {
      candidates.push(trimmed);
    }
  }

  if (Array.isArray(fallbackModels)) {
    for (const item of fallbackModels) {
      if (typeof item === 'string') {
        const trimmed = item.trim();
        if (trimmed && MODEL_REGEX.test(trimmed)) {
          candidates.push(trimmed);
        }
      }
    }
  }

  if (candidates.length === 0) {
    return [...DEFAULT_GEMINI_MODELS];
  }

  return Array.from(new Set(candidates));
}

function jsonError(status: number, message: string): Response {
  return new Response(JSON.stringify({ error: { message } }), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

export async function handleGeminiProxy(
  request: Request,
  env: WorkerEnv,
  uid: string,
  fetcher: typeof fetch = fetch
): Promise<Response> {
  let body: GeminiProxyRequestBody;
  try {
    body = (await request.json()) as GeminiProxyRequestBody;
  } catch {
    return jsonError(400, 'Invalid JSON request body.');
  }

  if (!body || typeof body.payload !== 'object' || body.payload === null || Array.isArray(body.payload)) {
    return jsonError(400, 'Missing or invalid "payload" object.');
  }

  const apiKeys = [env.GEMINI_API_KEY?.trim(), env.GEMINI_API_KEY_FALLBACK?.trim()].filter(
    (k): k is string => Boolean(k && k.length > 0)
  );
  if (apiKeys.length === 0) {
    return jsonError(503, 'GEMINI_API_KEY belum dikonfigurasi di Cloudflare Workers Secrets.');
  }

  const models = buildModelCascade(body.model, body.fallbackModels);
  const payloadJson = JSON.stringify(body.payload);

  let lastStatus = 502;
  let lastErrorBody = JSON.stringify({ error: { message: 'Gemini upstream error' } });

  for (let k = 0; k < apiKeys.length; k++) {
    const apiKey = apiKeys[k];
    const keySlot = k + 1;

    for (const model of models) {
      const upstreamUrl =
        `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent?key=${encodeURIComponent(apiKey)}`;

      const res = await fetcher(upstreamUrl, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: payloadJson,
      });

      if (res.ok) {
        console.log(
          JSON.stringify({
            event: 'gemini_ok',
            uid,
            model,
            keySlot,
            status: res.status,
          })
        );
        return new Response(res.body, {
          status: res.status,
          headers: {
            'Content-Type': res.headers.get('Content-Type') ?? 'application/json',
            'X-Cabs-Gemini-Model': model,
            'X-Cabs-Key-Slot': String(keySlot),
          },
        });
      }

      lastStatus = res.status;
      lastErrorBody = await res.text();

      if (res.status === 401 || res.status === 403) {
        console.log(
          JSON.stringify({
            event: 'gemini_key_auth_error',
            uid,
            model,
            keySlot,
            status: res.status,
          })
        );
        // Key auth/restriction error: skip remaining models on this key and try fallback key
        break;
      }

      if (res.status === 429 || res.status === 503 || res.status === 404) {
        console.log(
          JSON.stringify({
            event: 'gemini_model_fallback',
            uid,
            model,
            keySlot,
            status: res.status,
          })
        );
        continue;
      }

      // Non-retryable upstream error (e.g., 400 Bad Request)
      console.log(
        JSON.stringify({
          event: 'gemini_non_retryable_error',
          uid,
          model,
          keySlot,
          status: res.status,
        })
      );
      return new Response(lastErrorBody, {
        status: res.status,
        headers: { 'Content-Type': 'application/json' },
      });
    }
  }

  return new Response(lastErrorBody, {
    status: lastStatus,
    headers: { 'Content-Type': 'application/json' },
  });
}
