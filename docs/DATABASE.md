# مخطط قاعدة البيانات — PostgreSQL 16 (`docs/DATABASE.md`)

المصدر الرسمي الوحيد للمخطط هو: `backend/database/schema.sql`، والبيانات التجريبية: `backend/database/seed.sql`.

## 1. قواعد التصميم الأساسية
- جميع الطوابع الزمنية بتوقيت **UTC** (`TIMESTAMPTZ`).
- جميع المبالغ المالية بالقرش كأعداد صحيحة (**Integer Piasters**) مع قيود `CHECK (>= 0)`.
- لا حذف فعلي للكيانات التعليمية أو المالية (أرشفة عبر `status = 'archived'` أو `deleted` / `revoked_at`).
- المخطط متكرر وآمن لإعادة التشغيل (`CREATE TABLE IF NOT EXISTS` و`DO $$ ... EXCEPTION WHEN duplicate_object THEN NULL; END $$;`).

## 2. الجداول الرئيسية والعلاقات
| المجموعة | الجداول | ملاحظات مهمة |
| --- | --- | --- |
| الهيكلة التعليمية | `grades`, `student_groups` | صفوف دراسية ومجموعات مرتبطة بكل صف. |
| المستخدمون والأجهزة | `users`, `devices`, `sessions`, `device_change_requests` | بصمة `android_id_hash CHAR(64)` فريدة لكل طالب، `refresh_token_hash` فريد، وقيد حالة لطلبات تغيير الجهاز. |
| المحتوى | `courses`, `units`, `lessons`, `videos`, `files` | علاقة 1:1 بين الدرس والفيديو (`lesson_id UNIQUE`). الكتب والملخصات مرتبطة بـ `course_id` وتُحرس بالتحقق من الاشتراك. |
| الاشتراكات والمالية | `plans`, `plan_courses`, `subscriptions`, `payments`, `activation_code_batches`, `activation_codes`, `idempotency_keys` | أكواد التفعيل تُخزَّن كبصمة `SHA-256 + pepper` فقط. جدول `idempotency_keys` يمنع تكرار التفعيل عند إعادة الإرسال. |
| التقدم والتفاعل | `lesson_progress`, `lesson_feedback`, `lesson_comments`, `lesson_reports` | `completed_at` لا يُعيَّن إلا بعد مشاهدة ≥ 90% من مدة الفيديو فعليًا. |
| الامتحانات | `exams`, `exam_questions`, `exam_attempts` | `questions_snapshot JSONB` يحفظ نسخة مجمدة من الأسئلة وقت بدء المحاولة. |
| الرقابة والتشغيل | `notifications`, `audit_logs`, `schema_migrations` | **`audit_logs` محمي بـ Trigger `trg_audit_logs_immutable`** يمنع `UPDATE` و`DELETE` تمامًا. |

## 3. الفهارس المطبّقة للأداء
- فهارس جزئية للأجهزة النشطة (`idx_devices_user_active`) والجلسات النشطة (`idx_sessions_user_device`).
- فهارس للاستعلامات عالية التكرار ليلة الامتحان: `idx_subscriptions_user_active`, `idx_lessons_course_pos`, `idx_lessons_status_pub`, `idx_attempts_exam_user`.
- فهارس لوحة الإدارة: `idx_comments_moderation`, `idx_reports_status`, `idx_device_req_status`, `idx_payments_created_at`, `idx_audit_logs_actor_time`, `idx_activation_codes_batch`.

## 4. النسخ الاحتياطي والاستعادة
```bash
# نسخة احتياطية مضغوطة مع بصمة SHA-256 وحذف النسخ الأقدم من 14 يومًا
DATABASE_URL="postgresql://..." ./backend/database/backup.sh

# استعادة نسخة احتياطية مع فحص البصمة وتأكيد صريح
DATABASE_URL="postgresql://..." CONFIRM_RESTORE=YES ./backend/database/restore.sh ./backups/sanad_pg_YYYYMMDDTHHMMSSZ.dump
```
