// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
import {
  ArrayMaxSize,
  ArrayMinSize,
  IsArray,
  IsBoolean,
  IsIn,
  IsInt,
  IsObject,
  IsOptional,
  IsString,
  IsUUID,
  Max,
  MaxLength,
  Min,
  MinLength,
} from 'class-validator';

// --- Student Auth & Device DTOs ---
export class RegisterDto {
  @IsString()
  @MinLength(3)
  @MaxLength(160)
  fullName!: string;

  @IsString()
  @MinLength(10)
  @MaxLength(20)
  phone!: string;

  @IsString()
  @MinLength(8)
  @MaxLength(128)
  password!: string;

  @IsOptional()
  @IsUUID()
  gradeId?: string;

  @IsOptional()
  @IsString()
  @MaxLength(20)
  guardianPhone?: string;

  @IsOptional()
  @IsBoolean()
  isUnder15?: boolean;

  @IsBoolean()
  guardianConsentAccepted!: boolean;
}

export class OtpVerifyDto {
  @IsString()
  @MinLength(10)
  @MaxLength(20)
  phone!: string;

  @IsString()
  @MinLength(4)
  @MaxLength(10)
  code!: string;

  @IsIn(['register', 'recover', 'device_change'])
  purpose!: 'register' | 'recover' | 'device_change';

  @IsOptional()
  @IsIn(['whatsapp', 'sms'])
  channel?: 'whatsapp' | 'sms';
}

export class StudentLoginDto {
  @IsString()
  @MinLength(8)
  @MaxLength(20)
  phone!: string;

  @IsString()
  @MinLength(6)
  @MaxLength(128)
  password!: string;

  @IsOptional()
  @IsString()
  @MaxLength(2048)
  devicePublicKey?: string;

  @IsString()
  @MinLength(8)
  @MaxLength(128)
  androidIdHash!: string;

  @IsOptional()
  @IsString()
  @MaxLength(120)
  deviceModel?: string;

  @IsOptional()
  @IsString()
  @MaxLength(40)
  osVersion?: string;

  @IsOptional()
  @IsString()
  @MaxLength(40)
  widevineLevel?: string;
}

export class RefreshTokenDto {
  @IsString()
  @MinLength(16)
  @MaxLength(2048)
  refreshToken!: string;

  @IsOptional()
  @IsString()
  @MaxLength(1024)
  deviceChallengeSignature?: string;
}

export class DeviceChangeRequestDto {
  @IsOptional()
  @IsUUID()
  deviceId?: string;

  @IsString()
  @MinLength(5)
  @MaxLength(500)
  reason!: string;
}

// --- Playback & Interaction DTOs ---
export class PlaybackTokenDto {
  @IsOptional()
  @IsString()
  @MaxLength(1024)
  deviceSignature?: string;

  @IsOptional()
  @IsString()
  @MaxLength(40)
  widevineLevel?: string;
}

export class HeartbeatDto {
  @IsString()
  @MinLength(10)
  @MaxLength(128)
  sessionToken!: string;

  @IsUUID()
  lessonId!: string;

  @IsInt()
  @Min(0)
  positionSeconds!: number;

  @IsInt()
  @Min(0)
  @Max(120)
  watchedSecondsDelta!: number;
}

export class ReleasePlaybackDto {
  @IsOptional()
  @IsString()
  @MaxLength(128)
  sessionToken?: string;
}

export class LessonFeedbackDto {
  @IsIn(['understood', 'partial', 'not_understood'])
  understanding!: 'understood' | 'partial' | 'not_understood';

  @IsOptional()
  @IsString()
  @MaxLength(600)
  note?: string;

  @IsInt()
  @Min(1)
  @Max(5)
  rating!: number;
}

export class LessonCommentDto {
  @IsString()
  @MinLength(2)
  @MaxLength(800)
  content!: string;
}

export class LessonReportDto {
  @IsString()
  @MinLength(2)
  @MaxLength(100)
  category!: string;

  @IsString()
  @MinLength(3)
  @MaxLength(1000)
  details!: string;
}

export class RedeemCodeDto {
  @IsString()
  @MinLength(6)
  @MaxLength(64)
  code!: string;
}

export class ExamAutosaveDto {
  @IsObject()
  answers!: Record<string, number>;
}

// --- Admin DTOs ---
export class AdminBootstrapDto {
  @IsString()
  @MinLength(3)
  @MaxLength(160)
  fullName!: string;

