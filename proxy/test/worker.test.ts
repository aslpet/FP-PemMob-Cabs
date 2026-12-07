import assert from 'node:assert/strict';
import test from 'node:test';
import { AuthError } from '../src/auth.ts';
import { CHAT_GEMINI_TIMING, LONG_GEMINI_TIMING, timingForRequestKind } from '../src/gemini.ts';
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
