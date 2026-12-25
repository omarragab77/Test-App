// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
import { Module } from '@nestjs/common';
import { DatabaseService } from './common/database.service';
import { RedisService } from './common/redis.service';
import { SanadApiController } from './modules/sanad-api.controller';
import { AdminController } from './modules/admin.controller';
import { HealthController } from './modules/health.controller';
import { WebhooksController } from './modules/webhooks.controller';

@Module({
  controllers: [SanadApiController, AdminController, HealthController, WebhooksController],
  providers: [DatabaseService, RedisService],
})
export class AppModule {}