  @IsString()
  @MinLength(8)
  @MaxLength(20)
  phone!: string;

  @IsString()
  @MinLength(10)
  @MaxLength(128)
  password!: string;

  @IsOptional()
  @IsString()
  @MaxLength(200)
  bootstrapPasscode?: string;
}

export class AdminLoginDto {
  @IsString()
  @MinLength(8)
  @MaxLength(20)
  phone!: string;

  @IsString()
  @MinLength(6)
  @MaxLength(128)
  password!: string;
}

export class CreateCourseDto {
  @IsString()
  @MinLength(3)
  @MaxLength(180)
  title!: string;

  @IsString()
  @MinLength(2)
  @MaxLength(80)
  subject!: string;

  @IsOptional()
  @IsString()
  @MaxLength(1000)
  description?: string;

  @IsOptional()
  @IsIn(['draft', 'scheduled', 'published'])
  status?: 'draft' | 'scheduled' | 'published';
}

export class UpdateCourseStatusDto {
  @IsIn(['draft', 'scheduled', 'published', 'archived'])
  status!: 'draft' | 'scheduled' | 'published' | 'archived';
}

export class CreateLessonDto {
  @IsString()
  @MinLength(3)
  @MaxLength(200)
  title!: string;

  @IsOptional()
  @IsString()
  @MaxLength(1000)
  summary?: string;

  @IsOptional()
  @IsBoolean()
  isFreePreview?: boolean;

  @IsOptional()
  @IsInt()
  @Min(0)
  @Max(21600)
  durationSeconds?: number;
}

export class TusSignatureDto {
  @IsString()
  @MinLength(3)
  @MaxLength(160)
  videoId!: string;
}

export class UpdateStudentStatusDto {
  @IsIn(['active', 'suspended'])
  status!: 'active' | 'suspended';
}

export class ToggleDeviceExceptionDto {
  @IsBoolean()
  allowed!: boolean;
}

export class DeviceChangeDecisionDto {
  @IsIn(['approved', 'rejected'])
  decision!: 'approved' | 'rejected';
}

export class ManualSubscriptionDto {
  @IsUUID()
  userId!: string;

  @IsUUID()
  planId!: string;

  @IsOptional()
  @IsInt()
  @Min(1)
  @Max(365)
  durationDays?: number;

  @IsOptional()
  @IsIn(['cash_center', 'vodafone_cash', 'instapay', 'bank_transfer'])
  method?: string;

  @IsOptional()
  @IsString()
  @MaxLength(120)
  reference?: string;
}

export class CreateActivationBatchDto {
  @IsUUID()
  planId!: string;

  @IsString()
  @MinLength(2)
  @MaxLength(140)
  label!: string;

  @IsInt()
  @Min(1)
  @Max(200)
  quantity!: number;
}

export class CreateExamDto {
  @IsUUID()
  courseId!: string;

  @IsString()
  @MinLength(3)
  @MaxLength(200)
  title!: string;

  @IsInt()
  @Min(5)
  @Max(180)
  durationMinutes!: number;

  @IsInt()
  @Min(1)
  @Max(10)
  attemptsAllowed!: number;
}

export class AddExamQuestionDto {
  @IsIn(['mcq', 'true_false'])
  type!: 'mcq' | 'true_false';

  @IsString()
  @MinLength(3)
  @MaxLength(1000)
  prompt!: string;

  @IsArray()
  @ArrayMinSize(2)
  @ArrayMaxSize(6)
  @IsString({ each: true })
  options!: string[];

  @IsInt()
  @Min(0)
  @Max(5)
  correctIndex!: number;

  @IsOptional()
  @IsString()
  @MaxLength(1000)
  explanation?: string;

  @IsInt()
  @Min(1)
  @Max(100)
  points!: number;
}

export class ModerateCommentDto {
  @IsIn(['approved', 'rejected'])
  status!: 'approved' | 'rejected';
}

export class BroadcastNotificationDto {
  @IsString()
  @MinLength(2)
  @MaxLength(180)
  title!: string;

  @IsString()
  @MinLength(2)
  @MaxLength(1500)
  body!: string;

  @IsOptional()
  @IsUUID()
  courseId?: string;

  @IsOptional()
  @IsIn(['lesson', 'exam', 'announcement', 'subscription'])
  category?: string;
}
