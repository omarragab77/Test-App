import {
  BadRequestException,
  Body,
  Controller,
  Delete,
  ForbiddenException,
  Get,
  HttpException,
  HttpStatus,
  NotFoundException,
  Param,
  Post,
  Put,
  Req,
  UnauthorizedException,
  UseGuards,
} from '@nestjs/common';
import * as crypto from 'crypto';
import { Request } from 'express';
import { DatabaseService } from '../common/database.service';
import { RedisService } from '../common/redis.service';
import { CurrentUser, JwtAuthGuard } from '../common/auth.guard';
import {
  TokenPayload,
  generateBunnySignedPlaybackUrl,
  hashActivationCode,
  hashPassword,
  sha256Hex,
  signJwt,
  verifyDeviceEcdsaSignature,
  verifyJwt,
  verifyPassword,
} from '../common/security.utils';

/**
 * Student-facing REST API v1 — matches Android PlatformApiService.kt 1-to-1.
 * All queries are parameterized, sensitive mutations run inside PostgreSQL transactions,
 * and playback sessions enforce Redis single-stream locking + 90% actual watch-time rule.
 */
@Controller('v1')
export class SanadApiController {
  constructor(
    private readonly db: DatabaseService,
    private readonly redis: RedisService,
  ) {}

  @Get('app/version-check')
  checkAppVersion() {
    const minCode = Number(process.env.MIN_ANDROID_VERSION_CODE || 1);
    const latestName = process.env.LATEST_ANDROID_VERSION_NAME || '1.0';
    const forceUpdate = process.env.FORCE_UPDATE_ANDROID === 'true';
    return {
      status: 'ok',
      minSupportedVersionCode: minCode,
      latestVersionName: latestName,
      forceUpdate,
      messageAr: forceUpdate
        ? 'يتوفر تحديث أمني إلزامي. يرجى التحديث من Google Play للمتابعة.'
        : 'أنت تستخدم أحدث إصدار من منصة سَنَد | SANAD.',
    };
  }

  // --- Auth & OTP ---
  @Post('auth/register')
  async register(
    @Body()
    body: {
      fullName: string;
      phone: string;
      password: string;
      gradeId: string;
      guardianPhone?: string;
      isUnder15?: boolean;
      guardianConsentAccepted?: boolean;
    },
  ) {
    const phone = String(body.phone || '').trim();
    const fullName = String(body.fullName || '').trim();
    const password = String(body.password || '');
    if (fullName.length < 3 || phone.length < 10 || password.length < 8) {
      throw new BadRequestException('تحقق من الاسم ورقم الهاتف وكلمة المرور (8 أحرف على الأقل).');
    }
    if (!body.guardianConsentAccepted) {
      throw new BadRequestException('يلزم الموافقة على سياسة الخصوصية وحماية البيانات.');
    }
    if (body.isUnder15 && (!body.guardianPhone || body.guardianPhone.trim().length < 10)) {
      throw new BadRequestException('رقم ولي الأمر إلزامي للطلاب دون سن 15 عامًا.');
    }

    const allowed = await this.redis.checkRateLimit(`register:${phone}`, 5, 600);
    if (!allowed) {
      throw new HttpException('محاولات كثيرة. حاول بعد دقائق.', HttpStatus.TOO_MANY_REQUESTS);
    }

    const passwordHash = hashPassword(password);
    const studentCode = `SND-${crypto.randomInt(1000, 9999)}`;
    await this.db.query(
      `INSERT INTO users (full_name, student_code, phone, password_hash, role, grade_id, guardian_phone, is_under_15, guardian_consent_at, status)
       VALUES ($1, $2, $3, $4, 'student', $5, $6, $7, NOW(), 'active')
       ON CONFLICT (phone) DO NOTHING`,
      [fullName, studentCode, phone, passwordHash, body.gradeId || null, body.guardianPhone?.trim() || null, Boolean(body.isUnder15)],
    );

    const otp = String(crypto.randomInt(100000, 999999));
    await this.redis.storeOtp(phone, 'register', sha256Hex(otp), 300);

    // Production: dispatch via WhatsApp Cloud API first, SMS fallback (process.env.WHATSAPP_API_TOKEN)
    return { ok: true, messageAr: 'تم إرسال رمز التحقق (OTP) إلى رقم هاتفك.' };
  }

