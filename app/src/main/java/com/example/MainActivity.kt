// Copyright (c) 2026 SANAD | سَنَد Educational Platform. All rights reserved.
package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import com.example.ui.navigation.SanadRoute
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
import com.example.ui.theme.SanadTheme
import com.example.ui.viewmodel.SanadViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: SanadViewModel by viewModels()
    private var recordingCallbackToken: Any? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Enforce FLAG_SECURE across all screens to block screenshots/recording per executive report
        DeviceSecurityManager.enableFlagSecure(this)
        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            SanadTheme(darkTheme = uiState.isDarkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SanadAppRoot(viewModel = viewModel)
                }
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
private fun SanadAppRoot(viewModel: SanadViewModel) {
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

    BackHandler(enabled = backStack.size > 1) {
        viewModel.navigateBack()
    }

    if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val currentRoute = when {
        !uiState.isLoggedIn && backStack.lastOrNull() != SanadRoute.PrivacyPolicy -> SanadRoute.Auth
        else -> backStack.lastOrNull() ?: SanadRoute.Home
    }

    val showChrome = currentRoute is SanadRoute.Home ||
        currentRoute is SanadRoute.Courses ||
        currentRoute is SanadRoute.Exams ||
        currentRoute is SanadRoute.Subscription ||
        currentRoute is SanadRoute.Account

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showChrome && !isWide) {
                    Column {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                        ) {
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
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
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
                    AnimatedContent(
                        targetState = currentRoute,
                        transitionSpec = {
                            val isDetailPush = targetState !in BottomTab.entries.map { it.route }
                            if (isDetailPush) {
                                (fadeIn(tween(240)) + slideInHorizontally(tween(240)) { -it / 10 })
                                    .togetherWith(fadeOut(tween(160)))
                            } else {
                                fadeIn(tween(210)).togetherWith(fadeOut(tween(140)))
                            }
                        },
                        label = "sanad_route_transition"
                    ) { route ->
                    when (route) {
                        SanadRoute.Auth -> AuthScreen(
                            onDemoSignIn = { viewModel.signInDemo() },
                            onCompleteAuth = { name, phone, grade, guardian, under15, consent ->
                                viewModel.registerOrLogin(name, phone, grade, guardian, under15, consent)
                            },
                            onOpenPrivacyPolicy = { viewModel.navigateTo(SanadRoute.PrivacyPolicy) }
                        )

                        SanadRoute.Home -> HomeScreen(
                            uiState = uiState,
                            onOpenNotifications = { viewModel.navigateTo(SanadRoute.Notifications) },
                            onOpenCourse = { viewModel.navigateTo(SanadRoute.CourseDetail(it)) },
                            onResumeLesson = { viewModel.navigateTo(SanadRoute.VideoPlayer(it)) },
                            onOpenCoursesTab = { viewModel.selectTab(SanadRoute.Courses) },
                            onOpenSubscriptionTab = { viewModel.selectTab(SanadRoute.Subscription) },
                            onOpenExamsTab = { viewModel.selectTab(SanadRoute.Exams) },
                        )

                        SanadRoute.Courses -> CoursesScreen(
                            uiState = uiState,
                            onOpenCourse = { viewModel.navigateTo(SanadRoute.CourseDetail(it)) }
                        )

                        is SanadRoute.CourseDetail -> CourseDetailScreen(
                            courseId = route.courseId,
                            uiState = uiState,
                            viewModel = viewModel,
                            onBack = { viewModel.navigateBack() },
                            onOpenLesson = { viewModel.navigateTo(SanadRoute.VideoPlayer(it)) },
                            onOpenBook = { viewModel.navigateTo(SanadRoute.BookReader(it)) },
                            onStartExam = { viewModel.startExam(it) },
                            onGoToSubscription = { viewModel.selectTab(SanadRoute.Subscription) },
                        )

                        is SanadRoute.VideoPlayer -> VideoPlayerScreen(
                            lessonId = route.lessonId,
                            uiState = uiState,
                            viewModel = viewModel,
                            onBack = { viewModel.navigateBack() },
                            onOpenBook = { viewModel.navigateTo(SanadRoute.BookReader(it)) },
                        )

                        is SanadRoute.BookReader -> BookReaderScreen(
                            bookId = route.bookId,
                            uiState = uiState,
                            onBack = { viewModel.navigateBack() },
                        )

                        SanadRoute.Exams -> ExamsScreen(
                            uiState = uiState,
                            onStartExam = { viewModel.startExam(it) },
                            onOpenAttemptResult = { viewModel.navigateTo(SanadRoute.ExamResult(it)) },
                        )

                        is SanadRoute.ExamTaking -> {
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
                                LaunchedEffect(Unit) {
                                    viewModel.navigateBack()
                                }
                            }
                        }

                        is SanadRoute.ExamResult -> ExamResultScreen(
                            attemptId = route.attemptId,
                            uiState = uiState,
                            questions = reviewQuestions,
                            onLoadQuestions = { viewModel.loadQuestionsForReview(it) },
                            onBack = { viewModel.navigateBack() },
                        )

                        SanadRoute.Subscription -> SubscriptionScreen(
                            uiState = uiState,
                            onRedeemCode = { code, cb -> viewModel.redeemCode(code, cb) }
                        )

                        SanadRoute.Account -> AccountScreen(
                            uiState = uiState,
                            onToggleDarkTheme = { viewModel.setDarkTheme(it) },
                            onOpenNotifications = { viewModel.navigateTo(SanadRoute.Notifications) },
                            onOpenPrivacyPolicy = { viewModel.navigateTo(SanadRoute.PrivacyPolicy) },
                            onTestHardwareSignature = { viewModel.testHardwareKeySignature() },
                            onRequestDeviceChange = { viewModel.requestDeviceChange(it) },
                            onSaveServerConfig = { url, enabled -> viewModel.saveServerConfig(url, enabled) },
                            onPingServer = { url -> viewModel.pingServer(url) },
                            onShowForceUpdatePreview = { viewModel.setForceUpdateDialogVisible(true) },
                            onSignOut = { viewModel.signOut() },
                            onDeleteAccount = { viewModel.deleteAccount() },
                        )

                        SanadRoute.Notifications -> NotificationsScreen(
                            uiState = uiState,
                            onBack = { viewModel.navigateBack() },
                            onMarkRead = { viewModel.markNotificationRead(it) },
                            onMarkAllRead = { viewModel.markAllNotificationsRead() },
                        )

                        SanadRoute.PrivacyPolicy -> PrivacyPolicyScreen(
                            onBack = { viewModel.navigateBack() }
                        )
                    }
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
