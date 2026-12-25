package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ManaraDao {
    // User
    @Query("SELECT * FROM users LIMIT 1")
    fun observeCurrentUser(): Flow<UserEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserEntity)

    // Devices
    @Query("SELECT * FROM devices ORDER BY isCurrentDevice DESC, isPrimary DESC")
    fun observeDevices(): Flow<List<DeviceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDevice(device: DeviceEntity)

    @Query("UPDATE devices SET lastDeviceChangeRequestAt = :timestamp WHERE id = :deviceId")
    suspend fun markDeviceChangeRequested(deviceId: String, timestamp: Long)

    // Courses, Units, Lessons
    @Query("SELECT * FROM courses WHERE status = 'published' ORDER BY position ASC")
    fun observeCourses(): Flow<List<CourseEntity>>

    @Query("UPDATE courses SET isUnlocked = 1 WHERE id IN (:courseIds)")
    suspend fun unlockCourses(courseIds: List<String>)

    @Query("UPDATE courses SET isUnlocked = 1")
    suspend fun unlockAllCourses()

    @Query("SELECT * FROM units WHERE courseId = :courseId ORDER BY position ASC")
    fun observeUnitsForCourse(courseId: String): Flow<List<UnitEntity>>

    @Query("SELECT * FROM lessons WHERE courseId = :courseId ORDER BY position ASC")
    fun observeLessonsForCourse(courseId: String): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons ORDER BY position ASC")
    fun observeAllLessons(): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons WHERE id = :lessonId LIMIT 1")
    suspend fun getLessonById(lessonId: String): LessonEntity?

    // Books
    @Query("SELECT * FROM books")
    fun observeAllBooks(): Flow<List<BookEntity>>

    // Progress
    @Query("SELECT * FROM lesson_progress")
    fun observeAllProgress(): Flow<List<LessonProgressEntity>>

    @Query("SELECT * FROM lesson_progress WHERE lessonId = :lessonId LIMIT 1")
    suspend fun getProgress(lessonId: String): LessonProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: LessonProgressEntity)

    // Feedback, Comments, Reports
    @Query("SELECT * FROM lesson_feedback")
    fun observeAllFeedback(): Flow<List<LessonFeedbackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFeedback(feedback: LessonFeedbackEntity)

    @Query("SELECT * FROM lesson_comments WHERE lessonId = :lessonId ORDER BY id DESC")
    fun observeCommentsForLesson(lessonId: String): Flow<List<LessonCommentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComment(comment: LessonCommentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: LessonReportEntity)

    @Query("SELECT COUNT(*) FROM lesson_reports WHERE lessonId = :lessonId")
    fun observeReportCount(lessonId: String): Flow<Int>

    // Subscriptions, Payments, Activation Codes
    @Query("SELECT * FROM subscriptions")
    fun observeSubscriptions(): Flow<List<SubscriptionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubscription(subscription: SubscriptionEntity)

    @Query("SELECT * FROM payments ORDER BY id DESC")
    fun observePayments(): Flow<List<PaymentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: PaymentEntity)

    @Query("SELECT * FROM activation_codes WHERE codeNormalized = :code LIMIT 1")
    suspend fun findActivationCode(code: String): ActivationCodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActivationCode(entity: ActivationCodeEntity)

    @Query("SELECT * FROM activation_codes WHERE isRedeemed = 0 LIMIT 3")
    fun observeAvailableSampleCodes(): Flow<List<ActivationCodeEntity>>

    // Exams
    @Query("SELECT * FROM exams")
    fun observeExams(): Flow<List<ExamEntity>>

    @Query("SELECT * FROM exam_questions WHERE examId = :examId ORDER BY position ASC")
    suspend fun getQuestionsForExam(examId: String): List<ExamQuestionEntity>

    @Query("UPDATE exams SET attemptsUsed = attemptsUsed + 1 WHERE id = :examId")
    suspend fun incrementExamAttempts(examId: String)

    @Query("SELECT * FROM exam_attempts ORDER BY submittedAtText DESC")
    fun observeExamAttempts(): Flow<List<ExamAttemptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExamAttempt(attempt: ExamAttemptEntity)

    // Notifications
    @Query("SELECT * FROM notifications ORDER BY isRead ASC, id DESC")
    fun observeNotifications(): Flow<List<NotificationEntity>>

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markNotificationRead(id: String)

    @Query("UPDATE notifications SET isRead = 1")
    suspend fun markAllNotificationsRead()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: NotificationEntity)

    // Bulk inserts for initial seed
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourses(items: List<CourseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnits(items: List<UnitEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessons(items: List<LessonEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBooks(items: List<BookEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExams(items: List<ExamEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExamQuestions(items: List<ExamQuestionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotifications(items: List<NotificationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivationCodes(items: List<ActivationCodeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayments(items: List<PaymentEntity>)

    @Query("DELETE FROM users")
    suspend fun clearUsers()

    @Query("DELETE FROM lesson_progress")
    suspend fun clearProgress()

    @Query("DELETE FROM exam_attempts")
    suspend fun clearExamAttempts()

    @Query("DELETE FROM lesson_feedback")
    suspend fun clearFeedback()

    @Query("DELETE FROM lesson_comments")
    suspend fun clearComments()
}
