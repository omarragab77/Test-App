package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.security.DeviceSecurityManager
import com.example.ui.navigation.BottomTab
import com.example.ui.navigation.ManaraRoute
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BookReaderScreen
import com.example.ui.screens.CourseDetailScreen
import com.example.ui.screens.CoursesScreen
import com.example.ui.screens.ExamResultScreen
import com.example.ui.screens.ExamTakingScreen
import com.example.ui.screens.ExamsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.SubscriptionScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.theme.ManaraTheme
import com.example.ui.viewmodel.ManaraViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: ManaraViewModel by viewModels()
    private var recordingCallbackToken: Any? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Enforce FLAG_SECURE across all screens to block screenshots/recording per executive report
        DeviceSecurityManager.enableFlagSecure(this)
        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            ManaraTheme(darkTheme = uiState.isDarkTheme) {
                ManaraAppRoot(viewModel = viewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        recordingCallbackToken = DeviceSecurityManager.registerScreenRecordingListener(this) { recording ->
            viewModel.setScreenRecordingDetected(recording)
        }
    }

    override fun onStop() {
        DeviceSecurityManager.unregisterScreenRecordingListener(this, recordingCallbackToken)
        recordingCallbackToken = null
        super.onStop()
    }
}

@Composable
private fun ManaraAppRoot(viewModel: ManaraViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val backStack by viewModel.backStack.collectAsStateWithLifecycle()
    val activeExam by viewModel.activeExamSession.collectAsStateWithLifecycle()
    val reviewQuestions by viewModel.reviewQuestions.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeMessage()
    }

    if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val currentRoute = when {
        !uiState.isLoggedIn && backStack.lastOrNull() != ManaraRoute.PrivacyPolicy -> ManaraRoute.Auth
        else -> backStack.lastOrNull() ?: ManaraRoute.Home
    }

    val showChrome = currentRoute is ManaraRoute.Home ||
        currentRoute is ManaraRoute.Courses ||
        currentRoute is ManaraRoute.Exams ||
        currentRoute is ManaraRoute.Subscription ||
        currentRoute is ManaraRoute.Account

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showChrome && !isWide) {
                    NavigationBar {
                        BottomTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showChrome && isWide) {
                    NavigationRail {
                        BottomTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val route = currentRoute) {
                        ManaraRoute.Auth -> AuthScreen(
                            onDemoSignIn = { viewModel.signInDemo() },
                            onCompleteAuth = { name, phone, grade, guardian, under15, consent ->
                                viewModel.registerOrLogin(name, phone, grade, guardian, under15, consent)
                            },
                            onOpenPrivacyPolicy = { viewModel.navigateTo(ManaraRoute.PrivacyPolicy) }
                        )

                        ManaraRoute.Home -> HomeScreen(
                            uiState = uiState,
                            onOpenNotifications = { viewModel.navigateTo(ManaraRoute.Notifications) },
                            onOpenCourse = { viewModel.navigateTo(ManaraRoute.CourseDetail(it)) },
                            onResumeLesson = { viewModel.navigateTo(ManaraRoute.VideoPlayer(it)) },
                            onOpenCoursesTab = { viewModel.selectTab(ManaraRoute.Courses) },
                            onOpenSubscriptionTab = { viewModel.selectTab(ManaraRoute.Subscription) },
                            onOpenExamsTab = { viewModel.selectTab(ManaraRoute.Exams) },
                        )

                        ManaraRoute.Courses -> CoursesScreen(
                            uiState = uiState,
                            onOpenCourse = { viewModel.navigateTo(ManaraRoute.CourseDetail(it)) }
                        )

                        is ManaraRoute.CourseDetail -> CourseDetailScreen(
                            courseId = route.courseId,
                            uiState = uiState,
                            viewModel = viewModel,
                            onBack = { viewModel.navigateBack() },
                            onOpenLesson = { viewModel.navigateTo(ManaraRoute.VideoPlayer(it)) },
                            onOpenBook = { viewModel.navigateTo(ManaraRoute.BookReader(it)) },
                            onStartExam = { viewModel.startExam(it) },
                            onGoToSubscription = { viewModel.selectTab(ManaraRoute.Subscription) },
                        )

                        is ManaraRoute.VideoPlayer -> VideoPlayerScreen(
                            lessonId = route.lessonId,
                            uiState = uiState,
                            viewModel = viewModel,
                            onBack = { viewModel.navigateBack() },
                            onOpenBook = { viewModel.navigateTo(ManaraRoute.BookReader(it)) },
                        )

                        is ManaraRoute.BookReader -> BookReaderScreen(
                            bookId = route.bookId,
                            uiState = uiState,
                            onBack = { viewModel.navigateBack() },
                        )

                        ManaraRoute.Exams -> ExamsScreen(
                            uiState = uiState,
                            onStartExam = { viewModel.startExam(it) },
                            onOpenAttemptResult = { viewModel.navigateTo(ManaraRoute.ExamResult(it)) },
                        )

                        is ManaraRoute.ExamTaking -> {
                            val session = activeExam
                            if (session != null) {
                                ExamTakingScreen(
                                    session = session,
                                    onSelectAnswer = { qId, opt -> viewModel.selectExamAnswer(qId, opt) },
                                    onGoToQuestion = { viewModel.goToExamQuestion(it) },
                                    onSubmitExam = { viewModel.submitActiveExam() },
                                    onCancelExam = { viewModel.navigateBack() },
                                )
                            } else {
                                viewModel.navigateBack()
                            }
                        }

                        is ManaraRoute.ExamResult -> ExamResultScreen(
                            attemptId = route.attemptId,
                            uiState = uiState,
                            questions = reviewQuestions,
                            onLoadQuestions = { viewModel.loadQuestionsForReview(it) },
                            onBack = { viewModel.navigateBack() },
                        )

                        ManaraRoute.Subscription -> SubscriptionScreen(
                            uiState = uiState,
                            onRedeemCode = { code, cb -> viewModel.redeemCode(code, cb) }
                        )

                        ManaraRoute.Account -> AccountScreen(
                            uiState = uiState,
                            onToggleDarkTheme = { viewModel.setDarkTheme(it) },
                            onOpenNotifications = { viewModel.navigateTo(ManaraRoute.Notifications) },
                            onOpenPrivacyPolicy = { viewModel.navigateTo(ManaraRoute.PrivacyPolicy) },
                            onTestHardwareSignature = { viewModel.testHardwareKeySignature() },
                            onRequestDeviceChange = { viewModel.requestDeviceChange(it) },
                            onShowForceUpdatePreview = { viewModel.setForceUpdateDialogVisible(true) },
                            onSignOut = { viewModel.signOut() },
                            onDeleteAccount = { viewModel.deleteAccount() },
                        )

                        ManaraRoute.Notifications -> NotificationsScreen(
                            uiState = uiState,
                            onBack = { viewModel.navigateBack() },
                            onMarkRead = { viewModel.markNotificationRead(it) },
                            onMarkAllRead = { viewModel.markAllNotificationsRead() },
                        )

                        ManaraRoute.PrivacyPolicy -> PrivacyPolicyScreen(
                            onBack = { viewModel.navigateBack() }
                        )
                    }
                }
            }
        }
    }

    if (uiState.forceUpdateDialogVisible) {
        AlertDialog(
            onDismissRequest = { viewModel.setForceUpdateDialogVisible(false) },
            icon = { Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("تحديث التطبيق والأمان") },
            text = {
                Text("أنت تستخدم أحدث إصدار حاليًا (1.0). عند اكتشاف ثغرة أمنية حرجة، يعرض التطبيق نافذة تحديث إجباري لمنع تشغيل النسخ القديمة قبل التحديث من المتجر.")
            },
            confirmButton = {
                Button(onClick = { viewModel.setForceUpdateDialogVisible(false) }) {
                    Text("حسنًا")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.setForceUpdateDialogVisible(false) }) {
                    Text("إغلاق")
                }
            }
        )
    }
}
