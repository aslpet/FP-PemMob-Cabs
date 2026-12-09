import assert from 'node:assert/strict';
import test from 'node:test';
import { AuthError } from '../src/auth.ts';
import {
  buildModelCascade,
  CHAT_GEMINI_TIMING,
  DATABYTE_GATEWAY_URL,
  DEFAULT_GEMINI_MODELS,
  LONG_GEMINI_TIMING,
  timingForRequestKind,
} from '../src/gemini.ts';
import { createHandler } from '../src/index.ts';
import type { WorkerEnv } from '../src/types.ts';

const baseEnv: WorkerEnv = {
  FIREBASE_PROJECT_ID: 'fp-cabs',
  GEMINI_API_KEY: 'primary-gemini-key',
  GEMINI_API_KEY_FALLBACK: 'fallback-gemini-key',
  TOMTOM_API_KEY: 'tomtom-secret-key',
};

test('GET /health returns 200 ok without auth', async () => {
  const handler = createHandler();
  const res = await handler(new Request('https://proxy.test/health'), baseEnv);
  assert.equal(res.status, 200);
  const json = await res.json();
  assert.deepEqual(json, { status: 'ok' });
});

test('protected endpoints reject missing Authorization header with 401', async () => {
  const handler = createHandler();
  for (const [method, path] of [
    ['POST', '/gemini'],
    ['GET', '/tomtom/search?q=Malang'],
    ['GET', '/tomtom/route?locations=-7.9,112.6:-7.8,112.5'],
  ] as const) {
    const res = await handler(
      new Request(`https://proxy.test${path}`, { method }),
      baseEnv
    );
    assert.equal(res.status, 401);
  }
});

test('POST /gemini cascades through fallback models on 429, 503, and 404', async () => {
  const calls: string[] = [];
  const mockFetch: typeof fetch = async (input) => {
    const url = String(input);
    calls.push(url);
    if (url.includes('gemini-3.5-flash-lite')) {
      return new Response(JSON.stringify({ error: { message: 'rate limit' } }), { status: 429 });
    }
    if (url.includes('gemini-3.1-flash-lite')) {
      return new Response(JSON.stringify({ error: { message: 'overloaded' } }), { status: 503 });
    }
    return new Response(
      JSON.stringify({
        candidates: [{ content: { parts: [{ text: '{"ok":true}' }] } }],
      }),
      { status: 200, headers: { 'Content-Type': 'application/json' } }
    );
  };

  const handler = createHandler({
    verifyToken: async () => ({ uid: 'user-123' }),
    fetcher: mockFetch,
  });

  const res = await handler(
    new Request('https://proxy.test/gemini', {
      method: 'POST',
      headers: { Authorization: 'Bearer fake', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        model: 'gemini-3.5-flash-lite',
        fallbackModels: ['gemini-3.1-flash-lite', 'gemini-3.8-flash'],
        payload: { contents: [] },
      }),
    }),
    baseEnv
  );

  assert.equal(res.status, 200);
  assert.equal(res.headers.get('X-Cabs-Gemini-Model'), 'gemini-3.8-flash');
  assert.equal(res.headers.get('X-Cabs-Key-Slot'), '1');
  assert.equal(calls.length, 3);
});

test('POST /gemini switches immediately to GEMINI_API_KEY_FALLBACK on 401/403', async () => {
  const calls: string[] = [];
  const mockFetch: typeof fetch = async (input) => {
    const url = String(input);
    calls.push(url);
    if (url.includes('key=primary-gemini-key')) {
      return new Response(JSON.stringify({ error: { message: 'invalid key' } }), { status: 403 });
    }
    return new Response(JSON.stringify({ candidates: [{ content: { parts: [{ text: 'ok' }] } }] }), {
      status: 200,
    });
  };

  const handler = createHandler({
    verifyToken: async () => ({ uid: 'user-123' }),
    fetcher: mockFetch,
  });

  const res = await handler(
    new Request('https://proxy.test/gemini', {
      method: 'POST',
      headers: { Authorization: 'Bearer fake', 'Content-Type': 'application/json' },
      body: JSON.stringify({ payload: { contents: [] } }),
    }),
    baseEnv
  );

  assert.equal(res.status, 200);
  assert.equal(res.headers.get('X-Cabs-Gemini-Model'), 'gemini-3.5-flash-lite');
  assert.equal(res.headers.get('X-Cabs-Key-Slot'), '2');
  assert.equal(calls.length, 2);
});

