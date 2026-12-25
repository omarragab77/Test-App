# سجل التغييرات — سَنَد | SANAD

جميع التغييرات الجوهرية في منصة **سَنَد | SANAD** موثقة هنا.

## [1.0.0] — 2026-12-25 (مراجعة هندسية شاملة وجاهزية Staging)

### أُضيف (Added)
- **Backend (`/backend`):**
  - فحص الجاهزية والصحة `GET /v1/health` و`GET /v1/health/ready` (PostgreSQL + Redis).
  - استقبال Webhook موقّع من Bunny Stream لتحديث حالة معالجة الفيديو (`POST /v1/webhooks/bunny-stream`).
  - DTOs حقيقية باستخدام `class-validator` ومرشّح أخطاء موحد `AllExceptionsFilter`.
  - جدول `idempotency_keys` وجدول `schema_migrations` وحماية `audit_logs` بـ Trigger يمنع `UPDATE` و`DELETE`.
  - مسار بدء الامتحان `POST /v1/exams/:examId/start` مع لقطة أسئلة مجمدة دون تسريب الإجابات الصحيحة.
  - مسارات إدارة الأجهزة `GET /v1/admin/devices` ودفعات الأكواد `GET /v1/admin/activation-batches`.
  - مسار تسجيل الخروج `POST /v1/auth/logout`.
  - سكربتات النسخ الاحتياطي والاستعادة `database/backup.sh` و`database/restore.sh`.
  - اختبارات وحدة وأمان قابلة للتشغيل عبر `npm test` (`test/security.test.mjs`).
- **Admin Dashboard (`/admin-dashboard`):**
  - تبويب الأجهزة المسجلة (تفعيل استثناء جهاز ثانٍ وإلغاء الجهاز مباشرة).
  - تبويب دفعات الأكواد (نسبة الاستخدام وحالة الدفعة والإلغاء بضغطة واحدة).
  - مكون `ErrorBoundary` لاسترداد الأعطال برسالة عربية واضحة.
  - حماية تصدير CSV من حقن المعادلات وإرسال `Idempotency-Key` عند التفعيل اليدوي.
- **Android (`/app`):**
  - `network_security_config.xml` لمنع الاتصال غير المشفّر خارج نطاق التطوير المحلي.
  - اختبارات Robolectric للعلامة التجارية، منع HTTP في الإنتاج، قاعدة 90% للمشاهدة، استخدام الكود مرة واحدة، وتصحيح الامتحانات.
- **الحوكمة والتوثيق:** `LICENSE`، `SECURITY.md`، `CONTRIBUTING.md`، `README.md` الرئيسي، ووثائق `docs/`.

### أُصلح وحُسّن (Fixed & Security Hardening)
- إغلاق ثغرة الوصول للملخصات والكتب (`GET /v1/books/:bookId/signed-url`) عبر فرض التحقق من الاشتراك النشط وإصدار رابط موقّع.
- جعل استهلاك OTP وتحديد معدل الطلبات في Redis ذريين باستخدام Lua Scripts.
- فرض التحقق الحي من حالة المستخدم وصلاحيته وعدم إلغاء جهازه داخل `JwtAuthGuard`.
- منع سباق التأسيس الأول لحساب المدرس عبر `pg_advisory_xact_lock`.
- ربط `watchedSecondsDelta` بالزمن الحقيقي المنقضي في Redis لمنع التلاعب بنسبة إكمال 90%.
- إصلاح اقتطاع توقيع ECDSA P-256 واقتطاع بصمة SHA-256 في `DeviceSecurityManager.kt` وإضافة `getPublicKeyPem()`.
- توحيد `OkHttpClient` في Android كـ singleton وإلغاء النسخ السحابي التلقائي (`allowBackup="false"`).
- إضافة `BackHandler` للتنقل بالزر الخلفي وحارس `Mutex`/`AtomicBoolean` لمنع تكرار استرداد الكود أو تسليم الامتحان.
- تقييد منافذ PostgreSQL وRedis على `127.0.0.1` وتشغيل حاوية الخادم بمستخدم غير جذري `USER node`.