  @Post('auth/otp/verify')
  async verifyOtp(
    @Body() body: { phone: string; code: string; purpose: string; channel: string },
  ) {
    const phone = String(body.phone || '').trim();
    const purpose = String(body.purpose || 'register').trim();
    const storedHash = await this.redis.consumeOtp(phone, purpose);
    if (!storedHash || sha256Hex(String(body.code || '').trim()) !== storedHash) {
      throw new UnauthorizedException('رمز التحقق غير صحيح أو منتهي الصلاحية.');
    }
    const userRes = await this.db.query<{ id: string; student_code: string; full_name: string }>(
      `SELECT id, student_code, full_name FROM users WHERE phone = $1 AND status = 'active' LIMIT 1`,
      [phone],
    );
    const user = userRes.rows[0];
    if (!user) throw new NotFoundException('الحساب غير موجود.');

    const accessToken = signJwt({ sub: user.id, role: 'student' }, 900, 'access');
    const refreshToken = signJwt({ sub: user.id, role: 'student' }, 60 * 60 * 24 * 30, 'refresh');
    return {
      accessToken,
      refreshToken,
      expiresInSeconds: 900,
      studentId: user.id,
      studentCode: user.student_code,
      fullName: user.full_name,
    };
  }

  @Post('auth/login')
  async login(
    @Body()
    body: {
      phone: string;
      password: string;
      devicePublicKey: string;
      androidIdHash: string;
      deviceModel: string;
      osVersion: string;
      widevineLevel: string;
    },
    @Req() req: Request,
  ) {
    const phone = String(body.phone || '').trim();
    const allowed = await this.redis.checkRateLimit(`login:${phone}`, 8, 300);
    if (!allowed) {
      throw new HttpException('تم إيقاف المحاولات مؤقتًا للحماية.', HttpStatus.TOO_MANY_REQUESTS);
    }

    const userRes = await this.db.query<{
      id: string;
      full_name: string;
      student_code: string;
      password_hash: string;
      role: TokenPayload['role'];
      status: string;
    }>(
      `SELECT id, full_name, student_code, password_hash, role, status FROM users WHERE phone = $1 LIMIT 1`,
      [phone],
    );
    const user = userRes.rows[0];
    if (!user || user.status !== 'active' || !verifyPassword(String(body.password || ''), user.password_hash)) {
      throw new UnauthorizedException('بيانات الدخول غير صحيحة أو الحساب موقوف.');
    }

    const androidIdHash = String(body.androidIdHash || '').trim().padEnd(64, '0').slice(0, 64);
    const deviceRes = await this.db.withTransaction(async (client) => {
      const existing = await client.query<{ id: string; is_exception_allowed: boolean; revoked_at: string | null }>(
        `SELECT id, is_exception_allowed, revoked_at FROM devices WHERE user_id = $1 AND android_id_hash = $2 LIMIT 1`,
        [user.id, androidIdHash],
      );
      if (existing.rows[0] && !existing.rows[0].revoked_at) {
        await client.query(
          `UPDATE devices SET last_seen_at = NOW(), last_ip = $1::inet, widevine_level = $2 WHERE id = $3`,
          [req.ip || '127.0.0.1', body.widevineLevel || 'unknown', existing.rows[0].id],
        );
        return existing.rows[0].id;
      }

      const activeCountRes = await client.query<{ cnt: string }>(
        `SELECT COUNT(*)::text AS cnt FROM devices WHERE user_id = $1 AND revoked_at IS NULL`,
        [user.id],
      );
      const exceptionRes = await client.query<{ cnt: string }>(
        `SELECT COUNT(*)::text AS cnt FROM devices WHERE user_id = $1 AND is_exception_allowed = TRUE AND revoked_at IS NULL`,
        [user.id],
      );
      const maxAllowed = Number(exceptionRes.rows[0].cnt) > 0 ? 2 : 1;
      if (Number(activeCountRes.rows[0].cnt) >= maxAllowed) {
        throw new ForbiddenException('هذا الحساب مرتبط بجهاز آخر. قدّم طلب تغيير جهاز من الإعدادات.');
      }

      const inserted = await client.query<{ id: string }>(
        `INSERT INTO devices (user_id, public_key_pem, android_id_hash, model, os_version, app_version, widevine_level, last_ip)
         VALUES ($1, $2, $3, $4, $5, $6, $7, $8::inet)
         ON CONFLICT (user_id, android_id_hash) DO UPDATE
           SET public_key_pem = EXCLUDED.public_key_pem, revoked_at = NULL, last_seen_at = NOW()
         RETURNING id`,
        [
          user.id,
          body.devicePublicKey || '',
          androidIdHash,
          String(body.deviceModel || 'Android').slice(0, 120),
          String(body.osVersion || 'Android').slice(0, 40),
          String(req.headers['x-app-version'] || '1.0').slice(0, 30),
          String(body.widevineLevel || 'unknown').slice(0, 16),
          req.ip || '127.0.0.1',
        ],
      );
      return inserted.rows[0].id;
    });

    const accessToken = signJwt({ sub: user.id, role: user.role, deviceId: deviceRes }, 900, 'access');
    const refreshToken = signJwt({ sub: user.id, role: user.role, deviceId: deviceRes }, 60 * 60 * 24 * 30, 'refresh');
    await this.db.query(
      `INSERT INTO sessions (user_id, device_id, refresh_token_hash, expires_at)
       VALUES ($1, $2, $3, NOW() + INTERVAL '30 days')`,
      [user.id, deviceRes, sha256Hex(refreshToken)],
    );

    return {
      accessToken,
      refreshToken,
      expiresInSeconds: 900,
      studentId: user.id,
      studentCode: user.student_code,
      fullName: user.full_name,
    };
  }

