# تطبيق الطلاب Android — «سَنَد | SANAD»

تطبيق Android مبني بـ **Kotlin** و**Jetpack Compose** و**Material 3** (واجهة عربية RTL كاملة) متكامل في عقد الـ API مع خادم **NestJS (`/v1`)**.

## المعمارية الداخلية (`app/src/main/java/com/example/`)
- `core/network/PlatformApiService.kt` — عقد Retrofit + Moshi المطابق لمسارات الخادم (`/v1/*`) بما فيها تسجيل الخروج، بدء الامتحان، `Idempotency-Key`، وروابط الملخصات الموقّعة.
- `core/network/NetworkClient.kt` — عميل `OkHttpClient` مشترك (Singleton) يضيف ترويسات الجهاز وتوقيع `ECDSA` الكامل، يحجب الترويسات السرية في السجلات، ويمنع روابط `http://` غير المشفرة في إصدارات `Release`.
- `core/security/DeviceSecurityManager.kt` — إدارة مفتاح `Android Keystore ECDSA P-256` (مع `getPublicKeyPem()` وتوقيع كامل `signChallengeBase64`)، بصمة `SHA-256` كاملة لـ `ANDROID_ID`، فحص `Widevine`، وحماية `FLAG_SECURE` في إصدارات الإنتاج الحقيقية.
- `data/local/` — قاعدة بيانات Room محلية (`sanad_platform.db`) للوضع التجريبي السلس قبل ربط الخادم الخارجي.
- `data/repository/SanadRepository.kt` — طبقة البيانات الموحدة مع حراس `Mutex` لمنع تكرار استرداد الكود أو تسليم الامتحان، ومحدد معدل محاولات الأكواد، وقاعدة إكمال **90% مشاهدة فعلية**.
- `ui/` — السمة البصرية الدافئة (`Theme.kt`, `Color.kt`, `Type.kt`)، المكونات المشتركة، `SanadViewModel`، وجميع الشاشات.

## الأمان والخصوصية
- `android:allowBackup="false"` مع استبعاد `sanad_platform.db` و`datastore/` والتفضيلات في `backup_rules.xml` و`data_extraction_rules.xml`.
- `network_security_config.xml` يمنع أي اتصال غير مشفّر باستثناء نطاقات التطوير المحلية (`localhost`, `127.0.0.1`, `10.0.2.2`).
- `proguard-rules.pro` يحتوي قواعد الحفاظ لـ Retrofit/Moshi/Room وتنظيف سجلات Debug عند تفعيل R8.
- `BackHandler` مفعّل في `MainActivity.kt` للتنقل الصحيح عبر زر الرجوع.

## الاختبارات والبناء
```bash
# تشغيل اختبارات Robolectric + JUnit المحلية (من جذر المشروع)
./gradlew :app:testDebugUnitTest

# بناء نسخة التطوير
./gradlew assembleDebug
```
ملاحظة: لا تعدّل `signingConfigs` أو `applicationId` عند التحديث في بيئة AI Studio. لبناء نسخة متجر Play خارجيًا، اضبط متغيرات `KEYSTORE_PATH` و`STORE_PASSWORD` و`KEY_PASSWORD` في بيئة البناء ولا ترفع ملف `.jks` إلى Git.
