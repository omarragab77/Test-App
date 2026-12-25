package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardMembership
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import com.example.data.repository.CodeRedemptionResult
import com.example.ui.components.ManaraTopBar
import com.example.ui.components.SecurityPillBadge
import com.example.ui.components.formatEgpFromPiasters
import com.example.ui.theme.Crimson600
import com.example.ui.theme.Emerald600
import com.example.ui.theme.NileNavy800
import com.example.ui.theme.Teal700
import com.example.ui.viewmodel.ManaraUiState

@Composable
fun SubscriptionScreen(
    uiState: ManaraUiState,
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
            ManaraTopBar(
                title = "الاشتراك والأكواد",
                subtitle = "إدارة الباقات وتفعيل أكواد المراكز التعليمية"
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Active Plan Hero Card
                uiState.subscription?.let { sub ->
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(listOf(NileNavy800, Teal700)),
                                    shape = RoundedCornerShape(24.dp)
                                )
                                .padding(20.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SecurityPillBadge(
                                        text = when (sub.status) {
                                            "active" -> "اشتراك نشط"
                                            "expiring_soon" -> "يقترب من الانتهاء"
                                            else -> "منتهٍ"
                                        },
                                        tint = Color(0xFFCCFBF1)
                                    )
                                    Icon(Icons.Filled.CardMembership, contentDescription = null, tint = Color.White)
                                }
                                Text(sub.planName, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                                Text(
                                    text = "يشمل: ${sub.coveredCoursesSummary}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.86f)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "من ${sub.startsAtText} إلى ${sub.endsAtText}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f)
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

                // Prepaid Activation Code Card
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.ConfirmationNumber, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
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
                                placeholder = { Text("MNR-2026-CHEM") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("activation_code_input")
                            )
                            feedbackMessage?.let { (isOk, msg) ->
                                Surface(
                                    color = (if (isOk) Emerald600 else Crimson600).copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isOk) Emerald600 else Crimson600,
                                        modifier = Modifier.padding(10.dp)
                                    )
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
                                modifier = Modifier.fillMaxWidth().testTag("redeem_code_button")
                            ) {
                                Text("تفعيل الكود")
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
                                            modifier = Modifier.clickable { codeInput = sample.codeNormalized }
                                        ) {
                                            Text(
                                                text = sample.codeNormalized,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Google Play policy compliance notice (NO in-app purchase button or external payment links!)
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Text(
                                text = "للاشتراك أو تجديد الباقة، تتوفر الأكواد عبر المراكز المعتمدة أو إدارة المنصة خارج التطبيق. لا يتضمن هذا التطبيق عمليات شراء داخلية التزامًا بسياسة Google Play.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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

                items(uiState.payments, key = { it.id }) { pay ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(pay.method, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "مرجع: ${pay.reference} · ${pay.dateText} · ${pay.recordedBy}",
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
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Emerald600, modifier = Modifier.size(12.dp))
                                    Text(pay.status, style = MaterialTheme.typography.labelSmall, color = Emerald600)
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}