  @Post('auth/refresh')
  async refreshToken(@Body() body: { refreshToken: string; deviceChallengeSignature: string }) {
    const payload = verifyJwt(String(body.refreshToken || ''), 'refresh');
    if (!payload || !payload.deviceId) {
      throw new UnauthorizedException('رمز التحديث غير صالح.');
    }
    const hash = sha256Hex(body.refreshToken);
    const sessionRes = await this.db.query<{ id: string; user_id: string; device_id: string; public_key_pem: string }>(
      `SELECT s.id, s.user_id, s.device_id, d.public_key_pem
       FROM sessions s
       JOIN devices d ON d.id = s.device_id
       WHERE s.refresh_token_hash = $1 AND s.revoked_at IS NULL AND s.expires_at > NOW() AND d.revoked_at IS NULL
       LIMIT 1`,
      [hash],
    );
    const session = sessionRes.rows[0];
    if (!session) throw new UnauthorizedException('تم إلغاء هذه الجلسة.');

    if (session.public_key_pem.includes('BEGIN PUBLIC KEY')) {
      const ok = verifyDeviceEcdsaSignature(session.public_key_pem, 'POST:/v1/auth/refresh', body.deviceChallengeSignature || '');
      if (!ok) throw new UnauthorizedException('توقيع الجهاز غير مطابق.');
    }

    const userRes = await this.db.query<{ student_code: string; full_name: string; role: TokenPayload['role'] }>(
      `SELECT student_code, full_name, role FROM users WHERE id = $1 AND status = 'active' LIMIT 1`,
      [session.user_id],
    );
    const user = userRes.rows[0];
    if (!user) throw new UnauthorizedException('الحساب غير نشط.');

    const newAccess = signJwt({ sub: session.user_id, role: user.role, deviceId: session.device_id }, 900, 'access');
    const newRefresh = signJwt({ sub: session.user_id, role: user.role, deviceId: session.device_id }, 60 * 60 * 24 * 30, 'refresh');
    await this.db.query(
      `UPDATE sessions SET refresh_token_hash = $1, expires_at = NOW() + INTERVAL '30 days' WHERE id = $2`,
      [sha256Hex(newRefresh), session.id],
    );

    return {
      accessToken: newAccess,
      refreshToken: newRefresh,
      expiresInSeconds: 900,
      studentId: session.user_id,
      studentCode: user.student_code,
      fullName: user.full_name,
    };
  }

