import assert from 'node:assert/strict';
import test from 'node:test';
import { AuthError } from '../src/auth.ts';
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
