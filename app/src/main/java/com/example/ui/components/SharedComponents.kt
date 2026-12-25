package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SentimentDissatisfied
import androidx.compose.material.icons.filled.SentimentNeutral
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.Amber400
import com.example.ui.theme.Emerald600
import com.example.ui.theme.SubjectArabicEnd
import com.example.ui.theme.SubjectArabicStart
import com.example.ui.theme.SubjectBioEnd
import com.example.ui.theme.SubjectBioStart
import com.example.ui.theme.SubjectChemEnd
import com.example.ui.theme.SubjectChemStart
import com.example.ui.theme.SubjectMathEnd
import com.example.ui.theme.SubjectMathStart
import com.example.ui.theme.SubjectPhysicsEnd
import com.example.ui.theme.SubjectPhysicsStart
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ManaraTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("topbar_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
        } else {
            Spacer(modifier = Modifier.width(4.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        actions()
    }
}

@Composable
fun SubjectArtworkBanner(
    artworkKey: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {},
) {
    val (startColor, endColor) = when (artworkKey) {
        "physics" -> SubjectPhysicsStart to SubjectPhysicsEnd
        "math" -> SubjectMathStart to SubjectMathEnd
        "chem" -> SubjectChemStart to SubjectChemEnd
        "arabic" -> SubjectArabicStart to SubjectArabicEnd
        else -> SubjectBioStart to SubjectBioEnd
    }

    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(startColor, endColor),
                    start = Offset.Zero,
                    end = Offset(900f, 500f),
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val faintWhite = Color.White.copy(alpha = 0.13f)
            val accentGold = Amber400.copy(alpha = 0.25f)

            when (artworkKey) {
                "physics" -> {
                    // Sine wave + orbital rings
                    val wave = Path()
                    val step = w / 40f
                    wave.moveTo(0f, h * 0.55f)
                    for (i in 1..40) {
                        val x = i * step
                        val y = h * 0.55f + sin(i * 0.45) .toFloat() * (h * 0.2f)
                        wave.lineTo(x, y)
                    }
                    drawPath(wave, color = accentGold, style = Stroke(width = 4f, cap = StrokeCap.Round))
                    drawCircle(color = faintWhite, radius = h * 0.42f, center = Offset(w * 0.18f, h * 0.35f), style = Stroke(width = 3f))
                    drawCircle(color = faintWhite, radius = h * 0.24f, center = Offset(w * 0.18f, h * 0.35f), style = Stroke(width = 2.5f))
                    drawCircle(color = accentGold, radius = 9f, center = Offset(w * 0.18f, h * 0.35f))
                }
                "math" -> {
                    // Subtle coordinate grid + cubic curve
                    for (i in 1..5) {
                        val x = w * i / 6f
                        drawLine(faintWhite, Offset(x, 0f), Offset(x, h), strokeWidth = 1.5f)
                    }
                    for (j in 1..3) {
                        val y = h * j / 4f
                        drawLine(faintWhite, Offset(0f, y), Offset(w, y), strokeWidth = 1.5f)
                    }
                    val curve = Path().apply {
                        moveTo(0f, h * 0.85f)
                        cubicTo(w * 0.3f, h * 0.1f, w * 0.6f, h * 0.9f, w, h * 0.2f)
                    }
                    drawPath(curve, color = accentGold, style = Stroke(width = 5f, cap = StrokeCap.Round))
                }
                "chem" -> {
                    // Benzene-like hexagonal lattice
                    val centers = listOf(Offset(w * 0.2f, h * 0.45f), Offset(w * 0.33f, h * 0.68f), Offset(w * 0.12f, h * 0.78f))
                    centers.forEach { c ->
                        val r = h * 0.26f
                        val hex = Path()
                        for (k in 0..5) {
                            val angle = (k * 60.0) * PI / 180.0
                            val px = c.x + (r * cos(angle)).toFloat()
                            val py = c.y + (r * sin(angle)).toFloat()
                            if (k == 0) hex.moveTo(px, py) else hex.lineTo(px, py)
                        }
                        hex.close()
                        drawPath(hex, color = faintWhite, style = Stroke(width = 3.5f))
                        drawCircle(color = accentGold, radius = r * 0.55f, center = c, style = Stroke(width = 2.5f))
                    }
                }
                else -> {
                    // Geometric Islamic arch & radiating lines
                    val arch = Path().apply {
                        moveTo(w * 0.08f, h)
                        lineTo(w * 0.08f, h * 0.48f)
                        quadraticTo(w * 0.18f, h * 0.12f, w * 0.28f, h * 0.48f)
                        lineTo(w * 0.28f, h)
                    }
                    drawPath(arch, color = accentGold, style = Stroke(width = 4f))
                    drawCircle(color = faintWhite, radius = h * 0.38f, center = Offset(w * 0.18f, h * 0.45f), style = Stroke(width = 2.5f))
                    drawCircle(color = faintWhite, radius = h * 0.55f, center = Offset(w * 0.18f, h * 0.45f), style = Stroke(width = 2f))
                }
            }
        }
        content()
    }
}

