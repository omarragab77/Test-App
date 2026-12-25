package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.Amber500
import com.example.ui.theme.NileNavy800
import com.example.ui.theme.NileNavy900
import com.example.ui.theme.Teal700

private enum class AuthMode { LOGIN, REGISTER, OTP, RECOVER }

@Composable
fun AuthScreen(
    onDemoSignIn: () -> Unit,
    onCompleteAuth: (
        fullName: String,
        phone: String,
        gradeName: String,
        guardianPhone: String,
        isUnder15: Boolean,
        guardianConsentAccepted: Boolean,
    ) -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
) {
    var mode by remember { mutableStateOf(AuthMode.LOGIN) }
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("010") }
    var password by remember { mutableStateOf("") }
    var guardianPhone by remember { mutableStateOf("") }
    var selectedGrade by remember { mutableStateOf("الصف الثالث الثانوي") }
    var isUnder15 by remember { mutableStateOf(false) }
    var consentChecked by remember { mutableStateOf(true) }
    var otpCode by remember { mutableStateOf("") }
    var otpChannel by remember { mutableIntStateOf(0) } // 0 = WhatsApp, 1 = SMS
    var errorText by remember { mutableStateOf<String?>(null) }

    val grades = listOf("الصف الأول الثانوي", "الصف الثاني الثانوي", "الصف الثالث الثانوي")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            // Warm Editorial Brand Hero
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(NileNavy900, NileNavy800, Teal700.copy(alpha = 0.92f))
                        )
                    )
                    .padding(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 52.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(72.dp),
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White,
                        shadowElevation = 4.dp
                    ) {
                        Image(
                            painter = painterResource(R.drawable.sanad_logo_mark),
                            contentDescription = "شعار سَنَد | SANAD",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(8.dp)
                        )
                    }
                    Text(
                        text = "سَنَد | SANAD",
                        style = MaterialTheme.typography.displayMedium,
                        color = Color.White
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 40.dp, height = 3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Amber500)
                    )
                    Text(
                        text = "سندك في طريقك للجامعة.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Overlapping Editorial Form Sheet
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (-24).dp)
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (mode == AuthMode.LOGIN || mode == AuthMode.REGISTER) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = mode == AuthMode.LOGIN,
                                onClick = {
                                    mode = AuthMode.LOGIN
                                    errorText = null
                                },
                                label = {
                                    Text(
                                        "تسجيل الدخول",
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Center,
                                        fontWeight = if (mode == AuthMode.LOGIN) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.weight(1f).testTag("auth_tab_login")
                            )
                            FilterChip(
                                selected = mode == AuthMode.REGISTER,
                                onClick = {
                                    mode = AuthMode.REGISTER
                                    errorText = null
                                },
                                label = {
                                    Text(
                                        "حساب جديد",
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Center,
                                        fontWeight = if (mode == AuthMode.REGISTER) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.weight(1f).testTag("auth_tab_register")
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = mode,
                        transitionSpec = {
                            (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 14 })
                                .togetherWith(fadeOut(tween(150)))
                        },
                        label = "auth_mode_transition"
                    ) { currentMode ->
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            when (currentMode) {
                                AuthMode.LOGIN -> {
                                    OutlinedTextField(
                                        value = phone,
                                        onValueChange = { phone = it },
                                        label = { Text("رقم الهاتف") },
                                        leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        shape = RoundedCornerShape(14.dp),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("auth_phone_input")
                                    )
                                    OutlinedTextField(
                                        value = password,
                                        onValueChange = { password = it },
                                        label = { Text("كلمة المرور") },
                                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                        visualTransformation = PasswordVisualTransformation(),
                                        shape = RoundedCornerShape(14.dp),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("auth_password_input")
                                    )
                                    TextButton(
                                        onClick = { mode = AuthMode.RECOVER },
                                        modifier = Modifier.align(Alignment.End)
                                    ) {
                                        Text("نسيت كلمة المرور؟")
                                    }
                                    if (errorText != null) {
                                        Text(
                                            text = errorText!!,
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            if (phone.length < 10) {
                                                errorText = "أدخل رقم هاتف مصري صحيح."
                                            } else {
                                                onCompleteAuth(
                                                    fullName.ifBlank { "أحمد محمود الشريف" },
                                                    phone,
                                                    selectedGrade,
                                                    guardianPhone.ifBlank { "01001928374" },
                                                    false,
                                                    true
                                                )
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("auth_login_button")
                                    ) {
                                        Text("دخول إلى حسابك", fontWeight = FontWeight.Bold)
                                    }
                                }

                                AuthMode.REGISTER -> {
                                    OutlinedTextField(
                                        value = fullName,
                                        onValueChange = { fullName = it },
                                        label = { Text("اسم الطالب ثلاثيًا") },
                                        leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                                        shape = RoundedCornerShape(14.dp),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = phone,
                                        onValueChange = { phone = it },
                                        label = { Text("رقم هاتف الطالب") },
                                        leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        shape = RoundedCornerShape(14.dp),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        text = "الصف الدراسي",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        grades.forEach { grade ->
                                            FilterChip(
                                                selected = selectedGrade == grade,
                                                onClick = { selectedGrade = grade },
                                                label = { Text(grade) },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                    OutlinedTextField(
                                        value = guardianPhone,
                                        onValueChange = { guardianPhone = it },
                                        label = { Text("رقم ولي الأمر (للمتابعة)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        shape = RoundedCornerShape(14.dp),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Checkbox(checked = isUnder15, onCheckedChange = { isUnder15 = it })
                                        Text(
                                            text = "الطالب دون سن ١٥ عامًا (يتطلب موافقة ولي الأمر)",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Checkbox(checked = consentChecked, onCheckedChange = { consentChecked = it })
                                        Column {
                                            Text(
                                                text = "أوافق على سياسة الخصوصية وحماية المحتوى",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            TextButton(onClick = onOpenPrivacyPolicy) {
                                                Text("عرض سياسة الخصوصية والقانون ١٥١ لسنة ٢٠٢٠")
                                            }
                                        }
                                    }
                                    AnimatedVisibility(visible = errorText != null) {
                                        Text(
                                            text = errorText.orEmpty(),
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            when {
                                                fullName.trim().length < 4 -> errorText = "أدخل الاسم الكامل للطالب."
                                                phone.trim().length < 10 -> errorText = "أدخل رقم هاتف صحيحًا."
                                                !consentChecked -> errorText = "يجب الموافقة على سياسة الخصوصية للمتابعة."
                                                isUnder15 && guardianPhone.trim().length < 10 -> errorText = "رقم ولي الأمر إلزامي لمن هم دون ١٥ عامًا."
                                                else -> {
                                                    errorText = null
                                                    mode = AuthMode.OTP
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("auth_send_otp_button")
                                    ) {
                                        Text("إرسال رمز التحقق (OTP)", fontWeight = FontWeight.Bold)
                                    }
                                }

                                AuthMode.OTP -> {
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(40.dp).align(Alignment.CenterHorizontally)
                                    )
                                    Text(
                                        text = "تأكيد رقم الهاتف",
                                        style = MaterialTheme.typography.titleLarge,
                                        modifier = Modifier.align(Alignment.CenterHorizontally)
                                    )
                                    Text(
                                        text = "أُرسل رمز تجريبي (1234) إلى $phone عبر ${if (otpChannel == 0) "واتساب" else "رسالة SMS"}.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = otpChannel == 0,
                                            onClick = { otpChannel = 0 },
                                            label = { Text("واتساب") }
                                        )
                                        FilterChip(
                                            selected = otpChannel == 1,
                                            onClick = { otpChannel = 1 },
                                            label = { Text("رسالة SMS") }
                                        )
                                    }
                                    OutlinedTextField(
                                        value = otpCode,
                                        onValueChange = { otpCode = it.take(6) },
                                        label = { Text("رمز التحقق (مثال: 1234)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(14.dp),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Button(
                                        onClick = {
                                            if (otpCode.length >= 4) {
                                                onCompleteAuth(fullName, phone, selectedGrade, guardianPhone, isUnder15, consentChecked)
                                            } else {
                                                errorText = "أدخل الرمز المكوّن من ٤ أرقام."
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().height(52.dp)
                                    ) {
                                        Text("تأكيد وتفعيل الحساب", fontWeight = FontWeight.Bold)
                                    }
                                    TextButton(onClick = { mode = AuthMode.REGISTER }) {
                                        Text("تعديل البيانات")
                                    }
                                }

                                AuthMode.RECOVER -> {
                                    Text(
                                        text = "استرجاع كلمة المرور",
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Text(
                                        text = "سنرسل رمز تحقق عبر واتساب أو SMS لإعادة تعيين كلمة المرور.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedTextField(
                                        value = phone,
                                        onValueChange = { phone = it },
                                        label = { Text("رقم الهاتف المسجل") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        shape = RoundedCornerShape(14.dp),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Button(
                                        onClick = { mode = AuthMode.OTP },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().height(52.dp)
                                    ) {
                                        Text("إرسال رمز الاسترجاع", fontWeight = FontWeight.Bold)
                                    }
                                    TextButton(onClick = { mode = AuthMode.LOGIN }) {
                                        Text("العودة لتسجيل الدخول")
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    OutlinedButton(
                        onClick = onDemoSignIn,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.secondary
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("auth_demo_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("جرّب المنصة بحساب طالب تجريبي", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
