// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
import { Controller, Get, ServiceUnavailableException } from '@nestjs/common';
import { DatabaseService } from '../common/database.service';
import { RedisService } from '../common/redis.service';

@Controller('v1/health')
export class HealthController {
  constructor(
    private readonly db: DatabaseService,
    private readonly redis: RedisService,
  ) {}

  @Get()
  liveness() {
    return {
      status: 'ok',
      service: 'sanad-api',
      uptimeSeconds: Math.floor(process.uptime()),
      timestamp: new Date().toISOString(),
    };
  }

  @Get('ready')
  async readiness() {
    const [postgresOk, redisOk] = await Promise.all([this.db.ping(), this.redis.ping()]);
    if (!postgresOk || !redisOk) {
      throw new ServiceUnavailableException({
        status: 'degraded',
        checks: { postgres: postgresOk ? 'up' : 'down', redis: redisOk ? 'up' : 'down' },
      });
    }
    return {
      status: 'ready',
      checks: { postgres: 'up', redis: 'up' },
      timestamp: new Date().toISOString(),
    };
  }
}
