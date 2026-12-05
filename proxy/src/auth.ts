const JWKS_URL =
  'https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com';

export class AuthError extends Error {
  constructor(message: string) {
    super(message);
    this.name = 'AuthError';
  }
}

interface JwtHeader {
  alg?: string;
  kid?: string;
}

interface JwtPayload {
  aud?: string;
  iss?: string;
  sub?: string;
  exp?: number;
  iat?: number;
  auth_time?: number;
}

interface JwkWithKid extends JsonWebKey {
  kid?: string;
}

interface JwksResponse {
  keys?: JwkWithKid[];
}

function base64UrlToBytes(segment: string): Uint8Array {
  const base64 = segment.replace(/-/g, '+').replace(/_/g, '/');
  const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

function decodeJwtJson<T>(segment: string, label: string): T {
  try {
    const bytes = base64UrlToBytes(segment);
    const json = new TextDecoder().decode(bytes);
    return JSON.parse(json) as T;
  } catch {
    throw new AuthError(`Invalid JWT ${label}`);
  }
}

function getDefaultCache(): Cache | null {
  if (typeof caches !== 'undefined' && 'default' in caches) {
    return (caches as unknown as { default: Cache }).default;
  }
  return null;
}

async function fetchJwks(
  fetcher: typeof fetch,
  bypassCache: boolean
): Promise<JwksResponse> {
  const cache = getDefaultCache();
  const cacheReq = new Request(JWKS_URL, { method: 'GET' });

  if (!bypassCache && cache) {
    const cached = await cache.match(cacheReq);
    if (cached && cached.ok) {
      return (await cached.json()) as JwksResponse;
    }
  }

  const res = await fetcher(JWKS_URL);
  if (!res.ok) {
    throw new AuthError('Failed to fetch Firebase public keys');
  }
  const clone = res.clone();
  const data = (await res.json()) as JwksResponse;

  if (cache) {
    try {
      await cache.put(cacheReq, clone);
    } catch {
      // Ignore cache write errors in non-standard environments
    }
  }
  return data;
}

async function findJwk(
  kid: string,
  fetcher: typeof fetch
): Promise<JwkWithKid> {
  let jwks = await fetchJwks(fetcher, false);
  let found = jwks.keys?.find((k) => k.kid === kid);
  if (!found) {
    // Key rotation: bypass cache and re-fetch once
    jwks = await fetchJwks(fetcher, true);
    found = jwks.keys?.find((k) => k.kid === kid);
  }
  if (!found) {
    throw new AuthError('Public key not found for token kid');
  }
  return found;
}

export async function verifyFirebaseIdToken(
  authHeader: string | null,
  projectId: string,
  fetcher: typeof fetch = fetch
): Promise<{ uid: string }> {
  if (!authHeader || !authHeader.startsWith('Bearer ')) {
    throw new AuthError('Missing Bearer token');
  }
  const token = authHeader.slice('Bearer '.length).trim();
  const parts = token.split('.');
  if (parts.length !== 3 || !parts[0] || !parts[1] || !parts[2]) {
    throw new AuthError('Malformed JWT');
  }

  const header = decodeJwtJson<JwtHeader>(parts[0], 'header');
  if (header.alg !== 'RS256' || typeof header.kid !== 'string' || !header.kid) {
    throw new AuthError('Unsupported JWT algorithm or missing kid');
  }

  const payload = decodeJwtJson<JwtPayload>(parts[1], 'payload');
  const nowSec = Math.floor(Date.now() / 1000);

  if (payload.aud !== projectId) {
    throw new AuthError('Invalid token audience');
  }
  if (payload.iss !== `https://securetoken.google.com/${projectId}`) {
    throw new AuthError('Invalid token issuer');
  }
  if (typeof payload.sub !== 'string' || payload.sub.trim().length === 0) {
    throw new AuthError('Missing token subject');
  }
  if (typeof payload.exp !== 'number' || payload.exp <= nowSec) {
    throw new AuthError('Token expired');
  }
  if (typeof payload.iat !== 'number' || payload.iat > nowSec + 300) {
    throw new AuthError('Token issued in the future');
  }
  if (payload.auth_time !== undefined && (typeof payload.auth_time !== 'number' || payload.auth_time > nowSec + 300)) {
    throw new AuthError('Invalid token auth_time');
  }

  const jwk = await findJwk(header.kid, fetcher);
  const cryptoKey = await crypto.subtle.importKey(
    'jwk',
    jwk,
    { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' },
    false,
    ['verify']
  );

  const signingInput = new TextEncoder().encode(`${parts[0]}.${parts[1]}`);
  const signature = base64UrlToBytes(parts[2]);

  const isValid = await crypto.subtle.verify(
    'RSASSA-PKCS1-v1_5',
    cryptoKey,
    signature,
    signingInput
  );
  if (!isValid) {
    throw new AuthError('Invalid token signature');
  }

  return { uid: payload.sub };
}
