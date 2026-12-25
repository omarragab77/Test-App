// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
import * as crypto from 'crypto';
import * as net from 'net';
import { DatabaseService } from './database.service';

export interface TokenPayload {
  sub: string;
  role: 'student' | 'teacher' | 'content_admin' | 'support_admin' | 'finance_admin';
  deviceId?: string;
  exp: number;
}

const UUID_REGEX = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

const EPHEMERAL_DEV_ACCESS_SECRET = crypto.randomBytes(32).toString('hex');
const EPHEMERAL_DEV_REFRESH_SECRET = crypto.randomBytes(32).toString('hex');

function getAccessSecret(): string {
  const configured = process.env.JWT_ACCESS_SECRET?.trim();
  if (configured && configured.length >= 32 && !configured.startsWith('CHANGE_ME')) return configured;
  if (configured && configured.length >= 16 && process.env.NODE_ENV !== 'production') return configured;
  if (process.env.NODE_ENV === 'production') {
    throw new Error('JWT_ACCESS_SECRET must be set to a strong random secret (>= 32 chars) in production.');
  }
  return EPHEMERAL_DEV_ACCESS_SECRET;
}

function getRefreshSecret(): string {
  const configured = process.env.JWT_REFRESH_SECRET?.trim();
  if (configured && configured.length >= 32 && !configured.startsWith('CHANGE_ME')) return configured;
  if (configured && configured.length >= 16 && process.env.NODE_ENV !== 'production') return configured;
  if (process.env.NODE_ENV === 'production') {
    throw new Error('JWT_REFRESH_SECRET must be set to a strong random secret (>= 32 chars) in production.');
  }
  return EPHEMERAL_DEV_REFRESH_SECRET;
}

function base64Url(input: Buffer | string): string {
  return Buffer.from(input)
    .toString('base64')
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/g, '');
}

function fromBase64Url(input: string): string {
  const padded = input.replace(/-/g, '+').replace(/_/g, '/');
  return Buffer.from(padded, 'base64').toString('utf8');
}

export function isUuid(value: unknown): value is string {
  return typeof value === 'string' && UUID_REGEX.test(value.trim());
}

export function normalizeClientIp(rawIp: string | undefined): string {
  if (!rawIp) return '127.0.0.1';
  const candidate = rawIp.split(',')[0].trim().replace(/^::ffff:/i, '');
  return net.isIP(candidate) ? candidate : '127.0.0.1';
}

export function hashPassword(password: string): string {
  const salt = crypto.randomBytes(16).toString('hex');
  const derived = crypto.scryptSync(password, salt, 64).toString('hex');
  return `scrypt:${salt}:${derived}`;
}

export function verifyPassword(password: string, storedHash: string): boolean {
  if (!storedHash || !storedHash.startsWith('scrypt:')) return false;
  const parts = storedHash.split(':');
  if (parts.length !== 3) return false;
  const [, salt, hexHash] = parts;
  if (!salt || !hexHash || hexHash.length % 2 !== 0) return false;
  try {
    const expected = Buffer.from(hexHash, 'hex');
    const actual = crypto.scryptSync(password, salt, expected.length);
    return expected.length === actual.length && crypto.timingSafeEqual(expected, actual);
  } catch {
    return false;
  }
}

export function hashActivationCode(rawCode: string): string {
  const pepper = process.env.ACTIVATION_CODE_PEPPER?.trim() || '';
  if (process.env.NODE_ENV === 'production' && (pepper.length < 16 || pepper.startsWith('CHANGE_ME'))) {
    throw new Error('ACTIVATION_CODE_PEPPER must be configured with a strong secret in production.');
  }
  const normalized = rawCode.trim().toUpperCase();
  return crypto.createHash('sha256').update(`${pepper}:${normalized}`).digest('hex');
}

export function sha256Hex(value: string): string {
  return crypto.createHash('sha256').update(value).digest('hex');
}

