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
    val route: SanadRoute,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME(
        route = SanadRoute.Home,
        label = "الرئيسية",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    COURSES(
        route = SanadRoute.Courses,
        label = "الكورسات",
        selectedIcon = Icons.AutoMirrored.Filled.MenuBook,
        unselectedIcon = Icons.AutoMirrored.Outlined.MenuBook,
        testTag = "nav_courses"
    ),
    EXAMS(
        route = SanadRoute.Exams,
        label = "الامتحانات",
        selectedIcon = Icons.Filled.Quiz,
        unselectedIcon = Icons.Outlined.Quiz,
        testTag = "nav_exams"
    ),
    SUBSCRIPTION(
        route = SanadRoute.Subscription,
        label = "الاشتراك",
        selectedIcon = Icons.Filled.CardMembership,
        unselectedIcon = Icons.Outlined.CardMembership,
        testTag = "nav_subscription"
    ),
    ACCOUNT(
        route = SanadRoute.Account,
        label = "حسابي",
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person,
        testTag = "nav_account"
    ),
}

sealed interface SanadRoute {
    // Primary tabs
    data object Home : SanadRoute
    data object Courses : SanadRoute
    data object Exams : SanadRoute
    data object Subscription : SanadRoute
    data object Account : SanadRoute

    // Secondary screens
    data class CourseDetail(val courseId: String) : SanadRoute
    data class VideoPlayer(val lessonId: String) : SanadRoute
    data class BookReader(val bookId: String) : SanadRoute
    data class ExamTaking(val examId: String) : SanadRoute
    data class ExamResult(val attemptId: String) : SanadRoute
    data object Notifications : SanadRoute
    data object PrivacyPolicy : SanadRoute
    data object Auth : SanadRoute
}
