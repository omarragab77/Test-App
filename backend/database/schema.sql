-- Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
-- Proprietary and confidential. Unauthorized copying, modification, or commercial redistribution is prohibited.
--
-- PostgreSQL 16 Production Schema (Idempotent — safe to re-run)
-- UTC timestamps, integer piasters, soft archiving, immutable exam snapshots, immutable audit logs.

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- Migration Tracking
CREATE TABLE IF NOT EXISTS schema_migrations (
  version VARCHAR(64) PRIMARY KEY,
  applied_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Enums (idempotent)
DO $$ BEGIN CREATE TYPE user_role AS ENUM ('student', 'teacher', 'content_admin', 'support_admin', 'finance_admin'); EXCEPTION WHEN duplicate_object THEN NULL; END $$;
DO $$ BEGIN CREATE TYPE user_status AS ENUM ('active', 'suspended', 'deleted'); EXCEPTION WHEN duplicate_object THEN NULL; END $$;
DO $$ BEGIN CREATE TYPE content_status AS ENUM ('draft', 'scheduled', 'published', 'archived'); EXCEPTION WHEN duplicate_object THEN NULL; END $$;
DO $$ BEGIN CREATE TYPE video_status AS ENUM ('uploading', 'processing', 'ready', 'failed'); EXCEPTION WHEN duplicate_object THEN NULL; END $$;
DO $$ BEGIN CREATE TYPE subscription_status AS ENUM ('pending', 'active', 'suspended', 'expired', 'cancelled'); EXCEPTION WHEN duplicate_object THEN NULL; END $$;
DO $$ BEGIN CREATE TYPE understanding_level AS ENUM ('understood', 'partial', 'not_understood'); EXCEPTION WHEN duplicate_object THEN NULL; END $$;
DO $$ BEGIN CREATE TYPE comment_status AS ENUM ('pending_moderation', 'approved', 'rejected'); EXCEPTION WHEN duplicate_object THEN NULL; END $$;

-- 1. Grades & Groups
CREATE TABLE IF NOT EXISTS grades (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  name_ar VARCHAR(100) NOT NULL UNIQUE,
  sort_order INT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS student_groups (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  grade_id UUID NOT NULL REFERENCES grades(id),
  name_ar VARCHAR(120) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 2. Users (Students, Teacher, Assistants)
CREATE TABLE IF NOT EXISTS users (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  full_name VARCHAR(160) NOT NULL,
  student_code VARCHAR(24) UNIQUE,
  phone VARCHAR(20) NOT NULL UNIQUE,
  password_hash TEXT NOT NULL,
  role user_role NOT NULL DEFAULT 'student',
  grade_id UUID REFERENCES grades(id),
  group_id UUID REFERENCES student_groups(id),
  guardian_phone VARCHAR(20),
  is_under_15 BOOLEAN NOT NULL DEFAULT FALSE,
  guardian_consent_at TIMESTAMPTZ,
  totp_secret_encrypted TEXT, -- Reserved for mandatory 2FA on teacher & admin roles
  status user_status NOT NULL DEFAULT 'active',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3. Devices & Sessions (Hardware Keystore ECDSA + ANDROID_ID SHA-256 + Widevine)
CREATE TABLE IF NOT EXISTS devices (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id),
  public_key_pem TEXT NOT NULL,
  android_id_hash CHAR(64) NOT NULL,
  model VARCHAR(120) NOT NULL,
  os_version VARCHAR(40) NOT NULL,
  app_version VARCHAR(30) NOT NULL,
  widevine_level VARCHAR(16) NOT NULL DEFAULT 'unknown',
  last_ip INET,
  is_exception_allowed BOOLEAN NOT NULL DEFAULT FALSE,
  last_seen_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  revoked_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (user_id, android_id_hash)
);

CREATE TABLE IF NOT EXISTS sessions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id),
  device_id UUID NOT NULL REFERENCES devices(id),
  refresh_token_hash CHAR(64) NOT NULL UNIQUE,
  expires_at TIMESTAMPTZ NOT NULL,
  revoked_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS device_change_requests (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id),
  old_device_id UUID REFERENCES devices(id),
  reason TEXT,
  status VARCHAR(24) NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'approved', 'rejected')),
  reviewed_by UUID REFERENCES users(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  reviewed_at TIMESTAMPTZ
);

