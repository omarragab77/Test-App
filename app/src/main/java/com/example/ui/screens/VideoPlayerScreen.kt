package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.DynamicWatermarkOverlay
import com.example.ui.components.FormatDuration
import com.example.ui.components.ManaraTopBar
import com.example.ui.components.SecurityPillBadge
import com.example.ui.components.StarRatingRow
import com.example.ui.components.UnderstandingSelector
import com.example.ui.theme.Amber400
import com.example.ui.theme.Crimson600
import com.example.ui.theme.Emerald600
import com.example.ui.theme.NileNavy900
import com.example.ui.theme.Teal700
import com.example.ui.viewmodel.ManaraUiState
import com.example.ui.viewmodel.ManaraViewModel
import kotlinx.coroutines.delay
import kotlin.random.Random

@Composable
fun VideoPlayerScreen(
    lessonId: String,
    uiState: ManaraUiState,
    viewModel: ManaraViewModel,
    onBack: () -> Unit,
    onOpenBook: (String) -> Unit,
) {
    val lesson = uiState.allLessons.find { it.id == lessonId } ?: return
    val course = uiState.courses.find { it.id == lesson.courseId }
    val progress = uiState.progressMap[lessonId]
    val existingFeedback = uiState.feedbackMap[lessonId]
    val comments by viewModel.observeComments(lessonId).collectAsStateWithLifecycle(initialValue = emptyList())
    val linkedBook = uiState.allBooks.find { it.lessonId == lessonId } ?: uiState.allBooks.find { it.courseId == lesson.courseId }
    val user = uiState.currentUser

    var isPlaying by remember { mutableStateOf(true) }
    var isFullscreen by remember { mutableStateOf(false) }
    var positionSeconds by remember(lessonId) {
        mutableIntStateOf((progress?.lastPositionSeconds ?: 0).coerceIn(0, lesson.durationSeconds))
    }
    var sessionWatchedDelta by remember(lessonId) { mutableIntStateOf(0) }
    var heartbeatTick by remember { mutableIntStateOf(0) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var selectedQuality by remember { mutableStateOf("تلقائي (720p)") }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showQualityMenu by remember { mutableStateOf(false) }

    // Dynamic moving watermark coordinates
    var wmHBias by remember { mutableFloatStateOf(0.6f) }
    var wmVBias by remember { mutableFloatStateOf(-0.6f) }

    // Feedback / interaction state
    var selectedTab by remember { mutableIntStateOf(0) }
    var understanding by remember(existingFeedback) { mutableStateOf(existingFeedback?.understanding ?: "") }
    var feedbackNote by remember(existingFeedback) { mutableStateOf(existingFeedback?.note ?: "") }
    var rating by remember(existingFeedback) { mutableIntStateOf(existingFeedback?.rating ?: 0) }
    var commentDraft by remember { mutableStateOf("") }
    var showReportDialog by remember { mutableStateOf(false) }

    // Acquire/Release single-stream lock
    DisposableEffect(lessonId) {
        viewModel.acquireStreamLock(lessonId)
        onDispose {
            if (sessionWatchedDelta > 0 || positionSeconds > 0) {
                viewModel.recordPlaybackHeartbeat(lesson, positionSeconds, sessionWatchedDelta)
            }
            viewModel.releaseStreamLock(lessonId)
        }
    }

    // Pause automatically if Android 15 screen recording detected
    LaunchedEffect(uiState.isScreenRecordingDetected) {
        if (uiState.isScreenRecordingDetected) {
            isPlaying = false
        }
    }

    // Playback progression + 30s heartbeat sync
    LaunchedEffect(isPlaying, playbackSpeed, uiState.isScreenRecordingDetected) {
        while (isPlaying && !uiState.isScreenRecordingDetected && positionSeconds < lesson.durationSeconds) {
            val stepMs = (1000f / playbackSpeed).toLong().coerceAtLeast(350L)
            delay(stepMs)
            positionSeconds = (positionSeconds + 1).coerceAtMost(lesson.durationSeconds)
            sessionWatchedDelta += 1
            heartbeatTick += 1
            if (heartbeatTick >= 30) {
                viewModel.recordPlaybackHeartbeat(lesson, positionSeconds, sessionWatchedDelta)
                sessionWatchedDelta = 0
                heartbeatTick = 0
            }
        }
    }

    // Move dynamic watermark every 20 seconds (within report's 20-40s requirement)
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000L)
            wmHBias = Random.nextFloat() * 1.4f - 0.7f
            wmVBias = Random.nextFloat() * 1.4f - 0.7f
        }
    }

    BackHandler {
        if (isFullscreen) isFullscreen = false else onBack()
    }

    val keyPoints = remember(lesson.keyPointsCsv) {
        lesson.keyPointsCsv.split("|").filter { it.isNotBlank() }
    }
    val activeKeyPoint = if (keyPoints.isNotEmpty()) {
        val ratio = positionSeconds.toFloat() / lesson.durationSeconds.coerceAtLeast(1)
        val idx = (ratio * keyPoints.size).toInt().coerceIn(0, keyPoints.lastIndex)
        keyPoints[idx]
    } else lesson.title

    val watchedTotal = ((progress?.watchedSeconds ?: 0) + sessionWatchedDelta).coerceAtMost(lesson.durationSeconds)
    val watchedPct = ((watchedTotal * 100f) / lesson.durationSeconds.coerceAtLeast(1)).toInt().coerceIn(0, 100)
    val phoneLast4 = user?.phone?.takeLast(4) ?: "0000"
    val secondaryCode = "ID-${user?.studentCode?.takeLast(4) ?: "0000"}"

    val playerStage: @Composable (Modifier) -> Unit = { stageMod ->
        Box(
            modifier = stageMod
                .background(Brush.linearGradient(listOf(NileNavy900, Teal700)))
        ) {
            if (uiState.isScreenRecordingDetected) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(20.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = Amber400, modifier = Modifier.size(44.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "تم إيقاف التشغيل لاكتشاف تسجيل الشاشة",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "يرجى إيقاف برنامج التسجيل لمتابعة الدرس بأمان.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                // Visual animated lecture board representing protected HLS/DRM stream
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = "${course?.subject ?: ""} · ${selectedQuality}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = activeKeyPoint,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isPlaying) "جارٍ البث المحمي · رمز مؤقت قصير العمر" else "متوقف مؤقتًا — محفوظ عند ${FormatDuration(positionSeconds)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFCCFBF1),
                    )
                }

                // Dynamic moving watermark (stays visible in fullscreen too!)
                DynamicWatermarkOverlay(
                    studentName = user?.fullName ?: "طالب",
                    studentCode = user?.studentCode ?: "MNR",
                    phoneLast4 = phoneLast4,
                    horizontalBias = wmHBias,
                    verticalBias = wmVBias,
                    secondaryCode = secondaryCode,
                    lightOnDark = true,
                )

                // Player controls bar
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Slider(
                        value = positionSeconds.toFloat(),
                        onValueChange = { newVal ->
                            // Seeking updates position ONLY — does NOT inflate watchedSeconds (90% rule!)
                            positionSeconds = newVal.toInt().coerceIn(0, lesson.durationSeconds)
                        },
                        valueRange = 0f..lesson.durationSeconds.coerceAtLeast(1).toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = Amber400,
                            activeTrackColor = Amber400,
                            inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.fillMaxWidth().height(26.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { positionSeconds = (positionSeconds - 10).coerceAtLeast(0) }
                            ) {
                                Icon(Icons.Filled.Replay10, contentDescription = "ترجيع ١٠ ثوانٍ", tint = Color.White)
                            }
                            IconButton(
                                onClick = { isPlaying = !isPlaying },
                                modifier = Modifier
                                    .background(Color.White.copy(alpha = 0.2f), CircleShape)
                                    .testTag("player_play_pause_button")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = stringResource(R.string.cd_play_pause),
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = { positionSeconds = (positionSeconds + 10).coerceAtMost(lesson.durationSeconds) }
                            ) {
                                Icon(Icons.Filled.Forward10, contentDescription = "تقديم ١٠ ثوانٍ", tint = Color.White)
                            }
                            Text(
                                text = "${FormatDuration(positionSeconds)} / ${FormatDuration(lesson.durationSeconds)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                IconButton(onClick = { showSpeedMenu = true }) {
                                    Icon(Icons.Filled.Speed, contentDescription = "سرعة التشغيل", tint = Color.White)
                                }
                                DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
                                    listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                                        DropdownMenuItem(
                                            text = { Text("${spd}x") },
                                            onClick = {
                                                playbackSpeed = spd
                                                showSpeedMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                            Box {
                                IconButton(onClick = { showQualityMenu = true }) {
                                    Icon(Icons.Filled.HighQuality, contentDescription = "الجودة", tint = Color.White)
                                }
                                DropdownMenu(expanded = showQualityMenu, onDismissRequest = { showQualityMenu = false }) {
                                    listOf("تلقائي (720p)", "720p", "480p", "360p (توفير)", "240p (اقتصادي)").forEach { q ->
                                        DropdownMenuItem(
                                            text = { Text(q) },
                                            onClick = {
                                                selectedQuality = q
                                                showQualityMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { isFullscreen = !isFullscreen },
                                modifier = Modifier.testTag("player_fullscreen_button")
                            ) {
                                Icon(
                                    imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                    contentDescription = stringResource(R.string.cd_fullscreen),
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (isFullscreen) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            playerStage(Modifier.fillMaxSize())
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            ManaraTopBar(
                title = lesson.title,
                subtitle = course?.teacherName,
                onBack = onBack,
                actions = {
                    IconButton(onClick = { showReportDialog = true }) {
                        Icon(Icons.Filled.Flag, contentDescription = "الإبلاغ عن مشكلة")
                    }
                }
            )

            playerStage(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            )

            // Heartbeat & 90% completion bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SecurityPillBadge(
                            text = "نبضة حفظ كل ٣٠ ث · قفل جهاز واحد",
                            tint = Emerald600,
                        )
                        Text(
                            text = "مشاهدة فعلية $watchedPct% (المطلوب ٩٠%)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { watchedPct / 100f },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)),
                        color = if (watchedPct >= 90) Emerald600 else MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("الفهم والتقييم") },
                    modifier = Modifier.testTag("player_tab_feedback")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("الملخص والنقاط") },
                    modifier = Modifier.testTag("player_tab_summary")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("التعليقات (${comments.size})") },
                    modifier = Modifier.testTag("player_tab_comments")
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (selectedTab) {
                    0 -> {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text("ما مدى فهمك لهذا الدرس؟", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "يساعد تقييمك المدرس على تحديد الدروس الصعبة وإعادة شرحها.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    UnderstandingSelector(
                                        selected = understanding,
                                        onSelect = { understanding = it }
                                    )
                                    OutlinedTextField(
                                        value = feedbackNote,
                                        onValueChange = { feedbackNote = it },
                                        label = { Text("ملاحظة اختيارية للمدرس") },
                                        minLines = 2,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text("تقييم الشرح", style = MaterialTheme.typography.titleSmall)
                                    StarRatingRow(rating = rating, onRatingChanged = { rating = it })
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                viewModel.saveLessonFeedback(
                                                    lessonId = lessonId,
                                                    understanding = understanding.ifBlank { "understood" },
                                                    note = feedbackNote,
                                                    rating = rating.coerceAtLeast(1)
                                                )
                                            },
                                            modifier = Modifier.weight(1f).testTag("save_feedback_button")
                                        ) {
                                            Text("حفظ التقييم")
                                        }
                                        OutlinedButton(
                                            onClick = { showReportDialog = true },
                                            modifier = Modifier.testTag("report_issue_button")
                                        ) {
                                            Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("إبلاغ")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        item {
                            Text(lesson.summary, style = MaterialTheme.typography.bodyLarge)
                        }
                        if (keyPoints.isNotEmpty()) {
                            item {
                                Text("أبرز محاور الدرس", style = MaterialTheme.typography.titleMedium)
                            }
                            items(keyPoints) { pt ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "• $pt",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                        if (linkedBook != null) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenBook(linkedBook.id) }
                                        .testTag("open_linked_book_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(linkedBook.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                            Text(
                                                text = "فتح الملخص داخل القارئ المحمي (${linkedBook.pageCount} صفحات)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = commentDraft,
                                    onValueChange = { commentDraft = it },
                                    placeholder = { Text("اكتب سؤالك أو تعليقك...") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("comment_input")
                                )
                                IconButton(
                                    onClick = {
                                        if (commentDraft.isNotBlank()) {
                                            viewModel.postComment(lessonId, commentDraft)
                                            commentDraft = ""
                                        }
                                    },
                                    modifier = Modifier.testTag("send_comment_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال التعليق", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        items(comments, key = { it.id }) { comment ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(comment.authorName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = if (comment.status == "approved") comment.createdAtText else "بانتظار المراجعة",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (comment.status == "approved") MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFFD97706)
                                        )
                                    }
                                    Text(comment.content, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showReportDialog) {
        var selectedCat by remember { mutableStateOf("جودة الفيديو أو الصوت") }
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("الإبلاغ عن مشكلة في الدرس") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("جودة الفيديو أو الصوت", "خطأ علمي أو في الملخص", "مشكلة تقنية في التشغيل").forEach { cat ->
                        FilterChip(
                            selected = selectedCat == cat,
                            onClick = { selectedCat = cat },
                            label = { Text(cat) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        label = { Text("وصف مختصر للمشكلة") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.reportLessonIssue(lessonId, selectedCat, details)
                        showReportDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Crimson600)
                ) {
                    Text("إرسال البلاغ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }
}
