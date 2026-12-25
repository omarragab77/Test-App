package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.FormatDuration
import com.example.ui.components.ManaraTopBar
import com.example.ui.theme.Amber600
import com.example.ui.theme.Emerald600
import com.example.ui.viewmodel.ActiveExamSession
import kotlinx.coroutines.delay

@Composable
fun ExamTakingScreen(
    session: ActiveExamSession,
    onSelectAnswer: (questionId: String, optionIndex: Int) -> Unit,
    onGoToQuestion: (Int) -> Unit,
    onSubmitExam: () -> Unit,
    onCancelExam: () -> Unit,
) {
    var secondsRemaining by remember(session.exam.id) {
        mutableIntStateOf(session.exam.durationMinutes * 60)
    }
    var showSubmitDialog by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }

    BackHandler { showExitDialog = true }

    LaunchedEffect(session.exam.id) {
        while (secondsRemaining > 0) {
            delay(1000L)
            secondsRemaining--
        }
        onSubmitExam()
    }

    val currentQ = session.questions.getOrNull(session.currentQuestionIndex) ?: return
    val options = remember(currentQ.id) { currentQ.optionsDelimited.split("||") }
    val selectedOption = session.selectedAnswers[currentQ.id]

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            ManaraTopBar(
                title = session.exam.title,
                subtitle = "الإجابات الصحيحة مخفية حتى التسليم",
                onBack = { showExitDialog = true },
                actions = {
                    Surface(
                        color = if (secondsRemaining < 120) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Filled.Timer,
                                contentDescription = "الوقت المتبقي",
                                modifier = Modifier.size(16.dp),
                                tint = if (secondsRemaining < 120) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = FormatDuration(secondsRemaining),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (secondsRemaining < 120) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            )

            // Auto-save indicator
            Surface(
                color = Emerald600.copy(alpha = 0.1f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.CloudDone, contentDescription = null, tint = Emerald600, modifier = Modifier.size(16.dp))
                    Text(
                        text = if (session.lastSavedAtMillis != null) "تم الحفظ التلقائي لإجاباتك (${session.selectedAnswers.size}/${session.questions.size})"
                        else "الحفظ التلقائي مفعّل — انقطاع الإنترنت لن يضيّع إجاباتك",
                        style = MaterialTheme.typography.labelSmall,
                        color = Emerald600
                    )
                }
            }

            // Question navigator pills
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(session.questions) { idx, q ->
                    val isCurrent = idx == session.currentQuestionIndex
                    val isAnswered = session.selectedAnswers.containsKey(q.id)
                    Surface(
                        shape = CircleShape,
                        color = when {
                            isCurrent -> MaterialTheme.colorScheme.primary
                            isAnswered -> Emerald600.copy(alpha = 0.2f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { onGoToQuestion(idx) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = when {
                                    isCurrent -> MaterialTheme.colorScheme.onPrimary
                                    isAnswered -> Emerald600
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "سؤال ${session.currentQuestionIndex + 1} من ${session.questions.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "${currentQ.points} درجات",
                                style = MaterialTheme.typography.labelMedium,
                                color = Amber600
                            )
                        }
                        Text(
                            text = currentQ.prompt,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                options.forEachIndexed { optIdx, text ->
                    val isSelected = selectedOption == optIdx
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onSelectAnswer(currentQ.id, optIdx) }
                            .testTag("exam_option_$optIdx"),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { onSelectAnswer(currentQ.id, optIdx) }
                            )
                            Text(text = text, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Bottom Navigation / Submit
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onGoToQuestion(session.currentQuestionIndex - 1) },
                    enabled = session.currentQuestionIndex > 0,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("السابق")
                }
                if (session.currentQuestionIndex < session.questions.lastIndex) {
                    Button(
                        onClick = { onGoToQuestion(session.currentQuestionIndex + 1) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("التالي")
                    }
                } else {
                    Button(
                        onClick = { showSubmitDialog = true },
                        modifier = Modifier.weight(1f).testTag("submit_exam_button")
                    ) {
                        Text("تسليم الإجابات")
                    }
                }
            }
        }
    }

    if (showSubmitDialog) {
        val unanswered = session.questions.size - session.selectedAnswers.size
        AlertDialog(
            onDismissRequest = { showSubmitDialog = false },
            title = { Text("تأكيد تسليم الامتحان") },
            text = {
                Text(
                    if (unanswered > 0) "لديك $unanswered سؤال لم تتم الإجابة عنه. هل تريد التسليم الآن؟"
                    else "أجبت على جميع الأسئلة. هل أنت مستعد لتسليم الامتحان وعرض النتيجة؟"
                )
            },
            confirmButton = {
                Button(onClick = {
                    showSubmitDialog = false
                    onSubmitExam()
                }) {
                    Text("تسليم الآن")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitDialog = false }) { Text("مراجعة") }
            }
        )
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("الخروج من الامتحان؟") },
            text = { Text("سيتم إلغاء المحاولة الحالية إذا خرجت قبل التسليم.") },
            confirmButton = {
                Button(onClick = {
                    showExitDialog = false
                    onCancelExam()
                }) { Text("خروج") }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) { Text("متابعة الحل") }
            }
        )
    }
}