test('POST /gemini switches to GEMINI_API_KEY_FALLBACK when all models on primary key return 429', async () => {
  const calls: string[] = [];
  const mockFetch: typeof fetch = async (input) => {
    const url = String(input);
    calls.push(url);
    if (url.includes('key=primary-gemini-key')) {
      return new Response(JSON.stringify({ error: { message: 'quota exhausted' } }), { status: 429 });
    }
    return new Response(JSON.stringify({ candidates: [{ content: { parts: [{ text: 'ok' }] } }] }), {
      status: 200,
    });
  };

  const handler = createHandler({
    verifyToken: async () => ({ uid: 'user-123' }),
    fetcher: mockFetch,
  });

  const res = await handler(
    new Request('https://proxy.test/gemini', {
      method: 'POST',
      headers: { Authorization: 'Bearer fake', 'Content-Type': 'application/json' },
      body: JSON.stringify({ payload: { contents: [] } }),
    }),
    baseEnv
  );

  assert.equal(res.status, 200);
  assert.equal(res.headers.get('X-Cabs-Gemini-Model'), 'gemini-3.5-flash-lite');
  assert.equal(res.headers.get('X-Cabs-Key-Slot'), '2');
  // 3 models on primary key + 1st model on fallback key
  assert.equal(calls.length, 4);
});

test('POST /gemini does NOT retry on 400 Bad Request', async () => {
  let callCount = 0;
  const mockFetch: typeof fetch = async () => {
    callCount++;
    return new Response(JSON.stringify({ error: { message: 'bad payload' } }), { status: 400 });
  };

  const handler = createHandler({
    verifyToken: async () => ({ uid: 'user-123' }),
    fetcher: mockFetch,
  });

  const res = await handler(
    new Request('https://proxy.test/gemini', {
      method: 'POST',
      headers: { Authorization: 'Bearer fake', 'Content-Type': 'application/json' },
      body: JSON.stringify({ payload: { contents: [] } }),
    }),
    baseEnv
  );

  assert.equal(res.status, 400);
  assert.equal(callCount, 1);
});

test('POST /gemini does not retry overloaded (503) models on the fallback key', async () => {
  const calls: string[] = [];
  const mockFetch: typeof fetch = async (input) => {
    calls.push(String(input));
    return new Response(JSON.stringify({ error: { message: 'high demand' } }), { status: 503 });
  };

  const handler = createHandler({
    verifyToken: async () => ({ uid: 'user-123' }),
    fetcher: mockFetch,
  });

  const res = await handler(
    new Request('https://proxy.test/gemini', {
      method: 'POST',
      headers: { Authorization: 'Bearer fake', 'Content-Type': 'application/json' },
      body: JSON.stringify({ payload: { contents: [] } }),
    }),
    baseEnv
  );

  assert.equal(res.status, 503);
  // 3 default models once each; the fallback key would hit the same overloaded models.
  assert.equal(calls.length, 3);
  assert.ok(calls.every((url) => url.includes('key=primary-gemini-key')));
});

