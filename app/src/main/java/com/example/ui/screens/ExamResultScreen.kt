package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.local.ExamQuestionEntity
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.ManaraTopBar
import com.example.ui.theme.Crimson600
import com.example.ui.theme.Emerald600
import com.example.ui.viewmodel.ManaraUiState

@Composable
fun ExamResultScreen(
    attemptId: String,
    uiState: ManaraUiState,
    questions: List<ExamQuestionEntity>,
    onLoadQuestions: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val attempt = uiState.examAttempts.find { it.id == attemptId } ?: return
    LaunchedEffect(attempt.examId) {
        if (questions.none { it.examId == attempt.examId }) {
            onLoadQuestions(attempt.examId)
        }
    }

    val snapshotAnswers = remember(attempt.answersSnapshotDelimited) {
        attempt.answersSnapshotDelimited.split("||")
            .mapNotNull { part ->
                val kv = part.split(":")
                if (kv.size == 2) kv[0] to (kv[1].toIntOrNull() ?: -1) else null
            }.toMap()
    }
    val relevantQuestions = questions.filter { it.examId == attempt.examId }
    val passed = attempt.percentage >= 50

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            ManaraTopBar(
                title = "نتيجة الامتحان",
                subtitle = attempt.examTitle,
                onBack = onBack,
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressRing(
                                percent = attempt.percentage,
                                size = 96.dp,
                                strokeWidth = 9.dp,
                                progressColor = if (passed) Emerald600 else Crimson600,
                            )
                            Text(
                                text = if (passed) "ممتاز! اجتزت الاختبار" else "حاول مرة أخرى لمراجعة النقاط",
                                style = MaterialTheme.typography.headlineSmall,
                                color = if (passed) Emerald600 else Crimson600
                            )
                            Text(
                                text = "الدرجة: ${attempt.scorePoints} من ${attempt.totalPoints} · ${attempt.submittedAtText}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "محفوظة بنسخة ثابتة من الأسئلة وقت الحل.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    Text("مراجعة الإجابات والشرح", style = MaterialTheme.typography.titleMedium)
                }

                itemsIndexed(relevantQuestions) { idx, q ->
                    val options = q.optionsDelimited.split("||")
                    val chosen = snapshotAnswers[q.id] ?: -1
                    val isCorrect = chosen == q.correctOptionIndex
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isCorrect) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                                    contentDescription = null,
                                    tint = if (isCorrect) Emerald600 else Crimson600,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text("سؤال ${idx + 1}", style = MaterialTheme.typography.labelLarge)
                            }
                            Text(q.prompt, style = MaterialTheme.typography.titleSmall)
                            Surface(
                                color = (if (isCorrect) Emerald600 else Crimson600).copy(alpha = 0.1f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "إجابتك: ${options.getOrElse(chosen) { "لم تُجب" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isCorrect) Emerald600 else Crimson600,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            if (!isCorrect) {
                                Surface(
                                    color = Emerald600.copy(alpha = 0.1f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "الإجابة الصحيحة: ${options.getOrElse(q.correctOptionIndex) { "" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Emerald600,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            Text(
                                text = "الشرح: ${q.explanation}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                        Text("العودة إلى قائمة الامتحانات")
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}
