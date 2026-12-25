# خادم منصة «سَنَد | SANAD» الخلفي

خادم **NestJS Modular Monolith** جاهز للبناء والتشغيل مع **PostgreSQL 16** و**Redis 7** و**Bunny Stream**:
- `database/schema.sql` — المخطط الكامل للجداول والقيود والفهارس وسجل التعديلات `audit_logs`.
- `database/seed.sql` — بيانات تجريبية عربية مطابقة لتطبيق Android (صفوف، كورسات، وحدات، دروس، كتب، باقات، امتحانات، تعليقات، تقييمات).
- `src/modules/sanad-api.controller.ts` — جميع مسارات الطلاب (`/v1/*`) المتطابقة مع `PlatformApiService.kt`.
- `src/modules/admin.controller.ts` — جميع مسارات الإدارة المحمية بـ JWT وRBAC (`/v1/admin/*`).
- `src/scripts/seed-codes.ts` — سكربت لتوليد أكواد التفعيل التجريبية (`SND-2026-CHEM`, `SND-2026-FULL`, `SND-2026-EXT30`) ببصمة `SHA-256 + ACTIVATION_CODE_PEPPER`.

## خطوات التشغيل للاختبار التجريبي (Staging)
1. انسخ ملف البيئة وأدخل أسرارًا قوية (لا تشارك `.env`):
   ```bash
   cp .env.example .env
   ```
2. شغّل PostgreSQL وRedis عبر Docker (يطبّق `schema.sql` و`seed.sql` تلقائيًا عند أول تشغيل):
   ```bash
   docker compose up -d postgres redis
   ```
3. ثبّت الحزم وازرع أكواد التفعيل التجريبية ثم شغّل الخادم:
   ```bash
   npm install
   npm run seed:codes
   npm run start:dev
   ```
4. شغّل لوحة المدرس في `/admin-dashboard`، وأنشئ حساب المدرس الأول من شاشة التأسيس الأولى، ثم اربط تطبيق Android بعنوان الخادم عبر: **حسابي والأجهزة -> ربط الخادم الخارجي (API v1)**.
