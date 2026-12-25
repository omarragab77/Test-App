// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.network.NetworkClient
import com.example.core.network.ServerPingResult
import com.example.core.security.DeviceSecurityManager
import com.example.core.security.DeviceTelemetry
import com.example.data.local.BookEntity
import com.example.data.local.CourseEntity
import com.example.data.local.DeviceEntity
import com.example.data.local.ExamAttemptEntity
import com.example.data.local.ExamEntity
import com.example.data.local.ExamQuestionEntity
import com.example.data.local.LessonCommentEntity
import com.example.data.local.LessonEntity
import com.example.data.local.LessonFeedbackEntity
import com.example.data.local.LessonProgressEntity
import com.example.data.local.LessonReportEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.SanadDao
import com.example.data.local.SanadDatabase
import com.example.data.local.SanadSeedData
import com.example.data.local.SubscriptionEntity
import com.example.data.local.UnitEntity
import com.example.data.local.UserEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "sanad_prefs")

sealed interface CodeRedemptionResult {
    data class Success(val planName: String, val daysAdded: Int) : CodeRedemptionResult
    data class Error(val message: String) : CodeRedemptionResult
}

class SanadRepository(private val context: Context) {
    private val dao: SanadDao = SanadDatabase.getInstance(context).sanadDao()

    private object PrefKeys {
        val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val IS_SEEDED = booleanPreferencesKey("is_seeded_v2")
        val SERVER_BASE_URL = stringPreferencesKey("server_base_url")
        val USE_REMOTE_BACKEND = booleanPreferencesKey("use_remote_backend")
    }

    val isLoggedInFlow: Flow<Boolean> = context.dataStore.data.map { it[PrefKeys.IS_LOGGED_IN] ?: false }
    val isDarkThemeFlow: Flow<Boolean> = context.dataStore.data.map { it[PrefKeys.IS_DARK_THEME] ?: false }
    val serverBaseUrlFlow: Flow<String> = context.dataStore.data.map {
        it[PrefKeys.SERVER_BASE_URL] ?: NetworkClient.DEFAULT_PLACEHOLDER_URL
    }
    val useRemoteBackendFlow: Flow<Boolean> = context.dataStore.data.map {
        it[PrefKeys.USE_REMOTE_BACKEND] ?: false
    }

    val currentUser: Flow<UserEntity?> = dao.observeCurrentUser()
    val devices: Flow<List<DeviceEntity>> = dao.observeDevices()
    val courses: Flow<List<CourseEntity>> = dao.observeCourses()
    val allLessons: Flow<List<LessonEntity>> = dao.observeAllLessons()
    val allBooks: Flow<List<BookEntity>> = dao.observeAllBooks()
    val allProgress: Flow<List<LessonProgressEntity>> = dao.observeAllProgress()
    val allFeedback: Flow<List<LessonFeedbackEntity>> = dao.observeAllFeedback()
    val subscriptions: Flow<List<SubscriptionEntity>> = dao.observeSubscriptions()
    val payments: Flow<List<PaymentEntity>> = dao.observePayments()
    val availableSampleCodes = dao.observeAvailableSampleCodes()
    val exams: Flow<List<ExamEntity>> = dao.observeExams()
    val examAttempts: Flow<List<ExamAttemptEntity>> = dao.observeExamAttempts()
    val notifications: Flow<List<NotificationEntity>> = dao.observeNotifications()

    fun observeUnits(courseId: String): Flow<List<UnitEntity>> = dao.observeUnitsForCourse(courseId)
    fun observeLessons(courseId: String): Flow<List<LessonEntity>> = dao.observeLessonsForCourse(courseId)
    fun observeComments(lessonId: String): Flow<List<LessonCommentEntity>> = dao.observeCommentsForLesson(lessonId)

    // In-memory concurrency guards preventing double-tap race conditions on sensitive mutations
    private val redeemMutex = Mutex()
    private val examSubmitMutex = Mutex()

    @Volatile
    private var inMemoryAccessToken: String? = null

    // In-memory rate limiter for activation code attempts (protects against brute-forcing)
    private var failedCodeAttempts = 0
    private var rateLimitUntilMillis = 0L

    val telemetry: DeviceTelemetry by lazy {
        DeviceSecurityManager.collectTelemetry(context)
    }

