// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
import { Injectable, OnModuleDestroy, ServiceUnavailableException } from '@nestjs/common';
import Redis from 'ioredis';

const REFRESH_LOCK_LUA = `
  if redis.call("GET", KEYS[1]) == ARGV[1] then
    return redis.call("EXPIRE", KEYS[1], ARGV[2])
  else
    return 0
  end
`;

const RELEASE_LOCK_LUA = `
  if redis.call("GET", KEYS[1]) == ARGV[1] then
    return redis.call("DEL", KEYS[1])
  else
    return 0
  end
`;

const CONSUME_OTP_LUA = `
  local v = redis.call("GET", KEYS[1])
  if v then
    redis.call("DEL", KEYS[1])
  end
  return v
`;

const RATE_LIMIT_LUA = `
  local current = redis.call("INCR", KEYS[1])
  if current == 1 then
    redis.call("EXPIRE", KEYS[1], ARGV[1])
  end
  return current
`;

@Injectable()
export class RedisService implements OnModuleDestroy {
  private readonly client: Redis;

  constructor() {
    this.client = new Redis(process.env.REDIS_URL || 'redis://localhost:6379', {
      password: process.env.REDIS_PASSWORD?.trim() || undefined,
      maxRetriesPerRequest: 3,
      enableReadyCheck: true,
      connectTimeout: 5_000,
    });

    this.client.on('error', (err) => {
      console.error('[SANAD][Redis] Connection error:', err.message);
    });
  }

  async ping(): Promise<boolean> {
    try {
      return (await this.client.ping()) === 'PONG';
    } catch {
      return false;
    }
  }

  async acquirePlaybackLock(userId: string, sessionToken: string, ttlSeconds = 90): Promise<boolean> {
    try {
      const result = await this.client.set(`playback_lock:${userId}`, sessionToken, 'EX', ttlSeconds, 'NX');
      return result === 'OK';
    } catch {
      throw new ServiceUnavailableException('خدمة إدارة جلسات الفيديو غير متاحة مؤقتًا.');
    }
  }

  async forceReplacePlaybackLock(userId: string, sessionToken: string, ttlSeconds = 90): Promise<void> {
    try {
      await this.client.set(`playback_lock:${userId}`, sessionToken, 'EX', ttlSeconds);
    } catch {
      throw new ServiceUnavailableException('خدمة إدارة جلسات الفيديو غير متاحة مؤقتًا.');
    }
  }

  async revokeUserPlaybackLock(userId: string): Promise<void> {
    try {
      await this.client.del(`playback_lock:${userId}`);
    } catch {
      // Best-effort revocation when DB status already revoked
    }
  }

  async refreshPlaybackLock(userId: string, sessionToken: string, ttlSeconds = 90): Promise<boolean> {
    try {
      const res = await this.client.eval(REFRESH_LOCK_LUA, 1, `playback_lock:${userId}`, sessionToken, String(ttlSeconds));
      return Number(res) === 1;
    } catch {
      throw new ServiceUnavailableException('تعذر التحقق من جلسة المشاهدة مؤقتًا.');
    }
  }

  async releasePlaybackLock(userId: string, sessionToken: string): Promise<void> {
    try {
      await this.client.eval(RELEASE_LOCK_LUA, 1, `playback_lock:${userId}`, sessionToken);
    } catch {
      // Best-effort cleanup
    }
  }

  /**
   * Computes a wall-clock-bounded watched seconds delta so clients cannot fast-forward
   * or spam heartbeats to reach 90% completion in a few seconds.
   */
  async clampWatchedDeltaByElapsedTime(
    userId: string,
    lessonId: string,
    sessionToken: string,
    claimedDeltaSeconds: number,
  ): Promise<number> {
    const key = `hb_ts:${userId}:${lessonId}:${sessionToken}`;
    const nowSec = Math.floor(Date.now() / 1000);
    try {
      const prevRaw = await this.client.get(key);
      await this.client.set(key, String(nowSec), 'EX', 3600);
      if (!prevRaw) {
        return Math.max(0, Math.min(35, claimedDeltaSeconds));
      }
      const elapsed = Math.max(0, nowSec - Number(prevRaw));
      // Allow slight playback-speed tolerance (up to 1.5x + 5s buffer) capped at 60s
      const maxAllowed = Math.min(60, Math.ceil(elapsed * 1.5) + 5);
      return Math.max(0, Math.min(maxAllowed, claimedDeltaSeconds));
    } catch {
      return Math.max(0, Math.min(35, claimedDeltaSeconds));
    }
  }

  async checkRateLimit(bucket: string, maxRequests: number, windowSeconds: number): Promise<boolean> {
    try {
      const count = await this.client.eval(RATE_LIMIT_LUA, 1, `rl:${bucket}`, String(windowSeconds));
      return Number(count) <= maxRequests;
    } catch {
      // Fail closed on auth/code rate limits when Redis is down
      throw new ServiceUnavailableException('خدمة الحماية من تكرار الطلبات غير متاحة مؤقتًا.');
    }
  }

  async storeOtp(phone: string, purpose: string, codeHash: string, ttlSeconds = 300): Promise<void> {
    try {
      await this.client.set(`otp:${purpose}:${phone}`, codeHash, 'EX', ttlSeconds);
    } catch {
      throw new ServiceUnavailableException('خدمة رموز التحقق غير متاحة مؤقتًا.');
    }
  }

  async consumeOtp(phone: string, purpose: string): Promise<string | null> {
    try {
      const res = await this.client.eval(CONSUME_OTP_LUA, 1, `otp:${purpose}:${phone}`);
      return typeof res === 'string' ? res : null;
    } catch {
      throw new ServiceUnavailableException('خدمة رموز التحقق غير متاحة مؤقتًا.');
    }
  }

  async onModuleDestroy() {
    await this.client.quit();
  }
}
