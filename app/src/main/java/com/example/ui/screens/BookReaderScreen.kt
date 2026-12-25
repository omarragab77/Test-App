package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.DynamicWatermarkOverlay
import com.example.ui.components.SanadTopBar
import com.example.ui.components.SecurityPillBadge
import com.example.ui.theme.Emerald600
import com.example.ui.viewmodel.SanadUiState

@Composable
fun BookReaderScreen(
    bookId: String,
    uiState: SanadUiState,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val book = uiState.allBooks.find { it.id == bookId } ?: return
    val pages = remember(book.contentPagesDelimited) {
        book.contentPagesDelimited.split("||PAGE||").filter { it.isNotBlank() }
    }
    var currentPage by remember { mutableIntStateOf(0) }
    var fontScale by remember { mutableFloatStateOf(16f) }
    val user = uiState.currentUser

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            SanadTopBar(
                title = book.title,
                subtitle = "${book.author} · قراءة محمية دون مشاركة أو طباعة",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { fontScale = (fontScale - 1.5f).coerceAtLeast(13f) }) {
                        Icon(Icons.Filled.ZoomOut, contentDescription = "تصغير الخط")
                    }
                    IconButton(onClick = { fontScale = (fontScale + 1.5f).coerceAtMost(24f) }) {
                        Icon(Icons.Filled.ZoomIn, contentDescription = "تكبير الخط")
                    }
                }
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SecurityPillBadge(
                            text = if (uiState.telemetry?.isFlagSecureActive == true) {
                                "FLAG_SECURE مفعل · لا يُسمح بالنسخ أو الطباعة"
                            } else {
                                "وضع المعاينة · النسخ والطباعة معطّلان داخل القارئ"
                            },
                            tint = Emerald600
                        )
                        Text(
                            text = pages.getOrElse(currentPage) { "" },
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = fontScale.sp,
                                lineHeight = (fontScale * 1.65f).sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }

                // Permanent watermark overlay over document reader
                DynamicWatermarkOverlay(
                    studentName = user?.fullName ?: "طالب",
                    studentCode = user?.studentCode ?: "SND",
                    phoneLast4 = user?.phone?.takeLast(4) ?: "0000",
                    horizontalBias = if (currentPage % 2 == 0) 0.45f else -0.45f,
                    verticalBias = if (currentPage % 2 == 0) 0.2f else -0.25f,
                    secondaryCode = "سَنَد · ${user?.studentCode ?: ""}",
                    lightOnDark = false,
                )
            }

            // Bottom page switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                OutlinedButton(
                    onClick = { if (currentPage > 0) currentPage-- },
                    enabled = currentPage > 0,
                    modifier = Modifier.testTag("reader_prev_page")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    Text("السابق")
                }
                Text(
                    text = "صفحة ${currentPage + 1} من ${pages.size}",
                    style = MaterialTheme.typography.titleSmall,
                )
                Button(
                    onClick = { if (currentPage < pages.lastIndex) currentPage++ },
                    enabled = currentPage < pages.lastIndex,
                    modifier = Modifier.testTag("reader_next_page")
                ) {
                    Text("التالي")
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                }
            }
        }
    }
}
