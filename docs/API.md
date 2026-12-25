# دليل واجهات API — `docs/API.md`

المسار الأساسي: `/v1`. جميع الردود بصيغة JSON، وتستخدم الأخطاء تنسيقًا موحدًا:
```json
{ "ok": false, "statusCode": 403, "message": "...", "timestamp": "...", "path": "/v1/..." }
```

## 1. الصحة والـ Webhook (بدون JWT)
| الطريقة | المسار | الوصف |
| --- | --- | --- |
| `GET` | `/v1/health` | فحص عمل الخادم (`liveness`). |
| `GET` | `/v1/health/ready` | فحص جاهزية PostgreSQL وRedis (`readiness`). |
| `GET` | `/v1/app/version-check` | التحقق من الإصدار والتحديث الإلزامي لتطبيق Android. |
| `POST` | `/v1/webhooks/bunny-stream` | تحديث حالة الفيديو بتوقيع `X-Sanad-Webhook-Signature`. |

## 2. واجهات الطلاب (`/v1/*`)
| الطريقة | المسار | المصادقة | ملاحظات |
| --- | --- | --- | --- |
| `POST` | `/auth/register` | عام + Rate Limit | إنشاء حساب + OTP (رسالة موحدة لمنع كشف الأرقام المسجلة). |
| `POST` | `/auth/otp/verify` | عام + Rate Limit | استهلاك OTP ذري في Redis وإصدار التوكن. |
| `POST` | `/auth/login` | عام + Rate Limit | ربط الجهاز (ECDSA + `androidIdHash` كامل) وإصدار JWT + Refresh. |
| `POST` | `/auth/refresh` | عام + توقيع ECDSA | تدوير Refresh Token داخل معاملة `FOR UPDATE`. |
| `POST` | `/auth/logout` | `Bearer` | إلغاء الجلسة وفك قفل الفيديو. |
| `DELETE` | `/account` | `Bearer` | إيقاف الحساب وجميع الأجهزة والجلسات. |
| `GET` | `/devices/me` | `Bearer` | عرض أجهزة الطالب النشطة. |
| `POST` | `/devices/request-change` | `Bearer` | طلب تغيير جهاز (بفترة انتظار 60 يومًا). |
| `GET` | `/courses` | `Bearer` | الكورسات المنشورة مع `isUnlocked` و`progressPercent` الفعلي. |
| `GET` | `/books/:bookId/signed-url` | `Bearer` + اشتراك | رابط ملخص PDF موقّع قصير العمر مع العلامة المائية. |
| `POST` | `/lessons/:lessonId/playback-token` | `Bearer` + اشتراك | قفل Redis وإصدار رابط Bunny Stream موقّع. |
| `POST` | `/playback/heartbeat` | `Bearer` + قفل Redis | تجديد القفل وحساب زيادة المشاهدة بالزمن الحقيقي المنقضي (قاعدة 90%). |
| `POST` | `/playback/release` | `Bearer` | إنهاء جلسة المشاهدة وفك القفل. |
| `POST` | `/lessons/:lessonId/feedback` | `Bearer` | حفظ مستوى الفهم والتقييم (1–5). |
| `POST` | `/lessons/:lessonId/comments` | `Bearer` + Rate Limit | إرسال تعليق بحالة `pending_moderation`. |
| `POST` | `/lessons/:lessonId/reports` | `Bearer` | إرسال بلاغ فني عن الدرس. |
| `GET` | `/subscriptions/me` | `Bearer` | عرض الاشتراك الحالي وعدد الأيام المتبقية. |
| `POST` | `/subscriptions/redeem-code` | `Bearer` + `Idempotency-Key` | استرداد كود داخل معاملة `FOR UPDATE`. |
| `GET` | `/exams` | `Bearer` | قائمة الامتحانات المنشورة وعدد المحاولات المستخدمة. |
| `POST` | `/exams/:examId/start` | `Bearer` + اشتراك | بدء محاولة وتجميد الأسئلة دون كشف `correctIndex`. |
| `PUT` | `/attempts/:attemptId/answers` | `Bearer` | حفظ تلقائي للإجابات قبل انتهاء الوقت. |
| `POST` | `/attempts/:attemptId/submit` | `Bearer` | تصحيح وإغلاق المحاولة مرة واحدة فقط (`FOR UPDATE`). |

## 3. واجهات الإدارة (`/v1/admin/*`)
| الطريقة | المسار | الأدوار | الوصف |
| --- | --- | --- | --- |
| `GET` | `/admin/auth/status` | عام | معرفة ما إذا كان الحساب الإداري الأول بحاجة للتأسيس. |
| `POST` | `/admin/auth/setup-initial` | عام (يُقفل بعد الاستخدام) | تأسيس حساب المدرس الأول بقفل `pg_advisory_xact_lock`. |
| `POST` | `/admin/auth/login` | عام + Rate Limit | دخول الإدارة (JWT 4 ساعات). |
| `GET` | `/admin/overview` | جميع الأدوار الإدارية | إحصائيات المنصة المباشرة. |
| `GET`/`POST`/`PATCH` | `/admin/courses`, `/courses/:id/status` | `teacher`, `content_admin` | إدارة الكورسات وحالات النشر. |
| `POST` | `/admin/courses/:courseId/lessons`, `/videos/tus-upload-signature` | `teacher`, `content_admin` | إضافة درس وتوليد توقيع رفع Bunny TUS. |
| `GET`/`PATCH`/`DELETE`/`POST` | `/admin/students`, `/devices`, `/devices/:id`, `/device-change-requests` | `teacher`, `support_admin` | إدارة الطلاب والأجهزة والاستثناءات وطلبات التغيير. |
| `GET`/`POST` | `/admin/plans`, `/subscriptions/manual`, `/activation-batches`, `/payments` | `teacher`, `finance_admin` | الباقات، التفعيل اليدوي (`Idempotency-Key`)، توليد/عرض/إلغاء دفعات الأكواد، وسجل المدفوعات. |
| `GET`/`POST` | `/admin/exams`, `/exams/:examId/questions` | `teacher`, `content_admin` | إدارة الامتحانات وبنك الأسئلة. |
| `GET`/`POST` | `/admin/comments`, `/comments/:id/moderate`, `/hard-lessons` | `teacher`, `support_admin`, (`content_admin` للتقرير) | مراجعة التعليقات وتقرير الدروس الصعبة. |
| `POST`/`GET` | `/admin/notifications/broadcast`, `/admin/audit-logs` | `teacher` | بث الإشعارات واستعراض سجل `audit_logs`. |
