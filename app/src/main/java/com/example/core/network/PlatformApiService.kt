// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
package com.example.core.network

import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * Full REST API v1 contract matching the NestJS Modular Monolith backend
 * (PostgreSQL 16 + Redis 7 + Bunny Stream + Cloudflare R2/Bunny Storage).
 */

// --- Auth & OTP ---
@JsonClass(generateAdapter = true)
data class RegisterRequest(
    val fullName: String,
    val phone: String,
    val password: String,
    val gradeId: String? = null,
    val guardianPhone: String? = null,
    val isUnder15: Boolean = false,
    val guardianConsentAccepted: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class OtpVerifyRequest(
    val phone: String,
    val code: String,
    val purpose: String, // "register" | "recover" | "device_change"
    val channel: String, // "whatsapp" | "sms"
)

@JsonClass(generateAdapter = true)
data class LoginRequest(
    val phone: String,
    val password: String,
    val devicePublicKey: String,
    val androidIdHash: String,
    val deviceModel: String,
    val osVersion: String,
    val widevineLevel: String,
)

@JsonClass(generateAdapter = true)
data class AuthTokenResponse(
    val accessToken: String,
    val refreshToken: String,
    val expiresInSeconds: Int,
    val studentId: String,
    val studentCode: String,
    val fullName: String,
)

@JsonClass(generateAdapter = true)
data class RefreshTokenRequest(
    val refreshToken: String,
    val deviceChallengeSignature: String,
)

// --- Devices ---
@JsonClass(generateAdapter = true)
data class DeviceChangeRequest(
    val deviceId: String,
    val reason: String,
)

@JsonClass(generateAdapter = true)
data class DeviceInfoDto(
    val id: String,
    val model: String,
    val osVersion: String,
    val widevineLevel: String,
    val isPrimary: Boolean,
    val lastSeenAt: String,
)

// --- Courses & Protected Content ---
@JsonClass(generateAdapter = true)
data class CourseSummaryDto(
    val id: String,
    val title: String,
    val subject: String,
    val teacherName: String,
    val gradeName: String,
    val description: String,
    val unitCount: Int,
    val lessonCount: Int,
    val isUnlocked: Boolean,
    val progressPercent: Int,
)

@JsonClass(generateAdapter = true)
data class SignedBookUrlResponse(
    val signedUrl: String,
    val expiresInSeconds: Int,
    val watermarkText: String,
)

// --- Video Playback & Single-Stream Lock ---
@JsonClass(generateAdapter = true)
data class PlaybackTokenRequest(
    val deviceSignature: String,
    val widevineLevel: String,
)

@JsonClass(generateAdapter = true)
data class PlaybackTokenResponse(
    val sessionToken: String,
    val expiresInSeconds: Int,
    val manifestUrl: String,
    val provider: String, // "bunny_stream" | "vdocipher" | "cloudflare_stream"
    val drmLicenseUrl: String? = null,
    val watermarkPrimary: String,
    val watermarkSecondary: String,
    val resumePositionSeconds: Int = 0,
)

@JsonClass(generateAdapter = true)
data class HeartbeatRequest(
    val sessionToken: String,
    val lessonId: String,
    val positionSeconds: Int,
    val watchedSecondsDelta: Int,
)

@JsonClass(generateAdapter = true)
data class HeartbeatResponse(
    val accepted: Boolean,
    val watchedPercent: Int,
    val isCompleted: Boolean,
    val nextHeartbeatSeconds: Int = 30,
)

// --- Interaction ---
@JsonClass(generateAdapter = true)
data class LessonFeedbackRequest(
    val understanding: String, // "understood" | "partial" | "not_understood"
    val note: String? = null,
    val rating: Int,
)

@JsonClass(generateAdapter = true)
data class LessonCommentRequest(val content: String)

@JsonClass(generateAdapter = true)
data class LessonReportRequest(
    val category: String,
    val details: String,
)

// --- Subscriptions & Prepaid Activation Codes ---
@JsonClass(generateAdapter = true)
data class RedeemCodeRequest(val code: String)

@JsonClass(generateAdapter = true)
data class RedeemCodeResponse(
    val success: Boolean,
    val planName: String,
    val addedDays: Int,
    val endsAtUtc: String,
    val messageAr: String,
)

@JsonClass(generateAdapter = true)
data class SubscriptionDto(
    val id: String,
    val planName: String,
    val coveredCoursesSummary: String,
    val startsAtUtc: String,
    val endsAtUtc: String,
    val daysRemaining: Int,
    val status: String,
)

// --- Exams ---
@JsonClass(generateAdapter = true)
data class ExamSummaryDto(
    val id: String,
    val courseId: String,
    val title: String,
    val durationMinutes: Int,
    val attemptsAllowed: Int,
    val attemptsUsed: Int,
    val totalPoints: Int,
)

@JsonClass(generateAdapter = true)
data class PublicExamQuestionDto(
    val id: String,
    val position: Int,
    val type: String,
    val points: Int,
    val prompt: String,
    val options: List<String>,
)

@JsonClass(generateAdapter = true)
data class StartExamAttemptResponse(
    val attemptId: String,
    val examTitle: String,
    val expiresAtUtc: String,
    val questions: List<PublicExamQuestionDto>,
)

@JsonClass(generateAdapter = true)
data class ExamAnswersAutosaveRequest(
    val answers: Map<String, Int>,
)

@JsonClass(generateAdapter = true)
data class ExamSubmitResponse(
    val attemptId: String,
    val scorePoints: Int,
    val totalPoints: Int,
    val percentage: Int,
    val submittedAtUtc: String,
)

// --- Version & Health ---
@JsonClass(generateAdapter = true)
data class AppVersionStatusResponse(
    val status: String = "ok",
    val minSupportedVersionCode: Int = 1,
    val latestVersionName: String = "1.0",
    val forceUpdate: Boolean = false,
    val messageAr: String = "",
)

@JsonClass(generateAdapter = true)
data class SimpleApiMessage(
    val ok: Boolean,
    val messageAr: String,
)

interface PlatformApiService {
    // Health / Force Update
    @GET("app/version-check")
    suspend fun checkAppVersion(): AppVersionStatusResponse

    // Auth
    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): SimpleApiMessage

    @POST("auth/otp/verify")
    suspend fun verifyOtp(@Body request: OtpVerifyRequest): AuthTokenResponse

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): AuthTokenResponse

    @POST("auth/refresh")
    suspend fun refreshToken(@Body request: RefreshTokenRequest): AuthTokenResponse

    @POST("auth/logout")
    suspend fun logout(): SimpleApiMessage

    @DELETE("account")
    suspend fun deleteAccount(): SimpleApiMessage

    // Devices
    @GET("devices/me")
    suspend fun getMyDevices(): List<DeviceInfoDto>

    @POST("devices/request-change")
    suspend fun requestDeviceChange(@Body request: DeviceChangeRequest): SimpleApiMessage

    // Courses & Books
    @GET("courses")
    suspend fun getCourses(): List<CourseSummaryDto>

    @GET("books/{bookId}/signed-url")
    suspend fun getSignedBookUrl(@Path("bookId") bookId: String): SignedBookUrlResponse

    // Playback & Single-Stream Lock
    @POST("lessons/{lessonId}/playback-token")
    suspend fun requestPlaybackToken(
        @Path("lessonId") lessonId: String,
        @Body request: PlaybackTokenRequest
    ): PlaybackTokenResponse

    @POST("playback/heartbeat")
    suspend fun sendPlaybackHeartbeat(@Body request: HeartbeatRequest): HeartbeatResponse

    @POST("playback/release")
    suspend fun releasePlaybackLock(@Body body: Map<String, String>): SimpleApiMessage

    // Feedback, Comments & Reports
    @POST("lessons/{lessonId}/feedback")
    suspend fun submitFeedback(
        @Path("lessonId") lessonId: String,
        @Body request: LessonFeedbackRequest
    ): SimpleApiMessage

    @POST("lessons/{lessonId}/comments")
    suspend fun postComment(
        @Path("lessonId") lessonId: String,
        @Body request: LessonCommentRequest
    ): SimpleApiMessage

    @POST("lessons/{lessonId}/reports")
    suspend fun reportIssue(
        @Path("lessonId") lessonId: String,
        @Body request: LessonReportRequest
    ): SimpleApiMessage

    // Subscriptions & Prepaid Codes (No In-App Purchase!)
    @GET("subscriptions/me")
    suspend fun getMySubscription(): SubscriptionDto

    @POST("subscriptions/redeem-code")
    suspend fun redeemActivationCode(
        @Body request: RedeemCodeRequest,
        @Header("Idempotency-Key") idempotencyKey: String? = null
    ): RedeemCodeResponse

    // Exams (Server-enforced attempt start, timer & grading)
    @GET("exams")
    suspend fun getExams(): List<ExamSummaryDto>

    @POST("exams/{examId}/start")
    suspend fun startExamAttempt(@Path("examId") examId: String): StartExamAttemptResponse

    @PUT("attempts/{attemptId}/answers")
    suspend fun autosaveExamAnswers(
        @Path("attemptId") attemptId: String,
        @Body request: ExamAnswersAutosaveRequest
    ): SimpleApiMessage

    @POST("attempts/{attemptId}/submit")
    suspend fun submitExamAttempt(@Path("attemptId") attemptId: String): ExamSubmitResponse
}