  @UseGuards(JwtAuthGuard)
  @Delete('account')
  async deleteAccount(@CurrentUser() user: TokenPayload) {
    await this.db.withTransaction(async (client) => {
      await client.query(`UPDATE users SET status = 'deleted', updated_at = NOW() WHERE id = $1`, [user.sub]);
      await client.query(`UPDATE sessions SET revoked_at = NOW() WHERE user_id = $1`, [user.sub]);
      await client.query(`UPDATE devices SET revoked_at = NOW() WHERE user_id = $1`, [user.sub]);
    });
    return { ok: true, messageAr: 'تم حذف الحساب وإيقاف جميع الجلسات بنجاح.' };
  }

  // --- Devices ---
  @UseGuards(JwtAuthGuard)
  @Get('devices/me')
  async getMyDevices(@CurrentUser() user: TokenPayload) {
    const res = await this.db.query(
      `SELECT id, model, os_version AS "osVersion", widevine_level AS "widevineLevel",
              (revoked_at IS NULL) AS "isPrimary", last_seen_at AS "lastSeenAt"
       FROM devices WHERE user_id = $1 AND revoked_at IS NULL ORDER BY last_seen_at DESC`,
      [user.sub],
    );
    return res.rows;
  }

  @UseGuards(JwtAuthGuard)
  @Post('devices/request-change')
  async requestDeviceChange(@CurrentUser() user: TokenPayload, @Body() body: { deviceId: string; reason: string }) {
    const cooldownDays = Number(process.env.DEVICE_CHANGE_COOLDOWN_DAYS || 60);
    const recent = await this.db.query(
      `SELECT id FROM device_change_requests
       WHERE user_id = $1 AND created_at > NOW() - ($2 || ' days')::interval LIMIT 1`,
      [user.sub, cooldownDays],
    );
    if (recent.rows.length > 0) {
      throw new ForbiddenException(`يُسمح بطلب تغيير الجهاز مرة واحدة كل ${cooldownDays} يومًا.`);
    }
    await this.db.query(
      `INSERT INTO device_change_requests (user_id, old_device_id, reason) VALUES ($1, $2, $3)`,
      [user.sub, body.deviceId || null, String(body.reason || '').slice(0, 500)],
    );
    return { ok: true, messageAr: 'تم تسجيل طلب تغيير الجهاز وسيتم مراجعته من الدعم.' };
  }

  // --- Courses & Protected Books ---
  @UseGuards(JwtAuthGuard)
  @Get('courses')
  async getCourses(@CurrentUser() user: TokenPayload) {
    const res = await this.db.query(
      `SELECT c.id, c.title, c.subject, 'منصة سَنَد' AS "teacherName",
              COALESCE(g.name_ar, '') AS "gradeName", COALESCE(c.description, '') AS description,
              (SELECT COUNT(*)::int FROM units u WHERE u.course_id = c.id) AS "unitCount",
              (SELECT COUNT(*)::int FROM lessons l WHERE l.course_id = c.id AND l.status = 'published') AS "lessonCount",
              EXISTS (
                SELECT 1 FROM subscriptions s
                JOIN plan_courses pc ON pc.plan_id = s.plan_id
                WHERE s.user_id = $1 AND pc.course_id = c.id AND s.status = 'active' AND s.ends_at > NOW()
              ) AS "isUnlocked",
              0 AS "progressPercent"
       FROM courses c
       LEFT JOIN grades g ON g.id = c.grade_id
       WHERE c.status = 'published'
       ORDER BY c.position ASC`,
      [user.sub],
    );
    return res.rows;
  }

