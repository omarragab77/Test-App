// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
import {
  BadRequestException,
  Body,
  Controller,
  Delete,
  ForbiddenException,
  Get,
  Headers,
  HttpException,
  HttpStatus,
  NotFoundException,
  Param,
  Patch,
  Post,
  Query,
  Req,
  UnauthorizedException,
  UseGuards,
} from '@nestjs/common';
import * as crypto from 'crypto';
import { Request } from 'express';
import { DatabaseService } from '../common/database.service';
import { RedisService } from '../common/redis.service';
import { CurrentUser, JwtAuthGuard, Roles, RolesGuard } from '../common/auth.guard';
import {
  AddExamQuestionDto,
  AdminBootstrapDto,
  AdminLoginDto,
  BroadcastNotificationDto,
  CreateActivationBatchDto,
  CreateCourseDto,
  CreateExamDto,
  CreateLessonDto,
  DeviceChangeDecisionDto,
  ManualSubscriptionDto,
  ModerateCommentDto,
  ToggleDeviceExceptionDto,
  TusSignatureDto,
  UpdateCourseStatusDto,
  UpdateStudentStatusDto,
} from '../common/dto';
import {
  TokenPayload,
  createBunnyTusUploadSignature,
  generateActivationCode,
  hashActivationCode,
  hashPassword,
  isUuid,
  normalizeClientIp,
  recordAuditLog,
  sanitizePagination,
  signJwt,
  timingSafeStringEqual,
  verifyPassword,
} from '../common/security.utils';

const ADMIN_ROLES: TokenPayload['role'][] = ['teacher', 'content_admin', 'support_admin', 'finance_admin'];

/**
 * Teacher & Assistants Admin API (/v1/admin/*).
 * Protected by live DB-backed JWT Auth, Role-Based Access Control (RBAC), DTO validation,
 * advisory-locked first-run setup, pagination, idempotency, and append-only audit logging.
 */
@Controller('v1/admin')
export class AdminController {
  constructor(
    private readonly db: DatabaseService,
    private readonly redis: RedisService,
  ) {}

  // --- Admin Auth & First-Run Bootstrap ---
  @Get('auth/status')
  async getAdminAuthStatus() {
    const res = await this.db.query<{ cnt: string }>(
      `SELECT COUNT(*)::text AS cnt FROM users WHERE role IN ('teacher', 'content_admin', 'support_admin', 'finance_admin') AND status = 'active'`,
    );
    return {
      needsInitialSetup: Number(res.rows[0]?.cnt || 0) === 0,
      passcodeConfigured: Boolean(process.env.ADMIN_BOOTSTRAP_PASSCODE?.trim()),
    };
  }

  @Post('auth/setup-initial')
  async setupInitialTeacher(@Body() body: AdminBootstrapDto) {
    const envPasscode = process.env.ADMIN_BOOTSTRAP_PASSCODE?.trim();
    if (envPasscode && !timingSafeStringEqual(body.bootstrapPasscode || '', envPasscode)) {
      throw new ForbiddenException('رمز التأسيس غير صحيح.');
    }

    const teacher = await this.db.withTransaction(async (client) => {
      // Advisory lock guarantees two concurrent bootstrap calls cannot create two teacher accounts
      await client.query(`SELECT pg_advisory_xact_lock(72839104)`);
      const existing = await client.query<{ cnt: string }>(
        `SELECT COUNT(*)::text AS cnt FROM users WHERE role = 'teacher' AND status = 'active'`,
      );
      if (Number(existing.rows[0]?.cnt || 0) > 0) {
        throw new ForbiddenException('تم إعداد حساب المدرس بالفعل. استخدم تسجيل الدخول.');
      }
      const hash = hashPassword(body.password);
      const created = await client.query<{ id: string; full_name: string }>(
        `INSERT INTO users (full_name, phone, password_hash, role, status)
         VALUES ($1, $2, $3, 'teacher', 'active')
         RETURNING id, full_name`,
        [body.fullName.trim(), body.phone.trim(), hash],
      );
      return created.rows[0];
    });

    await recordAuditLog(this.db, teacher.id, 'admin_bootstrap_created', 'user', teacher.id);
    const accessToken = signJwt({ sub: teacher.id, role: 'teacher' }, 60 * 60 * 4, 'access');
    return { accessToken, user: { id: teacher.id, fullName: teacher.full_name, role: 'teacher' } };
  }