test('POST /gemini moves to the next model when one model hangs past the attempt timeout', async () => {
  const calls: string[] = [];
  const mockFetch: typeof fetch = async (input, init) => {
    const url = String(input);
    calls.push(url);
    if (url.includes('gemini-3.5-flash-lite')) {
      // Simulate a model that never answers: wait until the proxy aborts the request.
      return new Promise<Response>((_, reject) => {
        init?.signal?.addEventListener('abort', () => reject(init.signal?.reason));
      });
    }
    return new Response(JSON.stringify({ candidates: [{ content: { parts: [{ text: 'ok' }] } }] }), {
      status: 200,
    });
  };

  const handler = createHandler({
    verifyToken: async () => ({ uid: 'user-123' }),
    fetcher: mockFetch,
    geminiTiming: { attemptTimeoutMs: 50, totalBudgetMs: 1_000, minAttemptMs: 10 },
  });

  const res = await handler(
    new Request('https://proxy.test/gemini', {
      method: 'POST',
      headers: { Authorization: 'Bearer fake', 'Content-Type': 'application/json' },
      body: JSON.stringify({ payload: { contents: [] } }),
    }),
    baseEnv
  );

  assert.equal(res.status, 200);
  assert.equal(res.headers.get('X-Cabs-Gemini-Model'), 'gemini-3.1-flash-lite');
  assert.equal(calls.length, 2);
});

test('POST /gemini answers 503 within the time budget when every model hangs', async () => {
  let callCount = 0;
  const mockFetch: typeof fetch = async (_input, init) => {
    callCount++;
    return new Promise<Response>((_, reject) => {
      init?.signal?.addEventListener('abort', () => reject(init.signal?.reason));
    });
  };

  const handler = createHandler({
    verifyToken: async () => ({ uid: 'user-123' }),
    fetcher: mockFetch,
    geminiTiming: { attemptTimeoutMs: 100, totalBudgetMs: 250, minAttemptMs: 60 },
  });

  const started = Date.now();
  const res = await handler(
    new Request('https://proxy.test/gemini', {
      method: 'POST',
      headers: { Authorization: 'Bearer fake', 'Content-Type': 'application/json' },
      body: JSON.stringify({ payload: { contents: [] } }),
    }),
    baseEnv
  );
  const elapsed = Date.now() - started;

  assert.equal(res.status, 503);
  assert.ok(elapsed < 600, `expected the proxy to stop within its budget, took ${elapsed}ms`);
  // Budget 250ms with 100ms attempts: two full attempts, the third is skipped or cut short.
  assert.ok(callCount >= 2 && callCount <= 3, `unexpected call count ${callCount}`);
});

test('timingForRequestKind gives chat a short budget and everything else a long one', () => {
  assert.equal(timingForRequestKind('chat'), CHAT_GEMINI_TIMING);
  assert.equal(timingForRequestKind('itinerary'), LONG_GEMINI_TIMING);
  // Older app versions send no requestKind; they must not be cut off by the chat budget.
  assert.equal(timingForRequestKind(undefined), LONG_GEMINI_TIMING);
  // Each budget must stay below the app's matching OkHttp read timeout (45s chat, 100s long).
  assert.ok(CHAT_GEMINI_TIMING.totalBudgetMs < 45_000);
  assert.ok(LONG_GEMINI_TIMING.totalBudgetMs < 100_000);
  // A long request must allow at least one ~25s attempt (seen in production for itinerary finalization).
  assert.ok(LONG_GEMINI_TIMING.attemptTimeoutMs > 25_000);
});

test('GET /tomtom/search validates query and forwards typeahead + coordinates with secret key', async () => {
  let capturedUrl = '';
  const mockFetch: typeof fetch = async (input) => {
    capturedUrl = String(input);
    return new Response(JSON.stringify({ results: [] }), { status: 200 });
  };

  const handler = createHandler({
    verifyToken: async () => ({ uid: 'user-123' }),
    fetcher: mockFetch,
  });

  const badRes = await handler(
    new Request('https://proxy.test/tomtom/search', {
      headers: { Authorization: 'Bearer fake' },
    }),
    baseEnv
  );
  assert.equal(badRes.status, 400);

  const okRes = await handler(
    new Request(
      'https://proxy.test/tomtom/search?q=Bakso%20President&limit=5&typeahead=true&lat=-7.96&lon=112.63&language=id-ID',
      { headers: { Authorization: 'Bearer fake' } }
    ),
    baseEnv
  );
  assert.equal(okRes.status, 200);
  assert.ok(capturedUrl.startsWith('https://api.tomtom.com/search/2/search/Bakso%20President.json?'));
  assert.ok(capturedUrl.includes('key=tomtom-secret-key'));
  assert.ok(capturedUrl.includes('typeahead=true'));
  assert.ok(capturedUrl.includes('lat=-7.96'));
  assert.ok(capturedUrl.includes('lon=112.63'));
});

