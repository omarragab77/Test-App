package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.CardMembership
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.outlined.CardMembership
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.ui.graphics.vector.ImageVector

enum class BottomTab(
    val route: ManaraRoute,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME(
        route = ManaraRoute.Home,
        label = "الرئيسية",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    COURSES(
        route = ManaraRoute.Courses,
        label = "الكورسات",
        selectedIcon = Icons.AutoMirrored.Filled.MenuBook,
        unselectedIcon = Icons.AutoMirrored.Outlined.MenuBook,
        testTag = "nav_courses"
    ),
    EXAMS(
        route = ManaraRoute.Exams,
        label = "الامتحانات",
        selectedIcon = Icons.Filled.Quiz,
        unselectedIcon = Icons.Outlined.Quiz,
        testTag = "nav_exams"
    ),
    SUBSCRIPTION(
        route = ManaraRoute.Subscription,
        label = "الاشتراك",
        selectedIcon = Icons.Filled.CardMembership,
        unselectedIcon = Icons.Outlined.CardMembership,
        testTag = "nav_subscription"
    ),
    ACCOUNT(
        route = ManaraRoute.Account,
        label = "حسابي",
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person,
        testTag = "nav_account"
    ),
}

sealed interface ManaraRoute {
    // Primary tabs
    data object Home : ManaraRoute
    data object Courses : ManaraRoute
    data object Exams : ManaraRoute
    data object Subscription : ManaraRoute
    data object Account : ManaraRoute

    // Secondary screens
    data class CourseDetail(val courseId: String) : ManaraRoute
    data class VideoPlayer(val lessonId: String) : ManaraRoute
    data class BookReader(val bookId: String) : ManaraRoute
    data class ExamTaking(val examId: String) : ManaraRoute
    data class ExamResult(val attemptId: String) : ManaraRoute
    data object Notifications : ManaraRoute
    data object PrivacyPolicy : ManaraRoute
    data object Auth : ManaraRoute
}