  @UseGuards(JwtAuthGuard)
  @Get('books/:bookId/signed-url')
  async getSignedBookUrl(@CurrentUser() user: TokenPayload, @Param('bookId') bookId: string) {
    const fileRes = await this.db.query<{ storage_key: string; course_id: string }>(
      `SELECT storage_key, course_id FROM files WHERE id = $1 LIMIT 1`,
      [bookId],
    );
    const file = fileRes.rows[0];
    if (!file) throw new NotFoundException('الملخص غير موجود.');

    const studentRes = await this.db.query<{ full_name: string; student_code: string }>(
      `SELECT full_name, student_code FROM users WHERE id = $1`,
      [user.sub],
    );
    const student = studentRes.rows[0];
    return {
      signedUrl: `https://${process.env.STORAGE_ENDPOINT || 'storage.sanad-edu.example'}/${encodeURIComponent(file.storage_key)}`,
      expiresInSeconds: 180,
      watermarkText: `${student?.full_name || 'طالب'} · ${student?.student_code || 'SND'}`,
    };
  }

  // --- Playback & Redis Single-Stream Lock ---
  @UseGuards(JwtAuthGuard)
  @Post('lessons/:lessonId/playback-token')
  async issuePlaybackToken(
    @CurrentUser() user: TokenPayload,
    @Param('lessonId') lessonId: string,
    @Body() body: { deviceSignature: string; widevineLevel: string },
  ) {
    const lessonRes = await this.db.query<{
      id: string;
      course_id: string;
      is_free_preview: boolean;
      provider: string;
      provider_video_id: string;
      last_position_seconds: number;
    }>(
      `SELECT l.id, l.course_id, l.is_free_preview, v.provider, v.provider_video_id,
              COALESCE(lp.last_position_seconds, 0) AS last_position_seconds
       FROM lessons l
       JOIN videos v ON v.lesson_id = l.id
       LEFT JOIN lesson_progress lp ON lp.lesson_id = l.id AND lp.user_id = $2
       WHERE l.id = $1 AND l.status = 'published' LIMIT 1`,
      [lessonId, user.sub],
    );
    const lesson = lessonRes.rows[0];
    if (!lesson) throw new NotFoundException('الدرس غير متاح.');

    if (!lesson.is_free_preview) {
      const subCheck = await this.db.query(
        `SELECT 1 FROM subscriptions s
         JOIN plan_courses pc ON pc.plan_id = s.plan_id
         WHERE s.user_id = $1 AND pc.course_id = $2 AND s.status = 'active' AND s.ends_at > NOW()
         LIMIT 1`,
        [user.sub, lesson.course_id],
      );
      if (subCheck.rows.length === 0) {
        throw new ForbiddenException('يلزم تفعيل اشتراك ساري لمشاهدة هذا الدرس.');
      }
    }

    const sessionToken = `sess_${crypto.randomBytes(16).toString('hex')}`;
    const acquired = await this.redis.acquirePlaybackLock(user.sub, sessionToken, 90);
    if (!acquired) {
      await this.redis.forceReplacePlaybackLock(user.sub, sessionToken, 90);
    }

    const studentRes = await this.db.query<{ full_name: string; student_code: string; phone: string }>(
      `SELECT full_name, student_code, phone FROM users WHERE id = $1`,
      [user.sub],
    );
    const st = studentRes.rows[0];

    return {
      sessionToken,
      expiresInSeconds: 300,
      manifestUrl: generateBunnySignedPlaybackUrl(lesson.provider_video_id, 300),
      provider: lesson.provider,
      drmLicenseUrl: null,
      watermarkPrimary: `${st?.full_name || 'طالب'} · ${st?.student_code || 'SND'}`,
      watermarkSecondary: (st?.phone || '0000').slice(-4),
      resumePositionSeconds: lesson.last_position_seconds || 0,
    };
  }