@Composable
fun CircularProgressRing(
    percent: Int,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    strokeWidth: Dp = 6.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    progressColor: Color = MaterialTheme.colorScheme.secondary,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val animated by animateFloatAsState(
        targetValue = (percent.coerceIn(0, 100) / 100f),
        animationSpec = tween(durationMillis = 600),
        label = "ring_progress"
    )
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke
            )
            drawArc(
                color = progressColor,
                startAngle = -90f,
                sweepAngle = animated * 360f,
                useCenter = false,
                style = stroke
            )
        }
        Text(
            text = "$percent%",
            style = MaterialTheme.typography.labelLarge.copy(fontSize = if (size >= 60.dp) 14.sp else 11.sp),
            color = textColor,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun SecurityPillBadge(
    text: String,
    modifier: Modifier = Modifier,
    tint: Color = Emerald600,
) {
    Surface(
        modifier = modifier,
        color = tint.copy(alpha = 0.12f),
        shape = RoundedCornerShape(50),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = stringResource(R.string.cd_security_shield),
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun UnderstandingSelector(
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf(
        Triple("understood", "فهمت", Icons.Filled.SentimentSatisfiedAlt to Color(0xFF059669)),
        Triple("partial", "جزئيًا", Icons.Filled.SentimentNeutral to Color(0xFFD97706)),
        Triple("not_understood", "لم أفهم", Icons.Filled.SentimentDissatisfied to Color(0xFFDC2626)),
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (key, label, iconPair) ->
            val (icon, color) = iconPair
            val isSelected = selected == key
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) color else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable { onSelect(key) }
                    .testTag("understanding_$key"),
                color = if (isSelected) color.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (isSelected) color else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) color else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
fun StarRatingRow(
    rating: Int,
    onRatingChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        (1..5).forEach { star ->
            IconButton(
                onClick = { onRatingChanged(star) },
                modifier = Modifier.testTag("star_rating_$star")
            ) {
                Icon(
                    imageVector = if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = "تقييم $star من 5",
                    tint = if (star <= rating) Amber400 else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
fun DynamicWatermarkOverlay(
    studentName: String,
    studentCode: String,
    phoneLast4: String,
    horizontalBias: Float,
    verticalBias: Float,
    secondaryCode: String,
    modifier: Modifier = Modifier,
    lightOnDark: Boolean = true,
) {
    val textColor = if (lightOnDark) Color.White else Color.Black
    Box(modifier = modifier.fillMaxSize()) {
        // Primary moving watermark
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.TopStart,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .align(
                        androidx.compose.ui.BiasAlignment(
                            horizontalBias = horizontalBias,
                            verticalBias = verticalBias
                        )
                    )
                    .clip(RoundedCornerShape(8.dp))
                    .background(textColor.copy(alpha = 0.08f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "$studentName · $studentCode",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = textColor.copy(alpha = 0.42f),
                    maxLines = 1,
                )
                Text(
                    text = "••••$phoneLast4",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = textColor.copy(alpha = 0.34f),
                    maxLines = 1,
                )
            }
        }

        // Faint secondary deterrent code on opposite corner
        Text(
            text = secondaryCode,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = textColor.copy(alpha = 0.16f),
            modifier = Modifier
                .align(
                    androidx.compose.ui.BiasAlignment(
                        horizontalBias = -horizontalBias * 0.85f,
                        verticalBias = -verticalBias * 0.85f,
                    )
                )
                .alpha(0.75f)
                .padding(10.dp)
        )
    }
}

@Composable
fun FormatDuration(seconds: Int): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return "%02d:%02d".format(mins, secs)
}

fun formatDurationMinutesLabel(seconds: Int): String {
    val mins = (seconds / 60).coerceAtLeast(1)
    return "$mins د"
}

fun formatEgpFromPiasters(piasters: Int): String {
    val egp = piasters / 100
    return "$egp ج.م"
}
