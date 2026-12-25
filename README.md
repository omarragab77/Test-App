# منصة سَنَد | SANAD التعليمية

> **«سندك في طريقك للجامعة.»**  
> منصة تعليمية تجارية متكاملة لطلاب المرحلة الثانوية (عربي RTL)، مبنية بهيكل **Modular Monolith** قابل للتوسع يجمع تطبيق **Android (Kotlin + Jetpack Compose)** مع خادم **NestJS + PostgreSQL 16 + Redis 7 + Bunny Stream** ولوحة تحكم **React + Vite + Ant Design RTL**.

---

## 1. رؤية المشروع ومكونات النظام الثلاثة

تهدف منصة **سَنَد | SANAD** إلى تقديم تجربة تعلم عربية عالية الجودة مع حماية فعلية للمحتوى المرئي والكتب الرقمية، وإدارة منظمة للاشتراكات والأجهزة والامتحانات:

| المكون | المجلد | التقنيات الأساسية | الدور |
| --- | --- | --- | --- |
| **تطبيق الطلاب (Android)** | `app/` | Kotlin, Jetpack Compose, Material 3, Room, DataStore, Retrofit, Moshi, OkHttp, Coil | تصفح الكورسات، تشغيل الدروس مع علامة مائية و`FLAG_SECURE` في الإصدار النهائي، الكتب المحمية، الامتحانات، استرداد الأكواد، والأمان العتادي (`Android Keystore`). |
| **الخادم الخلفي (Backend API)** | `backend/` | NestJS 10, PostgreSQL 16 (`pg`), Redis 7 (`ioredis`), `class-validator`, Bunny Stream | واجهة REST `/v1` و`/v1/admin`، الجلسات والصلاحيات (RBAC)، قفل التشغيل المتزامن، قاعدة إكمال 90%، الأكواد المشفّرة، التصحيح على الخادم، الصحة، وWebhook الفيديو. |
| **لوحة تحكم المدرس والمساعدين** | `admin-dashboard/` | React 18, Vite 6, TypeScript 5, Ant Design 5 RTL | إدارة الكورسات والدروس وتوقيع رفع Bunny TUS، الطلاب والأجهزة، الباقات ودفعات الأكواد والمدفوعات، الامتحانات، التعليقات والدروس الصعبة، الإشعارات، وسجل `audit_logs`. |

---

## 2. هيكل المجلدات

```text
.
├── app/                         # تطبيق Android للطلاب (Kotlin / Jetpack Compose)
│   ├── src/main/java/com/example/
│   │   ├── core/network/        # NetworkClient + PlatformApiService (عقد /v1)
│   │   ├── core/security/       # DeviceSecurityManager (Keystore ECDSA, Widevine, FLAG_SECURE)
│   │   ├── data/local/          # Room entities, DAO, database, seed data
│   │   ├── data/repository/     # SanadRepository (Mutex, rate-limit, 90% rule)
│   │   └── ui/                  # Theme, shared components, navigation, screens, ViewModel
│   ├── src/main/res/xml/        # network_security_config, backup_rules, data_extraction_rules
│   ├── src/test/                # اختبارات Robolectric + JUnit
│   └── README.md
├── backend/                     # خادم NestJS + PostgreSQL 16 + Redis 7
│   ├── database/                # schema.sql, seed.sql, backup.sh, restore.sh
│   ├── src/common/              # database.service, redis.service, security.utils, auth.guard, dto, filter
│   ├── src/modules/             # sanad-api.controller, admin.controller, health.controller, webhooks.controller
│   ├── src/scripts/seed-codes.ts# زرع أكواد التجربة ببصمة SHA-256 + pepper
│   ├── test/security.test.mjs   # اختبارات أمان ومنطق قابلة للتشغيل عبر node --test
│   ├── Dockerfile & docker-compose.yml
│   └── README.md
├── admin-dashboard/             # لوحة تحكم المدرس والمساعدين (React + Ant Design RTL)
│   ├── src/api/client.ts        # عميل API موحد (جلسة في الذاكرة فقط)
│   ├── src/components/          # AuthGate, ErrorBoundary, Sections, OperationsSections
│   └── README.md
├── docs/                        # الوثائق الهندسية التفصيلية
│   ├── ARCHITECTURE.md
│   ├── DATABASE.md
│   ├── API.md
│   └── DEPLOYMENT.md
├── LICENSE                      # ترخيص تجاري مغلق (All Rights Reserved)
├── SECURITY.md                  # سياسة الأمان وقائمة ما قبل الإنتاج
├── CONTRIBUTING.md              # قواعد التطوير والمساهمة
└── CHANGELOG.md                 # سجل التغييرات
```

