package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ExamEntity
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.SanadTopBar
import com.example.ui.components.SecurityPillBadge
import com.example.ui.components.SubjectArtworkBanner
import com.example.ui.components.formatDurationMinutesLabel
import com.example.ui.theme.Amber600
import com.example.ui.theme.Emerald600
import com.example.ui.viewmodel.SanadUiState
import com.example.ui.viewmodel.SanadViewModel

@Composable
fun CourseDetailScreen(
    courseId: String,
    uiState: SanadUiState,
    viewModel: SanadViewModel,
    onBack: () -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenBook: (String) -> Unit,
    onStartExam: (ExamEntity) -> Unit,
    onGoToSubscription: () -> Unit,
) {
    BackHandler { onBack() }

    val course = uiState.courses.find { it.id == courseId } ?: return
    val units by viewModel.observeUnits(courseId).collectAsStateWithLifecycle(initialValue = emptyList())
    val lessons by viewModel.observeLessons(courseId).collectAsStateWithLifecycle(initialValue = emptyList())
    val books = uiState.allBooks.filter { it.courseId == courseId }
    val exams = uiState.exams.filter { it.courseId == courseId }
    val progressPct = uiState.courseProgressPercent(courseId)
    val expandedUnits = remember { mutableStateMapOf<String, Boolean>() }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            SanadTopBar(
                title = course.subject,
                subtitle = course.teacherName,
                onBack = onBack,
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Hero Summary Card
                item {
                    SubjectArtworkBanner(
                        artworkKey = course.artworkKey,
                        scrimStrength = 0.85f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SecurityPillBadge(
                                    text = if (course.isUnlocked) "اشتراك نشط" else "معاينة مجانية متاحة",
                                    tint = if (course.isUnlocked) Color(0xFFCCFBF1) else Color(0xFFFDE68A)
                                )
                                Text(
                                    text = course.title,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = course.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                            CircularProgressRing(
                                percent = progressPct,
                                size = 66.dp,
                                strokeWidth = 6.dp,
                                trackColor = Color.White.copy(alpha = 0.25f),
                                progressColor = Color(0xFFFBBF24),
                                textColor = Color.White,
                            )
                        }
                    }
                }

                if (!course.isUnlocked) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onGoToSubscription() },
                            color = Amber600.copy(alpha = 0.12f)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = Amber600)
                                Text(
                                    text = "يمكنك تجربة الدرس المجاني الآن، أو تفعيل الكورس باستخدام كود مسبق الدفع.",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Expandable Units and Lessons
                items(units, key = { it.id }) { unit ->
                    val isExpanded = expandedUnits[unit.id] ?: true
                    val unitLessons = lessons.filter { it.unitId == unit.id }
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expandedUnits[unit.id] = !isExpanded }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = unit.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "${unitLessons.size} دروس",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = "توسيع أو طي الوحدة"
                                )
                            }
                            AnimatedVisibility(visible = isExpanded) {
                                Column(
                                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    unitLessons.forEach { lesson ->
                                        val canAccess = course.isUnlocked || lesson.isFreePreview
                                        val prog = uiState.progressMap[lesson.id]
                                        val done = prog?.isCompleted == true
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable {
                                                    if (canAccess) onOpenLesson(lesson.id)
                                                    else viewModel.showMessage("هذا الدرس متاح للمشتركين. فعّل كود الكورس للمشاهدة.")
                                                }
                                                .testTag("lesson_row_${lesson.id}"),
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Surface(
                                                    modifier = Modifier.size(40.dp),
                                                    shape = CircleShape,
                                                    color = when {
                                                        done -> Emerald600.copy(alpha = 0.16f)
                                                        canAccess -> MaterialTheme.colorScheme.primaryContainer
                                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                                    }
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = when {
                                                                done -> Icons.Filled.CheckCircle
                                                                canAccess -> Icons.Filled.PlayArrow
                                                                else -> Icons.Filled.Lock
                                                            },
                                                            contentDescription = null,
                                                            tint = when {
                                                                done -> Emerald600
                                                                canAccess -> MaterialTheme.colorScheme.onPrimaryContainer
                                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                            },
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = lesson.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        Text(
                                                            text = formatDurationMinutesLabel(lesson.durationSeconds),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        if (lesson.isFreePreview && !course.isUnlocked) {
                                                            Text(
                                                                text = "معاينة مجانية",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.secondary,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        } else if (done) {
                                                            Text(
                                                                text = "مكتمل",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = Emerald600,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Linked Books / Summaries
                if (books.isNotEmpty()) {
                    item {
                        Text(
                            text = "الكتب والملخصات المحمية",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(books, key = { it.id }) { book ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (course.isUnlocked || book.lessonId == "les-phy-1") onOpenBook(book.id)
                                    else viewModel.showMessage("الكتاب متاح للمشتركين فقط")
                                }
                                .testTag("book_card_${book.id}"),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(book.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${book.pageCount} صفحات · قراءة داخل التطبيق فقط بعلامة مائية",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Linked Exams
                if (exams.isNotEmpty()) {
                    item {
                        Text(
                            text = "امتحانات الكورس",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(exams, key = { it.id }) { exam ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (exam.attemptsUsed < exam.attemptsAllowed) onStartExam(exam)
                                    else viewModel.showMessage("استنفدت عدد المحاولات المسموحة لهذا الاختبار.")
                                },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Quiz,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(exam.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${exam.durationMinutes} دقيقة · المحاولات: ${exam.attemptsUsed}/${exam.attemptsAllowed}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}
