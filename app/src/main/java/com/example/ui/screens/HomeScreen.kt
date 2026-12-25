package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CourseEntity
import com.example.data.local.ExamEntity
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.EditorialCard
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.SubjectArtworkBanner
import com.example.ui.components.bounceClick
import com.example.ui.components.formatDurationMinutesLabel
import com.example.ui.theme.Amber500
import com.example.ui.theme.Amber600
import com.example.ui.theme.Emerald600
import com.example.ui.theme.NileNavy800
import com.example.ui.viewmodel.SanadUiState

@Composable
fun HomeScreen(
    uiState: SanadUiState,
    onOpenNotifications: () -> Unit,
    onOpenCourse: (String) -> Unit,
    onResumeLesson: (String) -> Unit,
    onOpenCoursesTab: () -> Unit,
    onOpenSubscriptionTab: () -> Unit,
    onOpenExamsTab: () -> Unit,
) {
    val student = uiState.currentUser
    val resumeLesson = uiState.resumeLesson
    val resumeCourse = resumeLesson?.let { l -> uiState.courses.find { it.id == l.courseId } }
    val resumeProgress = resumeLesson?.let { uiState.progressMap[it.id] }
    val completedCount = uiState.allLessons.count { uiState.progressMap[it.id]?.isCompleted == true }
    val availableExamsCount = uiState.exams.count { it.attemptsUsed < it.attemptsAllowed }
    val nextExam: ExamEntity? = uiState.exams.firstOrNull { it.attemptsUsed < it.attemptsAllowed }
    val firstName = student?.fullName?.substringBefore(" ") ?: "طالبنا العزيز"

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Warm Editorial Greeting Header
            item {
                StaggeredEntrance(index = 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Image(
                                painter = painterResource(R.drawable.sanad_logo_mark),
                                contentDescription = "شعار سَنَد | SANAD",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().padding(6.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "أهلًا، $firstName",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${student?.gradeName ?: "الصف الثالث الثانوي"} · خطوة يومية نحو القمة",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            IconButton(
                                onClick = onOpenNotifications,
                                modifier = Modifier.testTag("home_notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (uiState.unreadNotificationsCount > 0) {
                                            Badge(containerColor = Amber500, contentColor = NileNavy800) {
                                                Text(
                                                    text = "${uiState.unreadNotificationsCount}",
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Notifications,
                                        contentDescription = stringResource(R.string.cd_notifications),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Resume Last Lesson — Editorial Illustrated Hero Card
            if (resumeLesson != null && resumeCourse != null) {
                item {
                    StaggeredEntrance(index = 1) {
                        val watchedPct = ((resumeProgress?.watchedSeconds ?: 0) * 100 /
                            resumeLesson.durationSeconds.coerceAtLeast(1)).coerceIn(0, 100)
                        SubjectArtworkBanner(
                            artworkKey = resumeCourse.artworkKey,
                            scrimStrength = 0.85f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(26.dp))
                                .bounceClick(targetScale = 0.98f) { onResumeLesson(resumeLesson.id) }
                                .testTag("home_resume_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Amber500)
                                    )
                                    Text(
                                        text = "استكمل درسك · ${resumeCourse.subject}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFFFDE68A),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Text(
                                    text = resumeLesson.title,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth(0.78f)
                                )
                                Text(
                                    text = "${resumeCourse.teacherName} · ${formatDurationMinutesLabel(resumeLesson.durationSeconds)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.86f),
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                LinearProgressIndicator(
                                    progress = { watchedPct / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = Amber500,
                                    trackColor = Color.White.copy(alpha = 0.24f),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "أتممت $watchedPct% من الدرس",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.9f),
                                    )
                                    Button(
                                        onClick = { onResumeLesson(resumeLesson.id) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = NileNavy800,
                                        ),
                                        shape = RoundedCornerShape(50),
                                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 9.dp),
                                        modifier = Modifier.testTag("home_resume_button")
                                    ) {
                                        Icon(
                                            Icons.Filled.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "متابعة",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quiet, Refined Subscription Reminder Strip
            uiState.subscription?.let { sub ->
                if (sub.daysRemaining <= 15) {
                    item {
                        StaggeredEntrance(index = 2) {
                            EditorialCard(
                                cornerRadius = 18.dp,
                                containerColor = Amber500.copy(alpha = 0.10f),
                                borderColor = Amber500.copy(alpha = 0.30f),
                                onClick = onOpenSubscriptionTab,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_sub_warning_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Amber500.copy(alpha = 0.20f),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.EventAvailable,
                                                contentDescription = null,
                                                tint = Amber600,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "يتبقى ${sub.daysRemaining} يومًا في باقتك الحالية",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "جدّد في أي وقت عبر كود التفعيل",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = "تجديد",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Amber600,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Editorial Stats Trio
            item {
                StaggeredEntrance(index = 3) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EditorialCard(modifier = Modifier.weight(1f), cornerRadius = 20.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CircularProgressRing(
                                    percent = uiState.overallProgressPercent,
                                    size = 50.dp,
                                    strokeWidth = 5.dp,
                                )
                                Text(
                                    "إنجازك",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        EditorialCard(modifier = Modifier.weight(1f), cornerRadius = 20.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Emerald600.copy(alpha = 0.12f),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = Emerald600,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "$completedCount / ${uiState.allLessons.size}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "دروس مكتملة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        EditorialCard(
                            modifier = Modifier.weight(1f),
                            cornerRadius = 20.dp,
                            onClick = onOpenExamsTab
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.Quiz,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "$availableExamsCount",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "امتحانات",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Courses Carousel Header
            item {
                StaggeredEntrance(index = 4) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 4.dp, height = 18.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Emerald600)
                            )
                            Text(
                                text = "موادك الدراسية",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        TextButton(onClick = onOpenCoursesTab) {
                            Text("عرض الكل", fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Horizontal Courses Carousel with bespoke editorial covers
            item {
                StaggeredEntrance(index = 5) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(uiState.courses, key = { it.id }) { course ->
                            HomeCourseCard(
                                course = course,
                                progressPercent = uiState.courseProgressPercent(course.id),
                                onClick = { onOpenCourse(course.id) }
                            )
                        }
                    }
                }
            }

            // Upcoming Exam Card
            if (nextExam != null) {
                item {
                    StaggeredEntrance(index = 5) {
                        EditorialCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_next_exam_card"),
                            cornerRadius = 22.dp,
                            onClick = onOpenExamsTab
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(54.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.Quiz,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "اختبار قادم متاح",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Emerald600,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = nextExam.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Schedule,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${nextExam.durationMinutes} دقيقة · ${nextExam.totalPoints} درجة",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun HomeCourseCard(
    course: CourseEntity,
    progressPercent: Int,
    onClick: () -> Unit,
) {
    EditorialCard(
        modifier = Modifier
            .width(244.dp)
            .testTag("home_course_${course.id}"),
        cornerRadius = 22.dp,
        onClick = onClick
    ) {
        Column {
            SubjectArtworkBanner(
                artworkKey = course.artworkKey,
                scrimStrength = 0.65f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(114.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                    Surface(
                        color = if (course.isUnlocked) Emerald600.copy(alpha = 0.90f)
                        else Color.Black.copy(alpha = 0.52f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.align(Alignment.TopStart)
                    ) {
                        Text(
                            text = if (course.isUnlocked) "مفتوح" else "معاينة",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = course.subject,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.BottomStart)
                    )
                }
            }
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    text = course.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = course.teacherName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                LinearProgressIndicator(
                    progress = { progressPercent / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50)),
                    color = Emerald600,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${course.lessonCount} دروس",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "$progressPercent%",
                        style = MaterialTheme.typography.labelSmall,
                        color = Emerald600,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
