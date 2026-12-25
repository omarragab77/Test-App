# دليل المساهمة والتطوير — سَنَد | SANAD

> حقوق الملكية الفكرية © 2026 منصة سَنَد | SANAD. هذا المستودع خاص ومملوك لصاحب المشروع، ولا يُسمح بالتطوير أو النشر إلا للمصرّح لهم كتابيًا.

## قواعد الهيكل والالتزامات البرمجية
1. **الفصل بين الطبقات:**
   - Android: `core/` (شبكة وأمان)، `data/` (Room + Repository)، `ui/` (شاشات ومكونات Compose + ViewModel).
   - Backend: `src/common/` (DB، Redis، JWT، DTOs، Error Filter، Security)، `src/modules/` (وحدات `/v1` و`/v1/admin` و`health` و`webhooks`).
   - Dashboard: `src/api/` (عميل HTTP موحد بدون تخزين دائم للتوكن)، `src/components/` (أقسام مستقلة حسب الدور).
2. **الأمان أولًا:**
   - لا تضع أي أسرار أو كلمات مرور أو مفاتيح API في الكود أو `VITE_*` أو Git.
   - كل مسار كتابة جديد في NestJS يجب أن يمتلك DTO متحققًا بـ `class-validator` واستعلامات SQL معلّمة (`$1, $2...`).
   - كل عملية إدارية حساسة يجب أن تُسجَّل عبر `recordAuditLog(...)`.
   - كل مسار يتعامل مع المال أو الأكواد أو الامتحانات يجب أن يعمل داخل `withTransaction` مع قفل `FOR UPDATE` أو `Idempotency-Key`.
3. **التحقق قبل الدمج:**
   - Backend: `npm run build` و`npm test`.
   - Dashboard: `npm run build`.
   - Android: `./gradlew assembleDebug` و`./gradlew :app:testDebugUnitTest`.