-- 4. Courses, Units, Lessons (Archived, never hard-deleted)
CREATE TABLE IF NOT EXISTS courses (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  title VARCHAR(180) NOT NULL,
  subject VARCHAR(80) NOT NULL,
  grade_id UUID REFERENCES grades(id),
  description TEXT,
  thumbnail_url TEXT,
  cover_url TEXT,
  position INT NOT NULL DEFAULT 0,
  status content_status NOT NULL DEFAULT 'draft',
  publish_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS units (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  course_id UUID NOT NULL REFERENCES courses(id),
  title VARCHAR(180) NOT NULL,
  position INT NOT NULL DEFAULT 0,
  status content_status NOT NULL DEFAULT 'published'
);

CREATE TABLE IF NOT EXISTS lessons (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  course_id UUID NOT NULL REFERENCES courses(id),
  unit_id UUID NOT NULL REFERENCES units(id),
  title VARCHAR(200) NOT NULL,
  summary TEXT,
  position INT NOT NULL DEFAULT 0,
  is_free_preview BOOLEAN NOT NULL DEFAULT FALSE,
  status content_status NOT NULL DEFAULT 'draft',
  publish_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 5. Videos (Bunny Stream) & Protected Books (R2 / Bunny Storage)
CREATE TABLE IF NOT EXISTS videos (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  lesson_id UUID NOT NULL UNIQUE REFERENCES lessons(id),
  provider VARCHAR(40) NOT NULL DEFAULT 'bunny_stream',
  provider_video_id VARCHAR(160) NOT NULL,
  duration_seconds INT NOT NULL DEFAULT 0 CHECK (duration_seconds >= 0),
  thumbnail_url TEXT,
  status video_status NOT NULL DEFAULT 'uploading',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS files (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  course_id UUID NOT NULL REFERENCES courses(id),
  lesson_id UUID REFERENCES lessons(id),
  title VARCHAR(200) NOT NULL,
  storage_key TEXT NOT NULL,
  page_count INT NOT NULL DEFAULT 1 CHECK (page_count >= 1),
  mime_type VARCHAR(80) NOT NULL DEFAULT 'application/pdf',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 6. Plans, Subscriptions, Payments & Prepaid Activation Codes
CREATE TABLE IF NOT EXISTS plans (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  name VARCHAR(160) NOT NULL,
  duration_days INT CHECK (duration_days IS NULL OR duration_days > 0),
  fixed_end_date TIMESTAMPTZ,
  price_piasters INT NOT NULL DEFAULT 0 CHECK (price_piasters >= 0),
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS plan_courses (
  plan_id UUID NOT NULL REFERENCES plans(id),
  course_id UUID NOT NULL REFERENCES courses(id),
  PRIMARY KEY (plan_id, course_id)
);

CREATE TABLE IF NOT EXISTS subscriptions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id),
  plan_id UUID NOT NULL REFERENCES plans(id),
  starts_at TIMESTAMPTZ NOT NULL,
  ends_at TIMESTAMPTZ NOT NULL,
  status subscription_status NOT NULL DEFAULT 'active',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CHECK (ends_at > starts_at)
);

CREATE TABLE IF NOT EXISTS payments (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  subscription_id UUID NOT NULL REFERENCES subscriptions(id),
  user_id UUID NOT NULL REFERENCES users(id),
  amount_piasters INT NOT NULL CHECK (amount_piasters >= 0),
  method VARCHAR(60) NOT NULL, -- activation_code | bank_transfer | cash_center | vodafone_cash | instapay
  reference VARCHAR(120),
  recorded_by UUID REFERENCES users(id),
  status VARCHAR(30) NOT NULL DEFAULT 'confirmed',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS activation_code_batches (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  plan_id UUID NOT NULL REFERENCES plans(id),
  label VARCHAR(140) NOT NULL,
  quantity INT NOT NULL CHECK (quantity > 0 AND quantity <= 5000),
  revoked_at TIMESTAMPTZ,
  created_by UUID REFERENCES users(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS activation_codes (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  batch_id UUID NOT NULL REFERENCES activation_code_batches(id),
  code_hash CHAR(64) NOT NULL UNIQUE, -- Stored hashed (SHA-256 + pepper)
  redeemed_by UUID REFERENCES users(id),
  redeemed_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Idempotency Keys for sensitive write mutations (code redemption, manual subscriptions)
CREATE TABLE IF NOT EXISTS idempotency_keys (
  idempotency_key VARCHAR(128) NOT NULL,
  user_id UUID NOT NULL REFERENCES users(id),
  scope VARCHAR(60) NOT NULL,
  response_json JSONB NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (idempotency_key, user_id, scope)
);

-- 7. Lesson Progress (90% real watchedSeconds rule) & Interaction
CREATE TABLE IF NOT EXISTS lesson_progress (
  user_id UUID NOT NULL REFERENCES users(id),
  lesson_id UUID NOT NULL REFERENCES lessons(id),
  last_position_seconds INT NOT NULL DEFAULT 0 CHECK (last_position_seconds >= 0),
  watched_seconds INT NOT NULL DEFAULT 0 CHECK (watched_seconds >= 0),
  completed_at TIMESTAMPTZ,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (user_id, lesson_id)
);

CREATE TABLE IF NOT EXISTS lesson_feedback (
  user_id UUID NOT NULL REFERENCES users(id),
  lesson_id UUID NOT NULL REFERENCES lessons(id),
  understanding understanding_level NOT NULL,
  note TEXT,
  rating SMALLINT CHECK (rating BETWEEN 1 AND 5),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (user_id, lesson_id)
);

CREATE TABLE IF NOT EXISTS lesson_comments (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  lesson_id UUID NOT NULL REFERENCES lessons(id),
  user_id UUID NOT NULL REFERENCES users(id),
  content TEXT NOT NULL,
  status comment_status NOT NULL DEFAULT 'pending_moderation',
  moderated_by UUID REFERENCES users(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS lesson_reports (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  lesson_id UUID NOT NULL REFERENCES lessons(id),
  user_id UUID NOT NULL REFERENCES users(id),
  category VARCHAR(100) NOT NULL,
  details TEXT,
  status VARCHAR(30) NOT NULL DEFAULT 'open' CHECK (status IN ('open', 'in_progress', 'resolved', 'dismissed')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 8. Exams, Questions & Immutable Attempt Snapshots
CREATE TABLE IF NOT EXISTS exams (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  course_id UUID NOT NULL REFERENCES courses(id),
  title VARCHAR(200) NOT NULL,
  duration_minutes INT NOT NULL CHECK (duration_minutes > 0),
  attempts_allowed INT NOT NULL DEFAULT 1 CHECK (attempts_allowed > 0),
  available_from TIMESTAMPTZ,
  available_until TIMESTAMPTZ,
  status content_status NOT NULL DEFAULT 'draft',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS exam_questions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  exam_id UUID NOT NULL REFERENCES exams(id),
  position INT NOT NULL,
  type VARCHAR(20) NOT NULL CHECK (type IN ('mcq', 'true_false')),
  body JSONB NOT NULL, -- { prompt, options[], correctIndex, explanation }
  points INT NOT NULL DEFAULT 1 CHECK (points > 0)
);

CREATE TABLE IF NOT EXISTS exam_attempts (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  exam_id UUID NOT NULL REFERENCES exams(id),
  user_id UUID NOT NULL REFERENCES users(id),
  started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  expires_at TIMESTAMPTZ NOT NULL,
  submitted_at TIMESTAMPTZ,
  score_points INT CHECK (score_points IS NULL OR score_points >= 0),
  total_points INT CHECK (total_points IS NULL OR total_points >= 0),
  questions_snapshot JSONB NOT NULL, -- Frozen copy of questions at attempt time
  answers_json JSONB NOT NULL DEFAULT '{}'::jsonb
);

-- 9. Notifications & Immutable Admin Audit Logs
CREATE TABLE IF NOT EXISTS notifications (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID REFERENCES users(id), -- NULL when targeted to a course/grade broadcast
  course_id UUID REFERENCES courses(id),
  title VARCHAR(180) NOT NULL,
  body TEXT NOT NULL,
  category VARCHAR(40) NOT NULL,
  is_read BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS audit_logs (
  id BIGSERIAL PRIMARY KEY,
  actor_id UUID REFERENCES users(id),
  action VARCHAR(120) NOT NULL,
  entity_type VARCHAR(60) NOT NULL,
  entity_id VARCHAR(120),
  metadata JSONB,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Database-level immutability guard for audit_logs
CREATE OR REPLACE FUNCTION prevent_audit_log_mutation()
RETURNS TRIGGER AS $$
BEGIN
  RAISE EXCEPTION 'audit_logs is append-only and cannot be modified or deleted';
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_audit_logs_immutable ON audit_logs;
CREATE TRIGGER trg_audit_logs_immutable
  BEFORE UPDATE OR DELETE ON audit_logs
  FOR EACH ROW
  EXECUTE FUNCTION prevent_audit_log_mutation();

-- Indexes for Scale & Exam Night Load
CREATE INDEX IF NOT EXISTS idx_devices_user_active ON devices (user_id) WHERE revoked_at IS NULL;
CREATE INDEX IF NOT EXISTS idx_sessions_user_device ON sessions (user_id, device_id) WHERE revoked_at IS NULL;
CREATE INDEX IF NOT EXISTS idx_device_req_status ON device_change_requests (status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_subscriptions_user_active ON subscriptions (user_id, status, ends_at);
CREATE INDEX IF NOT EXISTS idx_payments_created_at ON payments (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_activation_codes_batch ON activation_codes (batch_id);
CREATE INDEX IF NOT EXISTS idx_lessons_course_pos ON lessons (course_id, unit_id, position);
CREATE INDEX IF NOT EXISTS idx_lessons_status_pub ON lessons (status, course_id);
CREATE INDEX IF NOT EXISTS idx_comments_moderation ON lesson_comments (status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_reports_status ON lesson_reports (status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_attempts_exam_user ON exam_attempts (exam_id, user_id);
CREATE INDEX IF NOT EXISTS idx_notifications_target ON notifications (course_id, user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_logs_actor_time ON audit_logs (actor_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_idempotency_created_at ON idempotency_keys (created_at);

INSERT INTO schema_migrations (version) VALUES ('2026_12_25_v1_initial_hardened')
ON CONFLICT (version) DO NOTHING;
