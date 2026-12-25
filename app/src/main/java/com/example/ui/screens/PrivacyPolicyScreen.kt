package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.components.SanadTopBar

@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    BackHandler { onBack() }

    val sections = listOf(
        "١. الحد الأدنى من البيانات الشخصية" to
            "تجمع منصة سَنَد | SANAD الحد الأدنى اللازم فقط لتشغيل حساب الطالب: الاسم، رقم الهاتف، الصف الدراسي، رقم ولي الأمر عند الحاجة، ومؤشرات أمان الجهاز لحماية المحتوى.",
        "٢. الامتثال للقانون المصري ١٥١ لسنة ٢٠٢٠" to
            "يُراعى حفظ موافقة ولي الأمر وتاريخها بالنسبة للطلاب دون سن ١٥ عامًا باعتبار بيانات الأطفال بيانات حساسة. لا نبيع أو نشارك بيانات الطلاب مع أي طرف تسويقي خارجي.",
        "٣. شروط استخدام المحتوى ومنع التسريب" to
            "تخضع الدروس والملخصات لحماية حقوق الملكية الفكرية، وتُعرض بعلامة مائية باسم الطالب وكوده وآخر ٤ أرقام من هاتفه. يؤدي تصوير الشاشة أو إعادة نشر المحتوى أو مشاركة الحساب إلى إيقاف الحساب فورًا.",
        "٤. حذف الحساب واسترجاع البيانات" to
            "يمكنك في أي وقت حذف حسابك وجميع بيانات التقدم والامتحانات من شاشة (حسابي والأجهزة -> حذف الحساب) وفق سياسات Google Play.",
        "٥. أمان الجهاز والاتصال" to
            "يستخدم التطبيق مفتاح تشفير غير قابل للتصدير داخل Android Keystore، مع تفعيل FLAG_SECURE ومنع التقاط الصوت الداخلي، والتشغيل على جلسة فيديو واحدة متزامنة لكل حساب.",
    )

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            SanadTopBar(
                title = "سياسة الخصوصية والشروط",
                subtitle = "حماية البيانات وحقوق المحتوى",
                onBack = onBack,
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                sections.forEach { (title, body) ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