test('GET /tomtom/route validates locations & travelMode and forwards to TomTom Routing v1', async () => {
  let capturedUrl = '';
  const mockFetch: typeof fetch = async (input) => {
    capturedUrl = String(input);
    return new Response(JSON.stringify({ routes: [] }), { status: 200 });
  };

  const handler = createHandler({
    verifyToken: async () => ({ uid: 'user-123' }),
    fetcher: mockFetch,
  });

  const badLoc = await handler(
    new Request('https://proxy.test/tomtom/route?locations=invalid', {
      headers: { Authorization: 'Bearer fake' },
    }),
    baseEnv
  );
  assert.equal(badLoc.status, 400);

  const badMode = await handler(
    new Request('https://proxy.test/tomtom/route?locations=-7.9,112.6:-7.8,112.5&travelMode=rocket', {
      headers: { Authorization: 'Bearer fake' },
    }),
    baseEnv
  );
  assert.equal(badMode.status, 400);

  const okRes = await handler(
    new Request('https://proxy.test/tomtom/route?locations=-7.96,112.63:-7.98,112.64&travelMode=motorcycle', {
      headers: { Authorization: 'Bearer fake' },
    }),
    baseEnv
  );
  assert.equal(okRes.status, 200);
  assert.ok(
    capturedUrl.startsWith(
      'https://api.tomtom.com/routing/1/calculateRoute/-7.96,112.63:-7.98,112.64/json?'
    )
  );
  assert.ok(capturedUrl.includes('travelMode=motorcycle'));
  assert.ok(capturedUrl.includes('key=tomtom-secret-key'));
});

test('AuthError from verifier maps to HTTP 401', async () => {
  const handler = createHandler({
    verifyToken: async () => {
      throw new AuthError('Token expired');
    },
  });
  const res = await handler(
    new Request('https://proxy.test/gemini', {
      method: 'POST',
      headers: { Authorization: 'Bearer expired' },
    }),
    baseEnv
  );
  assert.equal(res.status, 401);
});

test('buildModelCascade accepts DataByte provider/model IDs and rejects invalid ones', () => {
  assert.deepEqual(
    buildModelCascade('openai/gpt-6-luna', [
      'anthropic/claude-haiku-5.5',
      'deepseek/deepseek-v4.1-flash-1017:cloudflare',
      '../bad',
      'a/b/c',
      '.leading-dot',
    ]),
    [
      'openai/gpt-6-luna',
      'anthropic/claude-haiku-5.5',
      'deepseek/deepseek-v4.1-flash-1017:cloudflare',
    ]
  );

  assert.deepEqual(buildModelCascade('../bad', ['a/b/c']), [...DEFAULT_GEMINI_MODELS]);
});

