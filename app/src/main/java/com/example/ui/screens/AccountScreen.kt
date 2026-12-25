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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.SanadTopBar
import com.example.ui.components.SecurityPillBadge
import com.example.ui.theme.Crimson600
import com.example.ui.theme.Emerald600
import com.example.ui.viewmodel.SanadUiState

@Composable
fun AccountScreen(
    uiState: SanadUiState,
    onToggleDarkTheme: (Boolean) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onTestHardwareSignature: () -> Unit,
    onRequestDeviceChange: (String) -> Unit,
    onSaveServerConfig: (String, Boolean) -> Unit,
    onPingServer: (String) -> Unit,
    onShowForceUpdatePreview: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    val user = uiState.currentUser
    val device = uiState.devices.firstOrNull { it.isCurrentDevice } ?: uiState.devices.firstOrNull()
    val telemetry = uiState.telemetry
    var showDeleteDialog by remember { mutableStateOf(false) }
    var serverUrlDraft by remember(uiState.serverBaseUrl) { mutableStateOf(uiState.serverBaseUrl) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            SanadTopBar(
                title = "حسابي والأجهزة",
                subtitle = "إدارة الهوية الرقمية وحماية الجهاز"
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Student Identity Card
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = user?.fullName?.firstOrNull()?.toString() ?: "م",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(user?.fullName ?: "طالب سَنَد", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${user?.gradeName ?: ""} · ${user?.groupName ?: ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("الهاتف: ${user?.phone ?: ""} · الكود: ${user?.studentCode ?: ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                if (!user?.guardianConsentAcceptedAt.isNullOrBlank()) {
                                    Text("موافقة ولي الأمر مسجلة: ${user?.guardianConsentAcceptedAt}", style = MaterialTheme.typography.labelSmall, color = Emerald600)
                                }
                            }
                        }
                    }
                }

                // Device Binding & Real Hardware Security Card
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.Security, contentDescription = null, tint = Emerald600)
                                    Text("أجهزتي والحماية العتادية", style = MaterialTheme.typography.titleMedium)
                                }
                                SecurityPillBadge(text = "١ / ١ جهاز", tint = Emerald600)
                            }
                            TelemetryRow("الطراز والنظام", "${telemetry?.manufacturer ?: ""} ${telemetry?.model ?: ""} · ${telemetry?.androidVersion ?: ""}")
                            TelemetryRow("معرّف ANDROID_ID", telemetry?.androidIdMasked ?: "—")
                            TelemetryRow("مستوى Widevine DRM", telemetry?.widevineLevel ?: "—")
                            TelemetryRow("بصمة مفتاح Keystore", telemetry?.keystoreKeyFingerprint ?: "—")
                            TelemetryRow(
                                "منع لقطات الشاشة (FLAG_SECURE)",
                                if (telemetry?.isFlagSecureActive == true) "مفعّل على جميع الشاشات"
                                else "معطّل مؤقتًا في بيئة المعاينة/المحاكي (مفعّل تلقائيًا على أجهزة الطلاب)"
                            )
                            TelemetryRow("منع التقاط الصوت الداخلي", "allowAudioPlaybackCapture = false")
                            TelemetryRow(
                                "رصد تسجيل الشاشة (Android 15+)",
                                if (telemetry?.supportsScreenRecordingDetection == true) "مدعوم ومفعّل" else "يتطلب Android 15 (FLAG_SECURE يغطي الجهاز)"
                            )
                            TelemetryRow("تشغيل الفيديو المتزامن", "مقفل على جلسة واحدة فقط لكل حساب")

                            uiState.challengeSignaturePreview?.let { sig ->
                                Surface(
                                    color = Emerald600.copy(alpha = 0.1f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "توقيع ECDSA الحقيقي للجلسة: $sig",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Emerald600,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onTestHardwareSignature,
                                    modifier = Modifier.weight(1f).testTag("sign_challenge_button")
                                ) {
                                    Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("اختبار المفتاح")
                                }
                                Button(
                                    onClick = { if (device != null) onRequestDeviceChange(device.id) },
                                    modifier = Modifier.weight(1f).testTag("request_device_change_button")
                                ) {
                                    Icon(Icons.Filled.PhoneAndroid, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("تغيير الجهاز")
                                }
                            }
                            if (device?.lastDeviceChangeRequestAt != null) {
                                Text(
                                    text = "لديك طلب تغيير جهاز مسجل قيد المراجعة (الحد: مرة كل ٦٠ يومًا).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }

                // External NestJS + PostgreSQL Backend Connection Card
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("ربط الخادم الخارجي (API v1)", style = MaterialTheme.typography.titleMedium)
                                }
                                SecurityPillBadge(
                                    text = if (uiState.useRemoteBackend) "خادم خارجي" else "محلي تجريبي",
                                    tint = if (uiState.useRemoteBackend) Emerald600 else MaterialTheme.colorScheme.secondary
                                )
                            }
                            Text(
                                text = "مجهّز للربط المباشر مع خادم NestJS وPostgreSQL وRedis وBunny Stream عبر واجهة Retrofit/Moshi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = serverUrlDraft,
                                onValueChange = { serverUrlDraft = it },
                                label = { Text("رابط الخادم (HTTPS Base URL)") },
                                placeholder = { Text("https://api.yourdomain.com/v1/") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("server_url_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("تفعيل الاتصال بالخادم الخارجي", style = MaterialTheme.typography.labelLarge)
                                    Text("عند الإيقاف يعمل التطبيق على البيانات المحلية", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = uiState.useRemoteBackend,
                                    onCheckedChange = { enabled -> onSaveServerConfig(serverUrlDraft, enabled) },
                                    modifier = Modifier.testTag("remote_backend_switch")
                                )
                            }
                            uiState.serverPingMessage?.let { msg ->
                                val tint = when (uiState.serverReachable) {
                                    true -> Emerald600
                                    false -> Crimson600
                                    null -> MaterialTheme.colorScheme.primary
                                }
                                Surface(
                                    color = tint.copy(alpha = 0.1f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tint,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onPingServer(serverUrlDraft) },
                                    enabled = !uiState.isPingingServer,
                                    modifier = Modifier.weight(1f).testTag("ping_server_button")
                                ) {
                                    if (uiState.isPingingServer) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text("فحص الاتصال")
                                    }
                                }
                                Button(
                                    onClick = { onSaveServerConfig(serverUrlDraft, uiState.useRemoteBackend) },
                                    modifier = Modifier.weight(1f).testTag("save_server_url_button")
                                ) {
                                    Text("حفظ الرابط")
                                }
                            }
                        }
                    }
                }

                // Settings & Legal Links
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AccountRowItem(
                                icon = Icons.Filled.Notifications,
                                title = "الإشعارات",
                                subtitle = if (uiState.unreadNotificationsCount > 0) "${uiState.unreadNotificationsCount} إشعارات غير مقروءة" else "لا توجد إشعارات جديدة",
                                onClick = onOpenNotifications,
                                testTag = "account_notifications_row"
                            )
                            AccountRowItem(
                                icon = Icons.Filled.Policy,
                                title = "سياسة الخصوصية والقانون ١٥١ لسنة ٢٠٢٠",
                                subtitle = "موافقة ولي الأمر وحماية البيانات الشخصية",
                                onClick = onOpenPrivacyPolicy,
                                testTag = "account_privacy_row"
                            )
                            AccountRowItem(
                                icon = Icons.Filled.SystemUpdate,
                                title = "فحص تحديثات التطبيق",
                                subtitle = "الإصدار الحالي ${telemetry?.appVersion ?: "1.0"} · معاينة سياسة التحديث الإجباري",
                                onClick = onShowForceUpdatePreview,
                                testTag = "account_update_row"
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Filled.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("الوضع الليلي للمذاكرة", style = MaterialTheme.typography.titleSmall)
                                    Text("مريح للعين أثناء الجلسات المسائية", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = uiState.isDarkTheme,
                                    onCheckedChange = onToggleDarkTheme,
                                    modifier = Modifier.testTag("dark_theme_switch")
                                )
                            }
                        }
                    }
                }

                // Sign out & Delete Account (Google Play policy requirement!)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.weight(1f).testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تسجيل الخروج")
                        }
                        OutlinedButton(
                            onClick = { showDeleteDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Crimson600),
                            modifier = Modifier.weight(1f).testTag("delete_account_button")
                        ) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("حذف الحساب")
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(14.dp)) }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("تأكيد حذف الحساب") },
            text = {
                Text("وفق سياسة Google Play وقانون حماية البيانات، سيتم حذف حسابك وجميع بيانات التقدم والمحاولات والتقييمات من هذا الجهاز نهائيًا. هل أنت متأكد؟")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Crimson600)
                ) {
                    Text("حذف نهائيًا")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun TelemetryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.48f))
        Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.52f))
    }
}

@Composable
private fun AccountRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}
