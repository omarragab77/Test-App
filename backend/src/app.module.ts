import { Module } from '@nestjs/common';
import { DatabaseService } from './common/database.service';
import { RedisService } from './common/redis.service';
import { SanadApiController } from './modules/sanad-api.controller';
import { AdminController } from './modules/admin.controller';

@Module({
  controllers: [SanadApiController, AdminController],
  providers: [DatabaseService, RedisService],
})
export class AppModule {}