test('POST /gemini routes provider/model to DataByte AI Gateway and translates Gemini <-> OpenAI', async () => {
  const captured: Array<{ url: string; headers: Headers; body: Record<string, unknown> }> = [];
  const mockFetch: typeof fetch = async (input, init) => {
    const headers = new Headers(init?.headers);
    const body = JSON.parse(String(init?.body ?? '{}')) as Record<string, unknown>;
    captured.push({ url: String(input), headers, body });
    return new Response(
      JSON.stringify({
        choices: [
          {
            message: { role: 'assistant', content: '{"replyText":"Halo dari DataByte!"}' },
            finish_reason: 'stop',
          },
        ],
        usage: { prompt_tokens: 120, completion_tokens: 30, total_tokens: 150 },
      }),
      { status: 200, headers: { 'Content-Type': 'application/json' } }
    );
  };

  const envWithDatabyte: WorkerEnv = {
    ...baseEnv,
    DATABYTE_API_KEY: 'sk-db-test-secret',
  };

  const handler = createHandler({
    verifyToken: async () => ({ uid: 'user-123' }),
    fetcher: mockFetch,
  });

  const chatRes = await handler(
    new Request('https://proxy.test/gemini', {
      method: 'POST',
      headers: { Authorization: 'Bearer fake', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        model: 'openai/gpt-6-luna',
        requestKind: 'chat',
        payload: {
          systemInstruction: { parts: [{ text: 'Kamu asisten Cabs.' }] },
          contents: [
            { role: 'user', parts: [{ text: 'Mau ke Malang' }] },
            { role: 'model', parts: [{ text: 'Berapa hari?' }] },
            { role: 'user', parts: [{ text: '2 hari' }] },
          ],
          generationConfig: { responseMimeType: 'application/json', temperature: 0.7 },
        },
      }),
    }),
    envWithDatabyte
  );

  assert.equal(chatRes.status, 200);
  assert.equal(chatRes.headers.get('X-Cabs-Gemini-Model'), 'openai/gpt-6-luna');
  assert.equal(chatRes.headers.get('X-Cabs-Provider'), 'databyte');
  const chatJson = (await chatRes.json()) as {
    candidates: Array<{ content: { parts: Array<{ text: string }> } }>;
    usageMetadata?: { promptTokenCount?: number; candidatesTokenCount?: number; totalTokenCount?: number };
  };
  assert.equal(chatJson.candidates[0].content.parts[0].text, '{"replyText":"Halo dari DataByte!"}');
  assert.equal(chatJson.usageMetadata?.totalTokenCount, 150);

  assert.equal(captured[0].url, DATABYTE_GATEWAY_URL);
  assert.equal(captured[0].headers.get('Authorization'), 'Bearer sk-db-test-secret');
  assert.equal(captured[0].headers.get('x-databyte-billing'), 'gateway');
  assert.equal(captured[0].body.model, 'openai/gpt-6-luna');
  assert.equal(captured[0].body.max_tokens, 2048);
  assert.equal(captured[0].body.temperature, 0.7);
  assert.equal(captured[0].body.stream, false);
  assert.equal('response_format' in captured[0].body, false);
  assert.deepEqual(captured[0].body.messages, [
    { role: 'system', content: 'Kamu asisten Cabs.' },
    { role: 'user', content: 'Mau ke Malang' },
    { role: 'assistant', content: 'Berapa hari?' },
    { role: 'user', content: '2 hari' },
  ]);

  // Itinerary / long request should use 6144 max_tokens
  const longRes = await handler(
    new Request('https://proxy.test/gemini', {
      method: 'POST',
      headers: { Authorization: 'Bearer fake', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        model: 'openai/gpt-6-luna',
        requestKind: 'itinerary',
        payload: { contents: [{ role: 'user', parts: [{ text: 'Buat itinerary' }] }] },
      }),
    }),
    envWithDatabyte
  );
  assert.equal(longRes.status, 200);
  assert.equal(captured[1].body.max_tokens, 6144);
});