---

## 3. ما هو مطبق فعليًا مقابل ما يُربط في بيئة الإنتاج الخارجية

| المجال | مطبق فعليًا داخل المستودع | يتطلب ربطًا/إعدادًا خارجيًا عند النشر |
| --- | --- | --- |
| **تطبيق Android** | واجهات RTL كاملة، Room محلي للعرض التجريبي، `Android Keystore ECDSA` غير مقتطع، `FLAG_SECURE` في release، حراس `Mutex`، `network_security_config.xml`، واختبارات Robolectric. | ربط التدفقات الحية داخل الشاشات بالخادم المنشور عبر HTTPS وإعداد `google-services.json` لـ FCM. |
| **قاعدة البيانات والـ API** | `schema.sql` المتكرر الآمن مع قيود `CHECK` وفهارس و`audit_logs` محمي بـ Trigger، `seed.sql`، جميع مسارات `/v1` و`/v1/admin`، `Idempotency-Key`، `health`، و`webhooks`. | تشغيل حاويات PostgreSQL/Redis وضبط أسرار `.env` القوية. |
| **الفيديو والملفات** | توليد توقيع رفع Bunny TUS وروابط بث وملفات موقّعة قصيرة العمر + Webhook موقّع. | إدخال مفاتيح حساب **Bunny Stream** و**Cloudflare R2 / Bunny Storage**. |
| **OTP والإشعارات و2FA** | تخزين/استهلاك OTP ذري في Redis مع Rate Limiting + حقل `totp_secret_encrypted` في DB. | ربط مزود **WhatsApp Cloud API / SMS**، إرسال **FCM**، وتفعيل تحقق **TOTP 2FA** الإلزامي للإدارة. |

---

## 4. التشغيل السريع من الصفر

### أ) الخادم وقاعدة البيانات (`backend/`)
```bash
cd backend
cp .env.example .env
# عدّل POSTGRES_PASSWORD وJWT_ACCESS_SECRET وJWT_REFRESH_SECRET وACTIVATION_CODE_PEPPER بقيم عشوائية قوية
docker compose up -d postgres redis
npm install
npm run seed:codes
npm test
npm run start:dev
```
فحص الجاهزية: `http://localhost:3000/v1/health/ready`

### ب) لوحة تحكم المدرس (`admin-dashboard/`)
```bash
cd admin-dashboard
cp .env.example .env
npm install
npm run dev
```
افتح `http://localhost:5173`. عند أول تشغيل بدون حساب إداري، تظهر شاشة **إعداد حساب المدرس الأول** لإنشاء الحساب بكلمة مرور قوية (10 أحرف على الأقل)، ثم يُغلق مسار التأسيس تلقائيًا بقفل معاملة في PostgreSQL.

### ج) تطبيق Android (`app/`)
```bash
# من جذر المشروع:
./gradlew :app:testDebugUnitTest
./gradlew assembleDebug
```
بعد تشغيل الخادم، اربط التطبيق من داخل **حسابي والأجهزة -> ربط الخادم الخارجي (API v1)** واضغط **فحص الاتصال**.

---

## 5. الوثائق التفصيلية
- [المعمارية والتكامل (`docs/ARCHITECTURE.md`)](docs/ARCHITECTURE.md)
- [قاعدة البيانات والنسخ الاحتياطي (`docs/DATABASE.md`)](docs/DATABASE.md)
- [دليل واجهات API (`docs/API.md`)](docs/API.md)
- [النشر والإنتاج واستكشاف الأخطاء (`docs/DEPLOYMENT.md`)](docs/DEPLOYMENT.md)
- [سياسة الأمان (`SECURITY.md`)](SECURITY.md) | [المساهمة (`CONTRIBUTING.md`)](CONTRIBUTING.md) | [سجل التغييرات (`CHANGELOG.md`)](CHANGELOG.md)

---

## 6. حقوق الملكية الفكرية والترخيص
جميع الحقوق محفوظة © 2026 **منصة سَنَد | SANAD التعليمية**. هذا المشروع مملوك ملكية خاصة بموجب [ملف LICENSE](LICENSE)، ويُحظر نسخه أو تعديله أو إعادة توزيعه تجاريًا دون إذن كتابي مسبق من المالك. تحتفظ المكتبات الخارجية مفتوحة المصدر بتراخيصها الأصلية.
