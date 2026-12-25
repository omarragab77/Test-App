// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
import { Body, Controller, Headers, Post, UnauthorizedException } from '@nestjs/common';
import { DatabaseService } from '../common/database.service';
import { verifyBunnyWebhookSignature } from '../common/security.utils';

/**
 * Bunny Stream video transcoding status webhook.
 * Verified via constant-time comparison against BUNNY_WEBHOOK_SIGNING_KEY.
 */
@Controller('v1/webhooks')
export class WebhooksController {
  constructor(private readonly db: DatabaseService) {}

  @Post('bunny-stream')
  async handleBunnyStream(
    @Headers('x-sanad-webhook-signature') signature: string | undefined,
    @Body() body: { VideoGuid?: string; Status?: number },
  ) {
    if (!verifyBunnyWebhookSignature(signature)) {
      throw new UnauthorizedException('توقيع Webhook غير صالح.');
    }

    const videoGuid = String(body.VideoGuid || '').trim();
    if (!videoGuid) {
      return { ok: true, ignored: true };
    }

    // Bunny Stream status codes: 3 = finished/playable, 4 = resolution ready, 5 = failed
    const numericStatus = Number(body.Status);
    const mappedStatus =
      numericStatus === 3 || numericStatus === 4
        ? 'ready'
        : numericStatus === 5
          ? 'failed'
          : 'processing';

    await this.db.query(
      `UPDATE videos SET status = $1::video_status, updated_at = NOW() WHERE provider_video_id = $2`,
      [mappedStatus, videoGuid],
    );

    return { ok: true, status: mappedStatus };
  }
}
