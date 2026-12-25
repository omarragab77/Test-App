package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardMembership
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.CodeRedemptionResult
import com.example.ui.components.EditorialCard
import com.example.ui.components.SanadTopBar
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.formatEgpFromPiasters
import com.example.ui.theme.Amber500
import com.example.ui.theme.Crimson600
import com.example.ui.theme.Emerald600
import com.example.ui.theme.NileNavy800
import com.example.ui.theme.NileNavy900
import com.example.ui.theme.Teal700
import com.example.ui.viewmodel.SanadUiState

@Composable
fun SubscriptionScreen(
    uiState: SanadUiState,
    onRedeemCode: (String, (CodeRedemptionResult) -> Unit) -> Unit,
) {
    var codeInput by remember { mutableStateOf("") }
    var feedbackMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            SanadTopBar(
                title = "الاشتراك والأكواد",
                subtitle = "إدارة الباقات وتفعيل أكواد المراكز التعليمية"
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Active Plan Hero Card — Premium Membership Pass Look
                uiState.subscription?.let { sub ->
                    item {
                        StaggeredEntrance(index = 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(NileNavy900, NileNavy800, Teal700.copy(alpha = 0.9f))
                                        )
                                    )
                                    .padding(22.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = Color.White.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                                        ) {
                                            Text(
                                                text = when (sub.status) {
                                                    "active" -> "اشتراك نشط"
                                                    "expiring_soon" -> "يقترب من الانتهاء"
                                                    else -> "منتهٍ"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFFDE68A),
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                            )
                                        }
                                        Icon(
                                            Icons.Filled.CardMembership,
                                            contentDescription = null,
                                            tint = Amber500,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Text(
                                        sub.planName,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "يشمل: ${sub.coveredCoursesSummary}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.86f)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "من ${sub.startsAtText} إلى ${sub.endsAtText}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.82f)
                                        )
                                        Text(
                                            text = "المتبقي: ${sub.daysRemaining} يومًا",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color(0xFFFDE68A),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Prepaid Activation Code Card
                item {
                    StaggeredEntrance(index = 1) {
                        EditorialCard(cornerRadius = 22.dp) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.ConfirmationNumber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                    Text("تفعيل كود مسبق الدفع", style = MaterialTheme.typography.titleMedium)
                                }
                                Text(
                                    text = "أدخل الكود المطبوع الذي حصلت عليه من المركز التعليمي أو المكتبة. الكود صالح للاستخدام مرة واحدة فقط ومشفّر على الخادم.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = codeInput,
                                    onValueChange = {
                                        codeInput = it.uppercase()
                                        feedbackMessage = null
                                    },
                                    label = { Text("كود التفعيل") },
                                    placeholder = { Text("SND-2026-CHEM") },
                                    shape = RoundedCornerShape(14.dp),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("activation_code_input")
                                )
                                AnimatedVisibility(visible = feedbackMessage != null) {
                                    feedbackMessage?.let { (isOk, msg) ->
                                        Surface(
                                            color = (if (isOk) Emerald600 else Crimson600).copy(alpha = 0.12f),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = msg,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isOk) Emerald600 else Crimson600,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                    }
                                }
                                Button(
                                    onClick = {
                                        onRedeemCode(codeInput) { result ->
                                            feedbackMessage = when (result) {
                                                is CodeRedemptionResult.Success -> {
                                                    codeInput = ""
                                                    true to "تم تفعيل «${result.planName}» وإضافة ${result.daysAdded} يومًا!"
                                                }
                                                is CodeRedemptionResult.Error -> false to result.message
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("redeem_code_button")
                                ) {
                                    Text("تفعيل الكود", fontWeight = FontWeight.Bold)
                                }

                                if (uiState.sampleCodes.isNotEmpty()) {
                                    Text(
                                        text = "أكواد تجريبية جاهزة للاختبار (اضغط للتعبئة):",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        uiState.sampleCodes.take(2).forEach { sample ->
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(50))
                                                    .clickable { codeInput = sample.codeNormalized }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = sample.codeNormalized,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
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

                // Google Play policy compliance notice (NO in-app purchase button or external payment links!)
                item {
                    StaggeredEntrance(index = 2) {
                        EditorialCard(
                            cornerRadius = 18.dp,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "للاشتراك أو تجديد الباقة، تتوفر الأكواد عبر المراكز المعتمدة أو إدارة المنصة خارج التطبيق. لا يتضمن هذا التطبيق عمليات شراء داخلية التزامًا بسياسة Google Play.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Payment History
                item {
                    Text(
                        text = "سجل التفعيلات والمدفوعات",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                itemsIndexed(uiState.payments, key = { _, p -> p.id }) { idx, pay ->
                    StaggeredEntrance(index = idx + 3) {
                        EditorialCard(cornerRadius = 18.dp) {
                            Row(
                                modifier = Modifier.padding(14.dp).fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.ReceiptLong,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(pay.method, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "مرجع: ${pay.reference} · ${pay.dateText}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatEgpFromPiasters(pay.amountPiasters),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Emerald600
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = Emerald600,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(pay.status, style = MaterialTheme.typography.labelSmall, color = Emerald600)
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(14.dp)) }
            }
        }
    }
}
