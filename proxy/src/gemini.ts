import type { WorkerEnv } from './types.ts';

export const DEFAULT_GEMINI_MODELS = [
  'gemini-3.5-flash-lite',
  'gemini-3.1-flash-lite',
  'gemini-3.8-flash',
] as const;

export const DATABYTE_GATEWAY_URL = 'https://ai.databyte.co.id/gateway/v1/chat/completions';

const MODEL_REGEX = /^[a-zA-Z0-9][a-zA-Z0-9._-]*(?:\/[a-zA-Z0-9][a-zA-Z0-9._:-]*)?$/;

const CHAT_DATABYTE_MAX_TOKENS = 2048;
const LONG_DATABYTE_MAX_TOKENS = 6144;

interface GeminiProxyRequestBody {
  model?: unknown;
  fallbackModels?: unknown;
  payload?: unknown;
  /** "chat" untuk balasan chat singkat; selain itu dianggap permintaan panjang (itinerary, replan). */
  requestKind?: unknown;
}

export function isDatabyteModel(model: string): boolean {
  return model.includes('/');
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

export interface GeminiTiming {
  /** Batas waktu satu percobaan ke satu model. */
  attemptTimeoutMs: number;
  /**
   * Batas total semua percobaan. Harus lebih kecil dari readTimeout OkHttp di aplikasi (45 detik,
   * lihat GeminiApiClient.java), supaya aplikasi menerima jawaban error yang jelas, bukan timeout.
   */
  totalBudgetMs: number;
  /** Percobaan baru tidak dimulai jika sisa waktu kurang dari ini. */
  minAttemptMs: number;
}

/** Balasan chat: harus cepat. Total di bawah readTimeout chat aplikasi (45 detik). */
export const CHAT_GEMINI_TIMING: GeminiTiming = {
  attemptTimeoutMs: 20_000,
  totalBudgetMs: 38_000,
  minAttemptMs: 3_000,
};

/**
 * Permintaan panjang (finalisasi itinerary, replan). Output JSON-nya besar, dan di log produksi
 * satu percobaan bisa butuh ~25 detik. Total di bawah readTimeout panjang aplikasi (100 detik).
 * Juga dipakai untuk request tanpa requestKind (aplikasi versi lama), supaya tidak ada yang terpotong.
 */
export const LONG_GEMINI_TIMING: GeminiTiming = {
  attemptTimeoutMs: 45_000,
  totalBudgetMs: 90_000,
  minAttemptMs: 5_000,
};

export function timingForRequestKind(requestKind: unknown): GeminiTiming {
  return requestKind === 'chat' ? CHAT_GEMINI_TIMING : LONG_GEMINI_TIMING;
}

function isPlainObject(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function extractPartsText(parts: unknown): string {
  if (!Array.isArray(parts)) {
    return '';
  }
  const texts: string[] = [];
  for (const part of parts) {
    if (isPlainObject(part) && typeof part.text === 'string') {
      texts.push(part.text);
    }
  }
  return texts.join('\n');
}

export function geminiPayloadToOpenAiBody(
  model: string,
  payload: Record<string, unknown>,
  requestKind: 'chat' | 'long'
): Record<string, unknown> {
  const messages: Array<{ role: 'system' | 'user' | 'assistant'; content: string }> = [];

  if (isPlainObject(payload.systemInstruction)) {
    const sysText = extractPartsText(payload.systemInstruction.parts);
    if (sysText.trim().length > 0) {
      messages.push({ role: 'system', content: sysText });
    }
  }

  if (Array.isArray(payload.contents)) {
    for (const turn of payload.contents) {
      if (!isPlainObject(turn)) {
        continue;
      }
      const role =
        turn.role === 'model' ? 'assistant' : turn.role === 'system' ? 'system' : 'user';
      const content = extractPartsText(turn.parts);
      messages.push({ role, content });
    }
  }

  let temperature: number | undefined;
  let maxTokens = requestKind === 'chat' ? CHAT_DATABYTE_MAX_TOKENS : LONG_DATABYTE_MAX_TOKENS;

  if (isPlainObject(payload.generationConfig)) {
    const cfg = payload.generationConfig;
    if (typeof cfg.temperature === 'number' && Number.isFinite(cfg.temperature)) {
      temperature = cfg.temperature;
    }
    if (
      typeof cfg.maxOutputTokens === 'number' &&
      Number.isFinite(cfg.maxOutputTokens) &&
      cfg.maxOutputTokens > 0
    ) {
      maxTokens = Math.floor(cfg.maxOutputTokens);
    }
  }

  const openAiBody: Record<string, unknown> = {
    model,
    messages,
    max_tokens: maxTokens,
    stream: false,
  };

  if (temperature !== undefined) {
    openAiBody.temperature = temperature;
  }

  return openAiBody;
}

export interface OpenAiTranslatedResponse {
  body: Record<string, unknown>;
  usage?: {
    promptTokens?: number;
    completionTokens?: number;
    totalTokens?: number;
  };
}

export function openAiResponseToGeminiBody(openAiJson: unknown): OpenAiTranslatedResponse | null {
  if (!isPlainObject(openAiJson) || !Array.isArray(openAiJson.choices) || openAiJson.choices.length === 0) {
    return null;
  }

  const firstChoice = openAiJson.choices[0];
  if (!isPlainObject(firstChoice) || !isPlainObject(firstChoice.message)) {
    return null;
  }

  const rawContent = firstChoice.message.content;
  let text = '';
  if (typeof rawContent === 'string') {
    text = rawContent;
  } else if (Array.isArray(rawContent)) {
    const parts: string[] = [];
    for (const item of rawContent) {
      if (isPlainObject(item) && typeof item.text === 'string' && item.text.length > 0) {
        parts.push(item.text);
      }
    }
    text = parts.join('\n');
  }

  if (text.trim().length === 0) {
    return null;
  }

  const finishReason =
    typeof firstChoice.finish_reason === 'string' && firstChoice.finish_reason.length > 0
      ? firstChoice.finish_reason
      : 'STOP';

  const geminiBody: Record<string, unknown> = {
    candidates: [
      {
        content: {
          role: 'model',
          parts: [{ text }],
        },
        finishReason,
      },
    ],
  };

  let usage: OpenAiTranslatedResponse['usage'];
  if (isPlainObject(openAiJson.usage)) {
    const promptTokens =
      typeof openAiJson.usage.prompt_tokens === 'number'
        ? openAiJson.usage.prompt_tokens
        : undefined;
    const completionTokens =
      typeof openAiJson.usage.completion_tokens === 'number'
        ? openAiJson.usage.completion_tokens
        : undefined;
    const totalTokens =
      typeof openAiJson.usage.total_tokens === 'number' ? openAiJson.usage.total_tokens : undefined;

    if (
      promptTokens !== undefined ||
      completionTokens !== undefined ||
      totalTokens !== undefined
    ) {
      usage = { promptTokens, completionTokens, totalTokens };
      geminiBody.usageMetadata = {
        ...(promptTokens !== undefined ? { promptTokenCount: promptTokens } : {}),
        ...(completionTokens !== undefined ? { candidatesTokenCount: completionTokens } : {}),
        ...(totalTokens !== undefined ? { totalTokenCount: totalTokens } : {}),
      };
    }
  }

  return { body: geminiBody, ...(usage ? { usage } : {}) };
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
  fetcher: typeof fetch = fetch,
  timingOverride?: GeminiTiming
): Promise<Response> {
  let body: GeminiProxyRequestBody;
  try {
    body = (await request.json()) as GeminiProxyRequestBody;
  } catch {
    return jsonError(400, 'Invalid JSON request body.');
  }

  if (!isPlainObject(body) || !isPlainObject(body.payload)) {
    return jsonError(400, 'Missing or invalid "payload" object.');
  }

  const geminiApiKeys = [
    env.GEMINI_API_KEY?.trim(),
    env.GEMINI_API_KEY_FALLBACK?.trim(),
  ].filter((k): k is string => Boolean(k && k.length > 0));
  const databyteApiKey = env.DATABYTE_API_KEY?.trim() ?? '';

  const models = buildModelCascade(body.model, body.fallbackModels);
  const hasDatabyteModels = models.some(isDatabyteModel);
  const hasGeminiModels = models.some((m) => !isDatabyteModel(m));

  if (hasDatabyteModels && !hasGeminiModels && !databyteApiKey) {
    return jsonError(503, 'DATABYTE_API_KEY belum dikonfigurasi di Cloudflare Workers Secrets.');
  }
  if (hasGeminiModels && !hasDatabyteModels && geminiApiKeys.length === 0) {
    return jsonError(503, 'GEMINI_API_KEY belum dikonfigurasi di Cloudflare Workers Secrets.');
  }
  if (hasDatabyteModels && hasGeminiModels && !databyteApiKey && geminiApiKeys.length === 0) {
    return jsonError(503, 'API key AI belum dikonfigurasi di Cloudflare Workers Secrets.');
  }

  const requestKind: 'chat' | 'long' = body.requestKind === 'chat' ? 'chat' : 'long';
  const timing = timingOverride ?? timingForRequestKind(body.requestKind);
  const payloadJson = JSON.stringify(body.payload);

  let databyteKeyBlocked = !databyteApiKey;
  let geminiKeyIndex = 0;
  const geminiRateLimitedModels: string[] = [];
  const startedAt = Date.now();

  let lastStatus = 502;
  let lastErrorBody = JSON.stringify({ error: { message: 'AI upstream error' } });
  let budgetExhausted = false;

  // Pass 1: iterate models in priority order, routing each to DataByte or Google Gemini.
  for (const model of models) {
    if (budgetExhausted) {
      break;
    }

    const remainingMs = timing.totalBudgetMs - (Date.now() - startedAt);
    if (remainingMs < timing.minAttemptMs) {
      budgetExhausted = true;
      console.log(JSON.stringify({ event: 'gemini_budget_exhausted', uid, model }));
      break;
    }

    if (isDatabyteModel(model)) {
      if (databyteKeyBlocked) {
        continue;
      }

      const openAiBody = geminiPayloadToOpenAiBody(model, body.payload, requestKind);
      let res: Response;
      try {
        res = await fetcher(DATABYTE_GATEWAY_URL, {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            Authorization: `Bearer ${databyteApiKey}`,
            'x-databyte-billing': 'gateway',
          },
          body: JSON.stringify(openAiBody),
          signal: AbortSignal.timeout(Math.min(timing.attemptTimeoutMs, remainingMs)),
        });
      } catch (err) {
        const isTimeout =
          err instanceof Error && (err.name === 'TimeoutError' || err.name === 'AbortError');
        console.log(
          JSON.stringify({
            event: isTimeout ? 'gemini_attempt_timeout' : 'gemini_fetch_error',
            provider: 'databyte',
            uid,
            model,
          })
        );
        lastStatus = 504;
        lastErrorBody = JSON.stringify({
          error: { message: `AI timeout: model ${model} tidak merespons tepat waktu.` },
        });
        continue;
      }

      if (res.ok) {
        let parsedJson: unknown;
        try {
          parsedJson = await res.json();
        } catch {
          parsedJson = null;
        }
        const translated = openAiResponseToGeminiBody(parsedJson);
        if (!translated) {
          console.log(
            JSON.stringify({
              event: 'gemini_model_fallback',
              provider: 'databyte',
              uid,
              model,
              reason: 'empty_or_invalid_response',
            })
          );
          lastStatus = 502;
          lastErrorBody = JSON.stringify({
            error: { message: `Model ${model} mengembalikan respons kosong atau tidak valid.` },
          });
          continue;
        }

        console.log(
          JSON.stringify({
            event: 'gemini_ok',
            provider: 'databyte',
            uid,
            model,
            keySlot: 1,
            status: res.status,
            requestKind,
            elapsedMs: Date.now() - startedAt,
            ...(translated.usage ? { usage: translated.usage } : {}),
          })
        );
        return new Response(JSON.stringify(translated.body), {
          status: 200,
          headers: {
            'Content-Type': 'application/json',
            'X-Cabs-Gemini-Model': model,
            'X-Cabs-Key-Slot': '1',
            'X-Cabs-Provider': 'databyte',
          },
        });
      }

      lastStatus = res.status;
      lastErrorBody = await res.text();

      if (res.status === 401 || res.status === 402) {
        console.log(
          JSON.stringify({
            event: 'databyte_key_error',
            provider: 'databyte',
            uid,
            model,
            status: res.status,
          })
        );
        databyteKeyBlocked = true;
        continue;
      }

      if (res.status === 403 || res.status === 404 || res.status === 429 || isOverloadStatus(res.status)) {
        console.log(
          JSON.stringify({
            event: 'gemini_model_fallback',
            provider: 'databyte',
            uid,
            model,
            status: res.status,
          })
        );
        continue;
      }

      console.log(
        JSON.stringify({
          event: 'gemini_non_retryable_error',
          provider: 'databyte',
          uid,
          model,
          status: res.status,
        })
      );
      return new Response(lastErrorBody, {
        status: res.status,
        headers: { 'Content-Type': 'application/json' },
      });
    }

    // Google Gemini direct model
    if (geminiApiKeys.length === 0) {
      continue;
    }

    while (geminiKeyIndex < geminiApiKeys.length) {
      const iterRemainingMs = timing.totalBudgetMs - (Date.now() - startedAt);
      if (iterRemainingMs < timing.minAttemptMs) {
        budgetExhausted = true;
        console.log(
          JSON.stringify({
            event: 'gemini_budget_exhausted',
            uid,
            model,
            keySlot: geminiKeyIndex + 1,
          })
        );
        break;
      }

      const apiKey = geminiApiKeys[geminiKeyIndex];
      const keySlot = geminiKeyIndex + 1;
      const upstreamUrl =
        `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent?key=${encodeURIComponent(apiKey)}`;

      let res: Response;
      try {
        res = await fetcher(upstreamUrl, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: payloadJson,
          signal: AbortSignal.timeout(Math.min(timing.attemptTimeoutMs, iterRemainingMs)),
        });
      } catch (err) {
        const isTimeout =
          err instanceof Error && (err.name === 'TimeoutError' || err.name === 'AbortError');
        console.log(
          JSON.stringify({
            event: isTimeout ? 'gemini_attempt_timeout' : 'gemini_fetch_error',
            provider: 'gemini',
            uid,
            model,
            keySlot,
          })
        );
        lastStatus = 504;
        lastErrorBody = JSON.stringify({
          error: { message: `Gemini timeout: model ${model} tidak merespons tepat waktu.` },
        });
        break;
      }

      if (res.ok) {
        console.log(
          JSON.stringify({
            event: 'gemini_ok',
            provider: 'gemini',
            uid,
            model,
            keySlot,
            status: res.status,
            requestKind,
            elapsedMs: Date.now() - startedAt,
          })
        );
        return new Response(res.body, {
          status: res.status,
          headers: {
            'Content-Type': res.headers.get('Content-Type') ?? 'application/json',
            'X-Cabs-Gemini-Model': model,
            'X-Cabs-Key-Slot': String(keySlot),
            'X-Cabs-Provider': 'gemini',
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
        geminiKeyIndex++;
        continue;
      }

      if (res.status === 429) {
        console.log(
          JSON.stringify({
            event: 'gemini_model_fallback',
            uid,
            model,
            keySlot,
            status: res.status,
          })
        );
        if (geminiKeyIndex === 0 && geminiApiKeys.length > 1) {
          geminiRateLimitedModels.push(model);
        }
        break;
      }

      if (res.status === 404 || isOverloadStatus(res.status)) {
        console.log(
          JSON.stringify({
            event: 'gemini_model_fallback',
            uid,
            model,
            keySlot,
            status: res.status,
          })
        );
        break;
      }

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

  // Pass 2: if primary Gemini key hit 429 on some models, retry those models on fallback key.
  if (
    !budgetExhausted &&
    geminiKeyIndex === 0 &&
    geminiApiKeys.length > 1 &&
    geminiRateLimitedModels.length > 0
  ) {
    geminiKeyIndex = 1;
    const apiKey = geminiApiKeys[geminiKeyIndex];
    const keySlot = 2;

    for (const model of geminiRateLimitedModels) {
      const remainingMs = timing.totalBudgetMs - (Date.now() - startedAt);
      if (remainingMs < timing.minAttemptMs) {
        console.log(
          JSON.stringify({ event: 'gemini_budget_exhausted', uid, model, keySlot })
        );
        break;
      }

      const upstreamUrl =
        `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent?key=${encodeURIComponent(apiKey)}`;

      let res: Response;
      try {
        res = await fetcher(upstreamUrl, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: payloadJson,
          signal: AbortSignal.timeout(Math.min(timing.attemptTimeoutMs, remainingMs)),
        });
      } catch (err) {
        const isTimeout =
          err instanceof Error && (err.name === 'TimeoutError' || err.name === 'AbortError');
        console.log(
          JSON.stringify({
            event: isTimeout ? 'gemini_attempt_timeout' : 'gemini_fetch_error',
            provider: 'gemini',
            uid,
            model,
            keySlot,
          })
        );
        lastStatus = 504;
        lastErrorBody = JSON.stringify({
          error: { message: `Gemini timeout: model ${model} tidak merespons tepat waktu.` },
        });
        continue;
      }

      if (res.ok) {
        console.log(
          JSON.stringify({
            event: 'gemini_ok',
            provider: 'gemini',
            uid,
            model,
            keySlot,
            status: res.status,
            requestKind,
            elapsedMs: Date.now() - startedAt,
          })
        );
        return new Response(res.body, {
          status: res.status,
          headers: {
            'Content-Type': res.headers.get('Content-Type') ?? 'application/json',
            'X-Cabs-Gemini-Model': model,
            'X-Cabs-Key-Slot': String(keySlot),
            'X-Cabs-Provider': 'gemini',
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
        break;
      }

      if (res.status === 429 || res.status === 404 || isOverloadStatus(res.status)) {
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

  // Semua model gagal karena lambat/timeout: kirim 503 supaya aplikasi menampilkan "AI sedang sibuk".
  if (lastStatus === 504) {
    lastStatus = 503;
  }

  return new Response(lastErrorBody, {
    status: lastStatus,
    headers: { 'Content-Type': 'application/json' },
  });
}

function isOverloadStatus(status: number): boolean {
  return status === 500 || status === 502 || status === 503 || status === 504;
}