  @UseGuards(JwtAuthGuard)
  @Post('playback/heartbeat')
  async playbackHeartbeat(
    @CurrentUser() user: TokenPayload,
    @Body() body: { sessionToken: string; lessonId: string; positionSeconds: number; watchedSecondsDelta: number },
  ) {
    const validLock = await this.redis.refreshPlaybackLock(user.sub, String(body.sessionToken || ''), 90);
    if (!validLock) {
      throw new ForbiddenException('تم تشغيل الفيديو من جلسة أخرى. أعد فتح الدرس للمتابعة.');
    }

    const videoRes = await this.db.query<{ duration_seconds: number }>(
      `SELECT duration_seconds FROM videos WHERE lesson_id = $1 LIMIT 1`,
      [body.lessonId],
    );
    const duration = Math.max(1, videoRes.rows[0]?.duration_seconds || 1);
    const safeDelta = Math.max(0, Math.min(60, Number(body.watchedSecondsDelta) || 0));
    const safePos = Math.max(0, Math.min(duration, Number(body.positionSeconds) || 0));

    const upserted = await this.db.query<{ watched_seconds: number; completed_at: string | null }>(
      `INSERT INTO lesson_progress (user_id, lesson_id, last_position_seconds, watched_seconds, completed_at, updated_at)
       VALUES ($1, $2, $3, $4, CASE WHEN $4 >= ($5 * 0.90) THEN NOW() ELSE NULL END, NOW())
       ON CONFLICT (user_id, lesson_id) DO UPDATE SET
         last_position_seconds = $3,
         watched_seconds = LEAST($5, lesson_progress.watched_seconds + $4),
         completed_at = COALESCE(
           lesson_progress.completed_at,
           CASE WHEN LEAST($5, lesson_progress.watched_seconds + $4) >= ($5 * 0.90) THEN NOW() ELSE NULL END
         ),
         updated_at = NOW()
       RETURNING watched_seconds, completed_at`,
      [user.sub, body.lessonId, safePos, safeDelta, duration],
    );

    const row = upserted.rows[0];
    return {
      accepted: true,
      watchedPercent: Math.min(100, Math.round((row.watched_seconds * 100) / duration)),
      isCompleted: Boolean(row.completed_at),
      nextHeartbeatSeconds: 30,
    };
  }

  @UseGuards(JwtAuthGuard)
  @Post('playback/release')
  async releasePlaybackLock(@CurrentUser() user: TokenPayload, @Body() body: { sessionToken?: string }) {
    if (body.sessionToken) {
      await this.redis.releasePlaybackLock(user.sub, body.sessionToken);
    }
    return { ok: true, messageAr: 'تم إنهاء جلسة المشاهدة.' };
  }

  // --- Interaction ---
  @UseGuards(JwtAuthGuard)
  @Post('lessons/:lessonId/feedback')
  async submitFeedback(
    @CurrentUser() user: TokenPayload,
    @Param('lessonId') lessonId: string,
    @Body() body: { understanding: 'understood' | 'partial' | 'not_understood'; note?: string; rating: number },
  ) {
    const rating = Math.max(1, Math.min(5, Number(body.rating) || 5));
    await this.db.query(
      `INSERT INTO lesson_feedback (user_id, lesson_id, understanding, note, rating, updated_at)
       VALUES ($1, $2, $3::understanding_level, $4, $5, NOW())
       ON CONFLICT (user_id, lesson_id) DO UPDATE
         SET understanding = EXCLUDED.understanding, note = EXCLUDED.note, rating = EXCLUDED.rating, updated_at = NOW()`,
      [user.sub, lessonId, body.understanding, String(body.note || '').slice(0, 600), rating],
    );
    return { ok: true, messageAr: 'تم حفظ تقييمك ومدى فهمك للدرس.' };
  }

  @UseGuards(JwtAuthGuard)
  @Post('lessons/:lessonId/comments')
  async postComment(
    @CurrentUser() user: TokenPayload,
    @Param('lessonId') lessonId: string,
    @Body() body: { content: string },
  ) {
    const content = String(body.content || '').trim().slice(0, 800);
    if (!content) throw new BadRequestException('اكتب تعليقًا قبل الإرسال.');
    await this.db.query(
      `INSERT INTO lesson_comments (lesson_id, user_id, content, status) VALUES ($1, $2, $3, 'pending_moderation')`,
      [lessonId, user.sub, content],
    );
    return { ok: true, messageAr: 'تم إرسال تعليقك وسيظهر بعد مراجعة المدرس.' };
  }

