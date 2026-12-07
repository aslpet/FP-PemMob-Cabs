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
  /** "chat" untuk balasan chat singkat; selain itu dianggap permintaan panjang (itinerary, replan). */
  requestKind?: unknown;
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
  const timing = timingOverride ?? timingForRequestKind(body.requestKind);
  const payloadJson = JSON.stringify(body.payload);

  // Model yang kewalahan (503/500/504/timeout) atau tidak ada (404) tidak akan membaik dengan
  // API key lain, jadi tidak dicoba ulang. Key cadangan hanya berguna untuk 429 (kuota) dan 401/403.
  const skippedModels = new Set<string>();
  const startedAt = Date.now();

  let lastStatus = 502;
  let lastErrorBody = JSON.stringify({ error: { message: 'Gemini upstream error' } });
  let budgetExhausted = false;

  for (let k = 0; k < apiKeys.length && !budgetExhausted; k++) {
    const apiKey = apiKeys[k];
    const keySlot = k + 1;

    for (const model of models) {
      if (skippedModels.has(model)) {
        continue;
      }

      const remainingMs = timing.totalBudgetMs - (Date.now() - startedAt);
      if (remainingMs < timing.minAttemptMs) {
        budgetExhausted = true;
        console.log(JSON.stringify({ event: 'gemini_budget_exhausted', uid, model, keySlot }));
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
        // Timeout atau gangguan jaringan ke Google: anggap model sedang lambat, lanjut ke model berikutnya.
        const isTimeout = err instanceof Error && (err.name === 'TimeoutError' || err.name === 'AbortError');
        console.log(
          JSON.stringify({
            event: isTimeout ? 'gemini_attempt_timeout' : 'gemini_fetch_error',
            uid,
            model,
            keySlot,
          })
        );
        skippedModels.add(model);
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
            uid,
            model,
            keySlot,
            status: res.status,
            requestKind: body.requestKind === 'chat' ? 'chat' : 'long',
            elapsedMs: Date.now() - startedAt,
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
        if (res.status !== 429) {
          skippedModels.add(model);
        }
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
  return status === 500 || status === 503 || status === 504;
}