  @Post('auth/login')
  async adminLogin(@Body() body: AdminLoginDto, @Req() req: Request) {
    const phone = body.phone.trim();
    const clientIp = normalizeClientIp(req.ip);
    const allowed = await this.redis.checkRateLimit(`admin_login:${clientIp}:${phone}`, 6, 300);
    if (!allowed) {
      throw new HttpException('محاولات كثيرة. تم التقييد مؤقتًا للحماية.', HttpStatus.TOO_MANY_REQUESTS);
    }
    const res = await this.db.query<{
      id: string;
      full_name: string;
      password_hash: string;
      role: TokenPayload['role'];
      status: string;
    }>(
      `SELECT id, full_name, password_hash, role, status FROM users WHERE phone = $1 LIMIT 1`,
      [phone],
    );
    const user = res.rows[0];
    if (!user || user.status !== 'active' || !ADMIN_ROLES.includes(user.role) || !verifyPassword(body.password, user.password_hash)) {
      throw new UnauthorizedException('بيانات الدخول غير صحيحة.');
    }
    await recordAuditLog(this.db, user.id, 'admin_login_succeeded', 'user', user.id);
    const accessToken = signJwt({ sub: user.id, role: user.role }, 60 * 60 * 4, 'access');
    return { accessToken, user: { id: user.id, fullName: user.full_name, role: user.role } };
  }

  // --- Overview KPIs ---
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles(...ADMIN_ROLES)
  @Get('overview')
  async getOverview() {
    const [students, subs, courses, pendingComments, openReports, pendingDeviceReqs] = await Promise.all([
      this.db.query<{ cnt: string }>(`SELECT COUNT(*)::text AS cnt FROM users WHERE role = 'student' AND status = 'active'`),
      this.db.query<{ cnt: string }>(`SELECT COUNT(*)::text AS cnt FROM subscriptions WHERE status = 'active' AND ends_at > NOW()`),
      this.db.query<{ cnt: string }>(`SELECT COUNT(*)::text AS cnt FROM courses WHERE status != 'archived'`),
      this.db.query<{ cnt: string }>(`SELECT COUNT(*)::text AS cnt FROM lesson_comments WHERE status = 'pending_moderation'`),
      this.db.query<{ cnt: string }>(`SELECT COUNT(*)::text AS cnt FROM lesson_reports WHERE status = 'open'`),
      this.db.query<{ cnt: string }>(`SELECT COUNT(*)::text AS cnt FROM device_change_requests WHERE status = 'pending'`),
    ]);
    return {
      activeStudents: Number(students.rows[0]?.cnt || 0),
      activeSubscriptions: Number(subs.rows[0]?.cnt || 0),
      totalCourses: Number(courses.rows[0]?.cnt || 0),
      pendingComments: Number(pendingComments.rows[0]?.cnt || 0),
      openReports: Number(openReports.rows[0]?.cnt || 0),
      pendingDeviceRequests: Number(pendingDeviceReqs.rows[0]?.cnt || 0),
    };
  }

