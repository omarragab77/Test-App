-- Sanad Educational Platform — PostgreSQL 16 Production Schema
-- Matches the Executive Report: Modular Monolith, UTC timestamps, integer piasters, soft archiving, immutable exam snapshots

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- Enums
CREATE TYPE user_role AS ENUM ('student', 'teacher', 'content_admin', 'support_admin', 'finance_admin');
CREATE TYPE user_status AS ENUM ('active', 'suspended', 'deleted');
CREATE TYPE content_status AS ENUM ('draft', 'scheduled', 'published', 'archived');
CREATE TYPE video_status AS ENUM ('uploading', 'processing', 'ready', 'failed');
CREATE TYPE subscription_status AS ENUM ('pending', 'active', 'suspended', 'expired', 'cancelled');
CREATE TYPE understanding_level AS ENUM ('understood', 'partial', 'not_understood');
CREATE TYPE comment_status AS ENUM ('pending_moderation', 'approved', 'rejected');

-- 1. Grades & Groups
CREATE TABLE grades (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  name_ar VARCHAR(100) NOT NULL UNIQUE,
  sort_order INT NOT NULL DEFAULT 0
);

CREATE TABLE student_groups (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  grade_id UUID NOT NULL REFERENCES grades(id),
  name_ar VARCHAR(120) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 2. Users (Students, Teacher, Assistants)
CREATE TABLE users (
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
  totp_secret_encrypted TEXT, -- Mandatory 2FA for teacher & admin roles
  status user_status NOT NULL DEFAULT 'active',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3. Devices & Sessions (Hardware Keystore ECDSA + ANDROID_ID + Widevine)
CREATE TABLE devices (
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

CREATE TABLE sessions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id),
  device_id UUID NOT NULL REFERENCES devices(id),
  refresh_token_hash CHAR(64) NOT NULL UNIQUE,
  expires_at TIMESTAMPTZ NOT NULL,
  revoked_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE device_change_requests (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id),
  old_device_id UUID REFERENCES devices(id),
  reason TEXT,
  status VARCHAR(24) NOT NULL DEFAULT 'pending', -- pending | approved | rejected
  reviewed_by UUID REFERENCES users(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  reviewed_at TIMESTAMPTZ
);

-- 4. Courses, Units, Lessons (Archived, never hard-deleted)
CREATE TABLE courses (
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

CREATE TABLE units (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  course_id UUID NOT NULL REFERENCES courses(id),
  title VARCHAR(180) NOT NULL,
  position INT NOT NULL DEFAULT 0,
  status content_status NOT NULL DEFAULT 'published'
);

CREATE TABLE lessons (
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

-- 5. Videos (Bunny Stream / VdoCipher) & Protected Books (R2 / Bunny Storage)
CREATE TABLE videos (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  lesson_id UUID NOT NULL UNIQUE REFERENCES lessons(id),
  provider VARCHAR(40) NOT NULL DEFAULT 'bunny_stream',
  provider_video_id VARCHAR(160) NOT NULL,
  duration_seconds INT NOT NULL DEFAULT 0,
  thumbnail_url TEXT,
  status video_status NOT NULL DEFAULT 'uploading',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE files (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  course_id UUID NOT NULL REFERENCES courses(id),
  lesson_id UUID REFERENCES lessons(id),
  title VARCHAR(200) NOT NULL,
  storage_key TEXT NOT NULL,
  page_count INT NOT NULL DEFAULT 1,
  mime_type VARCHAR(80) NOT NULL DEFAULT 'application/pdf',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 6. Plans, Subscriptions, Payments & Prepaid Activation Codes
CREATE TABLE plans (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  name VARCHAR(160) NOT NULL,
  duration_days INT,
  fixed_end_date TIMESTAMPTZ,
  price_piasters INT NOT NULL DEFAULT 0,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE plan_courses (
  plan_id UUID NOT NULL REFERENCES plans(id),
  course_id UUID NOT NULL REFERENCES courses(id),
  PRIMARY KEY (plan_id, course_id)
);

CREATE TABLE subscriptions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id),
  plan_id UUID NOT NULL REFERENCES plans(id),
  starts_at TIMESTAMPTZ NOT NULL,
  ends_at TIMESTAMPTZ NOT NULL,
  status subscription_status NOT NULL DEFAULT 'active',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE payments (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  subscription_id UUID NOT NULL REFERENCES subscriptions(id),
  user_id UUID NOT NULL REFERENCES users(id),
  amount_piasters INT NOT NULL,
  method VARCHAR(60) NOT NULL, -- activation_code | bank_transfer | cash_center
  reference VARCHAR(120),
  recorded_by UUID REFERENCES users(id),
  status VARCHAR(30) NOT NULL DEFAULT 'confirmed',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE activation_code_batches (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  plan_id UUID NOT NULL REFERENCES plans(id),
  label VARCHAR(140) NOT NULL,
  quantity INT NOT NULL,
  revoked_at TIMESTAMPTZ,
  created_by UUID REFERENCES users(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE activation_codes (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  batch_id UUID NOT NULL REFERENCES activation_code_batches(id),
  code_hash CHAR(64) NOT NULL UNIQUE, -- Stored hashed (SHA-256 + pepper)
  redeemed_by UUID REFERENCES users(id),
  redeemed_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 7. Lesson Progress (90% real watchedSeconds rule) & Interaction
CREATE TABLE lesson_progress (
  user_id UUID NOT NULL REFERENCES users(id),
  lesson_id UUID NOT NULL REFERENCES lessons(id),
  last_position_seconds INT NOT NULL DEFAULT 0,
  watched_seconds INT NOT NULL DEFAULT 0,
  completed_at TIMESTAMPTZ,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (user_id, lesson_id)
);

CREATE TABLE lesson_feedback (
  user_id UUID NOT NULL REFERENCES users(id),
  lesson_id UUID NOT NULL REFERENCES lessons(id),
  understanding understanding_level NOT NULL,
  note TEXT,
  rating SMALLINT CHECK (rating BETWEEN 1 AND 5),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (user_id, lesson_id)
);

CREATE TABLE lesson_comments (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  lesson_id UUID NOT NULL REFERENCES lessons(id),
  user_id UUID NOT NULL REFERENCES users(id),
  content TEXT NOT NULL,
  status comment_status NOT NULL DEFAULT 'pending_moderation',
  moderated_by UUID REFERENCES users(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE lesson_reports (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  lesson_id UUID NOT NULL REFERENCES lessons(id),
  user_id UUID NOT NULL REFERENCES users(id),
  category VARCHAR(100) NOT NULL,
  details TEXT,
  status VARCHAR(30) NOT NULL DEFAULT 'open',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 8. Exams, Questions & Immutable Attempt Snapshots
CREATE TABLE exams (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  course_id UUID NOT NULL REFERENCES courses(id),
  title VARCHAR(200) NOT NULL,
  duration_minutes INT NOT NULL,
  attempts_allowed INT NOT NULL DEFAULT 1,
  available_from TIMESTAMPTZ,
  available_until TIMESTAMPTZ,
  status content_status NOT NULL DEFAULT 'draft',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE exam_questions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  exam_id UUID NOT NULL REFERENCES exams(id),
  position INT NOT NULL,
  type VARCHAR(20) NOT NULL, -- mcq | true_false
  body JSONB NOT NULL, -- { prompt, options[], correctIndex, explanation }
  points INT NOT NULL DEFAULT 1
);

CREATE TABLE exam_attempts (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  exam_id UUID NOT NULL REFERENCES exams(id),
  user_id UUID NOT NULL REFERENCES users(id),
  started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  expires_at TIMESTAMPTZ NOT NULL,
  submitted_at TIMESTAMPTZ,
  score_points INT,
  total_points INT,
  questions_snapshot JSONB NOT NULL, -- Frozen copy of questions at attempt time
  answers_json JSONB NOT NULL DEFAULT '{}'::jsonb
);

-- 9. Notifications & Admin Audit Logs
CREATE TABLE notifications (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID REFERENCES users(id), -- NULL when targeted to a course/grade broadcast
  course_id UUID REFERENCES courses(id),
  title VARCHAR(180) NOT NULL,
  body TEXT NOT NULL,
  category VARCHAR(40) NOT NULL,
  is_read BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE audit_logs (
  id BIGSERIAL PRIMARY KEY,
  actor_id UUID REFERENCES users(id),
  action VARCHAR(120) NOT NULL,
  entity_type VARCHAR(60) NOT NULL,
  entity_id VARCHAR(120),
  metadata JSONB,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Helpful Indexes for Scale & Exam Night Load
CREATE INDEX idx_subscriptions_user_active ON subscriptions (user_id, status, ends_at);
CREATE INDEX idx_lessons_course_pos ON lessons (course_id, unit_id, position);
CREATE INDEX idx_attempts_exam_user ON exam_attempts (exam_id, user_id);
CREATE INDEX idx_audit_logs_actor_time ON audit_logs (actor_id, created_at DESC);
