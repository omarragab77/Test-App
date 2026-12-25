package com.example.core.security

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.media.MediaDrm
import android.os.Build
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import android.view.WindowManager
import com.example.BuildConfig
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.UUID

data class DeviceTelemetry(
    val model: String,
    val manufacturer: String,
    val androidVersion: String,
    val sdkInt: Int,
    val appVersion: String,
    val androidIdMasked: String,
    val androidIdHash: String,
    val widevineLevel: String,
    val keystoreKeyFingerprint: String,
    val isHardwareKeyReady: Boolean,
    val supportsScreenRecordingDetection: Boolean,
    val isFlagSecureActive: Boolean = true,
    val isAudioCaptureBlocked: Boolean = true,
)

object DeviceSecurityManager {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "sanad_device_binding_key_v1"
    private val WIDEVINE_UUID = UUID(-0x121074568629b532L, -0x5c37d8232ae2de13L)

    private const val TAG = "DeviceSecurityManager"

    fun shouldEnforceFlagSecure(): Boolean = !BuildConfig.DEBUG && !isLikelyEmulator()

    fun enableFlagSecure(activity: Activity): Boolean {
        return try {
            if (shouldEnforceFlagSecure()) {
                activity.window.setFlags(
                    WindowManager.LayoutParams.FLAG_SECURE,
                    WindowManager.LayoutParams.FLAG_SECURE
                )
                true
            } else {
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                Log.i(TAG, "FLAG_SECURE skipped in debug/emulator environment to allow display streaming")
                false
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to update FLAG_SECURE", e)
            false
        }
    }

    @SuppressLint("HardwareIds")
    fun getAndroidId(context: Context): String {
        return try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
                ?.takeIf { it.isNotBlank() } ?: "unknown-device"
        } catch (_: Exception) {
            "unknown-device"
        }
    }

    fun isLikelyEmulator(): Boolean {
        val fingerprint = Build.FINGERPRINT.orEmpty().lowercase()
        val model = Build.MODEL.orEmpty().lowercase()
        val hardware = Build.HARDWARE.orEmpty().lowercase()
        val product = Build.PRODUCT.orEmpty().lowercase()
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
        val brand = Build.BRAND.orEmpty().lowercase()
        val device = Build.DEVICE.orEmpty().lowercase()
        return fingerprint.startsWith("generic") ||
            fingerprint.contains("emulator") ||
            fingerprint.contains("cuttlefish") ||
            model.contains("emulator") ||
            model.contains("android sdk built for") ||
            model.contains("cuttlefish") ||
            hardware.contains("goldfish") ||
            hardware.contains("ranchu") ||
            hardware.contains("cutf_cvm") ||
            hardware.contains("vbox") ||
            product.contains("sdk") ||
            product.contains("emulator") ||
            product.contains("vsoc") ||
            product.contains("cuttlefish") ||
            manufacturer.contains("genymotion") ||
            brand.startsWith("generic") ||
            device.startsWith("generic") ||
            device.contains("vsoc")
    }

