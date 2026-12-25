# الخادم الخلفي — «سَنَد | SANAD» (`backend/`)

خادم **NestJS 10 Modular Monolith** متصل بـ **PostgreSQL 16** و**Redis 7** و**Bunny Stream** مع حزمة حماية متكاملة.

## البنية البرمجية
- `database/schema.sql` — مخطط PostgreSQL 16 متكرر الآمن (`IF NOT EXISTS`)، قيود `CHECK`، فهارس للأداء العالي، جدول `idempotency_keys`، جدول `schema_migrations`، وTrigger يمنع تعديل أو حذف `audit_logs`.
- `database/seed.sql` — بيانات تجريبية عربية (صفوف، طلاب، 4 كورسات، 6 وحدات، 11 درسًا، كتب، باقات، امتحانات، تعليقات).
- `database/backup.sh` و`database/restore.sh` — نسخ احتياطي مضغوط مع بصمة `SHA-256` واستعادة محمية بتأكيد صريح.
- `src/common/dto.ts` — DTOs فعلية بـ `class-validator` تعمل مع `ValidationPipe`.
- `src/common/http-exception.filter.ts` — تنسيق أخطاء JSON موحد مع حجب الأسرار من السجلات.
- `src/common/redis.service.ts` — Lua scripts ذرية لقفل التشغيل المتزامن، استهلاك OTP، تحديد معدل الطلبات، وحساب حد الزمن المنقضي للنبضات.
- `src/common/auth.guard.ts` — تحقق JWT مع فحص حي من حالة المستخدم وصلاحيته وعدم إلغاء الجهاز في قاعدة البيانات.
- `src/modules/` — وحدات `/v1` (`sanad-api.controller.ts`)، `/v1/admin` (`admin.controller.ts`)، `/v1/health` (`health.controller.ts`)، و`/v1/webhooks/bunny-stream` (`webhooks.controller.ts`).
- `test/security.test.mjs` — اختبارات وحدة وأمان تعمل بأداة `node --test` المدمجة دون حزم خارجية.

## التشغيل والاختبار المحلي
```bash
cp .env.example .env
docker compose up -d postgres redis
npm install
npm run seed:codes
npm test
npm run build
npm run start:dev
```
فحص الصحة:
- `GET /v1/health` (Liveness)
- `GET /v1/health/ready` (Readiness: PostgreSQL + Redis)

## ملاحظات أمنية وتشغيلية
- منافذ PostgreSQL وRedis في `docker-compose.yml` مرتبطة بـ `127.0.0.1` فقط لمنع انكشافها للإنترنت.
- حاوية `Dockerfile` تعمل بمستخدم غير جذري (`USER node`) مع `HEALTHCHECK`.
- جميع مفاتيح Bunny Stream وStorage وJWT تُقرأ حصريًا من متغيرات البيئة.