test('POST /gemini cascades across DataByte models on 429, 403, and empty content', async () => {
  const modelsTried: string[] = [];
  const mockFetch: typeof fetch = async (_input, init) => {
    const body = JSON.parse(String(init?.body ?? '{}')) as { model: string };
    modelsTried.push(body.model);

    if (body.model === 'openai/gpt-6-luna') {
      return new Response(JSON.stringify({ error: { message: 'rate limit' } }), { status: 429 });
    }
    if (body.model === 'anthropic/claude-haiku-5.5') {
      return new Response(JSON.stringify({ choices: [{ message: { content: '   ' } }] }), {
        status: 200,
      });
    }
    if (body.model === 'qwen/qwen3.8-flash') {
      return new Response(
        JSON.stringify({ choices: [{ message: { content: '{"ok":true}' } }] }),
        { status: 200 }
      );
    }
    return new Response(JSON.stringify({ error: { message: 'unexpected' } }), { status: 500 });
  };

  const handler = createHandler({
    verifyToken: async () => ({ uid: 'user-123' }),
    fetcher: mockFetch,
  });

  const res = await handler(
    new Request('https://proxy.test/gemini', {
      method: 'POST',
      headers: { Authorization: 'Bearer fake', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        model: 'openai/gpt-6-luna',
        fallbackModels: ['anthropic/claude-haiku-5.5', 'qwen/qwen3.8-flash'],
        payload: { contents: [{ role: 'user', parts: [{ text: 'Halo' }] }] },
      }),
    }),
    { ...baseEnv, DATABYTE_API_KEY: 'sk-db-test' }
  );

  assert.equal(res.status, 200);
  assert.equal(res.headers.get('X-Cabs-Gemini-Model'), 'qwen/qwen3.8-flash');
  assert.deepEqual(modelsTried, [
    'openai/gpt-6-luna',
    'anthropic/claude-haiku-5.5',
    'qwen/qwen3.8-flash',
  ]);
});

test('POST /gemini falls back from DataByte 402 spend limit to Google Gemini model', async () => {
  const urls: string[] = [];
  const mockFetch: typeof fetch = async (input) => {
    const url = String(input);
    urls.push(url);
    if (url === DATABYTE_GATEWAY_URL) {
      return new Response(JSON.stringify({ error: { message: 'key_spend_limit_exceeded' } }), {
        status: 402,
      });
    }
    return new Response(
      JSON.stringify({ candidates: [{ content: { parts: [{ text: '{"from":"gemini"}' }] } }] }),
      { status: 200, headers: { 'Content-Type': 'application/json' } }
    );
  };

  const handler = createHandler({
    verifyToken: async () => ({ uid: 'user-123' }),
    fetcher: mockFetch,
  });

  const res = await handler(
    new Request('https://proxy.test/gemini', {
      method: 'POST',
      headers: { Authorization: 'Bearer fake', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        model: 'openai/gpt-6-luna',
        fallbackModels: ['anthropic/claude-haiku-5.5', 'gemini-3.5-flash-lite'],
        payload: { contents: [{ role: 'user', parts: [{ text: 'Halo' }] }] },
      }),
    }),
    { ...baseEnv, DATABYTE_API_KEY: 'sk-db-test' }
  );

  assert.equal(res.status, 200);
  assert.equal(res.headers.get('X-Cabs-Gemini-Model'), 'gemini-3.5-flash-lite');
  assert.equal(res.headers.get('X-Cabs-Provider'), 'gemini');
  // 402 blocks remaining DataByte models, so anthropic/claude-haiku-5.5 is skipped.
  assert.equal(urls.length, 2);
  assert.equal(urls[0], DATABYTE_GATEWAY_URL);
  assert.ok(urls[1].includes('generativelanguage.googleapis.com'));
});

test('POST /gemini returns 503 when pure DataByte request is missing DATABYTE_API_KEY', async () => {
  const handler = createHandler({
    verifyToken: async () => ({ uid: 'user-123' }),
  });

  const res = await handler(
    new Request('https://proxy.test/gemini', {
      method: 'POST',
      headers: { Authorization: 'Bearer fake', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        model: 'openai/gpt-6-luna',
        payload: { contents: [{ role: 'user', parts: [{ text: 'Halo' }] }] },
      }),
    }),
    baseEnv
  );

  assert.equal(res.status, 503);
  const json = (await res.json()) as { error: { message: string } };
  assert.ok(json.error.message.includes('DATABYTE_API_KEY'));
});