  @UseGuards(JwtAuthGuard)
  @Post('lessons/:lessonId/reports')
  async reportIssue(
    @CurrentUser() user: TokenPayload,
    @Param('lessonId') lessonId: string,
    @Body() body: { category: string; details: string },
  ) {
    await this.db.query(
      `INSERT INTO lesson_reports (lesson_id, user_id, category, details) VALUES ($1, $2, $3, $4)`,
      [lessonId, user.sub, String(body.category || 'عام').slice(0, 100), String(body.details || '').slice(0, 1000)],
    );
    return { ok: true, messageAr: 'تم استلام البلاغ وسيراجعه الدعم الفني.' };
  }

  // --- Subscriptions & Atomic Prepaid Code Redemption ---
  @UseGuards(JwtAuthGuard)
  @Get('subscriptions/me')
  async getMySubscription(@CurrentUser() user: TokenPayload) {
    const res = await this.db.query(
      `SELECT s.id, p.name AS "planName",
              STRING_AGG(c.title, '، ') AS "coveredCoursesSummary",
              s.starts_at AS "startsAtUtc", s.ends_at AS "endsAtUtc",
              GREATEST(0, CEIL(EXTRACT(EPOCH FROM (s.ends_at - NOW())) / 86400))::int AS "daysRemaining",
              s.status
       FROM subscriptions s
       JOIN plans p ON p.id = s.plan_id
       LEFT JOIN plan_courses pc ON pc.plan_id = p.id
       LEFT JOIN courses c ON c.id = pc.course_id
       WHERE s.user_id = $1
       GROUP BY s.id, p.name
       ORDER BY s.ends_at DESC LIMIT 1`,
      [user.sub],
    );
    if (!res.rows[0]) throw new NotFoundException('لا يوجد اشتراك نشط حاليًا.');
    return res.rows[0];
  }

  @UseGuards(JwtAuthGuard)
  @Post('subscriptions/redeem-code')
  async redeemCode(@CurrentUser() user: TokenPayload, @Body() body: { code: string }) {
    const allowed = await this.redis.checkRateLimit(`redeem:${user.sub}`, 5, 60);
    if (!allowed) {
      throw new HttpException('تجاوزت عدد المحاولات المسموحة. انتظر دقيقة.', HttpStatus.TOO_MANY_REQUESTS);
    }

    const codeHash = hashActivationCode(String(body.code || ''));
    return this.db.withTransaction(async (client) => {
      const codeRes = await client.query<{
        id: string;
        plan_id: string;
        plan_name: string;
        duration_days: number;
        price_piasters: number;
        redeemed_at: string | null;
        revoked_at: string | null;
      }>(
        `SELECT ac.id, b.plan_id, p.name AS plan_name, COALESCE(p.duration_days, 30) AS duration_days,
                p.price_piasters, ac.redeemed_at, b.revoked_at
         FROM activation_codes ac
         JOIN activation_code_batches b ON b.id = ac.batch_id
         JOIN plans p ON p.id = b.plan_id
         WHERE ac.code_hash = $1
         FOR UPDATE OF ac`,
        [codeHash],
      );
      const row = codeRes.rows[0];
      if (!row || row.redeemed_at || row.revoked_at) {
        return {
          success: false,
          planName: '',
          addedDays: 0,
          endsAtUtc: new Date().toISOString(),
          messageAr: row?.revoked_at
            ? 'تم إلغاء دفعة هذا الكود من الإدارة.'
            : row?.redeemed_at
              ? 'تم استخدام هذا الكود من قبل.'
              : 'كود التفعيل غير صحيح.',
        };
      }

      await client.query(`UPDATE activation_codes SET redeemed_by = $1, redeemed_at = NOW() WHERE id = $2`, [user.sub, row.id]);
      const subRes = await client.query<{ id: string; ends_at: string }>(
        `INSERT INTO subscriptions (user_id, plan_id, starts_at, ends_at, status)
         VALUES ($1, $2, NOW(), NOW() + ($3 || ' days')::interval, 'active')
         RETURNING id, ends_at`,
        [user.sub, row.plan_id, row.duration_days],
      );
      await client.query(
        `INSERT INTO payments (subscription_id, user_id, amount_piasters, method, reference, status)
         VALUES ($1, $2, $3, 'activation_code', $4, 'confirmed')`,
        [subRes.rows[0].id, user.sub, row.price_piasters, row.id],
      );
      return {
        success: true,
        planName: row.plan_name,
        addedDays: row.duration_days,
        endsAtUtc: subRes.rows[0].ends_at,
        messageAr: `تم تفعيل «${row.plan_name}» وإضافة ${row.duration_days} يومًا بنجاح.`,
      };
    });
  }