  // --- Courses, Lessons & Bunny Stream TUS ---
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'content_admin')
  @Get('courses')
  async listCourses() {
    const res = await this.db.query(
      `SELECT c.id, c.title, c.subject, c.description, c.status, c.position,
              (SELECT COUNT(*)::int FROM lessons l WHERE l.course_id = c.id) AS "lessonCount",
              (SELECT COUNT(*)::int FROM units u WHERE u.course_id = c.id) AS "unitCount"
       FROM courses c
       ORDER BY c.position ASC, c.created_at DESC`,
    );
    return res.rows;
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'content_admin')
  @Post('courses')
  async createCourse(@CurrentUser() actor: TokenPayload, @Body() body: CreateCourseDto) {
    const status = body.status || 'draft';
    const created = await this.db.query<{ id: string }>(
      `INSERT INTO courses (title, subject, description, status) VALUES ($1, $2, $3, $4::content_status) RETURNING id`,
      [body.title.trim(), body.subject.trim(), String(body.description || '').trim(), status],
    );
    await recordAuditLog(this.db, actor.sub, 'course_created', 'course', created.rows[0].id, { title: body.title });
    return { id: created.rows[0].id, ok: true };
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'content_admin')
  @Patch('courses/:id/status')
  async updateCourseStatus(
    @CurrentUser() actor: TokenPayload,
    @Param('id') id: string,
    @Body() body: UpdateCourseStatusDto,
  ) {
    if (!isUuid(id)) throw new BadRequestException('معرّف الكورس غير صالح.');
    const res = await this.db.query(
      `UPDATE courses SET status = $1::content_status WHERE id = $2 RETURNING id`,
      [body.status, id],
    );
    if (res.rows.length === 0) throw new NotFoundException('الكورس غير موجود.');
    await recordAuditLog(this.db, actor.sub, 'course_status_changed', 'course', id, { status: body.status });
    return { ok: true };
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'content_admin')
  @Post('courses/:courseId/lessons')
  async createLesson(
    @CurrentUser() actor: TokenPayload,
    @Param('courseId') courseId: string,
    @Body() body: CreateLessonDto,
  ) {
    if (!isUuid(courseId)) throw new BadRequestException('معرّف الكورس غير صالح.');
    return this.db.withTransaction(async (client) => {
      const courseExists = await client.query(`SELECT id FROM courses WHERE id = $1 LIMIT 1`, [courseId]);
      if (courseExists.rows.length === 0) throw new NotFoundException('الكورس غير موجود.');

      let unitRes = await client.query<{ id: string }>(
        `SELECT id FROM units WHERE course_id = $1 ORDER BY position ASC LIMIT 1`,
        [courseId],
      );
      if (!unitRes.rows[0]) {
        unitRes = await client.query<{ id: string }>(
          `INSERT INTO units (course_id, title, position) VALUES ($1, 'الوحدة الأولى', 1) RETURNING id`,
          [courseId],
        );
      }
      const lessonRes = await client.query<{ id: string }>(
        `INSERT INTO lessons (course_id, unit_id, title, summary, is_free_preview, status)
         VALUES ($1, $2, $3, $4, $5, 'published') RETURNING id`,
        [courseId, unitRes.rows[0].id, body.title.trim(), String(body.summary || '').trim(), Boolean(body.isFreePreview)],
      );
      const videoId = `pending_${crypto.randomUUID()}`;
      await client.query(
        `INSERT INTO videos (lesson_id, provider, provider_video_id, duration_seconds, status)
         VALUES ($1, 'bunny_stream', $2, $3, 'uploading')`,
        [lessonRes.rows[0].id, videoId, Math.max(0, Number(body.durationSeconds) || 0)],
      );
      await recordAuditLog(this.db, actor.sub, 'lesson_created', 'lesson', lessonRes.rows[0].id, { title: body.title });
      return { lessonId: lessonRes.rows[0].id, videoId, tusUpload: createBunnyTusUploadSignature(videoId) };
    });
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'content_admin')
  @Post('videos/tus-upload-signature')
  createTusSignature(@Body() body: TusSignatureDto) {
    return createBunnyTusUploadSignature(body.videoId.trim());
  }

  // --- Students, Devices & Change Requests ---
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'support_admin')
  @Get('students')
  async listStudents(
    @Query('q') q?: string,
    @Query('page') page?: string,
    @Query('limit') limit?: string,
  ) {
    const search = `%${String(q || '').trim()}%`;
    const pg = sanitizePagination(page, limit, 100);
    const res = await this.db.query(
      `SELECT u.id, u.full_name AS "fullName", u.student_code AS "studentCode", u.phone, u.status,
              u.guardian_phone AS "guardianPhone",
              (SELECT COUNT(*)::int FROM devices d WHERE d.user_id = u.id AND d.revoked_at IS NULL) AS "activeDevices",
              EXISTS (
                SELECT 1 FROM subscriptions s WHERE s.user_id = u.id AND s.status = 'active' AND s.ends_at > NOW()
              ) AS "hasActiveSub"
       FROM users u
       WHERE u.role = 'student' AND ($1 = '%%' OR u.full_name ILIKE $1 OR u.phone ILIKE $1 OR COALESCE(u.student_code,'') ILIKE $1)
       ORDER BY u.created_at DESC LIMIT $2 OFFSET $3`,
      [search, pg.limit, pg.offset],
    );
    return res.rows;
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'support_admin')
  @Get('devices')
  async listStudentDevices(@Query('userId') userId?: string) {
    if (userId && !isUuid(userId)) throw new BadRequestException('معرّف الطالب غير صالح.');
    const res = await this.db.query(
      `SELECT d.id, d.user_id AS "userId", u.full_name AS "studentName", d.model,
              d.os_version AS "osVersion", d.widevine_level AS "widevineLevel",
              d.is_exception_allowed AS "isExceptionAllowed", d.last_seen_at AS "lastSeenAt",
              d.revoked_at AS "revokedAt"
       FROM devices d
       JOIN users u ON u.id = d.user_id
       WHERE ($1::uuid IS NULL OR d.user_id = $1::uuid)
       ORDER BY d.last_seen_at DESC LIMIT 100`,
      [userId || null],
    );
    return res.rows;
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'support_admin')
  @Patch('students/:id/status')
  async setStudentStatus(
    @CurrentUser() actor: TokenPayload,
    @Param('id') id: string,
    @Body() body: UpdateStudentStatusDto,
  ) {
    if (!isUuid(id)) throw new BadRequestException('معرّف الطالب غير صالح.');
    const updated = await this.db.query(
      `UPDATE users SET status = $1::user_status, updated_at = NOW() WHERE id = $2 AND role = 'student' RETURNING id`,
      [body.status, id],
    );
    if (updated.rows.length === 0) throw new NotFoundException('الطالب غير موجود.');
    if (body.status === 'suspended') {
      await this.db.query(`UPDATE sessions SET revoked_at = NOW() WHERE user_id = $1`, [id]);
      await this.redis.revokeUserPlaybackLock(id);
    }
    await recordAuditLog(this.db, actor.sub, 'student_status_updated', 'user', id, { status: body.status });
    return { ok: true };
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'support_admin')
  @Patch('devices/:id/exception')
  async toggleDeviceException(
    @CurrentUser() actor: TokenPayload,
    @Param('id') id: string,
    @Body() body: ToggleDeviceExceptionDto,
  ) {
    if (!isUuid(id)) throw new BadRequestException('معرّف الجهاز غير صالح.');
    const res = await this.db.query(
      `UPDATE devices SET is_exception_allowed = $1 WHERE id = $2 RETURNING id`,
      [body.allowed, id],
    );
    if (res.rows.length === 0) throw new NotFoundException('الجهاز غير موجود.');
    await recordAuditLog(this.db, actor.sub, 'device_exception_toggled', 'device', id, { allowed: body.allowed });
    return { ok: true };
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'support_admin')
  @Delete('devices/:id')
  async revokeDevice(@CurrentUser() actor: TokenPayload, @Param('id') id: string) {
    if (!isUuid(id)) throw new BadRequestException('معرّف الجهاز غير صالح.');
    const res = await this.db.query<{ user_id: string }>(
      `UPDATE devices SET revoked_at = NOW() WHERE id = $1 RETURNING user_id`,
      [id],
    );
    if (res.rows.length === 0) throw new NotFoundException('الجهاز غير موجود.');
    await this.db.query(`UPDATE sessions SET revoked_at = NOW() WHERE device_id = $1`, [id]);
    await this.redis.revokeUserPlaybackLock(res.rows[0].user_id);
    await recordAuditLog(this.db, actor.sub, 'device_revoked', 'device', id);
    return { ok: true };
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'support_admin')
  @Get('device-change-requests')
  async listDeviceChangeRequests() {
    const res = await this.db.query(
      `SELECT r.id, r.user_id AS "userId", u.full_name AS "studentName", u.phone,
              r.reason, r.status, r.created_at AS "createdAt"
       FROM device_change_requests r
       JOIN users u ON u.id = r.user_id
       ORDER BY (r.status = 'pending') DESC, r.created_at DESC LIMIT 100`,
    );
    return res.rows;
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'support_admin')
  @Post('device-change-requests/:id/decision')
  async decideDeviceChange(
    @CurrentUser() actor: TokenPayload,
    @Param('id') id: string,
    @Body() body: DeviceChangeDecisionDto,
  ) {
    if (!isUuid(id)) throw new BadRequestException('معرّف الطلب غير صالح.');
    return this.db.withTransaction(async (client) => {
      const reqRes = await client.query<{ user_id: string; old_device_id: string | null }>(
        `UPDATE device_change_requests
         SET status = $1, reviewed_by = $2, reviewed_at = NOW()
         WHERE id = $3 AND status = 'pending' RETURNING user_id, old_device_id`,
        [body.decision, actor.sub, id],
      );
      const row = reqRes.rows[0];
      if (!row) throw new BadRequestException('الطلب غير موجود أو تمت مراجعته بالفعل.');
      if (body.decision === 'approved' && row.old_device_id) {
        await client.query(`UPDATE devices SET revoked_at = NOW() WHERE id = $1`, [row.old_device_id]);
        await client.query(`UPDATE sessions SET revoked_at = NOW() WHERE device_id = $1`, [row.old_device_id]);
        await this.redis.revokeUserPlaybackLock(row.user_id);
      }
      await recordAuditLog(this.db, actor.sub, `device_change_${body.decision}`, 'device_change_request', id);
      return { ok: true };
    });
  }

  // --- Plans, Subscriptions, Activation Code Batches & Payments ---
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'finance_admin')
  @Get('plans')
  async listPlans() {
    const res = await this.db.query(
      `SELECT id, name, duration_days AS "durationDays", price_piasters AS "pricePiasters", is_active AS "isActive"
       FROM plans ORDER BY price_piasters ASC`,
    );
    return res.rows;
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'finance_admin')
  @Post('subscriptions/manual')
  async activateManualSubscription(
    @CurrentUser() actor: TokenPayload,
    @Body() body: ManualSubscriptionDto,
    @Headers('idempotency-key') idempotencyKey?: string,
  ) {
    const cleanKey = idempotencyKey?.trim().slice(0, 128) || '';
    return this.db.withTransaction(async (client) => {
      if (cleanKey) {
        const cached = await client.query<{ response_json: unknown }>(
          `SELECT response_json FROM idempotency_keys
           WHERE idempotency_key = $1 AND user_id = $2 AND scope = 'manual_sub' LIMIT 1`,
          [cleanKey, actor.sub],
        );
        if (cached.rows[0]) return cached.rows[0].response_json;
      }

      const planRes = await client.query<{ duration_days: number; price_piasters: number }>(
        `SELECT COALESCE(duration_days, 30) AS duration_days, price_piasters FROM plans WHERE id = $1`,
        [body.planId],
      );
      const plan = planRes.rows[0];
      if (!plan) throw new NotFoundException('الباقة غير موجودة.');

      const userExists = await client.query(`SELECT id FROM users WHERE id = $1 AND role = 'student' LIMIT 1`, [
        body.userId,
      ]);
      if (userExists.rows.length === 0) throw new NotFoundException('الطالب غير موجود.');

      const days = body.durationDays || plan.duration_days;
      const sub = await client.query<{ id: string }>(
        `INSERT INTO subscriptions (user_id, plan_id, starts_at, ends_at, status)
         VALUES ($1, $2, NOW(), NOW() + ($3 || ' days')::interval, 'active') RETURNING id`,
        [body.userId, body.planId, days],
      );
      await client.query(
        `INSERT INTO payments (subscription_id, user_id, amount_piasters, method, reference, recorded_by, status)
         VALUES ($1, $2, $3, $4, $5, $6, 'confirmed')`,
        [sub.rows[0].id, body.userId, plan.price_piasters, body.method || 'cash_center', body.reference || null, actor.sub],
      );
      await recordAuditLog(this.db, actor.sub, 'subscription_manual_activated', 'subscription', sub.rows[0].id, {
        userId: body.userId,
        days,
      });

      const response = { ok: true, subscriptionId: sub.rows[0].id };
      if (cleanKey) {
        await client.query(
          `INSERT INTO idempotency_keys (idempotency_key, user_id, scope, response_json)
           VALUES ($1, $2, 'manual_sub', $3::jsonb)
           ON CONFLICT (idempotency_key, user_id, scope) DO NOTHING`,
          [cleanKey, actor.sub, JSON.stringify(response)],
        );
      }
      return response;
    });
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'finance_admin')
  @Get('activation-batches')
  async listActivationBatches() {
    const res = await this.db.query(
      `SELECT b.id, b.label, p.name AS "planName", b.quantity, b.revoked_at AS "revokedAt",
              b.created_at AS "createdAt",
              (SELECT COUNT(*)::int FROM activation_codes ac WHERE ac.batch_id = b.id AND ac.redeemed_at IS NOT NULL) AS "redeemedCount"
       FROM activation_code_batches b
       JOIN plans p ON p.id = b.plan_id
       ORDER BY b.created_at DESC LIMIT 100`,
    );
    return res.rows;
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'finance_admin')
  @Post('activation-batches')
  async createActivationBatch(@CurrentUser() actor: TokenPayload, @Body() body: CreateActivationBatchDto) {
    const quantity = Math.max(1, Math.min(200, body.quantity));
    return this.db.withTransaction(async (client) => {
      const planCheck = await client.query(`SELECT id FROM plans WHERE id = $1 LIMIT 1`, [body.planId]);
      if (planCheck.rows.length === 0) throw new NotFoundException('الباقة غير موجودة.');

      const batchRes = await client.query<{ id: string }>(
        `INSERT INTO activation_code_batches (plan_id, label, quantity, created_by)
         VALUES ($1, $2, $3, $4) RETURNING id`,
        [body.planId, body.label.trim(), quantity, actor.sub],
      );
      const batchId = batchRes.rows[0].id;
      const plainCodes: string[] = [];
      for (let i = 0; i < quantity; i++) {
        const plain = generateActivationCode();
        plainCodes.push(plain);
        await client.query(`INSERT INTO activation_codes (batch_id, code_hash) VALUES ($1, $2)`, [
          batchId,
          hashActivationCode(plain),
        ]);
      }
      await recordAuditLog(this.db, actor.sub, 'activation_batch_created', 'activation_code_batch', batchId, {
        quantity,
      });
      return { batchId, quantity, codes: plainCodes };
    });
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'finance_admin')
  @Post('activation-batches/:id/revoke')
  async revokeActivationBatch(@CurrentUser() actor: TokenPayload, @Param('id') id: string) {
    if (!isUuid(id)) throw new BadRequestException('معرّف الدفعة غير صالح.');
    const res = await this.db.query(
      `UPDATE activation_code_batches SET revoked_at = COALESCE(revoked_at, NOW()) WHERE id = $1 RETURNING id`,
      [id],
    );
    if (res.rows.length === 0) throw new NotFoundException('الدفعة غير موجودة.');
    await recordAuditLog(this.db, actor.sub, 'activation_batch_revoked', 'activation_code_batch', id);
    return { ok: true };
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'finance_admin')
  @Get('payments')
  async listPayments(@Query('page') page?: string, @Query('limit') limit?: string) {
    const pg = sanitizePagination(page, limit, 100);
    const res = await this.db.query(
      `SELECT p.id, u.full_name AS "studentName", p.amount_piasters AS "amountPiasters",
              p.method, p.reference, p.status, p.created_at AS "createdAt"
       FROM payments p
       JOIN users u ON u.id = p.user_id
       ORDER BY p.created_at DESC LIMIT $1 OFFSET $2`,
      [pg.limit, pg.offset],
    );
    return res.rows;
  }

  // --- Exams & Questions ---
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'content_admin')
  @Get('exams')
  async listExams() {
    const res = await this.db.query(
      `SELECT e.id, e.title, c.title AS "courseTitle", e.duration_minutes AS "durationMinutes",
              e.attempts_allowed AS "attemptsAllowed", e.status,
              (SELECT COUNT(*)::int FROM exam_questions q WHERE q.exam_id = e.id) AS "questionCount"
       FROM exams e JOIN courses c ON c.id = e.course_id
       ORDER BY e.created_at DESC`,
    );
    return res.rows;
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'content_admin')
  @Post('exams')
  async createExam(@CurrentUser() actor: TokenPayload, @Body() body: CreateExamDto) {
    const courseCheck = await this.db.query(`SELECT id FROM courses WHERE id = $1 LIMIT 1`, [body.courseId]);
    if (courseCheck.rows.length === 0) throw new NotFoundException('الكورس غير موجود.');
    const res = await this.db.query<{ id: string }>(
      `INSERT INTO exams (course_id, title, duration_minutes, attempts_allowed, status)
       VALUES ($1, $2, $3, $4, 'published') RETURNING id`,
      [body.courseId, body.title.trim(), body.durationMinutes, body.attemptsAllowed],
    );
    await recordAuditLog(this.db, actor.sub, 'exam_created', 'exam', res.rows[0].id, { title: body.title });
    return { id: res.rows[0].id, ok: true };
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'content_admin')
  @Post('exams/:examId/questions')
  async addExamQuestion(
    @CurrentUser() actor: TokenPayload,
    @Param('examId') examId: string,
    @Body() body: AddExamQuestionDto,
  ) {
    if (!isUuid(examId)) throw new BadRequestException('معرّف الامتحان غير صالح.');
    const options = body.type === 'true_false' ? ['صواب', 'خطأ'] : body.options.map((o) => o.trim()).filter(Boolean);
    if (body.correctIndex < 0 || body.correctIndex >= options.length) {
      throw new BadRequestException('فهرس الإجابة الصحيحة خارج نطاق الاختيارات المتاحة.');
    }
    const posRes = await this.db.query<{ next_pos: number }>(
      `SELECT COALESCE(MAX(position), 0)::int + 1 AS next_pos FROM exam_questions WHERE exam_id = $1`,
      [examId],
    );
    const jsonBody = {
      prompt: body.prompt.trim(),
      options,
      correctIndex: body.correctIndex,
      explanation: String(body.explanation || '').trim(),
    };
    const res = await this.db.query<{ id: string }>(
      `INSERT INTO exam_questions (exam_id, position, type, body, points)
       VALUES ($1, $2, $3, $4::jsonb, $5) RETURNING id`,
      [examId, posRes.rows[0].next_pos, body.type, JSON.stringify(jsonBody), body.points],
    );
    await recordAuditLog(this.db, actor.sub, 'question_added', 'exam_question', res.rows[0].id, { examId });
    return { id: res.rows[0].id, ok: true };
  }

  // --- Comments Moderation & Hard Lessons Report ---
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'support_admin')
  @Get('comments')
  async listComments(@Query('page') page?: string, @Query('limit') limit?: string) {
    const pg = sanitizePagination(page, limit, 100);
    const res = await this.db.query(
      `SELECT lc.id, l.title AS "lessonTitle", u.full_name AS "authorName",
              lc.content, lc.status, lc.created_at AS "createdAt"
       FROM lesson_comments lc
       JOIN lessons l ON l.id = lc.lesson_id
       JOIN users u ON u.id = lc.user_id
       ORDER BY (lc.status = 'pending_moderation') DESC, lc.created_at DESC LIMIT $1 OFFSET $2`,
      [pg.limit, pg.offset],
    );
    return res.rows;
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'support_admin')
  @Post('comments/:id/moderate')
  async moderateComment(
    @CurrentUser() actor: TokenPayload,
    @Param('id') id: string,
    @Body() body: ModerateCommentDto,
  ) {
    if (!isUuid(id)) throw new BadRequestException('معرّف التعليق غير صالح.');
    const res = await this.db.query(
      `UPDATE lesson_comments SET status = $1::comment_status, moderated_by = $2 WHERE id = $3 RETURNING id`,
      [body.status, actor.sub, id],
    );
    if (res.rows.length === 0) throw new NotFoundException('التعليق غير موجود.');
    await recordAuditLog(this.db, actor.sub, `comment_${body.status}`, 'lesson_comment', id);
    return { ok: true };
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher', 'content_admin', 'support_admin')
  @Get('hard-lessons')
  async getHardLessons() {
    const res = await this.db.query(
      `SELECT l.id, l.title, c.title AS "courseTitle",
              COUNT(*) FILTER (WHERE lf.understanding = 'not_understood')::int AS "notUnderstoodCount",
              COUNT(*) FILTER (WHERE lf.understanding = 'partial')::int AS "partialCount",
              ROUND(AVG(lf.rating), 1)::float AS "avgRating"
       FROM lessons l
       JOIN courses c ON c.id = l.course_id
       JOIN lesson_feedback lf ON lf.lesson_id = l.id
       GROUP BY l.id, c.title
       HAVING COUNT(*) FILTER (WHERE lf.understanding IN ('not_understood', 'partial')) > 0
       ORDER BY "notUnderstoodCount" DESC, "partialCount" DESC LIMIT 30`,
    );
    return res.rows;
  }

  // --- Notifications & Audit Logs ---
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher')
  @Post('notifications/broadcast')
  async broadcastNotification(@CurrentUser() actor: TokenPayload, @Body() body: BroadcastNotificationDto) {
    const res = await this.db.query<{ id: string }>(
      `INSERT INTO notifications (course_id, title, body, category)
       VALUES ($1, $2, $3, $4) RETURNING id`,
      [body.courseId || null, body.title.trim(), body.body.trim(), String(body.category || 'lesson').slice(0, 40)],
    );
    await recordAuditLog(this.db, actor.sub, 'notification_broadcast', 'notification', res.rows[0].id, {
      title: body.title,
    });
    return { ok: true, id: res.rows[0].id };
  }

  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('teacher')
  @Get('audit-logs')
  async listAuditLogs(@Query('page') page?: string, @Query('limit') limit?: string) {
    const pg = sanitizePagination(page, limit, 100);
    const res = await this.db.query(
      `SELECT a.id, COALESCE(u.full_name, 'النظام') AS "actorName",
              a.action, a.entity_type AS "entityType", a.entity_id AS "entityId",
              a.metadata, a.created_at AS "createdAt"
       FROM audit_logs a
       LEFT JOIN users u ON u.id = a.actor_id
       ORDER BY a.created_at DESC LIMIT $1 OFFSET $2`,
      [pg.limit, pg.offset],
    );
    return res.rows;
  }
}