export function timingSafeStringEqual(a: string, b: string): boolean {
  const bufA = Buffer.from(a, 'utf8');
  const bufB = Buffer.from(b, 'utf8');
  if (bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

export function signJwt(
  payload: Omit<TokenPayload, 'exp'>,
  ttlSeconds: number,
  kind: 'access' | 'refresh' = 'access',
): string {
  const header = base64Url(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
  const body = base64Url(JSON.stringify({ ...payload, exp: Math.floor(Date.now() / 1000) + ttlSeconds }));
  const secret = kind === 'access' ? getAccessSecret() : getRefreshSecret();
  const sig = base64Url(crypto.createHmac('sha256', secret).update(`${header}.${body}`).digest());
  return `${header}.${body}.${sig}`;
}

export function verifyJwt(token: string, kind: 'access' | 'refresh' = 'access'): TokenPayload | null {
  try {
    const parts = token.split('.');
    if (parts.length !== 3) return null;
    const [header, body, sig] = parts;
    const parsedHeader = JSON.parse(fromBase64Url(header)) as { alg?: string; typ?: string };
    if (parsedHeader.alg !== 'HS256' || parsedHeader.typ !== 'JWT') return null;
    const secret = kind === 'access' ? getAccessSecret() : getRefreshSecret();
    const expected = base64Url(crypto.createHmac('sha256', secret).update(`${header}.${body}`).digest());
    if (!timingSafeStringEqual(sig, expected)) return null;
    const parsed = JSON.parse(fromBase64Url(body)) as TokenPayload;
    if (!parsed.sub || !parsed.role || typeof parsed.exp !== 'number' || parsed.exp < Math.floor(Date.now() / 1000)) {
      return null;
    }
    return parsed;
  } catch {
    return null;
  }
}

export function verifyDeviceEcdsaSignature(publicKeyPem: string, challenge: string, signatureBase64: string): boolean {
  try {
    if (!publicKeyPem.includes('BEGIN PUBLIC KEY') || !signatureBase64) return false;
    const verifier = crypto.createVerify('SHA256');
    verifier.update(challenge, 'utf8');
    verifier.end();
    return verifier.verify(publicKeyPem, Buffer.from(signatureBase64, 'base64'));
  } catch {
    return false;
  }
}

export function generateBunnySignedPlaybackUrl(providerVideoId: string, expiresInSeconds = 300): string {
  const cdnHost = process.env.BUNNY_CDN_HOSTNAME?.trim();
  const tokenKey = process.env.BUNNY_TOKEN_SECURITY_KEY?.trim();
  const expires = Math.floor(Date.now() / 1000) + expiresInSeconds;
  if (!cdnHost || !tokenKey) {
    return `https://stream-unconfigured.sanad-edu.example/${encodeURIComponent(providerVideoId)}/playlist.m3u8`;
  }
  const path = `/${providerVideoId}/playlist.m3u8`;
  const hash = crypto
    .createHash('sha256')
    .update(`${tokenKey}${path}${expires}`)
    .digest('base64')
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/g, '');
  return `https://${cdnHost}${path}?token=${hash}&expires=${expires}`;
}

export function generateSignedStorageUrl(storageKey: string, expiresInSeconds = 180): string {
  const endpoint = process.env.STORAGE_ENDPOINT?.trim() || 'storage.sanad-edu.example';
  const signingKey = process.env.STORAGE_SECRET_KEY?.trim() || '';
  const expires = Math.floor(Date.now() / 1000) + expiresInSeconds;
  const safePath = storageKey
    .split('/')
    .filter((segment) => segment && segment !== '.' && segment !== '..')
    .map(encodeURIComponent)
    .join('/');
  if (!signingKey) {
    return `https://${endpoint}/${safePath}?expires=${expires}`;
  }
  const sig = crypto
    .createHmac('sha256', signingKey)
    .update(`/${safePath}:${expires}`)
    .digest('hex');
  return `https://${endpoint}/${safePath}?expires=${expires}&sig=${sig}`;
}

export function createBunnyTusUploadSignature(videoId: string, expiresInSeconds = 3600) {
  const libraryId = process.env.BUNNY_LIBRARY_ID?.trim() || '';
  const apiKey = process.env.BUNNY_API_KEY?.trim() || '';
  const expirationTime = Math.floor(Date.now() / 1000) + expiresInSeconds;
  const authorizationSignature = apiKey
    ? crypto.createHash('sha256').update(`${libraryId}${apiKey}${expirationTime}${videoId}`).digest('hex')
    : '';
  return {
    tusEndpoint: 'https://video.bunnycdn.com/tusupload',
    libraryId,
    videoId,
    expirationTime,
    authorizationSignature,
    configured: Boolean(libraryId && apiKey),
  };
}

export function verifyBunnyWebhookSignature(providedSignature: string | undefined): boolean {
  const expectedSecret = process.env.BUNNY_WEBHOOK_SIGNING_KEY?.trim();
  if (!expectedSecret || !providedSignature) return false;
  return timingSafeStringEqual(providedSignature.trim(), expectedSecret);
}

export async function recordAuditLog(
  db: DatabaseService,
  actorId: string | null,
  action: string,
  entityType: string,
  entityId: string | null,
  metadata: Record<string, unknown> = {},
): Promise<void> {
  // Never persist sensitive fields inside audit metadata
  const sanitized: Record<string, unknown> = {};
  for (const [k, v] of Object.entries(metadata)) {
    if (/password|token|secret|pepper|code|authorization|signature/i.test(k)) continue;
    sanitized[k] = v;
  }
  await db.query(
    `INSERT INTO audit_logs (actor_id, action, entity_type, entity_id, metadata)
     VALUES ($1, $2, $3, $4, $5::jsonb)`,
    [actorId, action, entityType, entityId, JSON.stringify(sanitized)],
  );
}

export function generateActivationCode(): string {
  const alphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  const pick = (n: number) =>
    Array.from(crypto.randomBytes(n))
      .map((b) => alphabet[b % alphabet.length])
      .join('');
  return `SND-${pick(4)}-${pick(4)}`;
}

export function sanitizePagination(pageRaw?: string, limitRaw?: string, maxLimit = 100) {
  const page = Math.max(1, Math.floor(Number(pageRaw) || 1));
  const limit = Math.max(1, Math.min(maxLimit, Math.floor(Number(limitRaw) || 50)));
  return { page, limit, offset: (page - 1) * limit };
}
