package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val studentCode: String,
    val phone: String,
    val gradeName: String,
    val groupName: String,
    val guardianPhone: String,
    val guardianConsentAcceptedAt: String?,
    val status: String = "active",
    val isUnder15: Boolean = false,
)

@Entity(tableName = "devices")
data class DeviceEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val model: String,
    val osVersion: String,
    val androidIdMasked: String,
    val widevineLevel: String,
    val keyFingerprint: String,
    val lastSeenAt: String,
    val ipAddress: String,
    val isCurrentDevice: Boolean,
    val isPrimary: Boolean,
    val isExceptionAllowed: Boolean = false,
    val lastDeviceChangeRequestAt: Long? = null,
)

@Entity(tableName = "courses")
data class CourseEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subject: String,
    val teacherName: String,
    val gradeName: String,
    val description: String,
    val artworkKey: String,
    val totalDurationMinutes: Int,
    val unitCount: Int,
    val lessonCount: Int,
    val hasFreePreview: Boolean,
    val isUnlocked: Boolean,
    val position: Int,
    val status: String = "published",
)

@Entity(tableName = "units")
data class UnitEntity(
    @PrimaryKey val id: String,
    val courseId: String,
    val title: String,
    val position: Int,
)

@Entity(tableName = "lessons")
data class LessonEntity(
    @PrimaryKey val id: String,
    val courseId: String,
    val unitId: String,
    val title: String,
    val summary: String,
    val durationSeconds: Int,
    val position: Int,
    val isFreePreview: Boolean,
    val videoStatus: String = "ready",
    val provider: String = "bunny_stream",
    val hasBookSummary: Boolean = true,
    val keyPointsCsv: String = "",
)

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val id: String,
    val courseId: String,
    val lessonId: String,
    val title: String,
    val pageCount: Int,
    val author: String,
    val contentPagesDelimited: String,
)

@Entity(tableName = "lesson_progress")
data class LessonProgressEntity(
    @PrimaryKey val lessonId: String,
    val courseId: String,
    val lastPositionSeconds: Int,
    val watchedSeconds: Int,
    val isCompleted: Boolean,
    val completedAtMillis: Long? = null,
    val lastHeartbeatAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "lesson_feedback")
data class LessonFeedbackEntity(
    @PrimaryKey val lessonId: String,
    val understanding: String, // "understood", "partial", "not_understood"
    val note: String,
    val rating: Int,
    val updatedAtMillis: Long,
)

@Entity(tableName = "lesson_comments")
data class LessonCommentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lessonId: String,
    val authorName: String,
    val content: String,
    val createdAtText: String,
    val status: String = "approved", // "approved" or "pending_moderation"
)

@Entity(tableName = "lesson_reports")
data class LessonReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lessonId: String,
    val category: String,
    val details: String,
    val createdAtMillis: Long,
)

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey val id: String,
    val planName: String,
    val coveredCoursesSummary: String,
    val startsAtText: String,
    val endsAtText: String,
    val daysRemaining: Int,
    val status: String, // "active", "expiring_soon", "expired", "suspended"
)

@Entity(tableName = "payments")
data class PaymentEntity(
    @PrimaryKey val id: String,
    val amountPiasters: Int,
    val method: String,
    val reference: String,
    val recordedBy: String,
    val dateText: String,
    val status: String,
)

@Entity(tableName = "activation_codes")
data class ActivationCodeEntity(
    @PrimaryKey val codeNormalized: String,
    val planName: String,
    val durationDays: Int,
    val amountPiasters: Int,
    val isRedeemed: Boolean = false,
    val redeemedAtText: String? = null,
)

@Entity(tableName = "exams")
data class ExamEntity(
    @PrimaryKey val id: String,
    val courseId: String,
    val courseTitle: String,
    val title: String,
    val durationMinutes: Int,
    val attemptsAllowed: Int,
    val attemptsUsed: Int,
    val totalPoints: Int,
    val dueDateText: String,
    val isAvailable: Boolean = true,
)

@Entity(tableName = "exam_questions")
data class ExamQuestionEntity(
    @PrimaryKey val id: String,
    val examId: String,
    val position: Int,
    val prompt: String,
    val type: String, // "mcq" or "true_false"
    val optionsDelimited: String,
    val correctOptionIndex: Int,
    val points: Int,
    val explanation: String,
)

@Entity(tableName = "exam_attempts")
data class ExamAttemptEntity(
    @PrimaryKey val id: String,
    val examId: String,
    val examTitle: String,
    val courseTitle: String,
    val scorePoints: Int,
    val totalPoints: Int,
    val percentage: Int,
    val submittedAtText: String,
    val answersSnapshotDelimited: String, // "qId:selectedIndex||..."
)

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    val category: String, // "lesson", "exam", "subscription", "security"
    val createdAtText: String,
    val isRead: Boolean = false,
)