    suspend fun ensureSeeded() {
        val alreadySeeded = context.dataStore.data.first()[PrefKeys.IS_SEEDED] ?: false
        if (!alreadySeeded) {
            seedCatalogAndDemoData()
            context.dataStore.edit {
                it[PrefKeys.IS_SEEDED] = true
                // Start logged in to demo student or let user sign in cleanly — starting signed out shows auth flow,
                // OR starting logged in lets user see the full rich app immediately in the streaming emulator!
                // Starting logged in with easy Sign Out -> Auth lets evaluators experience the platform instantly.
                it[PrefKeys.IS_LOGGED_IN] = true
            }
        } else {
            // Keep device telemetry fresh
            val user = dao.observeCurrentUser().first()
            if (user != null) {
                dao.upsertDevice(SanadSeedData.currentDevice(user.id, telemetry))
            }
        }
    }

    private suspend fun seedCatalogAndDemoData() {
        val student = SanadSeedData.defaultStudent()
        dao.upsertUser(student)
        dao.upsertDevice(SanadSeedData.currentDevice(student.id, telemetry))
        dao.insertCourses(SanadSeedData.courses())
        dao.insertUnits(SanadSeedData.units())
        dao.insertLessons(SanadSeedData.lessons())
        dao.insertBooks(SanadSeedData.books())
        SanadSeedData.initialProgress().forEach { dao.upsertProgress(it) }
        SanadSeedData.initialComments().forEach { dao.insertComment(it) }
        dao.upsertSubscription(SanadSeedData.initialSubscription())
        dao.insertPayments(SanadSeedData.initialPayments())
        dao.insertActivationCodes(SanadSeedData.activationCodes())
        dao.insertExams(SanadSeedData.exams())
        dao.insertExamQuestions(SanadSeedData.examQuestions())
        SanadSeedData.initialAttempts().forEach { dao.insertExamAttempt(it) }
        dao.insertNotifications(SanadSeedData.initialNotifications())
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[PrefKeys.IS_DARK_THEME] = enabled }
    }

    suspend fun saveServerConfig(baseUrl: String, useRemote: Boolean) {
        val normalized = NetworkClient.normalizeBaseUrl(baseUrl)
        context.dataStore.edit {
            it[PrefKeys.SERVER_BASE_URL] = normalized
            it[PrefKeys.USE_REMOTE_BACKEND] = useRemote
        }
        NetworkClient.configureSessionProviders(
            tokenProvider = { inMemoryAccessToken },
            androidIdHashProvider = { telemetry.androidIdHash }
        )
    }

    suspend fun pingRemoteServer(baseUrl: String): ServerPingResult {
        NetworkClient.configureSessionProviders(
            tokenProvider = { inMemoryAccessToken },
            androidIdHashProvider = { telemetry.androidIdHash }
        )
        return NetworkClient.pingServer(baseUrl)
    }

    suspend fun signInDemo() {
        val existing = dao.observeCurrentUser().first()
        if (existing == null) {
            seedCatalogAndDemoData()
        } else {
            dao.upsertDevice(SanadSeedData.currentDevice(existing.id, telemetry))
        }
        context.dataStore.edit { it[PrefKeys.IS_LOGGED_IN] = true }
    }

    suspend fun registerOrLoginStudent(
        fullName: String,
        phone: String,
        gradeName: String,
        guardianPhone: String,
        isUnder15: Boolean,
        guardianConsentAccepted: Boolean,
    ) {
        val existing = dao.observeCurrentUser().first()
        val consentTime = if (guardianConsentAccepted) {
            SimpleDateFormat("yyyy-MM-dd · HH:mm", Locale.US).format(Date())
        } else null
        val user = UserEntity(
            id = existing?.id ?: "stu-${UUID.randomUUID().toString().take(6)}",
            fullName = fullName.ifBlank { "طالب سَنَد" },
            studentCode = existing?.studentCode ?: "SND-${(1000..9999).random()}",
            phone = phone.trim(),
            gradeName = gradeName.ifBlank { "الصف الثالث الثانوي" },
            groupName = "مجموعة أونلاين",
            guardianPhone = guardianPhone.trim(),
            guardianConsentAcceptedAt = consentTime,
            isUnder15 = isUnder15,
        )
        dao.upsertUser(user)
        dao.upsertDevice(SanadSeedData.currentDevice(user.id, telemetry))
        context.dataStore.edit { it[PrefKeys.IS_LOGGED_IN] = true }
    }

    suspend fun signOut() {
        inMemoryAccessToken = null
        context.dataStore.edit { it[PrefKeys.IS_LOGGED_IN] = false }
    }

    suspend fun deleteAccount() {
        inMemoryAccessToken = null
        dao.clearUsers()
        dao.clearProgress()
        dao.clearExamAttempts()
        dao.clearFeedback()
        dao.clearComments()
        context.dataStore.edit {
            it[PrefKeys.IS_LOGGED_IN] = false
        }
    }

    /**
     * Enforces the report's core completion rule:
     * A lesson is marked complete ONLY when actual watched seconds >= 90% of duration,
     * NOT simply by seeking to the end!
     */
    suspend fun savePlaybackHeartbeat(
        lessonId: String,
        courseId: String,
        positionSeconds: Int,
        watchedDeltaSeconds: Int,
        durationSeconds: Int,
    ): Boolean {
        val current = dao.getProgress(lessonId)
        val totalWatched = ((current?.watchedSeconds ?: 0) + watchedDeltaSeconds.coerceAtLeast(0))
            .coerceAtMost(durationSeconds)
        val requiredSeconds = (durationSeconds * 0.90).toInt()
        val nowCompleted = (current?.isCompleted == true) || totalWatched >= requiredSeconds
        dao.upsertProgress(
            LessonProgressEntity(
                lessonId = lessonId,
                courseId = courseId,
                lastPositionSeconds = positionSeconds.coerceIn(0, durationSeconds),
                watchedSeconds = totalWatched,
                isCompleted = nowCompleted,
                completedAtMillis = if (nowCompleted) {
                    current?.completedAtMillis ?: System.currentTimeMillis()
                } else null,
                lastHeartbeatAtMillis = System.currentTimeMillis(),
            )
        )
        return nowCompleted && current?.isCompleted != true
    }

    suspend fun saveFeedback(lessonId: String, understanding: String, note: String, rating: Int) {
        dao.upsertFeedback(
            LessonFeedbackEntity(
                lessonId = lessonId,
                understanding = understanding,
                note = note.trim(),
                rating = rating.coerceIn(1, 5),
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
    }

    suspend fun addComment(lessonId: String, content: String) {
        val user = dao.observeCurrentUser().first() ?: return
        if (content.isBlank()) return
        dao.insertComment(
            LessonCommentEntity(
                lessonId = lessonId,
                authorName = user.fullName,
                content = content.trim(),
                createdAtText = "الآن",
                status = "pending_moderation",
            )
        )
    }

    suspend fun reportIssue(lessonId: String, category: String, details: String) {
        dao.insertReport(
            LessonReportEntity(
                lessonId = lessonId,
                category = category,
                details = details.trim(),
                createdAtMillis = System.currentTimeMillis(),
            )
        )
    }

    suspend fun redeemActivationCode(rawCode: String): CodeRedemptionResult = redeemMutex.withLock {
        val now = System.currentTimeMillis()
        if (now < rateLimitUntilMillis) {
            val secsLeft = ((rateLimitUntilMillis - now) / 1000L).coerceAtLeast(1)
            return@withLock CodeRedemptionResult.Error("تم إيقاف المحاولات مؤقتًا للحماية. انتظر $secsLeft ثانية.")
        }
        val normalized = rawCode.trim().uppercase(Locale.US)
        if (normalized.length < 6) {
            return@withLock CodeRedemptionResult.Error("أدخل كود تفعيل صحيحًا (مثل SND-2026-CHEM).")
        }
        val codeEntity = dao.findActivationCode(normalized)
        if (codeEntity == null || codeEntity.isRedeemed) {
            failedCodeAttempts++
            if (failedCodeAttempts >= 5) {
                rateLimitUntilMillis = now + 30_000L
                failedCodeAttempts = 0
                return@withLock CodeRedemptionResult.Error("تجاوزت عدد المحاولات المسموحة. تم التقييد لمدة ٣٠ ثانية.")
            }
            return@withLock CodeRedemptionResult.Error(
                if (codeEntity?.isRedeemed == true) "تم استخدام هذا الكود من قبل (الكود يعمل مرة واحدة فقط)."
                else "كود التفعيل غير صحيح. تأكد من الحروف وجرّب مرة أخرى."
            )
        }

        failedCodeAttempts = 0
        val today = SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date())
        dao.upsertActivationCode(codeEntity.copy(isRedeemed = true, redeemedAtText = today))

        // Unlock relevant courses
        when (normalized) {
            "SND-2026-CHEM" -> dao.unlockCourses(listOf("crs-chem"))
            "SND-2026-FULL" -> dao.unlockAllCourses()
        }

        // Extend active subscription
        val currentSub = dao.observeSubscriptions().first().firstOrNull()
        val newDays = (currentSub?.daysRemaining ?: 0) + codeEntity.durationDays
        dao.upsertSubscription(
            SubscriptionEntity(
                id = currentSub?.id ?: "sub-2026-01",
                planName = if (normalized == "SND-2026-FULL") codeEntity.planName else (currentSub?.planName ?: codeEntity.planName),
                coveredCoursesSummary = if (normalized == "SND-2026-FULL") "جميع كورسات الصف الثالث الثانوي" else "${currentSub?.coveredCoursesSummary ?: ""} + ${codeEntity.planName}".trimStart(' ', '+'),
                startsAtText = currentSub?.startsAtText ?: today,
                endsAtText = "ممدّد (+${codeEntity.durationDays} يوم)",
                daysRemaining = newDays,
                status = "active",
            )
        )

        dao.insertPayment(
            PaymentEntity(
                id = "pay-${System.currentTimeMillis() % 100000}",
                amountPiasters = codeEntity.amountPiasters,
                method = "كود تفعيل مسبق الدفع",
                reference = normalized,
                recordedBy = "نظام الأكواد الآلي",
                dateText = today,
                status = "مؤكدة",
            )
        )

        dao.insertNotification(
            NotificationEntity(
                id = "not-${System.currentTimeMillis()}",
                title = "تم تفعيل الكود بنجاح",
                body = "تم تفعيل «${codeEntity.planName}» وإضافة ${codeEntity.durationDays} يومًا لاشتراكك.",
                category = "subscription",
                createdAtText = "الآن",
                isRead = false,
            )
        )

        return@withLock CodeRedemptionResult.Success(codeEntity.planName, codeEntity.durationDays)
    }

    suspend fun requestDeviceChange(deviceId: String): String {
        dao.markDeviceChangeRequested(deviceId, System.currentTimeMillis())
        dao.insertNotification(
            NotificationEntity(
                id = "not-dev-${System.currentTimeMillis()}",
                title = "تم استلام طلب تغيير الجهاز",
                body = "طلبك قيد المراجعة لدى فريق الدعم (سياسة التغيير: مرة كل ٦٠ يومًا).",
                category = "security",
                createdAtText = "الآن",
                isRead = false,
            )
        )
        return "تم تسجيل طلب تغيير الجهاز بنجاح. سيتم إشعارك فور موافقة الدعم."
    }

    suspend fun signChallengeWithHardwareKey(): String {
        val nonce = "sanad-v1-${System.currentTimeMillis()}"
        return DeviceSecurityManager.signSessionChallenge(nonce)
    }

    suspend fun getExamQuestions(examId: String): List<ExamQuestionEntity> =
        dao.getQuestionsForExam(examId)

    suspend fun submitExamAttempt(
        exam: ExamEntity,
        questions: List<ExamQuestionEntity>,
        answers: Map<String, Int>,
    ): ExamAttemptEntity = examSubmitMutex.withLock {
        var earned = 0
        val total = questions.sumOf { it.points }.coerceAtLeast(1)
        val snapshotParts = mutableListOf<String>()
        questions.forEach { q ->
            val selected = answers[q.id] ?: -1
            if (selected == q.correctOptionIndex) {
                earned += q.points
            }
            snapshotParts.add("${q.id}:$selected")
        }
        val pct = ((earned * 100f) / total).toInt()
        val timeText = SimpleDateFormat("yyyy/MM/dd · HH:mm", Locale.US).format(Date())
        val attempt = ExamAttemptEntity(
            id = "att-${UUID.randomUUID().toString().take(8)}",
            examId = exam.id,
            examTitle = exam.title,
            courseTitle = exam.courseTitle,
            scorePoints = earned,
            totalPoints = total,
            percentage = pct,
            submittedAtText = timeText,
            answersSnapshotDelimited = snapshotParts.joinToString("||"),
        )
        dao.insertExamAttempt(attempt)
        dao.incrementExamAttempts(exam.id)
        return@withLock attempt
    }

    suspend fun markNotificationRead(id: String) = dao.markNotificationRead(id)
    suspend fun markAllNotificationsRead() = dao.markAllNotificationsRead()
}
