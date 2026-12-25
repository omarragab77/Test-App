// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
export type AdminRole = 'teacher' | 'content_admin' | 'support_admin' | 'finance_admin';

export interface AdminUser {
  id: string;
  fullName: string;
  role: AdminRole;
}

export interface AuthResponse {
  accessToken: string;
  user: AdminUser;
}

export interface AdminAuthStatus {
  needsInitialSetup: boolean;
  passcodeConfigured: boolean;
}

export interface OverviewStats {
  activeStudents: number;
  activeSubscriptions: number;
  totalCourses: number;
  pendingComments: number;
  openReports: number;
  pendingDeviceRequests: number;
}

export interface AdminCourse {
  id: string;
  title: string;
  subject: string;
  description: string;
  status: 'draft' | 'scheduled' | 'published' | 'archived';
  position: number;
  lessonCount: number;
  unitCount: number;
}

export interface TusUploadSignature {
  tusEndpoint: string;
  libraryId: string;
  videoId: string;
  expirationTime: number;
  authorizationSignature: string;
  configured: boolean;
}

export interface CreateLessonResult {
  lessonId: string;
  videoId: string;
  tusUpload: TusUploadSignature;
}

export interface AdminStudent {
  id: string;
  fullName: string;
  studentCode: string | null;
  phone: string;
  status: 'active' | 'suspended';
  guardianPhone: string | null;
  activeDevices: number;
  hasActiveSub: boolean;
}

export interface DeviceChangeRequest {
  id: string;
  userId: string;
  studentName: string;
  phone: string;
  reason: string;
  status: 'pending' | 'approved' | 'rejected';
  createdAt: string;
}

export interface AdminDeviceRow {
  id: string;
  userId: string;
  studentName: string;
  model: string;
  osVersion: string;
  widevineLevel: string;
  isExceptionAllowed: boolean;
  lastSeenAt: string;
  revokedAt: string | null;
}

export interface ActivationBatchRow {
  id: string;
  label: string;
  planName: string;
  quantity: number;
  redeemedCount: number;
  revokedAt: string | null;
  createdAt: string;
}

export interface AdminPlan {
  id: string;
  name: string;
  durationDays: number | null;
  pricePiasters: number;
  isActive: boolean;
}

export interface ActivationBatchResult {
  batchId: string;
  quantity: number;
  codes: string[];
}

export interface AdminPayment {
  id: string;
  studentName: string;
  amountPiasters: number;
  method: string;
  reference: string | null;
  status: string;
  createdAt: string;
}

export interface AdminExam {
  id: string;
  title: string;
  courseTitle: string;
  durationMinutes: number;
  attemptsAllowed: number;
  status: string;
  questionCount: number;
}

export interface AdminComment {
  id: string;
  lessonTitle: string;
  authorName: string;
  content: string;
  status: 'pending_moderation' | 'approved' | 'rejected';
  createdAt: string;
}

export interface HardLessonStat {
  id: string;
  title: string;
  courseTitle: string;
  notUnderstoodCount: number;
  partialCount: number;
  avgRating: number | null;
}

export interface AuditLogRow {
  id: string;
  actorName: string;
  action: string;
  entityType: string;
  entityId: string | null;
  metadata: Record<string, unknown> | null;
  createdAt: string;
}

export class ApiError extends Error {
  status: number;

  constructor(message: string, status: number) {
    super(message);
    this.status = status;
  }
}

const rawBase = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:3000/v1').trim();
const API_BASE_URL = rawBase.replace(/\/+$/, '');

// Keep the admin JWT strictly in JS memory (never localStorage or sessionStorage).
let inMemoryAccessToken: string | null = null;
let onUnauthorizedHandler: (() => void) | null = null;

export function setAccessToken(token: string | null): void {
  inMemoryAccessToken = token;
}

export function getAccessToken(): string | null {
  return inMemoryAccessToken;
}

export function setUnauthorizedHandler(handler: (() => void) | null): void {
  onUnauthorizedHandler = handler;
}

export function getApiBaseUrl(): string {
  return API_BASE_URL;
}

