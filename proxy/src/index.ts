import { AuthError, verifyFirebaseIdToken } from './auth.ts';
import { handleGeminiProxy, type GeminiTiming } from './gemini.ts';
import { handleTomTomRoute, handleTomTomSearch } from './tomtom.ts';
import type { WorkerEnv } from './types.ts';

export interface HandlerDeps {
  verifyToken?: typeof verifyFirebaseIdToken;
  fetcher?: typeof fetch;
  geminiTiming?: GeminiTiming;
}

function jsonResponse(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

export function createHandler(deps: HandlerDeps = {}) {
  const verifyToken = deps.verifyToken ?? verifyFirebaseIdToken;
  const fetcher = deps.fetcher ?? fetch;

  return async function fetchHandler(
    request: Request,
    env: WorkerEnv,
    _ctx?: ExecutionContext
  ): Promise<Response> {
    const url = new URL(request.url);

    if (request.method === 'GET' && url.pathname === '/health') {
      return jsonResponse(200, { status: 'ok' });
    }

    try {
      const projectId = env.FIREBASE_PROJECT_ID?.trim() || 'fp-cabs';
      const { uid } = await verifyToken(
        request.headers.get('Authorization'),
        projectId,
        fetcher
      );

      if (request.method === 'POST' && url.pathname === '/gemini') {
        return await handleGeminiProxy(request, env, uid, fetcher, deps.geminiTiming);
      }

      if (request.method === 'GET' && url.pathname === '/tomtom/search') {
        return await handleTomTomSearch(url, env, uid, fetcher);
      }

      if (request.method === 'GET' && url.pathname === '/tomtom/route') {
        return await handleTomTomRoute(url, env, uid, fetcher);
      }

      return jsonResponse(404, { error: 'Not found' });
    } catch (err) {
      if (err instanceof AuthError) {
        return jsonResponse(401, { error: err.message });
      }
      console.error(
        JSON.stringify({
          event: 'proxy_unhandled_error',
          path: url.pathname,
          error: err instanceof Error ? err.message : String(err),
        })
      );
      return jsonResponse(500, { error: 'Internal proxy error' });
    }
  };
}

export const fetchHandler = createHandler();

export default {
  fetch: fetchHandler,
} satisfies ExportedHandler<WorkerEnv>;