    fun getWidevineSecurityLevel(): String {
        if (isLikelyEmulator()) {
            return "L3 (بيئة محاكي — يعمل على أجهزة الطلاب الحقيقية)"
        }
        return try {
            if (!MediaDrm.isCryptoSchemeSupported(WIDEVINE_UUID)) {
                return "غير مدعوم على هذا الجهاز"
            }
            val mediaDrm = MediaDrm(WIDEVINE_UUID)
            val level = try {
                mediaDrm.getPropertyString("securityLevel")
            } finally {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    mediaDrm.close()
                } else {
                    @Suppress("DEPRECATION")
                    mediaDrm.release()
                }
            }
            when (level) {
                "L1" -> "L1 (حماية عتادية عالية)"
                "L2" -> "L2 (حماية متوسطة)"
                "L3" -> "L3 (حماية برمجية — يُنصح بدقة 480p)"
                else -> level ?: "غير محدد"
            }
        } catch (_: Exception) {
            "L3 / غير متاح"
        }
    }

    fun ensureHardwareKeyPair(): Pair<Boolean, String> {
        return try {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            if (!keyStore.containsAlias(KEY_ALIAS)) {
                val generator = KeyPairGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_EC,
                    KEYSTORE_PROVIDER
                )
                val spec = KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
                )
                    .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                    .setDigests(KeyProperties.DIGEST_SHA256)
                    .build()
                generator.initialize(spec)
                generator.generateKeyPair()
            }
            val cert = keyStore.getCertificate(KEY_ALIAS)
            val publicKeyBytes = cert?.publicKey?.encoded ?: ByteArray(0)
            val digest = MessageDigest.getInstance("SHA-256").digest(publicKeyBytes)
            val hex = digest.take(8).joinToString(":") { "%02X".format(it) }
            true to hex
        } catch (_: Exception) {
            false to "غير مدعوم على هذا الجهاز"
        }
    }

    fun signSessionChallenge(challenge: String): String {
        return try {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val privateKey = keyStore.getKey(KEY_ALIAS, null) as? java.security.PrivateKey
                ?: run {
                    ensureHardwareKeyPair()
                    keyStore.getKey(KEY_ALIAS, null) as? java.security.PrivateKey
                } ?: return "unavailable"
            val signature = Signature.getInstance("SHA256withECDSA").apply {
                initSign(privateKey)
                update(challenge.toByteArray(Charsets.UTF_8))
            }.sign()
            Base64.encodeToString(signature, Base64.NO_WRAP).take(28) + "…"
        } catch (_: Exception) {
            "sign-error"
        }
    }

    fun collectTelemetry(context: Context): DeviceTelemetry {
        val rawId = getAndroidId(context)
        val masked = if (rawId.length > 6) {
            "${rawId.take(3)}••••${rawId.takeLast(3)}"
        } else {
            rawId
        }
        val hashHex = try {
            MessageDigest.getInstance("SHA-256")
                .digest(rawId.toByteArray(Charsets.UTF_8))
                .take(6)
                .joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            "n/a"
        }
        val (ready, fingerprint) = ensureHardwareKeyPair()
        val appVer = try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
        return DeviceTelemetry(
            model = Build.MODEL ?: "Android Device",
            manufacturer = Build.MANUFACTURER?.replaceFirstChar { it.uppercase() } ?: "Unknown",
            androidVersion = "Android ${Build.VERSION.RELEASE}",
            sdkInt = Build.VERSION.SDK_INT,
            appVersion = appVer,
            androidIdMasked = masked,
            androidIdHash = hashHex,
            widevineLevel = getWidevineSecurityLevel(),
            keystoreKeyFingerprint = fingerprint,
            isHardwareKeyReady = ready,
            supportsScreenRecordingDetection = Build.VERSION.SDK_INT >= 35,
            isFlagSecureActive = shouldEnforceFlagSecure(),
        )
    }

    fun registerScreenRecordingListener(
        activity: Activity,
        onRecordingChanged: (Boolean) -> Unit
    ): Any? {
        if (Build.VERSION.SDK_INT >= 35) {
            return try {
                val callback = java.util.function.Consumer<Int> { state ->
                    onRecordingChanged(state == 1)
                }
                activity.windowManager.addScreenRecordingCallback(activity.mainExecutor, callback)
                callback
            } catch (_: Exception) {
                null
            }
        }
        return null
    }

    fun unregisterScreenRecordingListener(activity: Activity, token: Any?) {
        if (Build.VERSION.SDK_INT >= 35 && token != null) {
            try {
                @Suppress("UNCHECKED_CAST")
                activity.windowManager.removeScreenRecordingCallback(
                    token as java.util.function.Consumer<Int>
                )
            } catch (_: Exception) {
                // Ignore cleanup exceptions on unsupported builds
            }
        }
    }
}
