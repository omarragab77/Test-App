# دليل النشر والتشغيل الإنتاجي — `docs/DEPLOYMENT.md`

## 1. المتطلبات الأساسية على الخادم (VPS / Cloud)
- Ubuntu 22.04/24.04 (الحد الأدنى المقترح للاختبار: 2 vCPU / 4 GB RAM).
- **Docker** و**Docker Compose v2**.
- نطاقان بـ **HTTPS** عبر Nginx أو Caddy أو Cloudflare:
  - `https://api.yourdomain.com` -> الخادم (`127.0.0.1:3000`).
  - `https://admin.yourdomain.com` -> ملفات البناء الثابتة من `admin-dashboard/dist`.

## 2. إعداد البيئات (`Staging` / `Production`)
1. انسخ `backend/.env.example` إلى `backend/.env` واضبط:
   - `NODE_ENV=production`
   - `TRUST_PROXY=true` (عند وجود Nginx/Cloudflare أمام الخادم)
   - `POSTGRES_PASSWORD` و`REDIS_PASSWORD` قوية وفريدة.
   - `JWT_ACCESS_SECRET` و`JWT_REFRESH_SECRET` و`ACTIVATION_CODE_PEPPER` (كل منها ≥ 32 حرفًا عشوائيًا، مثل: `openssl rand -hex 32`).
   - `CORS_ALLOWED_ORIGINS=https://admin.yourdomain.com`
   - `ADMIN_BOOTSTRAP_PASSCODE` لتأمين إنشاء حساب المدرس الأول.
   - مفاتيح `BUNNY_*` و`STORAGE_*` و`WHATSAPP_*` عند الربط الفعلي.
2. شغّل الخدمات عبر Docker Compose:
   ```bash
   cd backend
   docker compose up -d --build
   ```
   سيعمل الخادم بمستخدم غير جذري (`node`) مع فحص صحة تلقائي، وتبقى منافذ PostgreSQL وRedis محصورة على `127.0.0.1`.
3. ازرع أكواد التجربة فقط في بيئة **Staging** (لا تفعل ذلك في Production):
   ```bash
   docker compose exec api node -e "console.log('Run npm run seed:codes from staging host if needed')"
   ```
4. ابنِ لوحة التحكم:
   ```bash
   cd admin-dashboard
   VITE_API_BASE_URL=https://api.yourdomain.com/v1 npm run build
   ```
   وانشر محتويات `dist/` على Nginx/Cloudflare Pages.

## 3. النسخ الاحتياطي الدوري (Cron)
أضف مهمة يومية لجدولة `backup.sh` ونسخ الملفات المشفرة إلى تخزين خارجي (مثل Cloudflare R2 أو S3):
```cron
0 3 * * * DATABASE_URL="postgresql://..." BACKUP_DIR="/var/backups/sanad" /srv/sanad/backend/database/backup.sh >> /var/log/sanad-backup.log 2>&1
```

## 4. استكشاف الأخطاء الشائعة
- **خطأ CORS في لوحة الإدارة:** تأكد أن قيمة `CORS_ALLOWED_ORIGINS` تطابق رابط اللوحة بالكامل (مع `https://` وبدون `/` أخير).
- **فشل `GET /v1/health/ready`:** راجع `docker compose logs postgres redis api` وتأكد من مطابقة `DATABASE_URL` و`REDIS_PASSWORD`.
- **عدم قبول رابط `http://` في Android Release:** إصدار الإنتاج يرفض HTTP غير المشفر عمدًا؛ استخدم دومين `HTTPS` صالحًا.
- **انقطاع جلسة المشاهدة:** تحقق من اتصال Redis وعدم فتح الحساب من جهاز/تبويب آخر في نفس اللحظة.
- **فشل التأسيس الأول لحساب المدرس:** يُقفل المسار تلقائيًا بمجرد وجود حساب `teacher` نشط في جدول `users`.
