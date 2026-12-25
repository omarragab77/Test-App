import { Injectable, OnModuleDestroy } from '@nestjs/common';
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

@Injectable()
export class RedisService implements OnModuleDestroy {
  private readonly client: Redis;

  constructor() {
    this.client = new Redis(process.env.REDIS_URL || 'redis://localhost:6379', {
      maxRetriesPerRequest: 3,
      enableReadyCheck: true,
    });
  }

  async acquirePlaybackLock(userId: string, sessionToken: string, ttlSeconds = 90): Promise<boolean> {
    const result = await this.client.set(`playback_lock:${userId}`, sessionToken, 'EX', ttlSeconds, 'NX');
    return result === 'OK';
  }

  async forceReplacePlaybackLock(userId: string, sessionToken: string, ttlSeconds = 90): Promise<void> {
    await this.client.set(`playback_lock:${userId}`, sessionToken, 'EX', ttlSeconds);
  }

  async refreshPlaybackLock(userId: string, sessionToken: string, ttlSeconds = 90): Promise<boolean> {
    const res = await this.client.eval(REFRESH_LOCK_LUA, 1, `playback_lock:${userId}`, sessionToken, String(ttlSeconds));
    return Number(res) === 1;
  }

  async releasePlaybackLock(userId: string, sessionToken: string): Promise<void> {
    await this.client.eval(RELEASE_LOCK_LUA, 1, `playback_lock:${userId}`, sessionToken);
  }

  async checkRateLimit(bucket: string, maxRequests: number, windowSeconds: number): Promise<boolean> {
    const key = `rl:${bucket}`;
    const count = await this.client.incr(key);
    if (count === 1) {
      await this.client.expire(key, windowSeconds);
    }
    return count <= maxRequests;
  }

  async storeOtp(phone: string, purpose: string, codeHash: string, ttlSeconds = 300): Promise<void> {
    await this.client.set(`otp:${purpose}:${phone}`, codeHash, 'EX', ttlSeconds);
  }

  async consumeOtp(phone: string, purpose: string): Promise<string | null> {
    const key = `otp:${purpose}:${phone}`;
    const value = await this.client.get(key);
    if (value) await this.client.del(key);
    return value;
  }

  async onModuleDestroy() {
    await this.client.quit();
  }
}