async function request<T>(path: string, options: RequestInit = {}, includeAuth = true): Promise<T> {
  const headers = new Headers(options.headers);
  if (options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  if (includeAuth && inMemoryAccessToken) {
    headers.set('Authorization', `Bearer ${inMemoryAccessToken}`);
  }

  let response: Response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      ...options,
      headers,
      credentials: 'omit',
    });
  } catch {
    throw new ApiError('تعذر الاتصال بخادم المنصة. تأكد من تشغيل الخادم الخلفي وإعداد رابط الـ API.', 0);
  }

  if (response.status === 401 && includeAuth) {
    inMemoryAccessToken = null;
    onUnauthorizedHandler?.();
  }

  let payload: unknown = null;
  const contentType = response.headers.get('content-type') || '';
  if (contentType.includes('application/json')) {
    payload = await response.json().catch(() => null);
  }

  if (!response.ok) {
    const serverMessage = extractErrorMessage(payload);
    throw new ApiError(serverMessage || `فشل الطلب (HTTP ${response.status}).`, response.status);
  }

  return payload as T;
}

function extractErrorMessage(payload: unknown): string | null {
  if (!payload || typeof payload !== 'object') return null;
  const record = payload as { message?: unknown };
  if (typeof record.message === 'string') return record.message;
  if (Array.isArray(record.message)) {
    return record.message.filter((item): item is string => typeof item === 'string').join(' — ');
  }
  return null;
}

