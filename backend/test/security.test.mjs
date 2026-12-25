// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
// Standalone security & contract verification suite using Node.js built-in test runner.
// Run with: node --test backend/test/security.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import net from 'node:net';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const repoRoot = path.resolve(__dirname, '../..');

function hashPassword(password) {
  const salt = crypto.randomBytes(16).toString('hex');
  const derived = crypto.scryptSync(password, salt, 64).toString('hex');
  return `scrypt:${salt}:${derived}`;
}

function verifyPassword(password, storedHash) {
  if (!storedHash || !storedHash.startsWith('scrypt:')) return false;
  const [, salt, hexHash] = storedHash.split(':');
  const expected = Buffer.from(hexHash, 'hex');
  const actual = crypto.scryptSync(password, salt, expected.length);
  return expected.length === actual.length && crypto.timingSafeEqual(expected, actual);
}

function base64Url(input) {
  return Buffer.from(input).toString('base64').replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '');
}

function signJwt(payload, secret, ttlSeconds) {
  const header = base64Url(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
  const body = base64Url(JSON.stringify({ ...payload, exp: Math.floor(Date.now() / 1000) + ttlSeconds }));
  const sig = base64Url(crypto.createHmac('sha256', secret).update(`${header}.${body}`).digest());
  return `${header}.${body}.${sig}`;
}

function verifyJwt(token, secret) {
  const parts = token.split('.');
  if (parts.length !== 3) return null;
  const [header, body, sig] = parts;
  const parsedHeader = JSON.parse(Buffer.from(header.replace(/-/g, '+').replace(/_/g, '/'), 'base64').toString('utf8'));
  if (parsedHeader.alg !== 'HS256' || parsedHeader.typ !== 'JWT') return null;
  const expected = base64Url(crypto.createHmac('sha256', secret).update(`${header}.${body}`).digest());
  const a = Buffer.from(sig);
  const b = Buffer.from(expected);
  if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) return null;
  const payload = JSON.parse(Buffer.from(body.replace(/-/g, '+').replace(/_/g, '/'), 'base64').toString('utf8'));
  if (!payload.sub || !payload.role || payload.exp < Math.floor(Date.now() / 1000)) return null;
  return payload;
}

function safeStoragePath(storageKey) {
  return storageKey
    .split('/')
    .filter((segment) => segment && segment !== '.' && segment !== '..')
    .map(encodeURIComponent)
    .join('/');
}

test('scrypt password hashing verifies valid passwords and rejects tampered ones', () => {
  const hash = hashPassword('StrongPass!2026');
  assert.ok(hash.startsWith('scrypt:'));
  assert.equal(verifyPassword('StrongPass!2026', hash), true);
  assert.equal(verifyPassword('WrongPass!2026', hash), false);
  assert.equal(verifyPassword('StrongPass!2026', 'locked_demo_use_otp_or_register'), false);
});

test('JWT verification rejects wrong secret, expired token, and alg:none confusion', () => {
  const secret = crypto.randomBytes(32).toString('hex');
  const otherSecret = crypto.randomBytes(32).toString('hex');
  const valid = signJwt({ sub: 'u1', role: 'student' }, secret, 900);
  const expired = signJwt({ sub: 'u1', role: 'student' }, secret, -10);
  const forgedHeader = base64Url(JSON.stringify({ alg: 'none', typ: 'JWT' }));
  const forgedBody = base64Url(JSON.stringify({ sub: 'u1', role: 'teacher', exp: Math.floor(Date.now() / 1000) + 900 }));
  const algNone = `${forgedHeader}.${forgedBody}.`;

  assert.equal(verifyJwt(valid, secret)?.sub, 'u1');
  assert.equal(verifyJwt(valid, otherSecret), null);
  assert.equal(verifyJwt(expired, secret), null);
  assert.equal(verifyJwt(algNone, secret), null);
});

test('ECDSA P-256 device binding verifies full signatures and rejects truncated/modified ones', () => {
  const { publicKey, privateKey } = crypto.generateKeyPairSync('ec', { namedCurve: 'prime256v1' });
  const pem = publicKey.export({ type: 'spki', format: 'pem' }).toString();
  const challenge = 'POST:/v1/auth/refresh';
  const sign = crypto.createSign('SHA256');
  sign.update(challenge);
  sign.end();
  const fullSig = sign.sign(privateKey, 'base64');
  const truncatedSig = fullSig.slice(0, 28);

  const verify = (sig) => {
    const v = crypto.createVerify('SHA256');
    v.update(challenge);
    v.end();
    return v.verify(pem, Buffer.from(sig, 'base64'));
  };

  assert.equal(verify(fullSig), true);
  assert.equal(verify(truncatedSig), false);
});

test('storage key sanitizer neutralizes path traversal segments', () => {
  assert.equal(safeStoragePath('../../etc/passwd'), 'etc/passwd');
  assert.equal(safeStoragePath('books/physics-ch1.pdf'), 'books/physics-ch1.pdf');
});

test('IP normalization handles IPv4-mapped IPv6 and proxy lists safely', () => {
  const normalize = (raw) => {
    if (!raw) return '127.0.0.1';
    const candidate = raw.split(',')[0].trim().replace(/^::ffff:/i, '');
    return net.isIP(candidate) ? candidate : '127.0.0.1';
  };
  assert.equal(normalize('::ffff:192.168.1.5'), '192.168.1.5');
  assert.equal(normalize('10.0.0.1, 172.16.0.1'), '10.0.0.1');
  assert.equal(normalize('invalid; DROP TABLE'), '127.0.0.1');
});

test('static security invariants hold across backend and dashboard source files', () => {
  const schema = fs.readFileSync(path.join(repoRoot, 'backend/database/schema.sql'), 'utf8');
  assert.match(schema, /trg_audit_logs_immutable/);
  assert.match(schema, /CREATE TABLE IF NOT EXISTS idempotency_keys/);
  assert.match(schema, /CHECK \(price_piasters >= 0\)/);

  const dashboardClient = fs.readFileSync(path.join(repoRoot, 'admin-dashboard/src/api/client.ts'), 'utf8');
  assert.doesNotMatch(dashboardClient, /\blocalStorage\./);
  assert.doesNotMatch(dashboardClient, /\bsessionStorage\./);

  const studentApi = fs.readFileSync(path.join(repoRoot, 'backend/src/modules/sanad-api.controller.ts'), 'utf8');
  assert.match(studentApi, /getSignedBookUrl[\s\S]*?plan_courses/);
  assert.match(studentApi, /clampWatchedDeltaByElapsedTime/);

  const adminApi = fs.readFileSync(path.join(repoRoot, 'backend/src/modules/admin.controller.ts'), 'utf8');
  assert.match(adminApi, /pg_advisory_xact_lock/);
  assert.match(adminApi, /status = 'pending'/);
});