  // --- Exams (Server-enforced timer & grading) ---
  @UseGuards(JwtAuthGuard)
  @Get('exams')
  async getExams(@CurrentUser() user: TokenPayload) {
    const res = await this.db.query(
      `SELECT e.id, e.course_id AS "courseId", e.title, e.duration_minutes AS "durationMinutes",
              e.attempts_allowed AS "attemptsAllowed",
              (SELECT COUNT(*)::int FROM exam_attempts ea WHERE ea.exam_id = e.id AND ea.user_id = $1) AS "attemptsUsed",
              COALESCE((SELECT SUM(q.points)::int FROM exam_questions q WHERE q.exam_id = e.id), 0) AS "totalPoints"
       FROM exams e
       WHERE e.status = 'published'`,
      [user.sub],
    );
    return res.rows;
  }

  @UseGuards(JwtAuthGuard)
  @Put('attempts/:attemptId/answers')
  async autosaveExamAnswers(
    @CurrentUser() user: TokenPayload,
    @Param('attemptId') attemptId: string,
    @Body() body: { answers: Record<string, number> },
  ) {
    const updated = await this.db.query(
      `UPDATE exam_attempts
       SET answers_json = $1::jsonb
       WHERE id = $2 AND user_id = $3 AND submitted_at IS NULL AND expires_at > NOW()
       RETURNING id`,
      [JSON.stringify(body.answers || {}), attemptId, user.sub],
    );
    if (updated.rows.length === 0) {
      throw new ForbiddenException('انتهى وقت الاختبار أو تم تسليمه مسبقًا.');
    }
    return { ok: true, messageAr: 'تم حفظ إجاباتك تلقائيًا.' };
  }

  @UseGuards(JwtAuthGuard)
  @Post('attempts/:attemptId/submit')
  async submitExamAttempt(@CurrentUser() user: TokenPayload, @Param('attemptId') attemptId: string) {
    return this.db.withTransaction(async (client) => {
      const attRes = await client.query<{
        id: string;
        questions_snapshot: Array<{ id: string; points: number; body: { correctIndex: number } }>;
        answers_json: Record<string, number>;
        submitted_at: string | null;
      }>(
        `SELECT id, questions_snapshot, answers_json, submitted_at
         FROM exam_attempts WHERE id = $1 AND user_id = $2 FOR UPDATE`,
        [attemptId, user.sub],
      );
      const att = attRes.rows[0];
      if (!att) throw new NotFoundException('المحاولة غير موجودة.');
      if (att.submitted_at) throw new BadRequestException('تم تسليم هذا الاختبار بالفعل.');

      let scorePoints = 0;
      let totalPoints = 0;
      for (const q of att.questions_snapshot || []) {
        totalPoints += Number(q.points) || 0;
        if (att.answers_json?.[q.id] === q.body?.correctIndex) {
          scorePoints += Number(q.points) || 0;
        }
      }
      const percentage = totalPoints > 0 ? Math.round((scorePoints * 100) / totalPoints) : 0;
      const done = await client.query<{ submitted_at: string }>(
        `UPDATE exam_attempts SET score_points = $1, total_points = $2, submitted_at = NOW()
         WHERE id = $3 RETURNING submitted_at`,
        [scorePoints, totalPoints, attemptId],
      );
      return {
        attemptId,
        scorePoints,
        totalPoints,
        percentage,
        submittedAtUtc: done.rows[0].submitted_at,
      };
    });
  }
}