export const adminApi = {
  getAuthStatus(): Promise<AdminAuthStatus> {
    return request<AdminAuthStatus>('/admin/auth/status', { method: 'GET' }, false);
  },

  setupInitialTeacher(input: {
    fullName: string;
    phone: string;
    password: string;
    bootstrapPasscode?: string;
  }): Promise<AuthResponse> {
    return request<AuthResponse>(
      '/admin/auth/setup-initial',
      { method: 'POST', body: JSON.stringify(input) },
      false,
    );
  },

  login(input: { phone: string; password: string }): Promise<AuthResponse> {
    return request<AuthResponse>(
      '/admin/auth/login',
      { method: 'POST', body: JSON.stringify(input) },
      false,
    );
  },

  getOverview(): Promise<OverviewStats> {
    return request<OverviewStats>('/admin/overview');
  },

  listCourses(): Promise<AdminCourse[]> {
    return request<AdminCourse[]>('/admin/courses');
  },

  createCourse(input: {
    title: string;
    subject: string;
    description?: string;
    status?: 'draft' | 'scheduled' | 'published';
  }): Promise<{ id: string; ok: boolean }> {
    return request('/admin/courses', { method: 'POST', body: JSON.stringify(input) });
  },

  updateCourseStatus(id: string, status: AdminCourse['status']): Promise<{ ok: boolean }> {
    return request(`/admin/courses/${encodeURIComponent(id)}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ status }),
    });
  },

  createLesson(
    courseId: string,
    input: { title: string; summary?: string; isFreePreview?: boolean; durationSeconds?: number },
  ): Promise<CreateLessonResult> {
    return request(`/admin/courses/${encodeURIComponent(courseId)}/lessons`, {
      method: 'POST',
      body: JSON.stringify(input),
    });
  },

  createTusSignature(videoId: string): Promise<TusUploadSignature> {
    return request('/admin/videos/tus-upload-signature', {
      method: 'POST',
      body: JSON.stringify({ videoId }),
    });
  },

  listStudents(q = '', page = 1, limit = 50): Promise<AdminStudent[]> {
    const params = new URLSearchParams();
    if (q.trim()) params.set('q', q.trim());
    params.set('page', String(page));
    params.set('limit', String(limit));
    return request<AdminStudent[]>(`/admin/students?${params.toString()}`);
  },

  listDevices(userId?: string): Promise<AdminDeviceRow[]> {
    const query = userId ? `?userId=${encodeURIComponent(userId)}` : '';
    return request<AdminDeviceRow[]>(`/admin/devices${query}`);
  },

  setStudentStatus(id: string, status: 'active' | 'suspended'): Promise<{ ok: boolean }> {
    return request(`/admin/students/${encodeURIComponent(id)}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ status }),
    });
  },

  revokeDevice(deviceId: string): Promise<{ ok: boolean }> {
    return request(`/admin/devices/${encodeURIComponent(deviceId)}`, { method: 'DELETE' });
  },

  toggleDeviceException(deviceId: string, allowed: boolean): Promise<{ ok: boolean }> {
    return request(`/admin/devices/${encodeURIComponent(deviceId)}/exception`, {
      method: 'PATCH',
      body: JSON.stringify({ allowed }),
    });
  },

  listDeviceChangeRequests(): Promise<DeviceChangeRequest[]> {
    return request<DeviceChangeRequest[]>('/admin/device-change-requests');
  },

  decideDeviceChange(id: string, decision: 'approved' | 'rejected'): Promise<{ ok: boolean }> {
    return request(`/admin/device-change-requests/${encodeURIComponent(id)}/decision`, {
      method: 'POST',
      body: JSON.stringify({ decision }),
    });
  },

  listPlans(): Promise<AdminPlan[]> {
    return request<AdminPlan[]>('/admin/plans');
  },

  activateManualSubscription(
    input: {
      userId: string;
      planId: string;
      durationDays?: number;
      method?: string;
      reference?: string;
    },
    idempotencyKey?: string,
  ): Promise<{ ok: boolean; subscriptionId: string }> {
    const headers: Record<string, string> = {};
    if (idempotencyKey) headers['Idempotency-Key'] = idempotencyKey;
    return request('/admin/subscriptions/manual', {
      method: 'POST',
      headers,
      body: JSON.stringify(input),
    });
  },

  listActivationBatches(): Promise<ActivationBatchRow[]> {
    return request<ActivationBatchRow[]>('/admin/activation-batches');
  },

  createActivationBatch(input: {
    planId: string;
    label: string;
    quantity: number;
  }): Promise<ActivationBatchResult> {
    return request<ActivationBatchResult>('/admin/activation-batches', {
      method: 'POST',
      body: JSON.stringify(input),
    });
  },

  revokeActivationBatch(batchId: string): Promise<{ ok: boolean }> {
    return request(`/admin/activation-batches/${encodeURIComponent(batchId)}/revoke`, {
      method: 'POST',
    });
  },

  listPayments(): Promise<AdminPayment[]> {
    return request<AdminPayment[]>('/admin/payments');
  },

  listExams(): Promise<AdminExam[]> {
    return request<AdminExam[]>('/admin/exams');
  },

  createExam(input: {
    courseId: string;
    title: string;
    durationMinutes: number;
    attemptsAllowed: number;
  }): Promise<{ id: string; ok: boolean }> {
    return request('/admin/exams', { method: 'POST', body: JSON.stringify(input) });
  },

  addExamQuestion(
    examId: string,
    input: {
      type: 'mcq' | 'true_false';
      prompt: string;
      options: string[];
      correctIndex: number;
      explanation?: string;
      points: number;
    },
  ): Promise<{ id: string; ok: boolean }> {
    return request(`/admin/exams/${encodeURIComponent(examId)}/questions`, {
      method: 'POST',
      body: JSON.stringify(input),
    });
  },

  listComments(): Promise<AdminComment[]> {
    return request<AdminComment[]>('/admin/comments');
  },

  moderateComment(id: string, status: 'approved' | 'rejected'): Promise<{ ok: boolean }> {
    return request(`/admin/comments/${encodeURIComponent(id)}/moderate`, {
      method: 'POST',
      body: JSON.stringify({ status }),
    });
  },

  getHardLessons(): Promise<HardLessonStat[]> {
    return request<HardLessonStat[]>('/admin/hard-lessons');
  },

  broadcastNotification(input: {
    title: string;
    body: string;
    courseId?: string;
    category?: string;
  }): Promise<{ ok: boolean; id: string }> {
    return request('/admin/notifications/broadcast', {
      method: 'POST',
      body: JSON.stringify(input),
    });
  },

  listAuditLogs(): Promise<AuditLogRow[]> {
    return request<AuditLogRow[]>('/admin/audit-logs');
  },
};

export const ROLE_LABELS: Record<AdminRole, string> = {
  teacher: 'المدرس المسؤول',
  content_admin: 'مساعد المحتوى',
  support_admin: 'مساعد الدعم والأجهزة',
  finance_admin: 'مساعد الاشتراكات والحسابات',
};

export function formatEgp(piasters: number): string {
  const pounds = piasters / 100;
  return `${pounds.toLocaleString('ar-EG', { maximumFractionDigits: 2 })} ج.م`;
}

export function formatDateTime(iso: string): string {
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return d.toLocaleString('ar-EG', {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}
