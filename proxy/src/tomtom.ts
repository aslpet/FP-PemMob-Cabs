import type { WorkerEnv } from './types.ts';

const LOCATIONS_REGEX =
  /^-?\d+(\.\d+)?,-?\d+(\.\d+)?(:-?\d+(\.\d+)?,-?\d+(\.\d+)?)+$/;
const ALLOWED_TRAVEL_MODES = new Set([
  'car',
  'motorcycle',
  'pedestrian',
  'bicycle',
  'bus',
]);

function jsonError(status: number, message: string): Response {
  return new Response(JSON.stringify({ error: message }), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

export async function handleTomTomSearch(
  url: URL,
  env: WorkerEnv,
  uid: string,
  fetcher: typeof fetch = fetch
): Promise<Response> {
  const apiKey = env.TOMTOM_API_KEY?.trim();
  if (!apiKey) {
    return jsonError(503, 'TOMTOM_API_KEY belum dikonfigurasi di Cloudflare Workers Secrets.');
  }

  const q = url.searchParams.get('q')?.trim() ?? '';
  if (!q) {
    return jsonError(400, 'Missing required query parameter "q".');
  }

  const rawLimit = Number.parseInt(url.searchParams.get('limit') ?? '5', 10);
  const limit = Number.isFinite(rawLimit) ? Math.min(10, Math.max(1, rawLimit)) : 5;
  const typeahead = url.searchParams.get('typeahead') === 'true';
  const language = url.searchParams.get('language')?.trim() || 'id-ID';

  const upstream = new URL(
    `https://api.tomtom.com/search/2/search/${encodeURIComponent(q)}.json`
  );
  upstream.searchParams.set('key', apiKey);
  upstream.searchParams.set('limit', String(limit));
  upstream.searchParams.set('language', language);
  if (typeahead) {
    upstream.searchParams.set('typeahead', 'true');
  }

  const latStr = url.searchParams.get('lat');
  const lonStr = url.searchParams.get('lon');
  if (latStr !== null && lonStr !== null) {
    const lat = Number(latStr);
    const lon = Number(lonStr);
    if (Number.isFinite(lat) && Number.isFinite(lon)) {
      upstream.searchParams.set('lat', String(lat));
      upstream.searchParams.set('lon', String(lon));
    }
  }

  const res = await fetcher(upstream.toString(), { method: 'GET' });
  console.log(
    JSON.stringify({
      event: 'tomtom_search',
      uid,
      typeahead,
      status: res.status,
    })
  );

  return new Response(res.body, {
    status: res.status,
    headers: {
      'Content-Type': res.headers.get('Content-Type') ?? 'application/json',
    },
  });
}

export async function handleTomTomRoute(
  url: URL,
  env: WorkerEnv,
  uid: string,
  fetcher: typeof fetch = fetch
): Promise<Response> {
  const apiKey = env.TOMTOM_API_KEY?.trim();
  if (!apiKey) {
    return jsonError(503, 'TOMTOM_API_KEY belum dikonfigurasi di Cloudflare Workers Secrets.');
  }

  const locations = url.searchParams.get('locations')?.trim() ?? '';
  if (!LOCATIONS_REGEX.test(locations)) {
    return jsonError(400, 'Invalid "locations" parameter.');
  }

  const travelMode = (url.searchParams.get('travelMode')?.trim() || 'motorcycle').toLowerCase();
  if (!ALLOWED_TRAVEL_MODES.has(travelMode)) {
    return jsonError(400, 'Unsupported "travelMode".');
  }

  const upstream = new URL(
    `https://api.tomtom.com/routing/1/calculateRoute/${locations}/json`
  );
  upstream.searchParams.set('key', apiKey);
  upstream.searchParams.set('travelMode', travelMode);

  const res = await fetcher(upstream.toString(), { method: 'GET' });
  console.log(
    JSON.stringify({
      event: 'tomtom_route',
      uid,
      travelMode,
      status: res.status,
    })
  );

  return new Response(res.body, {
    status: res.status,
    headers: {
      'Content-Type': res.headers.get('Content-Type') ?? 'application/json',
    },
  });
}
