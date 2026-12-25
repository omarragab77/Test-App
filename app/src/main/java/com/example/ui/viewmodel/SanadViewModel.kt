// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
package com.example.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.security.DeviceTelemetry
import com.example.data.local.ActivationCodeEntity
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
import com.example.data.local.NotificationEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.UnitEntity
import com.example.data.local.UserEntity
import com.example.data.repository.CodeRedemptionResult
import com.example.data.repository.SanadRepository
import com.example.ui.navigation.SanadRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ActiveExamSession(
    val exam: ExamEntity,
    val questions: List<ExamQuestionEntity>,
    val selectedAnswers: Map<String, Int> = emptyMap(),
    val currentQuestionIndex: Int = 0,
    val lastSavedAtMillis: Long? = null,
)

data class SanadUiState(
    val isLoading: Boolean = true,
    val isLoggedIn: Boolean = true,
    val isDarkTheme: Boolean = false,
    val currentUser: UserEntity? = null,
    val devices: List<DeviceEntity> = emptyList(),
    val telemetry: DeviceTelemetry? = null,
    val courses: List<CourseEntity> = emptyList(),
    val allLessons: List<LessonEntity> = emptyList(),
    val allBooks: List<BookEntity> = emptyList(),
    val progressMap: Map<String, LessonProgressEntity> = emptyMap(),
    val feedbackMap: Map<String, LessonFeedbackEntity> = emptyMap(),
    val subscription: SubscriptionEntity? = null,
    val payments: List<PaymentEntity> = emptyList(),
    val sampleCodes: List<ActivationCodeEntity> = emptyList(),
    val exams: List<ExamEntity> = emptyList(),
    val examAttempts: List<ExamAttemptEntity> = emptyList(),
    val notifications: List<NotificationEntity> = emptyList(),
    val isScreenRecordingDetected: Boolean = false,
    val activeStreamLessonId: String? = null,
    val challengeSignaturePreview: String? = null,
    val snackbarMessage: String? = null,
    val forceUpdateDialogVisible: Boolean = false,
    val serverBaseUrl: String = "https://api.sanad-edu.example/v1/",
    val useRemoteBackend: Boolean = false,
    val isPingingServer: Boolean = false,
    val serverPingMessage: String? = null,
    val serverReachable: Boolean? = null,
) {
    val unreadNotificationsCount: Int
        get() = notifications.count { !it.isRead }

    val overallProgressPercent: Int
        get() {
            if (allLessons.isEmpty()) return 0
            val completed = allLessons.count { progressMap[it.id]?.isCompleted == true }
            return ((completed * 100f) / allLessons.size).toInt()
        }

    fun courseProgressPercent(courseId: String): Int {
        val courseLessons = allLessons.filter { it.courseId == courseId }
        if (courseLessons.isEmpty()) return 0
        val completed = courseLessons.count { progressMap[it.id]?.isCompleted == true }
        return ((completed * 100f) / courseLessons.size).toInt()
    }

    val resumeLesson: LessonEntity?
        get() {
            val inProgress = progressMap.values
                .filter { !it.isCompleted && it.lastPositionSeconds > 0 }
                .maxByOrNull { it.lastHeartbeatAtMillis }
            if (inProgress != null) {
                return allLessons.find { it.id == inProgress.lessonId }
            }
            return allLessons.firstOrNull { progressMap[it.id]?.isCompleted != true }
                ?: allLessons.firstOrNull()
        }
}

class SanadViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SanadRepository(application.applicationContext)

    private val _backStack = MutableStateFlow<List<SanadRoute>>(listOf(SanadRoute.Home))
    val backStack: StateFlow<List<SanadRoute>> = _backStack.asStateFlow()

    private val _activeExamSession = MutableStateFlow<ActiveExamSession?>(null)
    val activeExamSession: StateFlow<ActiveExamSession?> = _activeExamSession.asStateFlow()

    private val _reviewQuestions = MutableStateFlow<List<ExamQuestionEntity>>(emptyList())
    val reviewQuestions: StateFlow<List<ExamQuestionEntity>> = _reviewQuestions.asStateFlow()

    private val _ephemeral = MutableStateFlow(EphemeralFlags())
    private val isSubmittingExam = java.util.concurrent.atomic.AtomicBoolean(false)

    private data class EphemeralFlags(
        val isLoading: Boolean = true,
        val isScreenRecording: Boolean = false,
        val activeStreamLessonId: String? = null,
        val signaturePreview: String? = null,
        val snackbarMessage: String? = null,
        val forceUpdateVisible: Boolean = false,
        val isPingingServer: Boolean = false,
        val serverPingMessage: String? = null,
        val serverReachable: Boolean? = null,
    )

    val uiState: StateFlow<SanadUiState> = combine(
        repository.isLoggedInFlow,
        repository.isDarkThemeFlow,
        repository.currentUser,
        repository.devices,
        repository.courses,
        repository.allLessons,
        repository.allBooks,
        repository.allProgress,
        repository.allFeedback,
        repository.subscriptions,
        repository.payments,
        repository.availableSampleCodes,
        repository.exams,
        repository.examAttempts,
        repository.notifications,
        repository.serverBaseUrlFlow,
        repository.useRemoteBackendFlow,
        _ephemeral,
    ) { values: Array<Any?> ->
        @Suppress("UNCHECKED_CAST")
        val loggedIn = values[0] as Boolean
        val dark = values[1] as Boolean
        val user = values[2] as UserEntity?
        @Suppress("UNCHECKED_CAST")
        val devices = values[3] as List<DeviceEntity>
        @Suppress("UNCHECKED_CAST")
        val courses = values[4] as List<CourseEntity>
        @Suppress("UNCHECKED_CAST")
        val lessons = values[5] as List<LessonEntity>
        @Suppress("UNCHECKED_CAST")
        val books = values[6] as List<BookEntity>
        @Suppress("UNCHECKED_CAST")
        val progressList = values[7] as List<LessonProgressEntity>
        @Suppress("UNCHECKED_CAST")
        val feedbackList = values[8] as List<LessonFeedbackEntity>
        @Suppress("UNCHECKED_CAST")
        val subs = values[9] as List<SubscriptionEntity>
        @Suppress("UNCHECKED_CAST")
        val payments = values[10] as List<PaymentEntity>
        @Suppress("UNCHECKED_CAST")
        val sampleCodes = values[11] as List<ActivationCodeEntity>
        @Suppress("UNCHECKED_CAST")
        val exams = values[12] as List<ExamEntity>
        @Suppress("UNCHECKED_CAST")
        val attempts = values[13] as List<ExamAttemptEntity>
        @Suppress("UNCHECKED_CAST")
        val notifications = values[14] as List<NotificationEntity>
        val serverUrl = values[15] as String
        val useRemote = values[16] as Boolean
        val flags = values[17] as EphemeralFlags

        SanadUiState(
            isLoading = flags.isLoading,
            isLoggedIn = loggedIn,
            isDarkTheme = dark,
            currentUser = user,
            devices = devices,
            telemetry = repository.telemetry,
            courses = courses,
            allLessons = lessons,
            allBooks = books,
            progressMap = progressList.associateBy { it.lessonId },
            feedbackMap = feedbackList.associateBy { it.lessonId },
            subscription = subs.firstOrNull(),
            payments = payments,
            sampleCodes = sampleCodes,
            exams = exams,
            examAttempts = attempts,
            notifications = notifications,
            isScreenRecordingDetected = flags.isScreenRecording,
            activeStreamLessonId = flags.activeStreamLessonId,
            challengeSignaturePreview = flags.signaturePreview,
            snackbarMessage = flags.snackbarMessage,
            forceUpdateDialogVisible = flags.forceUpdateVisible,
            serverBaseUrl = serverUrl,
            useRemoteBackend = useRemote,
            isPingingServer = flags.isPingingServer,
            serverPingMessage = flags.serverPingMessage,
            serverReachable = flags.serverReachable,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SanadUiState(isLoading = true)
    )

    init {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    repository.ensureSeeded()
                }
            } catch (e: Exception) {
                Log.e("SanadViewModel", "Failed during initial seed", e)
                _ephemeral.update {
                    it.copy(snackbarMessage = "حدث خطأ أثناء تهيئة البيانات المحلية")
                }
            } finally {
                _ephemeral.update { it.copy(isLoading = false) }
            }
        }
    }

    // Navigation
    fun navigateTo(route: SanadRoute) {
        _backStack.update { stack ->
            if (stack.lastOrNull() == route) stack else stack + route
        }
    }

    fun selectTab(route: SanadRoute) {
        _backStack.value = listOf(route)
    }

    fun navigateBack() {
        _backStack.update { stack ->
            if (stack.size > 1) stack.dropLast(1) else listOf(SanadRoute.Home)
        }
    }

    // Queries
    fun observeUnits(courseId: String): Flow<List<UnitEntity>> = repository.observeUnits(courseId)
    fun observeLessons(courseId: String): Flow<List<LessonEntity>> = repository.observeLessons(courseId)
    fun observeComments(lessonId: String): Flow<List<LessonCommentEntity>> = repository.observeComments(lessonId)

    // System flags
    fun setScreenRecordingDetected(detected: Boolean) {
        _ephemeral.update { it.copy(isScreenRecording = detected) }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { repository.setDarkTheme(enabled) }
    }

    fun showMessage(msg: String) {
        _ephemeral.update { it.copy(snackbarMessage = msg) }
    }

    fun consumeMessage() {
        _ephemeral.update { it.copy(snackbarMessage = null) }
    }

    fun setForceUpdateDialogVisible(visible: Boolean) {
        _ephemeral.update { it.copy(forceUpdateVisible = visible) }
    }

    fun saveServerConfig(baseUrl: String, useRemote: Boolean) {
        viewModelScope.launch {
            repository.saveServerConfig(baseUrl, useRemote)
            showMessage(
                if (useRemote) "تم حفظ رابط الخادم وتفعيل وضع الاتصال الخارجي"
                else "تم حفظ الرابط والبقاء على الوضع المحلي التجريبي"
            )
        }
    }

    fun pingServer(baseUrl: String) {
        viewModelScope.launch {
            _ephemeral.update {
                it.copy(isPingingServer = true, serverPingMessage = "جارٍ فحص الاتصال بـ /v1/app/version-check …", serverReachable = null)
            }
            val result = repository.pingRemoteServer(baseUrl)
            _ephemeral.update {
                it.copy(
                    isPingingServer = false,
                    serverPingMessage = result.message,
                    serverReachable = result.reachable,
                    forceUpdateVisible = result.forceUpdateRequired,
                )
            }
        }
    }

    // Auth
    fun signInDemo() {
        viewModelScope.launch {
            repository.signInDemo()
            _backStack.value = listOf(SanadRoute.Home)
            showMessage("مرحبًا بك في منصة سَنَد | SANAD")
        }
    }

    fun registerOrLogin(
        fullName: String,
        phone: String,
        gradeName: String,
        guardianPhone: String,
        isUnder15: Boolean,
        guardianConsentAccepted: Boolean,
    ) {
        viewModelScope.launch {
            repository.registerOrLoginStudent(
                fullName = fullName,
                phone = phone,
                gradeName = gradeName,
                guardianPhone = guardianPhone,
                isUnder15 = isUnder15,
                guardianConsentAccepted = guardianConsentAccepted,
            )
            _backStack.value = listOf(SanadRoute.Home)
            showMessage("تم تفعيل جلستك وربط مفتاح الجهاز بنجاح")
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOut()
            _backStack.value = listOf(SanadRoute.Auth)
        }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            repository.deleteAccount()
            _backStack.value = listOf(SanadRoute.Auth)
            showMessage("تم حذف الحساب وجميع السجلات المحلية نهائيًا")
        }
    }

    // Playback & Single-Stream Lock
    fun acquireStreamLock(lessonId: String) {
        _ephemeral.update { it.copy(activeStreamLessonId = lessonId) }
    }

    fun releaseStreamLock(lessonId: String) {
        _ephemeral.update {
            if (it.activeStreamLessonId == lessonId) it.copy(activeStreamLessonId = null) else it
        }
    }

    fun recordPlaybackHeartbeat(
        lesson: LessonEntity,
        positionSeconds: Int,
        watchedDeltaSeconds: Int,
    ) {
        viewModelScope.launch {
            val newlyCompleted = repository.savePlaybackHeartbeat(
                lessonId = lesson.id,
                courseId = lesson.courseId,
                positionSeconds = positionSeconds,
                watchedDeltaSeconds = watchedDeltaSeconds,
                durationSeconds = lesson.durationSeconds,
            )
            if (newlyCompleted) {
                showMessage("أحسنت! تم إكمال الدرس بعد مشاهدة 90% من مدته فعليًا")
            }
        }
    }

    // Feedback, Comments, Reports
    fun saveLessonFeedback(lessonId: String, understanding: String, note: String, rating: Int) {
        viewModelScope.launch {
            repository.saveFeedback(lessonId, understanding, note, rating)
            showMessage("تم حفظ تقييمك ومدى فهمك للدرس")
        }
    }

    fun postComment(lessonId: String, text: String) {
        viewModelScope.launch {
            repository.addComment(lessonId, text)
            showMessage("تم إرسال تعليقك وسيظهر للجميع بعد المراجعة")
        }
    }

    fun reportLessonIssue(lessonId: String, category: String, details: String) {
        viewModelScope.launch {
            repository.reportIssue(lessonId, category, details)
            showMessage("تم استلام البلاغ وسيراجعه فريق الدعم الفني")
        }
    }

    // Subscription & Prepaid Codes
    fun redeemCode(code: String, onResult: (CodeRedemptionResult) -> Unit) {
        viewModelScope.launch {
            val result = repository.redeemActivationCode(code)
            onResult(result)
            if (result is CodeRedemptionResult.Success) {
                showMessage("تم تفعيل ${result.planName} (+${result.daysAdded} يومًا)")
            }
        }
    }

    // Device Security
    fun requestDeviceChange(deviceId: String) {
        viewModelScope.launch {
            val msg = repository.requestDeviceChange(deviceId)
            showMessage(msg)
        }
    }

    fun testHardwareKeySignature() {
        viewModelScope.launch {
            val sig = repository.signChallengeWithHardwareKey()
            _ephemeral.update { it.copy(signaturePreview = sig) }
            showMessage("تم توقيع تحدي الجلسة بمفتاح Android Keystore")
        }
    }

    // Exams
    fun startExam(exam: ExamEntity) {
        viewModelScope.launch {
            val questions = repository.getExamQuestions(exam.id)
            if (questions.isNotEmpty()) {
                _activeExamSession.value = ActiveExamSession(
                    exam = exam,
                    questions = questions,
                )
                navigateTo(SanadRoute.ExamTaking(exam.id))
            } else {
                showMessage("لا توجد أسئلة متاحة لهذا الاختبار حاليًا")
            }
        }
    }

    fun selectExamAnswer(questionId: String, optionIndex: Int) {
        _activeExamSession.update { session ->
            session?.copy(
                selectedAnswers = session.selectedAnswers + (questionId to optionIndex),
                lastSavedAtMillis = System.currentTimeMillis(),
            )
        }
    }

    fun goToExamQuestion(index: Int) {
        _activeExamSession.update { session ->
            if (session == null) null
            else session.copy(currentQuestionIndex = index.coerceIn(0, session.questions.lastIndex))
        }
    }

    fun submitActiveExam() {
        val session = _activeExamSession.value ?: return
        if (!isSubmittingExam.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                val attempt = repository.submitExamAttempt(
                    exam = session.exam,
                    questions = session.questions,
                    answers = session.selectedAnswers,
                )
                _reviewQuestions.value = session.questions
                _activeExamSession.value = null
                _backStack.update { stack ->
                    stack.dropLast(1) + SanadRoute.ExamResult(attempt.id)
                }
            } finally {
                isSubmittingExam.set(false)
            }
        }
    }

    fun loadQuestionsForReview(examId: String) {
        viewModelScope.launch {
            _reviewQuestions.value = repository.getExamQuestions(examId)
        }
    }

    // Notifications
    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            repository.markAllNotificationsRead()
            showMessage("تم تحديد كل الإشعارات كمقروءة")
        }
    }
}
